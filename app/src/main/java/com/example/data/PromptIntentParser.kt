package com.example.data

import java.util.Locale

sealed interface PromptIntent {
    data class LanguageSwitch(
        val language: AppLanguage,
        val originalText: String
    ) : PromptIntent

    data class ImageRequest(
        val visualPrompt: String,
        val originalText: String
    ) : PromptIntent

    data class TextQuestion(
        val text: String
    ) : PromptIntent
}

enum class PromptSource {
    TEXT,
    VOICE
}

enum class RequestKind {
    TEXT_CHAT,
    IMAGE_GENERATION,
    IMAGE_EDIT,
    VOICE_CONVERSATION,
    VOICE_IMAGE_REQUEST,
    WEB_SEARCH,
    GENERAL_KNOWLEDGE,
    TRANSLATION,
    CODING,
    VIDEO_REQUEST,
    LANGUAGE_SWITCH
}

/**
 * Structured understanding of a user request preserving subject, clothing, background,
 * pose, explicit style, image count, source modality, and reference-photo edit mode.
 */
data class ParsedPrompt(
    val kind: RequestKind,
    val source: PromptSource,
    val originalText: String,
    val visualPrompt: String = "",
    val requestedCount: Int = 1,
    val isRealistic: Boolean = true,
    val explicitStyle: String? = null,
    val hasReferenceImage: Boolean = false,
    val language: AppLanguage? = null
)

/**
 * Smart multilingual intent parser for English, Hindi (Devanagari & Roman), and Urdu (Nastaliq & Roman).
 * Classifies language switch commands, image generation requests (any word order), and normal Q&A.
 */
object PromptIntentParser {

    private val imageNounPatterns = listOf(
        // English visual nouns
        "photo", "photos", "photograph", "image", "images", "pic", "pics", "picture", "pictures",
        "portrait", "portraits", "wallpaper", "wallpapers", "illustration", "sketch", "painting",
        "artwork", "poster", "logo", "avatar", "cartoon", "drawing", "icon",
        // Roman Hindi / Urdu visual nouns
        "tasveer", "tasweer", "tsveer", "tsweer", "chitra", "chitr", "foto", "phota",
        // Hindi Devanagari visual nouns
        "फोटो", "फ़ोटो", "तस्वीर", "इमेज", "चित्र", "पिक्चर", "पोर्ट्रेट", "वॉलपेपर", "स्केच", "पेंटिंग", "आर्ट", "लोगो",
        // Urdu script visual nouns
        "تصویر", "تصویریں", "فوٹو", "امیج", "پکچر", "پورٹ ریٹ", "وال پیپر", "خاکہ", "پینٹنگ", "لوگو",
        // Arabic visual nouns
        "صورة", "صور", "رسمة", "خلفية", "شعار", "بورتريه"
    )

    private val imageVerbPatterns = listOf(
        // English verbs
        "create", "generate", "make", "draw", "paint", "render", "design", "produce", "imagine",
        "sketch", "illustrate", "build me", "give me", "show me",
        // Roman Hindi / Urdu verbs
        "banao", "bana do", "banado", "bana dena", "bana dijiye", "banayen", "banye", "bna do", "bnao",
        "bnado", "banana", "generate karo", "create karo", "kardo", "kar do", "dikhao", "chahiye",
        // Hindi Devanagari verbs
        "बनाओ", "बना दो", "बनाकर दो", "बनाइए", "बनाये", "बनाएं", "बनाना", "बना दे", "जेनरेट करो", "दिखाओ", "चाहिए",
        // Urdu script verbs
        "بناؤ", "بنا دو", "بنا کر دو", "بنائیں", "بنا دیں", "بنادیں", "بنانا", "تخلیق کرو", "تخلیق کریں", "دکھاؤ", "دکھائیں", "چاہیے",
        // Arabic verbs
        "ارسم", "أنشئ", "انشئ", "اصنع", "صمم", "اعمل", "توليد"
    )

    // Phrases that ask *about* how images work rather than asking to generate one
    private val imageMetaQuestionHints = listOf(
        "what is a photo", "what is an image", "meaning of photo", "how to take a photo",
        "how to edit", "how do i edit", "how can i edit", "how do i make a photo", "how to make a photo",
        "explain photography", "difference between", "फोटो क्या", "تصویر کیا"
    )

