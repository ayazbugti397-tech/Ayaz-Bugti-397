package com.example.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.brain.AiBrain
import com.example.data.AnswerResult
import com.example.data.AppLanguage
import com.example.data.BillingStatus
import com.example.data.ChatDatabase
import com.example.data.ChatMessage
import com.example.data.DislikeReport
import com.example.data.FEEDBACK_EMAIL
import com.example.data.FeedbackReporter
import com.example.data.FirestoreAdminRepository
import com.example.data.FirestoreFeedbackItem
import com.example.data.FirestoreUserQuota
import com.example.data.ImageGenResult
import com.example.data.MAX_GENERATED_PHOTOS
import com.example.data.NomiBrain
import com.example.data.NomiPersona
import com.example.data.NomiRepository
import com.example.data.PromptIntent
import com.example.data.PromptIntentParser
import com.example.data.PromptSource
import com.example.data.RequestKind
import com.example.data.checkAdminAccess
import com.example.image.ImageGenerationError
import com.example.image.ImageReferenceProcessor
import com.example.image.ReferenceImageResult
import com.example.admin.ManagedAccountStatus
import com.example.admin.ManagedUserAccount
import com.example.ui.theme.AccentColorOption
import com.example.util.AppCheckStatus
import com.example.util.ImageUtils
import com.example.util.checkAndRefreshAppCheckToken
import com.example.util.safeGetAppCheckToken
import com.example.util.saveDebugAppCheckToken
import com.example.voice.NomiVoice
import com.example.voice.VoiceManager
import com.example.voice.VoiceTone
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

private const val TAG = "ChatViewModel"
private const val PREFS_NAME = "nomi_ui_prefs"
private const val KEY_DARK_THEME = "is_dark_theme"
private const val KEY_ACCENT_COLOR = "accent_color_id"
private const val KEY_ACCOUNT_NAME = "account_name"
private const val KEY_NOTIFICATIONS = "notifications_enabled"
private const val DEFAULT_ACCOUNT_NAME = ""

class ChatViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val chatDao = ChatDatabase.getDatabase(application).chatDao()
    val repository = NomiRepository(application)
    val voiceManager = VoiceManager(application)
    private val firestoreAdminRepo: FirestoreAdminRepository by lazy {
        FirestoreAdminRepository(getApplication())
    }

    private var userQuotaListenerJob: Job? = null
    private var adminUsersListenerJob: Job? = null
    private var adminFeedbackListenerJob: Job? = null
    private var activeFirestoreUid: String? = null

    private val submissionInFlight = AtomicBoolean(false)

    val messages: StateFlow<List<ChatMessage>> = chatDao.getAllMessages()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _inputText = MutableStateFlow("")
    val inputText: StateFlow<String> = _inputText.asStateFlow()

    private val _selectedImageUri = MutableStateFlow<Uri?>(null)
    val selectedImageUri: StateFlow<Uri?> = _selectedImageUri.asStateFlow()

    private val _isBotTyping = MutableStateFlow(false)
    val isBotTyping: StateFlow<Boolean> = _isBotTyping.asStateFlow()

    private val _streamingText = MutableStateFlow<String?>(null)
    val streamingText: StateFlow<String?> = _streamingText.asStateFlow()

    private val _isDarkTheme = MutableStateFlow(prefs.getBoolean(KEY_DARK_THEME, false))
    val isDarkTheme: StateFlow<Boolean> = _isDarkTheme.asStateFlow()

    private val _accentOption = MutableStateFlow(
        AccentColorOption.fromId(prefs.getString(KEY_ACCENT_COLOR, AccentColorOption.BLUE.id))
    )
    val accentOption: StateFlow<AccentColorOption> = _accentOption.asStateFlow()

    private val _accountName = MutableStateFlow(
        prefs.getString(KEY_ACCOUNT_NAME, DEFAULT_ACCOUNT_NAME)?.trim().orEmpty()
    )
    val accountName: StateFlow<String> = _accountName.asStateFlow()

    val memoryFacts: StateFlow<List<String>> = repository.memoryStore.facts
    val preferredLanguage: StateFlow<AppLanguage> = repository.memoryStore.preferredLanguage
    val generatedPhotoCount: StateFlow<Int> = repository.memoryStore.generatedPhotoCount
    val totalPromptsCount: StateFlow<Int> = repository.memoryStore.totalPromptsCount
    val billingStatus: StateFlow<BillingStatus> = repository.billingStatus
    val lastServiceDiagnostic: StateFlow<String?> = repository.lastServiceDiagnostic

    private val _currentUserQuota = MutableStateFlow<FirestoreUserQuota?>(null)
    val currentUserQuota: StateFlow<FirestoreUserQuota?> = _currentUserQuota.asStateFlow()

    private val _managedUsers = MutableStateFlow<List<ManagedUserAccount>>(emptyList())
    val managedUsers: StateFlow<List<ManagedUserAccount>> = _managedUsers.asStateFlow()

    private val _liveFeedbackItems = MutableStateFlow<List<FirestoreFeedbackItem>>(emptyList())
    val liveFeedbackItems: StateFlow<List<FirestoreFeedbackItem>> = _liveFeedbackItems.asStateFlow()

    private val _adminFirestoreError = MutableStateFlow<String?>(null)
    val adminFirestoreError: StateFlow<String?> = _adminFirestoreError.asStateFlow()

    private val _appCheckStatus = MutableStateFlow<AppCheckStatus>(AppCheckStatus.Unknown)
    val appCheckStatus: StateFlow<AppCheckStatus> = _appCheckStatus.asStateFlow()

    private val _notificationsEnabled = MutableStateFlow(prefs.getBoolean(KEY_NOTIFICATIONS, true))
    val notificationsEnabled: StateFlow<Boolean> = _notificationsEnabled.asStateFlow()

    private val _cachedCount = MutableStateFlow(0)
    val cachedCount: StateFlow<Int> = _cachedCount.asStateFlow()

    private val _currentPersona = MutableStateFlow(NomiPersona.FRIENDLY)
    val currentPersona: StateFlow<NomiPersona> = _currentPersona.asStateFlow()

    private val _speakingMessageId = MutableStateFlow<Long?>(null)
    val speakingMessageId: StateFlow<Long?> = _speakingMessageId.asStateFlow()

    private val _userFeedbackMessage = MutableStateFlow<String?>(null)
    val userFeedbackMessage: StateFlow<String?> = _userFeedbackMessage.asStateFlow()

    private val _isLiveMode = MutableStateFlow(false)
    val isLiveMode: StateFlow<Boolean> = _isLiveMode.asStateFlow()

    private val _isGeneratingImage = MutableStateFlow(false)
    val isGeneratingImage: StateFlow<Boolean> = _isGeneratingImage.asStateFlow()

    private val _pendingVoiceReview = MutableStateFlow(false)
    val pendingVoiceReview: StateFlow<Boolean> = _pendingVoiceReview.asStateFlow()

    private val _lastImageError = MutableStateFlow<ImageGenerationError?>(null)
    val lastImageError: StateFlow<ImageGenerationError?> = _lastImageError.asStateFlow()

    private var pendingInputSource: PromptSource = PromptSource.TEXT
    val activeGenerationJob = repository.requestManager.activeJob

    init {
        repository.memoryStore.setUserName(_accountName.value)
        viewModelScope.launch {
            repository.memoryStore.userName.collect { learnedName ->
                if (learnedName != _accountName.value) {
                    _accountName.value = learnedName
                    prefs.edit().putString(KEY_ACCOUNT_NAME, learnedName).apply()
                }
            }
        }
        viewModelScope.launch {
            voiceManager.isSpeaking.collect { isSpeaking ->
                if (!isSpeaking) {
                    _speakingMessageId.value = null
                }
            }
        }
        refreshCacheCount()
    }

    fun refreshCacheCount() {
        viewModelScope.launch(Dispatchers.IO) {
            _cachedCount.value = repository.questionCacheDao.getCacheCount()
        }
    }

    fun onInputChanged(text: String) {
        _inputText.value = text
        if (text.isBlank()) {
            _pendingVoiceReview.value = false
            pendingInputSource = PromptSource.TEXT
        }
    }

    fun clearLastImageError() {
        _lastImageError.value = null
    }

    fun onPhotoSelected(uri: Uri?) {
        _selectedImageUri.value = uri
    }

    fun clearSelectedImage() {
        _selectedImageUri.value = null
    }

    fun setDarkTheme(dark: Boolean) {
        _isDarkTheme.value = dark
        prefs.edit().putBoolean(KEY_DARK_THEME, dark).apply()
    }

    fun toggleTheme() {
        setDarkTheme(!_isDarkTheme.value)
    }

    fun setAccentColor(option: AccentColorOption) {
        _accentOption.value = option
        prefs.edit().putString(KEY_ACCENT_COLOR, option.id).apply()
    }

    fun setPreferredLanguage(language: AppLanguage, announce: Boolean = true) {
        repository.memoryStore.setPreferredLanguage(language)
        if (announce) {
            notifyUser("Language: ${language.displayName} (${language.nativeLabel})")
        }
    }

    fun setAccountName(name: String) {
        val clean = name.trim()
        _accountName.value = clean
        prefs.edit().putString(KEY_ACCOUNT_NAME, clean).apply()
        repository.memoryStore.setUserName(clean)
        notifyUser(if (clean.isNotBlank()) "Account: $clean" else "Display name cleared")
    }

    fun clearAccountName() {
        _accountName.value = ""
        prefs.edit().putString(KEY_ACCOUNT_NAME, "").apply()
        repository.memoryStore.setUserName("")
    }

    fun syncGoogleAccountName(name: String) {
        val clean = name.trim()
        if (clean.isBlank() || clean == _accountName.value) return
        _accountName.value = clean
        prefs.edit().putString(KEY_ACCOUNT_NAME, clean).apply()
        repository.memoryStore.setUserName(clean)
    }

    fun addMemoryFact(fact: String) {
        repository.memoryStore.addFact(fact)
        notifyUser("Saved to memory")
    }

    fun removeMemoryFact(fact: String) {
        repository.memoryStore.removeFact(fact)
        notifyUser("Memory removed")
    }

    fun clearMemoryFacts() {
        repository.memoryStore.clearFacts()
        notifyUser("Memory facts cleared")
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        _notificationsEnabled.value = enabled
        prefs.edit().putBoolean(KEY_NOTIFICATIONS, enabled).apply()
    }

    fun setPersona(persona: NomiPersona) {
        _currentPersona.value = persona
        notifyUser("Persona: ${persona.title}")
    }

    fun setVoiceTone(tone: VoiceTone) {
        voiceManager.setVoiceTone(tone)
        notifyUser("Voice: ${tone.englishLabel}")
    }

    fun setSelectedVoice(voice: NomiVoice, preview: Boolean = true) {
        voiceManager.setVoice(voice)
        if (preview) {
            voiceManager.speak(
                text = voice.previewSampleText(preferredLanguage.value),
                voice = voice,
                language = preferredLanguage.value
            )
        }
        notifyUser(voice.displayName)
    }

    fun previewVoicePersona(voice: NomiVoice, customMessage: String): String {
        voiceManager.setVoice(voice)
        val cleanQuestion = customMessage.trim().ifBlank { "नमस्ते" }
        val previewReply = "[${voice.displayName}] \"$cleanQuestion\" — ${voice.previewSampleText(preferredLanguage.value)}"
        voiceManager.speak(
            text = previewReply,
            voice = voice,
            language = preferredLanguage.value
        )
        return previewReply
    }

    fun setAutoSpeak(enabled: Boolean) {
        voiceManager.setAutoSpeak(enabled)
        notifyUser(if (enabled) "Auto-Speak enabled" else "Auto-Speak disabled")
    }

    fun setLiveMode(active: Boolean) {
        _isLiveMode.value = active
        if (active) {
            notifyUser("Live voice mode started")
        }
    }

    private fun notifyUser(msg: String) {
        if (_notificationsEnabled.value) {
            _userFeedbackMessage.value = msg
        }
    }

    fun clearFeedback() {
        _userFeedbackMessage.value = null
    }

    fun generatePhoto(
        promptText: String,
        displayUserText: String? = null,
        referenceUri: Uri? = null,
        requestedCount: Int = PromptIntentParser.extractRequestedImageCount(promptText),
        isRealistic: Boolean = !PromptIntentParser.isExplicitlyNonRealistic(promptText)
    ) {
        val cleanPrompt = PromptIntentParser.extractVisualPrompt(promptText)
        val userBubbleText = displayUserText?.trim()?.ifBlank { "Create image: $cleanPrompt" }
            ?: "Create image: $cleanPrompt"
        if (cleanPrompt.isBlank() && referenceUri == null) return

        val quota = _currentUserQuota.value
        if (quota != null) {
            if (quota.isBlocked) {
                notifyUser("Your account is currently blocked by the administrator.")
                return
            }
            if (quota.isImageLimitReached) {
                notifyUser("Image quota reached (${quota.imageUsed}/${quota.imageLimit}). Contact $FEEDBACK_EMAIL for more quota.")
                return
            }
        }

        val job = repository.requestManager.beginJob(
            prompt = promptText,
            isReferenceEdit = referenceUri != null,
            requestedCount = requestedCount
        )
        if (job == null) {
            notifyUser(ImageGenerationError.DuplicateRequest().toUserMessage(preferredLanguage.value))
            return
        }
        if (!submissionInFlight.compareAndSet(false, true)) {
            repository.requestManager.finishJob(job.requestId, succeeded = false)
            notifyUser(ImageGenerationError.DuplicateRequest().toUserMessage(preferredLanguage.value))
            return
        }

        val responseLang = AppLanguage.resolveResponseLanguage(
            preferredLanguage.value,
            userBubbleText
        )

        _inputText.value = ""
        _selectedImageUri.value = null
        _pendingVoiceReview.value = false
        pendingInputSource = PromptSource.TEXT
        _lastImageError.value = null
        _isGeneratingImage.value = true

        viewModelScope.launch {
            var jobSucceeded = false
            try {
                repository.memoryStore.incrementTotalPromptsCount()

                var refBitmap: android.graphics.Bitmap? = null
                var persistedRefUri: String? = null
                if (referenceUri != null) {
                    val processed = withContext(Dispatchers.IO) {
                        ImageReferenceProcessor.processUri(getApplication(), referenceUri)
                    }
                    when (processed) {
                        is ReferenceImageResult.Ready -> {
                            refBitmap = processed.reference.bitmap
                            persistedRefUri = processed.reference.persistedUri
                        }
                        is ReferenceImageResult.Failed -> {
                            _lastImageError.value = processed.error
                            chatDao.insertMessage(
                                ChatMessage(text = userBubbleText, isUser = true)
                            )
                            chatDao.insertMessage(
                                ChatMessage(
                                    text = processed.error.toUserMessage(responseLang),
                                    isUser = false
                                )
                            )
                            return@launch
                        }
                    }
                }

                chatDao.insertMessage(
                    ChatMessage(
                        text = userBubbleText,
                        isUser = true,
                        imageUri = persistedRefUri
                    )
                )
                _isBotTyping.value = true
                _streamingText.value = when (responseLang) {
                    AppLanguage.HINDI ->
                        if (refBitmap != null) "संदर्भ फ़ोटो एडिट कर रहा हूँ: **$cleanPrompt**..." else "इमेज बना रहा हूँ: **$cleanPrompt**..."
                    AppLanguage.URDU ->
                        if (refBitmap != null) "تصویر ایڈٹ کر رہا ہوں: **$cleanPrompt**..." else "تصویر بنا رہا ہوں: **$cleanPrompt**..."
                    AppLanguage.ARABIC ->
                        if (refBitmap != null) "جارٍ تعديل الصورة: **$cleanPrompt**..." else "جارٍ إنشاء الصورة: **$cleanPrompt**..."
                    else ->
                        if (refBitmap != null) "Editing reference photo: **$cleanPrompt**..." else "Generating image: **$cleanPrompt**..."
                }

                val result = repository.generateImageWithRequest(
                    promptText = promptText,
                    language = responseLang,
                    requestedCount = if (refBitmap != null) 1 else job.requestedCount,
                    referenceBitmap = refBitmap,
                    requestId = job.requestId,
                    isRealistic = isRealistic,
                    activeImageUsed = activePhotoUsed(),
                    activeImageLimit = activePhotoLimit()
                )

                when (result) {
                    is ImageGenResult.Success -> {
                        if (!repository.requestManager.markRequestDisplayed(job.requestId)) {
                            _streamingText.value = null
                            _isBotTyping.value = false
                            return@launch
                        }

                        val savedUris = withContext(Dispatchers.IO) {
                            result.images.mapNotNull { bmp ->
                                ImageUtils.saveBitmapToInternalStorage(getApplication(), bmp)
                            }
                        }
                        _streamingText.value = null
                        _isBotTyping.value = false

                        if (savedUris.isNotEmpty()) {
                            jobSucceeded = true
                            savedUris.forEach { _ ->
                                repository.memoryStore.incrementGeneratedPhotoCount()
                            }
                            if (Firebase.auth.currentUser != null) {
                                firestoreAdminRepo.incrementCurrentUserUsage(
                                    imageDelta = savedUris.size.toLong()
                                )
                            }
                            val syncedQuota = _currentUserQuota.value
                            val activeLimit = syncedQuota?.imageLimit?.toInt() ?: MAX_GENERATED_PHOTOS
                            val used = if (syncedQuota != null) {
                                (syncedQuota.imageUsed.toInt() + savedUris.size).coerceAtMost(activeLimit)
                            } else {
                                repository.memoryStore.generatedPhotoCount.value
                            }
                            val left = (activeLimit - used).coerceAtLeast(0)
                            var lastBotId: Long? = null
                            var lastCaption = ""
                            savedUris.forEachIndexed { idx, uriStr ->
                                val caption = if (savedUris.size > 1) {
                                    NomiBrain.photoGeneratedCaption(
                                        prompt = "$cleanPrompt (${idx + 1}/${savedUris.size})",
                                        used = used,
                                        left = left,
                                        language = responseLang,
                                        limit = activeLimit
                                    )
                                } else {
                                    NomiBrain.photoGeneratedCaption(
                                        prompt = cleanPrompt,
                                        used = used,
                                        left = left,
                                        language = responseLang,
                                        limit = activeLimit
                                    )
                                }
                                lastCaption = caption
                                lastBotId = chatDao.insertMessage(
                                    ChatMessage(
                                        text = caption,
                                        isUser = false,
                                        imageUri = uriStr
                                    )
                                )
                            }
                            if (lastBotId != null && (voiceManager.isAutoSpeakEnabled.value || _isLiveMode.value)) {
                                _speakingMessageId.value = lastBotId
                                voiceManager.speak(lastCaption, language = responseLang)
                            }
                        } else {
                            val saveError = ImageGenerationError.InvalidImageResponse(
                                "Generated image could not be saved to device storage."
                            )
                            _lastImageError.value = saveError
                            chatDao.insertMessage(
                                ChatMessage(
                                    text = saveError.toUserMessage(responseLang),
                                    isUser = false
                                )
                            )
                        }
                    }
                    is ImageGenResult.Error -> {
                        _streamingText.value = null
                        _isBotTyping.value = false
                        _lastImageError.value = result.error
                        chatDao.insertMessage(ChatMessage(text = result.message, isUser = false))
                    }
                }
            } catch (e: CancellationException) {
                _streamingText.value = null
                _isBotTyping.value = false
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Photo generation failed", e)
                val classified = ImageGenerationError.classify(e)
                _lastImageError.value = classified
                _streamingText.value = null
                _isBotTyping.value = false
                chatDao.insertMessage(
                    ChatMessage(
                        text = NomiBrain.photoFailedMessage(
                            classified.toUserMessage(responseLang),
                            responseLang
                        ),
                        isUser = false
                    )
                )
            } finally {
                _isGeneratingImage.value = false
                repository.requestManager.finishJob(job.requestId, succeeded = jobSucceeded)
                submissionInFlight.set(false)
            }
        }
    }

    /**
     * Captures a live CameraX frame and sends it through the real Firebase AI Logic multimodal pipeline.
     * Uses the currently typed input as the question, or a localized default vision prompt.
     */
    fun analyzeCameraFrame(
        bitmap: android.graphics.Bitmap,
        customPrompt: String? = null,
        autoSpeak: Boolean = true,
        onReplyReady: ((String) -> Unit)? = null
    ) {
        if (!submissionInFlight.compareAndSet(false, true)) return

        val typed = (customPrompt ?: _inputText.value).trim()
        val lang = AppLanguage.resolveResponseLanguage(preferredLanguage.value, typed)
        val prompt = typed.ifBlank {
            when (lang) {
                AppLanguage.HINDI ->
                    "स्क्वायर के अंदर जो व्यक्ति, किताब, पज़ल या चीज़ है उसे 1-2 छोटे वाक्यों में पूरी स्पष्टता से हिंदी में बताओ।"
                AppLanguage.URDU ->
                    "اسکوائر کے اندر جو شخص، کتاب، تحریر یا چیز ہے اسے 1-2 مختصر جملوں میں اردو میں بتائیں۔"
                AppLanguage.ARABIC ->
                    "صف بوضوح في جملة أو جملتين بالعربية من أو ماذا يوجد داخل الإطار المربع."
                else ->
                    "Identify who or what is inside the square frame with concise, accurate details."
            }
        }

        _inputText.value = ""
        viewModelScope.launch {
            try {
                repository.memoryStore.incrementTotalPromptsCount()
                val savedUri = withContext(Dispatchers.IO) {
                    ImageUtils.saveBitmapToInternalStorage(getApplication(), bitmap)
                }
                val currentHistory = messages.value
                chatDao.insertMessage(
                    ChatMessage(
                        text = prompt,
                        isUser = true,
                        imageUri = savedUri
                    )
                )
                _isBotTyping.value = true
                _streamingText.value = null

                val result = repository.getAnswerResult(
                    userQuery = prompt,
                    persona = _currentPersona.value,
                    history = currentHistory,
                    imageBitmap = bitmap,
                    voicePersona = voiceManager.selectedVoice.value,
                    onStreamUpdate = { partial ->
                        _streamingText.value = partial
                    }
                )

                val finalReply = when (result) {
                    is AnswerResult.Success -> result.text
                    is AnswerResult.Error -> result.message
                }

                _streamingText.value = null
                _isBotTyping.value = false

                val botId = chatDao.insertMessage(ChatMessage(text = finalReply, isUser = false))
                refreshCacheCount()
                onReplyReady?.invoke(finalReply)

                if (autoSpeak && result is AnswerResult.Success) {
                    _speakingMessageId.value = botId
                    voiceManager.speak(finalReply, language = lang)
                }
            } catch (e: CancellationException) {
                _streamingText.value = null
                _isBotTyping.value = false
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Live camera analysis failed", e)
                _streamingText.value = null
                _isBotTyping.value = false
                val errMsg = "Unable to analyze the camera frame right now. Please try again."
                chatDao.insertMessage(ChatMessage(text = errMsg, isUser = false))
                onReplyReady?.invoke(errMsg)
            } finally {
                submissionInFlight.set(false)
            }
        }
    }

    fun sendMessage(customText: String? = null) {
        val rawText = (customText ?: _inputText.value).trim()
        val pendingImageUri = _selectedImageUri.value
        val source = if (customText == null) pendingInputSource else PromptSource.TEXT
        if (rawText.isBlank() && pendingImageUri == null) {
            notifyUser("Please type or speak a message first.")
            return
        }
        val quota = _currentUserQuota.value
        if (quota != null) {
            if (quota.isBlocked) {
                notifyUser("Your account is currently blocked by the administrator.")
                return
            }
            if (quota.isChatLimitReached) {
                notifyUser("Chat quota reached (${quota.chatUsed}/${quota.chatLimit}). Contact $FEEDBACK_EMAIL for more quota.")
                return
            }
        }
        if (submissionInFlight.get() || repository.requestManager.isBusy()) {
            notifyUser(ImageGenerationError.DuplicateRequest().toUserMessage(preferredLanguage.value))
            return
        }

        val decision = AiBrain.analyzeRequest(
            rawInput = rawText,
            source = source,
            preferredLanguage = preferredLanguage.value,
            pendingUploadedImageUri = pendingImageUri?.toString(),
            sessionMessages = messages.value
        )

        when (decision.intentKind) {
            RequestKind.LANGUAGE_SWITCH -> {
                val lang = decision.targetLanguage
                if (!submissionInFlight.compareAndSet(false, true)) return
                _inputText.value = ""
                _pendingVoiceReview.value = false
                pendingInputSource = PromptSource.TEXT
                viewModelScope.launch {
                    try {
                        repository.memoryStore.incrementTotalPromptsCount()
                        repository.memoryStore.setPreferredLanguage(lang)
                        chatDao.insertMessage(ChatMessage(text = decision.originalText, isUser = true))
                        val confirmation = NomiBrain.languageSwitchConfirmation(
                            language = lang,
                            userName = repository.memoryStore.userName.value
                        )
                        val botId = chatDao.insertMessage(ChatMessage(text = confirmation, isUser = false))
                        if (voiceManager.isAutoSpeakEnabled.value || _isLiveMode.value) {
                            _speakingMessageId.value = botId
                            voiceManager.speak(confirmation, language = lang)
                        }
                    } finally {
                        submissionInFlight.set(false)
                    }
                }
                return
            }
            RequestKind.IMAGE_GENERATION,
            RequestKind.VOICE_IMAGE_REQUEST -> {
                generatePhoto(
                    promptText = decision.originalText,
                    displayUserText = decision.originalText,
                    referenceUri = null,
                    requestedCount = decision.requestedImageCount,
                    isRealistic = decision.isRealisticImage
                )
                return
            }
            RequestKind.IMAGE_EDIT -> {
                val resolvedUri = pendingImageUri
                    ?: decision.resolvedReferenceImageUri?.let { Uri.parse(it) }
                if (resolvedUri == null) {
                    val missingRefMsg = when (decision.targetLanguage) {
                        AppLanguage.HINDI -> "फ़ोटो एडिट करने के लिए कृपया पहले `+` बटन से एक फ़ोटो अपलोड करें।"
                        AppLanguage.URDU -> "تصویر ایڈٹ کرنے کے لیے براہ کرم پہلے `+` بٹن سے ایک تصویر اپ لوڈ کریں۔"
                        AppLanguage.ARABIC -> "لتعديل الصورة، يرجى أولاً رفع صورة عبر زر `+`."
                        else -> "Please upload a reference photo using the `+` button first so I can edit it."
                    }
                    viewModelScope.launch {
                        chatDao.insertMessage(ChatMessage(text = decision.originalText, isUser = true))
                        chatDao.insertMessage(ChatMessage(text = missingRefMsg, isUser = false))
                    }
                    _inputText.value = ""
                    return
                }
                generatePhoto(
                    promptText = decision.originalText,
                    displayUserText = decision.originalText,
                    referenceUri = resolvedUri,
                    requestedCount = 1,
                    isRealistic = decision.isRealisticImage
                )
                return
            }
            RequestKind.WEB_SEARCH,
            RequestKind.GENERAL_KNOWLEDGE,
            RequestKind.TRANSLATION,
            RequestKind.CODING,
            RequestKind.VIDEO_REQUEST,
            RequestKind.VOICE_CONVERSATION,
            RequestKind.TEXT_CHAT -> {
                // Proceed with text/search/vision Q&A (NEVER activates live video or random image gen)
            }
        }

        if (!submissionInFlight.compareAndSet(false, true)) return

        val displayText = if (rawText.isBlank() && pendingImageUri != null) {
            when (preferredLanguage.value) {
                AppLanguage.HINDI -> "यह कौन/क्या है? पूरी जानकारी दें।"
                AppLanguage.URDU -> "یہ کون/کیا ہے؟ مکمل تفصیل بتائیں۔"
                AppLanguage.ARABIC -> "من أو ما هذا؟ أعطني التفاصيل الكاملة."
                else -> "Who is this? Give full details."
            }
        } else {
            rawText
        }

        val responseLang = AppLanguage.resolveResponseLanguage(preferredLanguage.value, displayText)

        _inputText.value = ""
        _selectedImageUri.value = null
        _pendingVoiceReview.value = false
        pendingInputSource = PromptSource.TEXT
        _lastImageError.value = null

        viewModelScope.launch {
            try {
                repository.memoryStore.incrementTotalPromptsCount()

                var persistedUriString: String? = null
                var imageBitmap: android.graphics.Bitmap? = null
                if (pendingImageUri != null) {
                    val processed = withContext(Dispatchers.IO) {
                        ImageReferenceProcessor.processUri(getApplication(), pendingImageUri)
                    }
                    when (processed) {
                        is ReferenceImageResult.Ready -> {
                            imageBitmap = processed.reference.bitmap
                            persistedUriString = processed.reference.persistedUri ?: pendingImageUri.toString()
                        }
                        is ReferenceImageResult.Failed -> {
                            _lastImageError.value = processed.error
                            chatDao.insertMessage(ChatMessage(text = displayText, isUser = true))
                            chatDao.insertMessage(
                                ChatMessage(
                                    text = processed.error.toUserMessage(responseLang),
                                    isUser = false
                                )
                            )
                            return@launch
                        }
                    }
                }

                val currentHistory = messages.value
                val userMsg = ChatMessage(
                    text = displayText,
                    isUser = true,
                    imageUri = persistedUriString
                )
                chatDao.insertMessage(userMsg)

                _isBotTyping.value = true
                _streamingText.value = null

                val result = repository.getAnswerResult(
                    userQuery = displayText,
                    persona = _currentPersona.value,
                    history = currentHistory,
                    imageBitmap = imageBitmap,
                    voicePersona = voiceManager.selectedVoice.value,
                    onStreamUpdate = { partial ->
                        _streamingText.value = partial
                    }
                )

                val rawFinalReply = when (result) {
                    is AnswerResult.Success -> result.text
                    is AnswerResult.Error -> result.message
                }
                val validated = AiBrain.validateResponse(
                    decision = decision,
                    replyText = rawFinalReply,
                    preferredLanguage = preferredLanguage.value,
                    hasAttachedOrGeneratedImage = false
                )
                val finalReply = validated.finalText

                _streamingText.value = null
                _isBotTyping.value = false

                val botMsg = ChatMessage(text = finalReply, isUser = false)
                val insertedId = chatDao.insertMessage(botMsg)
                refreshCacheCount()
                if (result is AnswerResult.Success && Firebase.auth.currentUser != null) {
                    firestoreAdminRepo.incrementCurrentUserUsage(chatDelta = 1L)
                }

                if (result is AnswerResult.Success &&
                    (voiceManager.isAutoSpeakEnabled.value || _isLiveMode.value)
                ) {
                    _speakingMessageId.value = insertedId
                    voiceManager.speak(finalReply, language = responseLang)
                }
            } catch (e: CancellationException) {
                _streamingText.value = null
                _isBotTyping.value = false
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to send message", e)
                _streamingText.value = null
                _isBotTyping.value = false
                chatDao.insertMessage(
                    ChatMessage(
                        text = "Unable to get a response right now. Please try again.",
                        isUser = false
                    )
                )
            } finally {
                submissionInFlight.set(false)
            }
        }
    }

    fun toggleReaction(message: ChatMessage, targetReaction: Int): DislikeReport? {
        val nextReaction = if (message.reaction == targetReaction) 0 else targetReaction
        val allMsgs = messages.value
        val idx = allMsgs.indexOfFirst { it.id == message.id }
        val precedingUserPrompt = if (idx > 0) {
            allMsgs.subList(0, idx).lastOrNull { it.isUser }?.text.orEmpty()
        } else {
            ""
        }
        viewModelScope.launch {
            chatDao.updateMessageReaction(message.id, nextReaction)
            val signedInUser = Firebase.auth.currentUser
            if (signedInUser != null && (nextReaction == 1 || nextReaction == -1)) {
                val feedbackType = if (nextReaction == 1) "like" else "dislike"
                firestoreAdminRepo.submitFeedback(
                    user = signedInUser,
                    feedbackType = feedbackType,
                    messageId = message.id,
                    userPrompt = precedingUserPrompt,
                    aiReply = message.text
                )
            }
        }
        return if (nextReaction == -1) {
            val report = DislikeReport(
                to = FEEDBACK_EMAIL,
                messageId = message.id,
                userPrompt = precedingUserPrompt,
                aiReply = message.text
            )
            FeedbackReporter.saveDislikeLocally(getApplication(), report)
            report
        } else {
            null
        }
    }

    fun togglePin(message: ChatMessage) {
        val nextPinned = !message.isPinned
        viewModelScope.launch {
            chatDao.updateMessagePinned(message.id, nextPinned)
            notifyUser(if (nextPinned) "Message pinned" else "Message unpinned")
        }
    }

    fun speakMessage(message: ChatMessage) {
        if (_speakingMessageId.value == message.id) {
            voiceManager.stopSpeaking()
            _speakingMessageId.value = null
        } else {
            _speakingMessageId.value = message.id
            voiceManager.speak(
                text = message.text,
                voice = voiceManager.selectedVoice.value,
                language = preferredLanguage.value
            )
        }
    }

    fun deleteMessage(id: Long) {
        viewModelScope.launch {
            if (_speakingMessageId.value == id) {
                voiceManager.stopSpeaking()
                _speakingMessageId.value = null
            }
            chatDao.deleteMessage(id)
            notifyUser("Message deleted")
        }
    }

    fun clearChat() {
        viewModelScope.launch {
            voiceManager.stopSpeaking()
            repository.requestManager.resetDeduplicationCache()
            chatDao.clearAllMessages()
            notifyUser("Chat history cleared")
        }
    }

    fun clearOfflineCache() {
        viewModelScope.launch {
            repository.clearOfflineCache()
            refreshCacheCount()
            notifyUser("Offline cache cleared")
        }
    }

    fun savePhotoToGallery(imageUriString: String) {
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) {
                ImageUtils.saveImageToGallery(getApplication(), imageUriString)
            }
            _userFeedbackMessage.value = if (saved) {
                "Saved to Gallery (Pictures/NomiAsk)!"
            } else {
                "Couldn't save photo to Gallery."
            }
        }
    }

    /**
     * Captures recognized speech from the microphone.
     * - Normal mic mode: places recognized text in the input bar so the user can review/edit before pressing Send.
     * - Live mode: automatically routes the complete spoken command (question, image request, or language switch).
     */
    fun onSpeechRecognized(text: String, autoSend: Boolean = false) {
        val clean = text.trim()
        if (clean.isBlank()) {
            notifyUser("No speech captured. Please try again.")
            return
        }
        pendingInputSource = PromptSource.VOICE
        _inputText.value = clean
        _pendingVoiceReview.value = !autoSend
        if (autoSend) {
            sendMessage()
        } else {
            notifyUser("Voice captured — review or edit, then tap Send!")
        }
    }

    fun activePhotoLimit(): Int = _currentUserQuota.value?.imageLimit?.toInt() ?: MAX_GENERATED_PHOTOS

    fun activePhotoUsed(): Int = _currentUserQuota.value?.imageUsed?.toInt() ?: generatedPhotoCount.value

    fun remainingPhotos(): Int = (activePhotoLimit() - activePhotoUsed()).coerceAtLeast(0)

    fun refreshAppCheckStatus(forceRefresh: Boolean = false) {
        if (_appCheckStatus.value is AppCheckStatus.Checking) return
        _appCheckStatus.value = AppCheckStatus.Checking
        viewModelScope.launch {
            val result = safeGetAppCheckToken(getApplication(), forceRefresh = forceRefresh)
            _appCheckStatus.value = result
            when (result) {
                is AppCheckStatus.Valid -> notifyUser("Firebase App Check token is valid.")
                is AppCheckStatus.Invalid -> notifyUser(result.message)
                else -> Unit
            }
        }
    }

    fun applyDebugAppCheckToken(token: String) {
        val saved = saveDebugAppCheckToken(getApplication(), token)
        if (saved) {
            notifyUser("Debug token saved. Checking with Firebase...")
            refreshAppCheckStatus(forceRefresh = true)
        } else {
            notifyUser("Couldn't save debug token (available in debug builds only).")
        }
    }

    fun syncAuthSession(user: FirebaseUser?) {
        val uid = user?.uid?.takeIf { it.isNotBlank() }
        if (uid == null) {
            stopFirestoreListeners()
            return
        }
        if (activeFirestoreUid == uid && userQuotaListenerJob?.isActive == true) {
            return
        }
        stopFirestoreListeners()
        activeFirestoreUid = uid

        userQuotaListenerJob = viewModelScope.launch {
            firestoreAdminRepo.ensureAndObserveCurrentUser(user).collect { quota ->
                _currentUserQuota.value = quota
            }
        }

        if (checkAdminAccess(user.email)) {
            adminUsersListenerJob = viewModelScope.launch {
                firestoreAdminRepo.observeAllUsersForAdmin().collect { result ->
                    result.onSuccess { list ->
                        _adminFirestoreError.value = null
                        _managedUsers.value = list.mapIndexed { idx, item ->
                            item.toManagedUserAccount(indexFallback = idx + 1)
                        }
                    }.onFailure { err ->
                        _adminFirestoreError.value = err.localizedMessage ?: "Failed to load users"
                    }
                }
            }
            adminFeedbackListenerJob = viewModelScope.launch {
                firestoreAdminRepo.observeFeedbackForAdmin().collect { result ->
                    result.onSuccess { items ->
                        _liveFeedbackItems.value = items
                    }.onFailure { err ->
                        _adminFirestoreError.value = err.localizedMessage ?: "Failed to load feedback"
                    }
                }
            }
        }
    }

    fun stopFirestoreListeners() {
        userQuotaListenerJob?.cancel()
        adminUsersListenerJob?.cancel()
        adminFeedbackListenerJob?.cancel()
        userQuotaListenerJob = null
        adminUsersListenerJob = null
        adminFeedbackListenerJob = null
        activeFirestoreUid = null
        _currentUserQuota.value = null
        _managedUsers.value = emptyList()
        _liveFeedbackItems.value = emptyList()
        _adminFirestoreError.value = null
    }

    fun refreshAdminLiveData() {
        if (!checkAdminAccess(Firebase.auth.currentUser?.email)) {
            notifyUser("Admin access restricted to $FEEDBACK_EMAIL.")
            return
        }
        viewModelScope.launch {
            val usersRes = firestoreAdminRepo.fetchAllUsersForAdminOnce()
            usersRes.onSuccess { list ->
                _adminFirestoreError.value = null
                _managedUsers.value = list.mapIndexed { idx, item ->
                    item.toManagedUserAccount(indexFallback = idx + 1)
                }
            }.onFailure { err ->
                _adminFirestoreError.value = err.localizedMessage ?: "Failed to refresh users"
            }

            val fbRes = firestoreAdminRepo.fetchFeedbackForAdminOnce()
            fbRes.onSuccess { items ->
                _liveFeedbackItems.value = items
            }
            if (usersRes.isSuccess) {
                notifyUser("Live accounts refreshed (${_managedUsers.value.size})")
            }
        }
    }

    fun syncManagedUserLimits(
        targetUser: ManagedUserAccount,
        imageLimit: Int,
        chatLimit: Int,
        voiceLimitMinutes: Int,
        status: ManagedAccountStatus
    ) {
        if (!checkAdminAccess(Firebase.auth.currentUser?.email)) {
            notifyUser("Admin access restricted to $FEEDBACK_EMAIL.")
            return
        }
        val uid = targetUser.userId
        if (uid.isBlank()) {
            notifyUser("Missing Firestore user ID for ${targetUser.email}")
            return
        }
        viewModelScope.launch {
            val result = firestoreAdminRepo.syncUserLimits(
                targetUserId = uid,
                imageLimit = imageLimit,
                chatLimit = chatLimit,
                voiceLimit = voiceLimitMinutes,
                status = status
            )
            result.onSuccess {
                notifyUser("Limits synced for ${targetUser.email}")
            }.onFailure { err ->
                notifyUser(err.localizedMessage ?: "Failed to sync limits to Firestore")
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopFirestoreListeners()
        voiceManager.destroy()
    }
}
