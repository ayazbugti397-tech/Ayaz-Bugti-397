package com.example.brain

import com.example.data.AppLanguage
import com.example.data.ChatMessage
import com.example.data.PromptIntentParser
import com.example.data.PromptSource
import com.example.data.RequestKind
import java.util.Locale

/**
 * High-level internal understanding of a user message before executing any AI function.
 * Captures the actual question, language control, intent category, instruction vs question,
 * whether web search is genuinely needed, and resolved follow-up image context.
 */
data class BrainDecision(
    val originalText: String,
    val source: PromptSource,
    val intentKind: RequestKind,
    val isInstruction: Boolean,
    val targetLanguage: AppLanguage,
    val shouldSearchWeb: Boolean,
    val shouldActivateLiveVideo: Boolean = false,
    val isFollowUpReference: Boolean = false,
    val resolvedReferenceImageUri: String? = null,
    val requestedImageCount: Int = 1,
    val isRealisticImage: Boolean = true,
    val explicitStyle: String? = null,
    val confidenceNote: String? = null
)

data class ValidationResult(
    val originalText: String,
    val finalText: String,
    val isLanguageValid: Boolean,
    val isRelevanceValid: Boolean,
    val isFunctionValid: Boolean,
    val isContextValid: Boolean,
    val correctionApplied: Boolean,
    val issues: List<String>
)

/**
 * Central AI Brain coordinating:
 * 1. User intent & instruction vs question understanding
 * 2. Strict language lock verification (Hindi / Urdu / English / Arabic)
 * 3. Session-only follow-up context resolution ("Make its background green.")
 * 4. Smart Google Search gating (only explicit search or current-info queries)
 * 5. Pre-display response validation layer
 */
object AiBrain {

    private val followUpImageMarkers = listOf(
        "its ", "it's ", "that photo", "that image", "this photo", "this image",
        "the photo", "the image", "same photo", "same image", "previous photo",
        "previous image", "make it ", "change it ", "edit it", "turn it ",
        "remove its", "change its", "replace its",
        "इसका", "इसकी", "इसके", "उसका", "उसकी", "उसके", "पिछली फोटो", "इस फोटो", "इस तस्वीर",
        "اس کی", "اس کا", "اس کے", "پچھلی تصویر", "اس تصویر", "یہ تصویر",
        "خلفيتها", "هذه الصورة", "تلك الصورة"
    )

    private val followUpBackgroundEditVerbs = listOf(
        "background", "color", "colour", "brighter", "darker", "sky", "outfit",
        "clothes", "shirt", "jacket", "hair", "lighting", "blur", "green", "blue",
        "red", "white", "black", "night", "sunset", "rain", "beach", "forest",
        "बैकग्राउंड", "रंग", "हरा", "नीला", "लाल", "कपड़े", "रोशनी", "रात",
        "بیک گراؤنڈ", "رنگ", "سبز", "نیلا", "سرخ", "کپڑے", "روشنی"
    )

    private val explicitSearchPhrases = listOf(
        "search google", "google search", "on google", "search web", "search the web",
        "search online", "look up", "find online", "google par", "google pe",
        "internet par", "web par", "search for", "search about",
        "google पर", "गूगल पर", "गूगल", "खोजकर दो", "खोजो", "सर्च करो", "सर्च करके", "ढूंढकर दो",
        "گوگل پر", "گوگل", "تلاش کریں", "تلاش کرو", "سرچ کریں", "سرچ کرو",
        "ابحث في جوجل", "ابحث على جوجل", "بحث جوجل"
    )

    private val metaQuestionAboutVideo = listOf(
        "what is live video", "explain live video", "about live video", "how does live video",
        "tell me about live video", "meaning of live video",
        "लाइव वीडियो के बारे में", "लाइव वीडियो क्या", "लाइव वीडियो कैसे", "वीडियो के बारे में समझाओ",
        "لائیو ویڈیو کے بارے میں", "لائیو ویڈیو کیا", "لائیو ویڈیو کیسے",
        "عن الفيديو المباشر", "ما هو الفيديو المباشر"
    )