    // High-frequency Hindi/Urdu/Roman visual vocabulary helper so free AI image engines
    // receive crisp, accurate English visual prompts when Gemini Nano Banana is unavailable.
    private val visualTranslations = listOf(
        "खूबसूरत" to "beautiful",
        "सुंदर" to "beautiful",
        "خوبصورت" to "beautiful",
        "khoobsurat" to "beautiful",
        "khubsurat" to "beautiful",
        "sundar" to "beautiful",
        "असली" to "realistic",
        "यथार्थवादी" to "realistic",
        "حقیقی" to "realistic",
        "asli" to "realistic",
        "लाल" to "red",
        "سرخ" to "red",
        "لال" to "red",
        "laal" to "red",
        "सफेद" to "white",
        "सफ़ेद" to "white",
        "سفید" to "white",
        "safed" to "white",
        "काला" to "black",
        "काली" to "black",
        "کالا" to "black",
        "کالی" to "black",
        "kaala" to "black",
        "kala" to "black",
        "नीला" to "blue",
        "नीली" to "blue",
        "نیلا" to "blue",
        "نیلی" to "blue",
        "neela" to "blue",
        "हरा" to "green",
        "سبز" to "green",
        "हरा भरा" to "lush green",
        "पीला" to "yellow",
        "پیلا" to "yellow",
        "गुलाबी" to "pink",
        "گلابی" to "pink",
        "सुनहरा" to "golden",
        "سنہری" to "golden",
        "स्पोर्ट्स कार" to "sports car",
        "سپورٹس کار" to "sports car",
        "लग्जरी कार" to "luxury car",
        "لگژری کار" to "luxury car",
        "लक्ज़री" to "luxury",
        "لگژری" to "luxury",
        "कार" to "car",
        "گاڑی" to "car",
        "کار" to "car",
        "gaadi" to "car",
        "gadi" to "car",
        "बाइक" to "motorcycle",
        "موٹر سائیکل" to "motorcycle",
        "بائیک" to "motorcycle",
        "प्रकृति" to "nature landscape",
        "कुदरत" to "nature landscape",
        "قدرت" to "nature landscape",
        "قدرتی منظر" to "beautiful nature landscape",
        "منظر" to "scenic landscape",
        "पहाड़" to "mountains",
        "پہاڑ" to "mountains",
        "नदी" to "river",
        "دریا" to "river",
        "समुद्र" to "ocean",
        "سمندر" to "ocean",
        "फूल" to "flower",
        "پھول" to "flower",
        "शेर" to "lion",
        "شیر" to "lion",
        "बिल्ली" to "cat",
        "بلی" to "cat",
        "कुत्ता" to "dog",
        "کتا" to "dog",
        "घोड़ा" to "horse",
        "گھوڑا" to "horse",
        "पक्षी" to "bird",
        "پرندہ" to "bird",
        "घर" to "house",
        "گھر" to "house",
        "महल" to "palace",
        "محل" to "palace",
        "चांद" to "moon",
        "چاند" to "moon",
        "सूरज" to "sunset",
        "سورج" to "sunset",
        "मस्जिद" to "mosque",
        "مسجد" to "mosque",
        "लड़की" to "girl",
        "لڑکی" to "girl",
        "लड़का" to "boy",
        "لڑکا" to "boy",
        "आदमी" to "man",
        "آدمی" to "man",
        "औरत" to "woman",
        "عورت" to "woman",
        "बच्चा" to "child",
        "بچہ" to "child",
        "आसमान" to "sky",
        "آسمان" to "sky",
        "रात" to "night",
        "رات" to "night",
        "बारिश" to "rain",
        "بارش" to "rain",
        "जंगल" to "forest",
        "جنگل" to "forest",
        "शहर" to "city",
        "شہر" to "city",
        "एक" to "a",
        "ایک" to "a",
        "की" to "",
        "का" to "",
        "के" to "",
        "کی" to "",
        "کا" to "",
        "کے" to "",
        "वाली" to "",
        "والا" to "",
        "اور" to "and",
        "और" to "and"
    )

    fun parse(rawInput: String): PromptIntent {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) return PromptIntent.TextQuestion("")

        detectLanguageSwitch(trimmed)?.let { lang ->
            return PromptIntent.LanguageSwitch(language = lang, originalText = trimmed)
        }

        if (isImageRequest(trimmed)) {
            val cleaned = extractVisualPrompt(trimmed)
            return PromptIntent.ImageRequest(visualPrompt = cleaned, originalText = trimmed)
        }

