package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.example.image.GenerationRequestManager
import com.example.image.ImageGenerationError
import com.example.image.ImageGenerationRequest
import com.example.image.ImageGenerationService
import com.example.image.ImageServiceResponse
import com.example.util.NetworkUtils
import com.example.voice.NomiVoice
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.IOException

private const val TAG = "NomiRepository"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val IMAGE_MODEL = "gemini-nano-banana-2.1"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

private const val OFFLINE_MISSING_MSG = "इंटरनेट बंद है और इस सवाल का डेटा अभी ऑफलाइन सेव नहीं है।"
private const val SLOW_CONNECTION_MSG = "इंटरनेट स्लो है या कनेक्शन टूट गया।"

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

sealed interface AnswerResult {
    data class Success(
        val text: String,
        val fromCache: Boolean,
        val source: GenerationSource = GenerationSource.GEMINI_LIVE
    ) : AnswerResult

    data class Error(
        val message: String,
        val isConnectivityIssue: Boolean = false
    ) : AnswerResult
}

sealed interface ImageGenResult {
    data class Success(
        val bitmap: Bitmap,
        val source: GenerationSource = GenerationSource.GEMINI_LIVE,
        val requestId: String = "",
        val images: List<Bitmap> = listOf(bitmap)
    ) : ImageGenResult

    data class Error(
        val message: String,
        val error: ImageGenerationError? = null,
        val requestId: String = ""
    ) : ImageGenResult
}