    /**
     * Analyzes a user prompt inside the current chat session before invoking any model or feature.
     */
    fun analyzeRequest(
        rawInput: String,
        source: PromptSource,
        preferredLanguage: AppLanguage,
        pendingUploadedImageUri: String?,
        sessionMessages: List<ChatMessage>
    ): BrainDecision {
        val trimmed = rawInput.trim()
        val lower = trimmed.lowercase(Locale.ROOT)

        val resolvedLang = AppLanguage.resolveResponseLanguage(preferredLanguage, trimmed)
        val hasUploadedImage = !pendingUploadedImageUri.isNullOrBlank()
        val isFollowUp = isFollowUpImageReference(trimmed)
        val lastSessionImageUri = if (!hasUploadedImage && isFollowUp) {
            findMostRecentSessionImage(sessionMessages)
        } else {
            null
        }
        val effectiveRefUri = pendingUploadedImageUri ?: lastSessionImageUri
        val hasEffectiveRef = !effectiveRefUri.isNullOrBlank()

        val parsed = PromptIntentParser.analyze(
            rawInput = trimmed,
            source = source,
            hasReferenceImage = hasEffectiveRef
        )

        // Ensure meta-questions about live video NEVER activate live video or image generation
        val isVideoExplanation = metaQuestionAboutVideo.any { lower.contains(it) } ||
            (parsed.kind == RequestKind.GENERAL_KNOWLEDGE && lower.contains("live video"))

        val explicitSearch = explicitSearchPhrases.any { lower.contains(it) }
        val shouldSearch = when {
            parsed.kind == RequestKind.LANGUAGE_SWITCH -> false
            parsed.kind == RequestKind.IMAGE_GENERATION ||
                parsed.kind == RequestKind.VOICE_IMAGE_REQUEST ||
                parsed.kind == RequestKind.IMAGE_EDIT -> false
            parsed.kind == RequestKind.WEB_SEARCH -> true
            explicitSearch -> true
            else -> PromptIntentParser.needsWebSearch(trimmed)
        }

        val finalKind = when {
            isVideoExplanation -> RequestKind.GENERAL_KNOWLEDGE
            parsed.kind == RequestKind.IMAGE_EDIT && hasEffectiveRef -> RequestKind.IMAGE_EDIT
            else -> parsed.kind
        }

        val isInstruction = finalKind == RequestKind.LANGUAGE_SWITCH ||
            finalKind == RequestKind.IMAGE_GENERATION ||
            finalKind == RequestKind.VOICE_IMAGE_REQUEST ||
            finalKind == RequestKind.IMAGE_EDIT ||
            finalKind == RequestKind.WEB_SEARCH ||
            finalKind == RequestKind.TRANSLATION

        return BrainDecision(
            originalText = trimmed,
            source = source,
            intentKind = finalKind,
            isInstruction = isInstruction,
            targetLanguage = parsed.language ?: resolvedLang,
            shouldSearchWeb = shouldSearch,
            // Never auto-open camera/live video from text or voice chat questions
            shouldActivateLiveVideo = false,
            isFollowUpReference = isFollowUp && lastSessionImageUri != null,
            resolvedReferenceImageUri = if (finalKind == RequestKind.IMAGE_EDIT) effectiveRefUri else pendingUploadedImageUri,
            requestedImageCount = parsed.requestedCount,
            isRealisticImage = parsed.isRealistic,
            explicitStyle = parsed.explicitStyle
        )
    }

    /**
     * Detects follow-up references like "Make its background green." so "its" maps
     * to the most recently generated/uploaded image inside the current chat session.
     */
    fun isFollowUpImageReference(rawInput: String): Boolean {
        val q = rawInput.trim().lowercase(Locale.ROOT)
        if (q.isBlank()) return false
        val hasExplicitPhotoNoun = listOf(
            "photo", "image", "picture", "pic",
            "फोटो", "तस्वीर", "تصویر", "فوٹو", "صورة"
        ).any { q.contains(it) }
        val isGeneralQuestion = q.endsWith("?") || q.endsWith("؟") ||
            Regex("""^(what|who|where|when|why|how|explain|tell me)\b""").containsMatchIn(q)
        if (isGeneralQuestion && !hasExplicitPhotoNoun) return false

        val hasRefWord = followUpImageMarkers.any { q.contains(it) }
        val hasEditDetail = followUpBackgroundEditVerbs.any { q.contains(it) } ||
            PromptIntentParser.isReferenceEditInstruction(rawInput)
        return hasRefWord && hasEditDetail
    }

    /**
     * Finds the latest image URI in the current active chat session (never crosses cleared sessions).
     */
    fun findMostRecentSessionImage(sessionMessages: List<ChatMessage>): String? {
        return sessionMessages.asReversed().firstOrNull { !it.imageUri.isNullOrBlank() }?.imageUri
    }