        return PromptIntent.TextQuestion(trimmed)
    }

    /**
     * Full structured analysis for text, voice, image generation, and reference-photo editing.
     */
    fun analyze(
        rawInput: String,
        source: PromptSource = PromptSource.TEXT,
        hasReferenceImage: Boolean = false
    ): ParsedPrompt {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) {
            return ParsedPrompt(
                kind = RequestKind.TEXT_CHAT,
                source = source,
                originalText = "",
                hasReferenceImage = hasReferenceImage
            )
        }

        if (!hasReferenceImage) {
            detectLanguageSwitch(trimmed)?.let { lang ->
                return ParsedPrompt(
                    kind = RequestKind.LANGUAGE_SWITCH,
                    source = source,
                    originalText = trimmed,
                    language = lang
                )
            }
        }

        val explicitStyle = detectExplicitStyle(trimmed)
        val isRealistic = explicitStyle == null
        val requestedCount = extractRequestedImageCount(trimmed)

        if (hasReferenceImage) {
            if (isReferenceEditInstruction(trimmed)) {
                return ParsedPrompt(
                    kind = RequestKind.IMAGE_EDIT,
                    source = source,
                    originalText = trimmed,
                    visualPrompt = extractVisualPrompt(trimmed),
                    requestedCount = 1,
                    isRealistic = isRealistic,
                    explicitStyle = explicitStyle,
                    hasReferenceImage = true
                )
            }
            return ParsedPrompt(
                kind = RequestKind.TEXT_CHAT,
                source = source,
                originalText = trimmed,
                hasReferenceImage = true
            )
        }

        // Check explicit image-editing phrase even before upload (e.g., "मेरी फोटो का बैकग्राउंड बदल दो")
        if (isStandaloneImageEditRequest(trimmed)) {
            return ParsedPrompt(
                kind = RequestKind.IMAGE_EDIT,
                source = source,
                originalText = trimmed,
                visualPrompt = extractVisualPrompt(trimmed),
                requestedCount = 1,
                isRealistic = isRealistic,
                explicitStyle = explicitStyle,
                hasReferenceImage = false
            )
        }

        // Check explicit Google / web search request BEFORE image generation or generic chat
        if (isExplicitWebSearchRequest(trimmed)) {
            return ParsedPrompt(
                kind = RequestKind.WEB_SEARCH,
                source = source,
                originalText = trimmed,
                hasReferenceImage = false
            )
        }

        // Check image generation request (text or voice)
        if (isImageRequest(trimmed)) {
            val cleaned = extractVisualPrompt(trimmed)
            val kind = if (source == PromptSource.VOICE) {
                RequestKind.VOICE_IMAGE_REQUEST
            } else {
                RequestKind.IMAGE_GENERATION
            }
            return ParsedPrompt(
                kind = kind,
                source = source,
                originalText = trimmed,
                visualPrompt = cleaned,
                requestedCount = requestedCount,
                isRealistic = isRealistic,
                explicitStyle = explicitStyle,
                hasReferenceImage = false
            )
        }

        // Meta questions about live video MUST be answered as GENERAL_KNOWLEDGE, never activating live video
        if (isMetaVideoQuestion(trimmed)) {
            return ParsedPrompt(
                kind = RequestKind.GENERAL_KNOWLEDGE,
                source = source,
                originalText = trimmed
            )
        }

        if (isTranslationRequest(trimmed)) {
            return ParsedPrompt(
                kind = RequestKind.TRANSLATION,
                source = source,
                originalText = trimmed
            )
        }

        if (isCodingRequest(trimmed)) {
            return ParsedPrompt(
                kind = RequestKind.CODING,
                source = source,
                originalText = trimmed
            )
        }

        if (isVideoCreationRequest(trimmed)) {
            return ParsedPrompt(
                kind = RequestKind.VIDEO_REQUEST,
                source = source,
                originalText = trimmed
            )
        }

        if (isGeneralKnowledgeQuestion(trimmed)) {
            return ParsedPrompt(
                kind = RequestKind.GENERAL_KNOWLEDGE,
                source = source,
                originalText = trimmed
            )
        }

        val defaultKind = if (source == PromptSource.VOICE) {
            RequestKind.VOICE_CONVERSATION
        } else {
            RequestKind.TEXT_CHAT
        }

        return ParsedPrompt(
            kind = defaultKind,
            source = source,
            originalText = trimmed,
            hasReferenceImage = false
        )
    }

    fun isStandaloneImageEditRequest(rawInput: String): Boolean {
        val q = rawInput.trim().lowercase(Locale.ROOT)
        if (q.endsWith("?") || q.endsWith("؟") ||
            Regex("""^(how|what|which|where|when|why|can you tell|explain|should i)\b""").containsMatchIn(q) ||
            q.contains("क्या ") || q.contains("कैसे ") || q.contains("क्यों ") ||
            q.contains("کیسے ") || q.contains("کیا ") || q.contains("کیوں ")
        ) {
            return false
        }
        val phrases = listOf(
            "change background of my photo", "edit my photo", "change my photo background",
            "remove background from my photo", "replace background of my photo",
            "मेरी फोटो का बैकग्राउंड बदल", "मेरी तस्वीर का बैकग्राउंड बदल", "फोटो का बैकग्राउंड बदल",
            "मेरी फोटो एडिट", "मेरी तस्वीर एडिट",
            "میری تصویر کا بیک گراؤنڈ بدل", "میری فوٹو کا بیک گراؤنڈ بدل", "تصویر کا بیک گراؤنڈ بدل"
        )
        return phrases.any { q.contains(it) }
    }

    fun isExplicitWebSearchRequest(rawInput: String): Boolean {
        val q = rawInput.trim().lowercase(Locale.ROOT)
        val phrases = listOf(
            "search google", "google search", "search on google", "on google",
            "search web", "search the web", "search online", "look up online",
            "google par", "google pe", "internet par khoj", "web search",
            "google पर", "गूगल पर", "खोजकर दो", "सर्च करो", "सर्च करके दो", "ढूंढकर दो",
            "گوگل پر", "گوگل", "تلاش کر کے دو", "تلاش کریں", "سرچ کریں",
            "ابحث في جوجل", "ابحث على جوجل"
        )
        return phrases.any { q.contains(it) }
    }

    fun isTranslationRequest(rawInput: String): Boolean {
        val q = rawInput.trim().lowercase(Locale.ROOT)
        return Regex("""\b(translate|translation|meaning in hindi|meaning in urdu|meaning in english|in arabic)\b""")
            .containsMatchIn(q) ||
            q.contains("अनुवाद") || q.contains("ट्रांसलेट") ||
            q.contains("ترجمہ") || q.contains("ترجم")
    }

    fun isCodingRequest(rawInput: String): Boolean {
        val q = rawInput.trim().lowercase(Locale.ROOT)
        return Regex("""\b(code|coding|kotlin|python|javascript|typescript|react|html|css|java|sql|debug|bug fix|function|algorithm|program|regex)\b""")
            .containsMatchIn(q) ||
            q.contains("कोड लिखो") || q.contains("کوڈ لکھیں")
    }

    fun isMetaVideoQuestion(rawInput: String): Boolean {
        val q = rawInput.trim().lowercase(Locale.ROOT)
        return q.contains("लाइव वीडियो के बारे में") ||
            q.contains("लाइव वीडियो क्या") ||
            q.contains("लाइव वीडियो कैसे") ||
            q.contains("लाईव वीडियो के बारे में") ||
            q.contains("लाئيو ويڈیو") ||
            q.contains("لائیو ویڈیو کے بارے میں") ||
            q.contains("لائیو ویڈیو کیا") ||
            q.contains("about live video") ||
            q.contains("what is live video") ||
            q.contains("explain live video") ||
            q.contains("how does live video") ||
            q.contains("عن الفيديو المباشر") ||
            q.contains("ما هو الفيديو المباشر")
    }

    fun isVideoCreationRequest(rawInput: String): Boolean {
        val q = rawInput.trim().lowercase(Locale.ROOT)
        if (isMetaVideoQuestion(rawInput)) return false
        return Regex("""\b(video script|video idea|youtube script|create a video|make a video|reel script|shorts script)\b""")
            .containsMatchIn(q) ||
            q.contains("वीडियो बनाओ") || q.contains("वीडियो स्क्रिप्ट") ||
            q.contains("ویڈیو بنائیں") || q.contains("ویڈیو اسکرپٹ")
    }

    fun isGeneralKnowledgeQuestion(rawInput: String): Boolean {
        val q = rawInput.trim().lowercase(Locale.ROOT)
        return Regex("""\b(what is|who is|where is|when did|why is|how does|how do i|how can i|how to|explain|history of|capital of|define|tell me about)\b""")
            .containsMatchIn(q) ||
            q.contains("क्या है") || q.contains("कौन है") || q.contains("के बारे में समझाओ") ||
            q.contains("کیا ہے") || q.contains("کون ہے") || q.contains("کے بارے میں") ||
            q.contains("ما هو") || q.contains("من هو")
    }

    /**
     * Distinguishes image-editing requests from vision Q&A when a reference photo is attached.
     */
    fun isReferenceEditInstruction(rawInput: String): Boolean {
        val q = rawInput.trim().lowercase(Locale.ROOT)
        if (q.isBlank()) return false

        val isQuestion = q.endsWith("?") || q.endsWith("؟") ||
            Regex("""^(who|what|where|when|why|how|describe|identify|explain|tell me)\b""").containsMatchIn(q) ||
            q.contains("कौन") || q.contains("क्या है") || q.contains("کون") || q.contains("کیا ہے")
        if (isQuestion) return false

        val editPhrases = listOf(
            "edit this", "edit the photo", "edit photo", "edit image",
            "change background", "replace background", "remove background",
            "make its background", "change its background", "background green",
            "background blue", "background white", "background black", "background red",
            "change outfit", "change clothes", "change dress", "change shirt", "change hair",
            "make it realistic", "make this realistic", "turn into", "convert to",
            "put me in", "place me in", "put this person", "keep the face", "keep my face",
            "same face", "same person", "retouch", "enhance this photo", "colorize",
            "बैकग्राउंड बदलो", "बैकग्राउंड बदल", "फोटो एडिट", "एडिट करो", "कपड़े बदलो",
            "بیک گراؤنڈ بدلیں", "بیک گراؤنڈ بدل", "تصویر ایڈٹ", "ایڈٹ کرو"
        )
        if (editPhrases.any { q.contains(it) }) return true

        return isImageRequest(rawInput)
    }

    /**
     * Returns explicit requested image count (1..4). Defaults strictly to 1 so a single request
     * never generates duplicate/extra images unless the user explicitly asks for multiple.
     */
    fun extractRequestedImageCount(rawInput: String): Int {
        val q = rawInput.trim().lowercase(Locale.ROOT)
        val start = """(?:^|[\s,;:(\["'])"""
        val end = """(?:$|[\s,;:)\]"'.!?।۔])"""
        val nouns = """(?:photos?|images?|pics?|pictures?|portraits?|wallpapers?|تصاویر|تصویریں|فوٹو|फोटो|फ़ोटो|तस्वीरें|तस्वीर|इमेज|صور|صورة)"""
        val digitMatch = Regex(
            """$start([1-4])\s+(?:different\s+|unique\s+|realistic\s+|new\s+)?$nouns$end"""
        ).find(q)
        if (digitMatch != null) {
            return digitMatch.groupValues[1].toIntOrNull()?.coerceIn(1, 4) ?: 1
        }
        val wordMatch = Regex(
            """$start(two|three|four|दो|तीन|चार|دو|تین|چار)\s+(?:different\s+|unique\s+|realistic\s+|new\s+)?$nouns$end"""
        ).find(q)
        if (wordMatch != null) {
            return when (wordMatch.groupValues[1]) {
                "two", "दो", "دو" -> 2
                "three", "तीन", "تین" -> 3
                "four", "चार", "چار" -> 4
                else -> 1
            }
        }
        return 1
    }

    private fun detectExplicitStyle(rawInput: String): String? {
        val lower = toEnglishVisualPrompt(rawInput).lowercase(Locale.ROOT)
        val styleMap = listOf(
            "cartoon" to "cartoon",
            "anime" to "anime",
            "comic" to "comic",
            "pixar" to "3D animated",
            "3d render" to "3D render",
            "3d character" to "3D character",
            "watercolor" to "watercolor painting",
            "oil painting" to "oil painting",
            "painting" to "painting",
            "illustration" to "illustration",
            "sketch" to "sketch",
            "drawing" to "drawing",
            "कार्टून" to "cartoon",
            "کارٹون" to "cartoon"
        )
        return styleMap.firstOrNull { (token, _) ->
            if (token.all { it.code < 128 }) {
                Regex("""\b${Regex.escape(token)}\b""").containsMatchIn(lower)
            } else {
                rawInput.lowercase(Locale.ROOT).contains(token)
            }
        }?.second
    }

    fun isExplicitlyNonRealistic(rawInput: String): Boolean = detectExplicitStyle(rawInput) != null

    fun detectLanguageSwitch(rawInput: String): AppLanguage? {
        val q = rawInput.trim().lowercase(Locale.ROOT)
            .replace(Regex("[.!?।۔,]+$"), "")
            .trim()
        if (q.length > 80) return null

        // Explicit short language command helper (avoids false positives on factual questions like "what is Hindi?")
        val isFactualQuestion = q.startsWith("what is ") || q.startsWith("what's ") ||
            q.startsWith("who is ") || q.startsWith("history of ") ||
            q.startsWith("meaning of ") || q.startsWith("tell me about ") ||
            q.contains("क्या है") || q.contains("کیا ہے") || q.contains("ما هي") || q.contains("ما هو")

        fun matchesLangCommand(exactWords: List<String>, fullPhrases: List<String>, keywordRegex: Regex? = null): Boolean {
            if (fullPhrases.any { q == it || q.contains(it) }) return true
            if (exactWords.any { q == it }) return true
            if (!isFactualQuestion && keywordRegex != null && keywordRegex.containsMatchIn(q)) {
                return true
            }
            return false
        }

        // Explicit Hindi switch requests
        val hindiSwitchPhrases = listOf(
            "hindi mein baat karo", "hindi me baat karo", "hindi mein bolo", "hindi me bolo",
            "mujhse hindi mein baat karo", "mujhse hindi me baat karo",
            "hindi bolo", "hindi me", "hindi mein",
            "hindi mein jawab do", "hindi me jawab do", "hindi mein likho", "hindi me likho",
            "speak in hindi", "talk in hindi", "reply in hindi", "answer in hindi",
            "switch to hindi", "change to hindi", "use hindi", "in hindi please", "hindi language",
            "speak hindi", "talk hindi", "reply hindi", "answer hindi", "only hindi", "hindi please", "hindi mode",
            "मुझसे हिंदी में बात करो", "हिंदी में बात करो", "हिंदी में बोलो", "हिंदी बोलो", "हिंदी में जवाब दो", "हिंदी में लिखो",
            "मुझसे हिन्दी में बात करो", "हिन्दी में बात करो", "हिन्दी में बोलो", "हिन्दी बोलो", "हिन्दी में जवाब दो", "हिंदी भाषा", "सिर्फ हिंदी"
        )
        if (matchesLangCommand(
                exactWords = listOf("hindi", "हिंदी", "हिन्दी"),
                fullPhrases = hindiSwitchPhrases,
                keywordRegex = Regex("""^(?:ab\s+|please\s+|use\s+|set\s+|only\s+|now\s+)?hindi(?:\s+mein|\s+me|\s+bolo|\s+only|\s+please|\s+mode)?$""")
            )
        ) {
            return AppLanguage.HINDI
        }

        // Explicit Urdu switch requests
        val urduSwitchPhrases = listOf(
            "urdu mein baat karo", "urdu me baat karo", "urdu mein bolo", "urdu me bolo",
            "mujhse urdu mein baat karo", "mujhse urdu me baat karo",
            "urdu bolo", "urdu me", "urdu mein",
            "urdu mein jawab do", "urdu me jawab do", "urdu mein likho", "urdu me likho",
            "speak in urdu", "talk in urdu", "reply in urdu", "answer in urdu",
            "switch to urdu", "change to urdu", "use urdu", "in urdu please", "urdu language",
            "speak urdu", "talk urdu", "reply urdu", "answer urdu", "only urdu", "urdu please", "urdu mode",
            "مجھ سے اردو میں بات کرو", "مجھ سے اردو میں بات کریں",
            "اردو میں بات کرو", "اردو میں بات کریں", "اردو میں بولو", "اردو بولو", "اردو میں جواب دو",
            "اردو میں جواب دیں", "اردو میں لکھو", "اردو میں لکھیں", "اردو زبان", "صرف اردو"
        )
        if (matchesLangCommand(
                exactWords = listOf("urdu", "اردو"),
                fullPhrases = urduSwitchPhrases,
                keywordRegex = Regex("""^(?:ab\s+|please\s+|use\s+|set\s+|only\s+|now\s+)?urdu(?:\s+mein|\s+me|\s+bolo|\s+only|\s+please|\s+mode)?$""")
            )
        ) {
            return AppLanguage.URDU
        }

        // Explicit Arabic switch requests
        val arabicSwitchPhrases = listOf(
            "arabic mein baat karo", "arabic me baat karo", "arbi mein baat karo", "arbi me baat karo",
            "arbi mein bolo", "arbi me bolo", "arbi mein jawab do", "arbi me jawab do",
            "speak in arabic", "talk in arabic", "reply in arabic", "answer in arabic",
            "switch to arabic", "change to arabic", "use arabic", "in arabic please", "arabic language",
            "speak arabic", "talk arabic", "reply arabic", "answer arabic", "only arabic", "arabic please", "arabic mode",
            "تحدث بالعربية", "تكلم بالعربية", "أجب بالعربية", "اجب بالعربية", "بالعربية", "اللغة العربية", "العربية فقط",
            "अरबी में बात करो", "अरबी में जवाब दो", "अरबी में बोलो",
            "عربی میں بات کرو", "عربی میں جواب دو", "عربی میں بات کریں"
        )
        if (matchesLangCommand(
                exactWords = listOf("arabic", "arbi", "عربي", "عربی", "العربية"),
                fullPhrases = arabicSwitchPhrases,
                keywordRegex = Regex("""^(?:ab\s+|please\s+|use\s+|set\s+|only\s+|now\s+)?(?:arabic|arbi)(?:\s+mein|\s+me|\s+only|\s+please|\s+mode)?$""")
            )
        ) {
            return AppLanguage.ARABIC
        }

        // Explicit English switch requests
        val englishSwitchPhrases = listOf(
            "speak in english", "talk in english", "reply in english", "answer in english",
            "switch to english", "change to english", "use english", "in english", "in english please", "english language",
            "speak english", "talk english", "reply english", "answer english", "only english", "english please", "english mode",
            "english mein baat karo", "english me baat karo", "english mein bolo", "english bolo",
            "english mein jawab do", "angrezi mein baat karo", "angrezi me baat karo",
            "अंग्रेजी में बात करो", "इंग्लिश में बात करो", "अंग्रेज़ी में बात करो",
            "انگریزی میں بات کرو", "انگلش میں بات کرو"
        )
        if (matchesLangCommand(
                exactWords = listOf("english", "इंग्लिश", "انگلش", "إنجليزي"),
                fullPhrases = englishSwitchPhrases,
                keywordRegex = Regex("""^(?:ab\s+|please\s+|use\s+|set\s+|only\s+|now\s+)?english(?:\s+mein|\s+me|\s+bolo|\s+only|\s+please|\s+mode)?$""")
            )
        ) {
            return AppLanguage.ENGLISH
        }

        return null
    }

    /**
     * Strict web search intent detection: ONLY triggers when the user explicitly requests
     * Google/web search or asks for current/real-time information — NEVER for ordinary chat.
     */
    fun needsWebSearch(rawInput: String): Boolean {
        val clean = rawInput.trim()
        if (clean.isBlank()) return false
        if (isExplicitWebSearchRequest(clean)) return true
        val lower = clean.lowercase(Locale.ROOT)
        if (lower.startsWith("how are you") || lower == "hi" || lower == "hello" || lower == "hey") {
            return false
        }
        return Regex("""\b(news|latest|today|price|weather|score|live score|current|2025|2026|2027)\b""")
            .containsMatchIn(lower) ||
            lower.contains("ताज़ा") || lower.contains("आज की खबर") || lower.contains("मौसम") ||
            lower.contains("آج کی خبر") || lower.contains("موسم") || lower.contains("موجودہ")
    }

    fun isImageRequest(rawInput: String): Boolean {
        val q = rawInput.trim().lowercase(Locale.ROOT)
        if (q.isBlank()) return false
        if (imageMetaQuestionHints.any { q.contains(it) }) return false

        val hasNoun = imageNounPatterns.any { token ->
            if (token.all { it.code < 128 }) {
                Regex("""\b${Regex.escape(token)}\b""").containsMatchIn(q)
            } else {
                q.contains(token)
            }
        }
        val hasVerb = imageVerbPatterns.any { token ->
            if (token.all { it.code < 128 }) {
                Regex("""\b${Regex.escape(token)}\b""").containsMatchIn(q)
            } else {
                q.contains(token)
            }
        }

        if (hasNoun && hasVerb) return true

        // Short direct commands like "imagine a flying car", "draw a lion", "create a realistic red sports car"
        val strongImageStarters = listOf(
            "draw ", "paint ", "sketch ", "illustrate ", "imagine ",
            "generate a ", "generate an ", "generate ",
            "create a ", "create an ", "create ",
            "make a realistic ", "make an realistic ", "make a beautiful ",
            "make a futuristic ", "make a 3d ", "make a hd ", "make a 4k ",
            "make a cute ", "make a luxury ",
            "portrait of ", "picture of ", "photo of ", "image of ", "wallpaper of "
        )
        if (strongImageStarters.any { q.startsWith(it) }) {
            // Avoid catching non-image "create/generate a poem/story/essay/list/code/paragraph/script/app"
            val textOnlyNouns = listOf(
                "poem", "story", "essay", "list", "code", "script", "paragraph",
                "email", "letter", "message", "summary", "answer", "shayari", "joke",
                "recipe", "plan", "schedule", "bio", "caption", "song", "lyrics",
                "quiz", "table", "title", "name", "sentence", "translation", "speech",
                "note", "notes", "headline", "review", "guide", "tutorial", "program",
                "app", "website", "function", "class", "database", "account", "chat",
                "playlist", "hashtag", "description", "routine", "workout", "diet",
                "resume", "cv", "report", "proposal", "outline", "roadmap", "strategy",
                "presentation", "slides", "spreadsheet", "formula", "equation",
                "explanation", "analysis", "comparison", "questions", "answers"
            )
            if (textOnlyNouns.none { Regex("""\b$it\b""").containsMatchIn(q) }) {
                return true
            }
        }

        return false
    }

    /**
     * Strips conversational command verbs/fillers to leave the crisp visual subject.
     * Example: "car photo create" -> "car"
     * Example: "Create a realistic red sports car." -> "realistic red sports car"
     */
    fun extractVisualPrompt(rawInput: String): String {
        var cleaned = rawInput.trim()
            .replace(Regex("[.!?।۔]+$"), "")
            .replace(Regex("(?i)^(?:please\\s+|kindly\\s+|can you\\s+|could you\\s+|mujhe\\s+|ek\\s+|zara\\s+|براہ کرم\\s+|مجھے\\s+|कृपया\\s+)"), "")
            .trim()

        // Remove explicit image-request verbs and generic wrapper nouns (both leading & trailing)
        val removableEnglishWords = listOf(
            "generate image", "generate an image", "generate a photo", "generate photo",
            "create image", "create an image", "create a photo", "create photo",
            "make image", "make an image", "make a photo", "make photo",
            "create a", "create an", "create",
            "generate a", "generate an", "generate",
            "make a", "make an", "make",
            "draw a", "draw an", "draw",
            "paint a", "paint an", "paint",
            "render a", "render an", "render",
            "design a", "design an", "design",
            "show me a", "show me an", "show me",
            "give me a", "give me an", "give me",
            "imagine a", "imagine an", "imagine",
            "photo create", "image create", "photo generate", "image generate",
            "photo banao", "photo bana do", "tasveer banao", "tasweer banao",
            "image banao", "pic banao", "picture banao",
            "ki photo", "ki tasveer", "ki tasweer", "ki image",
            "a photo of", "an image of", "a picture of", "photo of", "image of", "picture of",
            "photo", "photos", "image", "images", "picture", "pictures", "pic", "pics", "tasveer", "tasveeren", "tasweer",
            "banao", "bana do", "banado", "bana dena", "bana dijiye", "banayen", "karo", "dikhao"
        )
        for (phrase in removableEnglishWords) {
            cleaned = cleaned.replace(Regex("(?i)\\b${Regex.escape(phrase)}\\b"), " ")
        }

        // Remove Devanagari & Urdu command words while preserving adjectives/subjects
        val removableIndicPhrases = listOf(
            "फोटो बनाओ", "फ़ोटो बनाओ", "तस्वीर बनाओ", "इमेज बनाओ", "चित्र बनाओ",
            "बनाकर दो", "बना दो", "बनाइए", "बनाएं", "बनाये", "बनाओ", "बना दे", "दिखाओ",
            "फोटो", "फ़ोटो", "तस्वीरें", "तस्वीर", "इमेज", "चित्र", "पिक्चर", "की", "का", "के", "एक",
            "تصویر بنائیں", "تصویر بناؤ", "فوٹو بنائیں", "فوٹو بناؤ", "امیج بنائیں",
            "بنا کر دو", "بنا دو", "بنائیں", "بنا دیں", "بنادیں", "بناؤ", "تخلیق کریں", "دکھائیں", "دکھاؤ",
            "تصویریں", "تصویر", "فوٹو", "امیج", "پکچر"
        )
        for (phrase in removableIndicPhrases) {
            cleaned = cleaned.replace(phrase, " ")
        }

        cleaned = cleaned.replace(Regex("\\s+"), " ").trim().trimEnd(',', '.', '-', ':')
        // Keep "portrait" if the user asked specifically for a portrait (e.g., "realistic portrait")
        if (cleaned.isBlank()) {
            return "beautiful scenic landscape photography"
        }
        return cleaned
    }

    /**
     * Converts common Hindi/Urdu visual terms to clean English descriptors for public
     * text-to-image fallback APIs while preserving any English words verbatim.
     */
    fun toEnglishVisualPrompt(visualPrompt: String): String {
        var result = visualPrompt
        val hasNonAscii = result.any { it.code > 127 }
        if (!hasNonAscii) {
            // Still translate common Roman Hindi/Urdu words
            for ((src, dst) in visualTranslations) {
                if (src.all { it.code < 128 }) {
                    result = result.replace(Regex("(?i)\\b${Regex.escape(src)}\\b"), dst)
                }
            }
            return result.replace(Regex("\\s+"), " ").trim().ifBlank { visualPrompt }
        }

        for ((src, dst) in visualTranslations) {
            result = result.replace(src, " $dst ")
        }
        val asciiClean = result.replace(Regex("\\s+"), " ").trim()
        return asciiClean.ifBlank { visualPrompt }
    }

    /**
     * Applies landmark/athlete subject lock while preserving ALL user-requested clothing,
     * background, pose, lighting, and style descriptors. Never substitutes an unrelated subject
     * such as Dubai when the prompt is about something else.
     */
    fun applySubjectLock(rawInput: String): String {
        val cleaned = extractVisualPrompt(rawInput)
        val englishSubject = toEnglishVisualPrompt(cleaned)
        val lower = englishSubject.lowercase(Locale.ROOT)
        val rawLower = rawInput.lowercase(Locale.ROOT)

        val isRonaldo = Regex("""\bronaldo\b|\bcristiano\b""").containsMatchIn(lower) ||
            rawLower.contains("रोनाल्डो") || rawLower.contains("رونالڈو") || rawLower.contains("رونالدو")
        val isDubai = Regex("""\bdubai\b""").containsMatchIn(lower) ||
            rawLower.contains("दुबई") || rawLower.contains("دبئی") || rawLower.contains("دبي")

        val hasExtraDetails = englishSubject
            .replace(Regex("(?i)\\b(ronaldo|cristiano|dubai|single|realistic|photo|photos|image|picture)\\b"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .length >= 4

        return when {
            isRonaldo && !hasExtraDetails ->
                "Cristiano Ronaldo in a football stadium during a match, single subject, authentic sports photography"
            isRonaldo ->
                englishSubject.replace(Regex("(?i)\\bcristiano ronaldo\\b|\\bronaldo\\b"), "Cristiano Ronaldo") +
                    ", single subject, authentic photography"
            isDubai && !hasExtraDetails ->
                "Dubai city skyline at golden hour, Burj Khalifa, Dubai Marina towers, realistic architectural photography"
            isDubai ->
                "$englishSubject, realistic architectural photography"
            englishSubject.isBlank() ->
                cleaned.ifBlank { rawInput.trim() }
            else -> englishSubject
        }
    }

    /**
     * Builds an image generation prompt honoring the user's exact request.
     * - Defaults to photorealistic DSLR photography with natural proportions, skin texture,
     *   lighting, and no unrequested extra people/objects.
     * - Honors cartoon/anime/illustration/painting styles ONLY when explicitly requested.
     */
    fun buildEnrichedImagePrompt(rawInput: String, searchContext: String = ""): String {
        val subjectLock = applySubjectLock(rawInput)
        val explicitStyle = detectExplicitStyle(rawInput)
        val isSports = Regex("""\b(ronaldo|cristiano|messi|football|soccer|cricket|stadium|match)\b""")
            .containsMatchIn(subjectLock.lowercase(Locale.ROOT))
        val lighting = if (isSports) "natural stadium lighting" else "natural lighting"
        val qualitySuffix = if (explicitStyle != null) {
            "in $explicitStyle style, follow exact user description, single coherent composition, no unrequested extra people, no watermarks"
        } else {
            "ultra-detailed 8K DSLR photo, natural human facial proportions, realistic skin texture, $lighting, " +
                "realistic background, sharp focus, no extra people or unrequested objects, " +
                "no cartoon, no illustration, no anime, no split screen, no duplicate faces, no watermarks"
        }
        val cleanContext = searchContext.trim().take(200)
        val contextPrefix = if (cleanContext.isNotBlank() && explicitStyle == null) "Reference facts: $cleanContext. " else ""
        return "$contextPrefix$subjectLock, $qualitySuffix"
    }

    /**
     * Smart negative prompt preventing cartoons, 3D renders, split-screen duplicate faces,
     * blurry output, watermarks, or distorted faces unless the user explicitly requested that style.
     */
    fun buildNegativePrompt(rawInput: String): String {
        val lower = toEnglishVisualPrompt(rawInput).lowercase(Locale.ROOT)
        val asksForCartoon = isExplicitlyNonRealistic(rawInput)
        val asksForGroup = Regex("""\b(couple|family|team|crowd|friends|group|two people|both|people)\b""")
            .containsMatchIn(lower)
        val parts = mutableListOf<String>()
        if (!asksForCartoon) {
            parts.add("cartoon, anime, 3d render, illustration, painting")
        }
        if (!asksForGroup) {
            parts.add("duplicate person, two faces, split screen, extra people")
        }
        parts.add("blurry, low resolution, watermark, distorted")
        return parts.joinToString(", ")
    }
}