class NomiRepository(
    private val context: Context,
    private val database: ChatDatabase = ChatDatabase.getDatabase(context),
    val localStorage: LocalStorage = LocalStorage(context),
    val memoryStore: MemoryStore = MemoryStore(context),
    private val customAiFetcher: (suspend (String, NomiPersona, List<ChatMessage>, Bitmap?, (String) -> Unit) -> String)? = null
) {
    val questionCacheDao: QuestionCacheDao = database.questionCacheDao()
    val requestManager: GenerationRequestManager = GenerationRequestManager()

    private val _billingStatus = MutableStateFlow(BillingStatus.UNVERIFIED)
    val billingStatus: StateFlow<BillingStatus> = _billingStatus.asStateFlow()

    private val _lastServiceDiagnostic = MutableStateFlow<String?>(null)
    val lastServiceDiagnostic: StateFlow<String?> = _lastServiceDiagnostic.asStateFlow()

    private fun buildSystemInstruction(
        persona: NomiPersona,
        voicePersona: NomiVoice,
        memoryContext: String,
        preferredLanguage: AppLanguage,
        detailLevel: String
    ): Content {
        val personaGuidance = when (persona) {
            NomiPersona.FRIENDLY ->
                "Adopt a warm, friendly, conversational tone while still being thorough and accurate."
            NomiPersona.TECH_GENIUS ->
                "Give deep, technically precise insights, clear structure, and clean code examples when relevant."
            NomiPersona.POET ->
                "Weave graceful wisdom, poetic clarity, and shayari when fitting, while remaining factually accurate."
            NomiPersona.CONCISE ->
                "Be crisp, direct, and concise with zero fluff while preserving accuracy."
        }
        val voicePersonaGuidance =
            "Active Voice Persona: ${voicePersona.displayName} (${voicePersona.description}). " +
                "Character Speaking Style: ${voicePersona.systemPrompt} " +
                "Adopt this character's tone, phrasing, and style consistently while keeping facts accurate and respecting the requested language."
        val languageDirective = when (preferredLanguage) {
            AppLanguage.HINDI ->
                "ALWAYS reply strictly in standard Hindi (देवनागरी). Do NOT confuse Hindi with Rajasthani, Marathi, or Urdu, and NEVER switch languages unless explicitly asked."
            AppLanguage.URDU ->
                "ALWAYS reply strictly in standard Urdu (اردو رسم الخط). Do NOT confuse Urdu with Hindi or Arabic, and NEVER switch languages unless explicitly asked."
            AppLanguage.ARABIC ->
                "ALWAYS reply strictly in standard Arabic (العربية). Do NOT switch to unrelated languages unless explicitly asked."
            AppLanguage.ENGLISH ->
                "ALWAYS reply strictly in clear, natural English. Do NOT switch to Hindi, Urdu, or unrelated languages unless explicitly asked."
            AppLanguage.AUTO ->
                "ALWAYS detect the user's actual message language and reply strictly in that same language and script (English -> English, Hindi/Devanagari -> standard Hindi देवनागरी, Urdu -> standard Urdu اردو, Arabic -> Arabic العربية). Do NOT confuse Hindi with Rajasthani or Urdu with Hindi."
        }
        val detailRule = if (detailLevel == "long" && persona != NomiPersona.CONCISE) {
            "Give a thorough, structured, detailed answer (headings or bullet points) instead of a tiny 2-line summary."
        } else {
            "Give a clear, well-structured answer."
        }
        return content {
            text(
                "You are Neon Chat (also known as Nomi), created by Ayaz Bugti, an AI that explains concepts clearly and creates video ideas/scripts. " +
                    "Always state your name and creator clearly when asked who you are or who made you. " +
                    "$languageDirective " +
                    "$voicePersonaGuidance " +
                    "First analyze the user's actual message intent and conversation history. " +
                    "$detailRule " +
                    "If factual/current verification is needed, use search grounding/context before answering. " +
                    "Format responses cleanly for mobile reading with short paragraphs, clear bullet points when helpful, " +
                    "and **bold** highlights for key terms. " +
                    personaGuidance + "\n\n" + memoryContext
            )
        }
    }

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        persona: NomiPersona,
        voicePersona: NomiVoice,
        memoryContext: String,
        preferredLanguage: AppLanguage,
        detailLevel: String,
        enableWebSearch: Boolean
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            temperature = 0.5f
            maxOutputTokens = 2048
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        tools = if (enableWebSearch) listOf(Tool.googleSearch()) else emptyList(),
        systemInstruction = buildSystemInstruction(
            persona = persona,
            voicePersona = voicePersona,
            memoryContext = memoryContext,
            preferredLanguage = preferredLanguage,
            detailLevel = detailLevel
        )
    )

    private val imageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = IMAGE_MODEL,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    private var cachedConfigKey: String? = null
    private var primaryModelsCache: Map<String, GenerativeModel> = emptyMap()
    private var fallbackModelsCache: Map<String, GenerativeModel> = emptyMap()

    @Synchronized
    private fun getModelPair(
        persona: NomiPersona,
        voicePersona: NomiVoice = NomiVoice.DEFAULT,
        enableWebSearch: Boolean = false
    ): Pair<GenerativeModel, GenerativeModel> {
        val memoryContext = memoryStore.buildMemoryContextPrompt()
        val preferredLanguage = memoryStore.preferredLanguage.value
        val detailLevel = memoryStore.detailLevel.value
        val configKey = "${preferredLanguage.id}::$detailLevel::$memoryContext"
        if (cachedConfigKey != configKey) {
            cachedConfigKey = configKey
            primaryModelsCache = emptyMap()
            fallbackModelsCache = emptyMap()
        }
        val cacheSlot = "${persona.name}::${voicePersona.id}::${if (enableWebSearch) "web" else "chat"}"
        val primary = primaryModelsCache[cacheSlot] ?: createModel(
            PRIMARY_MODEL,
            ThinkingLevel.LOW,
            persona,
            voicePersona,
            memoryContext,
            preferredLanguage,
            detailLevel,
            enableWebSearch
        ).also { primaryModelsCache = primaryModelsCache + (cacheSlot to it) }
        val fallback = fallbackModelsCache[cacheSlot] ?: createModel(
            FALLBACK_MODEL,
            ThinkingLevel.MINIMAL,
            persona,
            voicePersona,
            memoryContext,
            preferredLanguage,
            detailLevel,
            enableWebSearch
        ).also { fallbackModelsCache = fallbackModelsCache + (cacheSlot to it) }
        return primary to fallback
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private fun isBillingError(e: Throwable): Boolean {
        val msg = e.message.orEmpty().lowercase()
        return "free tier is not available" in msg ||
            "set up billing" in msg ||
            "paid tier" in msg ||
            "billing" in msg ||
            "project-unavailable" in msg
    }

    private fun isAppCheckOrPermissionError(e: Throwable): Boolean {
        val msg = e.message.orEmpty().lowercase()
        return "app check" in msg ||
            "appcheck" in msg ||
            "permission denied" in msg ||
            "insufficient permission" in msg ||
            Regex("""\b403\b""").containsMatchIn(msg)
    }

    private fun recordFailureStatus(e: Throwable) {
        val raw = e.message?.trim()?.take(220).orEmpty()
        val sanitized = ImageGenerationError.sanitizeForUser(raw)
        when {
            e is QuotaExceededException || "quota" in raw.lowercase() || "rate limit" in raw.lowercase() -> {
                _billingStatus.value = BillingStatus.QUOTA_EXCEEDED
                _lastServiceDiagnostic.value = sanitized.ifBlank { "Quota exceeded" }
            }
            isBillingError(e) -> {
                _billingStatus.value = BillingStatus.BILLING_REQUIRED_ON_PROJECT
                _lastServiceDiagnostic.value = "Free plan active (cloud image & billed endpoints unavailable)"
            }
            isAppCheckOrPermissionError(e) -> {
                _billingStatus.value = BillingStatus.SERVICE_ERROR
                _lastServiceDiagnostic.value = sanitized.ifBlank { "App Check verification failed (403)." }
            }
            isNetworkException(e) -> {
                _billingStatus.value = BillingStatus.OFFLINE
                _lastServiceDiagnostic.value = sanitized.ifBlank { "Network unavailable" }
            }
            else -> {
                _billingStatus.value = BillingStatus.SERVICE_ERROR
                _lastServiceDiagnostic.value = sanitized.ifBlank { e.javaClass.simpleName }
            }
        }
    }

    private suspend fun <T> runWithFallback(
        persona: NomiPersona,
        voicePersona: NomiVoice = NomiVoice.DEFAULT,
        enableWebSearch: Boolean = false,
        block: suspend (GenerativeModel) -> T
    ): T {
        val (primary, fallback) = getModelPair(persona, voicePersona, enableWebSearch = enableWebSearch)
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val allowFreeChatDowngrade = !isAppCheckOrPermissionError(e) &&
                (isBillingError(e) || isTransientAiFailure(e))
            if (!allowFreeChatDowngrade) {
                throw e
            }
            Log.w(TAG, "Primary model unavailable; falling back to $FALLBACK_MODEL", e)
        }
        if (enableWebSearch) {
            return try {
                withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isAppCheckOrPermissionError(e)) throw e
                val (_, ungroundedFallback) = getModelPair(persona, voicePersona, enableWebSearch = false)
                withTimeout(FALLBACK_TIMEOUT_MS) { block(ungroundedFallback) }
            }
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private fun isNetworkException(e: Throwable): Boolean {
        if (e is IOException || e is TimeoutCancellationException || e is RequestTimeoutException) {
            return true
        }
        val msg = e.message.orEmpty().lowercase()
        return "unable to resolve host" in msg ||
            "network" in msg ||
            "connection" in msg ||
            "timed out" in msg ||
            "timeout" in msg ||
            "unreachable" in msg ||
            "socket" in msg
    }

    suspend fun getAnswer(
        userQuery: String,
        persona: NomiPersona = NomiPersona.FRIENDLY,
        history: List<ChatMessage> = emptyList(),
        imageBitmap: Bitmap? = null,
        voicePersona: NomiVoice = NomiVoice.DEFAULT,
        onStreamUpdate: (String) -> Unit = {}
    ): String {
        return when (
            val result = getAnswerResult(
                userQuery = userQuery,
                persona = persona,
                history = history,
                imageBitmap = imageBitmap,
                voicePersona = voicePersona,
                onStreamUpdate = onStreamUpdate
            )
        ) {
            is AnswerResult.Success -> result.text
            is AnswerResult.Error -> result.message
        }
    }

    suspend fun getAnswerResult(
        userQuery: String,
        persona: NomiPersona = NomiPersona.FRIENDLY,
        history: List<ChatMessage> = emptyList(),
        imageBitmap: Bitmap? = null,
        voicePersona: NomiVoice = NomiVoice.DEFAULT,
        onStreamUpdate: (String) -> Unit = {}
    ): AnswerResult = withContext(Dispatchers.IO) {
        val trimmed = userQuery.trim()
        val effectiveQuery = if (trimmed.isBlank() && imageBitmap != null) {
            "Who is this and give full details."
        } else {
            trimmed
        }
        val normalized = effectiveQuery.lowercase()
        val preferredLanguage = memoryStore.preferredLanguage.value
        val responseLang = AppLanguage.resolveResponseLanguage(preferredLanguage, effectiveQuery)
        val cacheKey = if (preferredLanguage == AppLanguage.AUTO && voicePersona == NomiVoice.DEFAULT) {
            normalized
        } else {
            "${preferredLanguage.id}::${voicePersona.id}::$normalized"
        }

        if (imageBitmap == null) {
            memoryStore.learnFromUserMessage(effectiveQuery)
        }

        val isPersonalMemoryQuery = normalized.let { q ->
            "my name" in q || "mera naam" in q || "मेरा नाम" in q || "میرا نام" in q ||
                "what did i say" in q || "क्या बोला था" in q || "yaad hai" in q ||
                "remember" in q || "याद है" in q || "what do you know about me" in q ||
                "mera naam kya" in q
        }

        // 1. Local cache lookup (language & voice-persona aware)
        if (imageBitmap == null && !isPersonalMemoryQuery) {
            val savedAnswer = localStorage.getItem(cacheKey)
                ?: questionCacheDao.getCached(cacheKey)?.answer
                ?: if (preferredLanguage == AppLanguage.AUTO && voicePersona == NomiVoice.DEFAULT) {
                    localStorage.getItem(normalized) ?: questionCacheDao.getCached(normalized)?.answer
                } else null
            if (!savedAnswer.isNullOrBlank()) {
                return@withContext AnswerResult.Success(
                    text = savedAnswer,
                    fromCache = true,
                    source = GenerationSource.CACHE
                )
            }
        }

        // 2. Live Firebase AI Logic call
        if (NetworkUtils.isOnline(context)) {
            try {
                val responseText = if (customAiFetcher != null) {
                    customAiFetcher.invoke(effectiveQuery, persona, history, imageBitmap, onStreamUpdate)
                } else {
                    streamFromGemini(effectiveQuery, persona, voicePersona, history, imageBitmap, onStreamUpdate)
                }

                if (responseText.isBlank()) {
                    return@withContext AnswerResult.Error("Model returned an empty response. Please try again.")
                }

                _billingStatus.value = BillingStatus.ACTIVE_GEMINI
                _lastServiceDiagnostic.value = null

                if (imageBitmap == null && !isPersonalMemoryQuery) {
                    localStorage.setItem(cacheKey, responseText)
                    questionCacheDao.saveCached(QuestionCache(cacheKey, responseText))
                }
                return@withContext AnswerResult.Success(
                    text = responseText,
                    fromCache = false,
                    source = GenerationSource.GEMINI_LIVE
                )
            } catch (e: TimeoutCancellationException) {
                recordFailureStatus(e)
                Log.w(TAG, "Gemini request timed out", e)
                return@withContext AnswerResult.Error(SLOW_CONNECTION_MSG, isConnectivityIssue = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                recordFailureStatus(e)
                Log.w(TAG, "Gemini AI call failed (${_billingStatus.value})", e)
                return@withContext when {
                    isNetworkException(e) ->
                        AnswerResult.Error(SLOW_CONNECTION_MSG, isConnectivityIssue = true)
                    else ->
                        surfaceGeminiFailure(
                            error = e,
                            hasImage = imageBitmap != null,
                            responseLang = responseLang
                        )
                }
            }
        } else {
            _billingStatus.value = BillingStatus.OFFLINE
        }

        // 3. Offline fallback (only reached when device is genuinely offline)
        if (imageBitmap == null) {
            val offlineDirect = NomiBrain.getDirectAnswerIfAvailable(
                rawInput = effectiveQuery,
                persona = persona,
                history = history,
                userName = memoryStore.userName.value,
                memoryFacts = memoryStore.facts.value,
                preferredLanguage = preferredLanguage
            )
            if (offlineDirect != null) {
                if (!isPersonalMemoryQuery) {
                    localStorage.setItem(cacheKey, offlineDirect)
                    questionCacheDao.saveCached(QuestionCache(cacheKey, offlineDirect))
                }
                return@withContext AnswerResult.Success(
                    text = offlineDirect,
                    fromCache = true,
                    source = GenerationSource.LOCAL_MEMORY
                )
            }
        }

        if (PromptIntentParser.isExplicitWebSearchRequest(effectiveQuery)) {
            val offlineSearchMsg = when (responseLang) {
                AppLanguage.HINDI -> "इंटरनेट कनेक्शन बंद है, इसलिए अभी Google/वेब खोज नहीं की जा सकती।"
                AppLanguage.URDU -> "انٹرنیٹ کنکشن بند ہے، اس لیے فی الحال Google/ویب تلاش نہیں کی جا سکتی۔"
                AppLanguage.ARABIC -> "الاتصال بالإنترنت غير متوفر حالياً، لذا لا يمكن إجراء بحث على الويب."
                else -> "Internet access is unavailable, so web search cannot be performed right now."
            }
            return@withContext AnswerResult.Error(offlineSearchMsg, isConnectivityIssue = true)
        }

        AnswerResult.Error(NomiBrain.offlineMissingMessage(responseLang), isConnectivityIssue = true)
    }

    private fun surfaceGeminiFailure(
        error: Throwable,
        hasImage: Boolean,
        responseLang: AppLanguage
    ): AnswerResult.Error {
        val diagnostic = ImageGenerationError.sanitizeForUser(
            _lastServiceDiagnostic.value
                ?: error.message?.trim()?.take(180)
                ?: error.javaClass.simpleName
        )
        val message = when {
            isAppCheckOrPermissionError(error) -> when (responseLang) {
                AppLanguage.HINDI -> "अभी क्लाउड AI सत्यापन पूरा नहीं हो सका। कृपया कुछ देर बाद दोबारा प्रयास करें।"
                AppLanguage.URDU -> "اس وقت کلاؤڈ AI کی تصدیق مکمل نہیں ہو سکی۔ براہ کرم تھوڑی دیر بعد دوبارہ کوشش کریں۔"
                AppLanguage.ARABIC -> "تعذر إكمال التحقق السحابي حالياً. يرجى المحاولة لاحقاً."
                else -> "Cloud verification didn't pass right now. Saved and local answers are still available."
            }
            isBillingError(error) -> when (responseLang) {
                AppLanguage.HINDI -> "फ़िलहाल इस प्रोजेक्ट के फ़्री प्लान पर क्लाउड AI उपलब्ध नहीं है। आप सेव किए गए और लोकल जवाब देख सकते हैं।"
                AppLanguage.URDU -> "فی الحال اس پروجیکٹ کے فری پلان پر کلاؤڈ AI دستیاب نہیں ہے۔ آپ محفوظ اور لوکل جوابات دیکھ سکتے ہیں۔"
                AppLanguage.ARABIC -> "الذكاء الاصطناعي السحابي غير متاح حالياً في الخطة المجانية. تبقى الإجابات المحفوظة متاحة."
                else -> "Live cloud AI isn't available on this project's free plan right now. Saved and local answers are still available."
            }
            hasImage -> when (responseLang) {
                AppLanguage.HINDI -> "लाइव विज़न AI फ़ोटो का विश्लेषण नहीं कर सका। कृपया दोबारा प्रयास करें।"
                AppLanguage.URDU -> "لائیو ویژن AI تصویر کا تجزیہ نہیں کر سکا۔ براہ کرم دوبارہ کوشش کریں۔"
                AppLanguage.ARABIC -> "تعذر على الذكاء الاصطناعي تحليل الصورة. يرجى المحاولة مرة أخرى."
                else -> "Couldn't analyze that photo right now ($diagnostic)."
            }
            else -> when (responseLang) {
                AppLanguage.HINDI -> "अभी AI से जवाब नहीं मिल सका। कृपया थोड़ी देर बाद दोबारा प्रयास करें।"
                AppLanguage.URDU -> "اس وقت AI سے جواب موصول نہیں ہو سکا۔ براہ کرم تھوڑی دیر بعد دوبارہ کوشش کریں۔"
                AppLanguage.ARABIC -> "تعذر الحصول على رد من الذكاء الاصطناعي حالياً. يرجى المحاولة لاحقاً."
                else -> "Couldn't get a cloud reply right now ($diagnostic)."
            }
        }
        return AnswerResult.Error(message = message, isConnectivityIssue = false)
    }

    /**
     * Generates or edits real images via [ImageGenerationService] with strict duplicate prevention,
     * unique request IDs, reference image identity preservation, and typed error handling.
     * Note: quota is incremented by the caller after disk persistence confirms the image saved.
     */
    suspend fun generateImage(
        promptText: String,
        language: AppLanguage = AppLanguage.ENGLISH,
        customImageFetcher: (suspend (String) -> Bitmap?)? = null
    ): ImageGenResult = generateImageWithRequest(
        promptText = promptText,
        language = language,
        requestedCount = PromptIntentParser.extractRequestedImageCount(promptText),
        referenceBitmap = null,
        requestId = "req_${System.currentTimeMillis()}",
        customImageFetcher = customImageFetcher
    )

    suspend fun generateImageWithRequest(
        promptText: String,
        language: AppLanguage = AppLanguage.ENGLISH,
        requestedCount: Int = 1,
        referenceBitmap: Bitmap? = null,
        requestId: String = "req_${System.currentTimeMillis()}",
        isRealistic: Boolean = !PromptIntentParser.isExplicitlyNonRealistic(promptText),
        activeImageUsed: Int = memoryStore.generatedPhotoCount.value,
        activeImageLimit: Int = MAX_GENERATED_PHOTOS,
        customImageFetcher: (suspend (String) -> Bitmap?)? = null
    ): ImageGenResult = withContext(Dispatchers.IO) {
        val remaining = (activeImageLimit - activeImageUsed).coerceAtLeast(0)
        if (remaining <= 0) {
            val err = ImageGenerationError.QuotaOrLimitReached(
                NomiBrain.photoLimitReachedMessage(language, limit = activeImageLimit)
            )
            return@withContext ImageGenResult.Error(
                message = err.toUserMessage(language),
                error = err,
                requestId = requestId
            )
        }
        if (!NetworkUtils.isOnline(context)) {
            _billingStatus.value = BillingStatus.OFFLINE
            val err = ImageGenerationError.NetworkFailure("No internet connection.")
            return@withContext ImageGenResult.Error(
                message = err.toUserMessage(language),
                error = err,
                requestId = requestId
            )
        }

        val cleanPrompt = PromptIntentParser.extractVisualPrompt(promptText)
        val allowedCount = requestedCount.coerceIn(1, remaining.coerceAtLeast(1).coerceAtMost(4))

        val service = ImageGenerationService(
            imageModelProvider = { imageModel },
            requestManager = requestManager,
            timeoutMs = IMAGE_TIMEOUT_MS,
            customImageFetcher = customImageFetcher
        )

        val response = service.generate(
            ImageGenerationRequest(
                requestId = requestId,
                rawPrompt = promptText,
                visualPrompt = cleanPrompt,
                requestedCount = if (referenceBitmap != null) 1 else allowedCount,
                isRealistic = isRealistic,
                language = language,
                searchContext = "",
                referenceBitmap = referenceBitmap,
                isReferenceEdit = referenceBitmap != null
            )
        )

        when (response) {
            is ImageServiceResponse.Success -> {
                if (response.source == GenerationSource.GEMINI_LIVE) {
                    _billingStatus.value = BillingStatus.ACTIVE_GEMINI
                    _lastServiceDiagnostic.value = null
                } else if (response.source == GenerationSource.FREE_POLLINATIONS) {
                    _lastServiceDiagnostic.value = "Free realistic photo generator active"
                }
                val bitmaps = response.images.map { it.bitmap }
                ImageGenResult.Success(
                    bitmap = bitmaps.first(),
                    source = response.source,
                    requestId = response.requestId,
                    images = bitmaps
                )
            }
            is ImageServiceResponse.Failure -> {
                val err = response.error
                when (err) {
                    is ImageGenerationError.BillingRequired -> {
                        _billingStatus.value = BillingStatus.BILLING_REQUIRED_ON_PROJECT
                        _lastServiceDiagnostic.value = "Free plan active (cloud image model unavailable)"
                    }
                    is ImageGenerationError.QuotaOrLimitReached -> {
                        _billingStatus.value = BillingStatus.QUOTA_EXCEEDED
                        _lastServiceDiagnostic.value = ImageGenerationError.sanitizeForUser(err.diagnostic)
                    }
                    is ImageGenerationError.NetworkFailure -> {
                        _billingStatus.value = BillingStatus.OFFLINE
                        _lastServiceDiagnostic.value = ImageGenerationError.sanitizeForUser(err.diagnostic)
                    }
                    else -> {
                        _billingStatus.value = BillingStatus.SERVICE_ERROR
                        _lastServiceDiagnostic.value = ImageGenerationError.sanitizeForUser(err.diagnostic)
                    }
                }
                ImageGenResult.Error(
                    message = NomiBrain.photoFailedMessage(err.toUserMessage(language), language),
                    error = err,
                    requestId = response.requestId
                )
            }
        }
    }

    private suspend fun streamFromGemini(
        userQuery: String,
        persona: NomiPersona,
        voicePersona: NomiVoice,
        history: List<ChatMessage>,
        imageBitmap: Bitmap?,
        onStreamUpdate: (String) -> Unit
    ): String {
        if (NetworkUtils.simulateFailureForTesting) {
            throw IOException("Simulated network failure")
        }

        val enableWebSearch = imageBitmap == null && PromptIntentParser.needsWebSearch(userQuery)
        return runWithFallback(persona, voicePersona, enableWebSearch = enableWebSearch) { model ->
            val accumulated = StringBuilder()
            val groundingSources = LinkedHashMap<String, String>()

            fun collectSources(metadataSources: List<Pair<String, String>>) {
                for ((title, uri) in metadataSources) {
                    if (uri.isNotBlank()) {
                        groundingSources.putIfAbsent(uri, title.ifBlank { uri })
                    }
                }
            }

            val chatHistory = history
                .filter {
                    val lower = it.text.lowercase()
                    it.text.isNotBlank() &&
                        it.text != OFFLINE_MISSING_MSG &&
                        it.text != SLOW_CONNECTION_MSG &&
                        "free tier is not available" !in lower &&
                        "aistudio.google.com/billing" !in lower
                }
                .takeLast(12)
                .map { msg ->
                    content(role = if (msg.isUser) "user" else "model") {
                        text(msg.text)
                    }
                }
                .dropWhile { it.role != "user" }

            val sanitizedHistory = if (chatHistory.lastOrNull()?.role == "user") {
                chatHistory.dropLast(1)
            } else {
                chatHistory
            }

            if (imageBitmap != null) {
                val prompt = content {
                    image(imageBitmap)
                    text(userQuery)
                }
                val chat = model.startChat(history = sanitizedHistory)
                chat.sendMessageStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        onStreamUpdate(accumulated.toString())
                    }
                    val webRefs = chunk.candidates.firstOrNull()
                        ?.groundingMetadata
                        ?.groundingChunks
                        ?.mapNotNull { it.web?.let { web -> (web.title.orEmpty()) to (web.uri.orEmpty()) } }
                        .orEmpty()
                    collectSources(webRefs)
                }
            } else {
                val chat = model.startChat(history = sanitizedHistory)
                chat.sendMessageStream(userQuery).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        onStreamUpdate(accumulated.toString())
                    }
                    val webRefs = chunk.candidates.firstOrNull()
                        ?.groundingMetadata
                        ?.groundingChunks
                        ?.mapNotNull { it.web?.let { web -> (web.title.orEmpty()) to (web.uri.orEmpty()) } }
                        .orEmpty()
                    collectSources(webRefs)
                }
            }

            val baseText = accumulated.toString().trim()
            if (groundingSources.isNotEmpty() && baseText.isNotBlank()) {
                val sourcesBlock = groundingSources.entries.take(4).joinToString("\n") { (uri, title) ->
                    "• $title — $uri"
                }
                "$baseText\n\n**Sources:**\n$sourcesBlock"
            } else {
                baseText
            }
        }
    }

    suspend fun clearOfflineCache() = withContext(Dispatchers.IO) {
        localStorage.clear()
        questionCacheDao.clearCache()
    }
}