    /**
     * Pre-display response validation layer verifying:
     * 1. Relevance to the actual user question
     * 2. Selected/locked language compliance
     * 3. Correct function activation (no fake image/search claims)
     * 4. Context consistency
     * 5. No accidental unrelated feature activation
     */
    fun validateResponse(
        decision: BrainDecision,
        replyText: String,
        preferredLanguage: AppLanguage,
        hasAttachedOrGeneratedImage: Boolean = false
    ): ValidationResult {
        val issues = mutableListOf<String>()
        val cleanReply = replyText.trim()

        // 1. Relevance check
        val isRelevanceValid = cleanReply.isNotBlank() && !(
            isFactualPersonQuery(decision.originalText) &&
                cleanReply.contains("I was created by **Ayaz Bugti**", ignoreCase = true)
            )
        if (!isRelevanceValid) {
            issues.add("Response appeared empty or mismatched with factual question.")
        }

        // 2. Language lock check (only strictly enforced when user explicitly locked a language)
        val isLanguageValid = checkLanguageCompliance(cleanReply, preferredLanguage)
        if (!isLanguageValid) {
            issues.add("Response script did not match locked language ${preferredLanguage.displayName}.")
        }

        // 3. Function consistency check (never falsely claim live video started or image generated)
        val lowerReply = cleanReply.lowercase(Locale.ROOT)
        val fakeImageClaim = !hasAttachedOrGeneratedImage &&
            decision.intentKind != RequestKind.IMAGE_GENERATION &&
            decision.intentKind != RequestKind.VOICE_IMAGE_REQUEST &&
            decision.intentKind != RequestKind.IMAGE_EDIT &&
            ("here is your generated image" in lowerReply || "इमेज तैयार है" in cleanReply)
        val isFunctionValid = !fakeImageClaim
        if (!isFunctionValid) {
            issues.add("Response claimed an image was generated without an image payload.")
        }

        // 4. Context check
        val isContextValid = !(decision.isFollowUpReference && decision.resolvedReferenceImageUri.isNullOrBlank())
        if (!isContextValid) {
            issues.add("Follow-up reference image was missing from current session.")
        }

        // Apply safe localized correction ONLY when output was completely blank or mismatched creator blurb
        val finalText = when {
            cleanReply.isBlank() -> localizedEmptyFallback(decision.targetLanguage)
            !isRelevanceValid && isFactualPersonQuery(decision.originalText) ->
                localizedRetryMessage(decision.targetLanguage, decision.originalText)
            else -> cleanReply
        }

        return ValidationResult(
            originalText = cleanReply,
            finalText = finalText,
            isLanguageValid = isLanguageValid,
            isRelevanceValid = isRelevanceValid,
            isFunctionValid = isFunctionValid,
            isContextValid = isContextValid,
            correctionApplied = finalText != cleanReply,
            issues = issues
        )
    }

    private fun isFactualPersonQuery(raw: String): Boolean {
        val q = raw.trim().lowercase(Locale.ROOT)
        return Regex("""\b(who is|biography of|history of|tell me about)\b""").containsMatchIn(q) &&
            !q.contains("who made you") &&
            !q.contains("who created you") &&
            !q.contains("who are you") &&
            !q.contains("your creator")
    }

    private fun checkLanguageCompliance(text: String, lockedLang: AppLanguage): Boolean {
        if (lockedLang == AppLanguage.AUTO || text.isBlank()) return true
        val hasDevanagari = text.any { it in '\u0900'..'\u097F' }
        val hasArabicScript = text.any { it in '\u0600'..'\u06FF' }
        val hasLatinLetters = text.any { it in 'a'..'z' || it in 'A'..'Z' }
        return when (lockedLang) {
            AppLanguage.HINDI -> !hasArabicScript && (hasDevanagari || text.length < 15)
            AppLanguage.URDU -> !hasDevanagari && (hasArabicScript || text.length < 15)
            AppLanguage.ARABIC -> !hasDevanagari && (hasArabicScript || text.length < 15)
            AppLanguage.ENGLISH -> !hasDevanagari && !hasArabicScript && hasLatinLetters
            AppLanguage.AUTO -> true
        }
    }

    private fun localizedEmptyFallback(lang: AppLanguage): String = when (lang) {
        AppLanguage.HINDI -> "माफ़ कीजिए, अभी सही जवाब तैयार नहीं हो सका। कृपया अपना सवाल दोबारा पूछें।"
        AppLanguage.URDU -> "معذرت، ابھی درست جواب تیار نہیں ہو سکا۔ براہ کرم اپنا سوال دوبارہ پوچھیں۔"
        AppLanguage.ARABIC -> "عذراً، لم يتمكن النظام من إنشاء إجابة صالحة. يرجى إعادة المحاولة."
        else -> "Sorry, I couldn't generate a valid response right now. Please try asking again."
    }

    private fun localizedRetryMessage(lang: AppLanguage, query: String): String = when (lang) {
        AppLanguage.HINDI -> "मैं \"$query\" के बारे में सही जानकारी देने के लिए तैयार हूँ। कृपया स्पष्ट करें कि आप कौन-सी जानकारी जानना चाहते हैं।"
        AppLanguage.URDU -> "میں \"$query\" کے بارے میں درست معلومات دینے کے لیے تیار ہوں۔ براہ کرم واضح کریں کہ آپ کیا جاننا چاہتے ہیں۔"
        AppLanguage.ARABIC -> "أنا مستعد لتقديم معلومات دقيقة حول \"$query\". يرجى توضيح ما تود معرفته."
        else -> "I'm ready to answer accurately about \"$query\". Live search/AI is required to fetch verified details for this topic."
    }
}
