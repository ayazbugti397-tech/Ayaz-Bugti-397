package com.example.data

import java.util.Locale

enum class AppLanguage(
    val id: String,
    val displayName: String,
    val nativeLabel: String,
    val shortChip: String,
    val speechLocaleTag: String,
    val ttsLocale: Locale
) {
    AUTO(
        id = "auto",
        displayName = "Auto Detect",
        nativeLabel = "Auto",
        shortChip = "Auto",
        speechLocaleTag = "en-US",
        ttsLocale = Locale.US
    ),
    ENGLISH(
        id = "en",
        displayName = "English",
        nativeLabel = "English",
        shortChip = "EN",
        speechLocaleTag = "en-US",
        ttsLocale = Locale.US
    ),
    HINDI(
        id = "hi",
        displayName = "Hindi",
        nativeLabel = "हिंदी",
        shortChip = "हिं",
        speechLocaleTag = "hi-IN",
        ttsLocale = Locale.forLanguageTag("hi-IN")
    ),
    URDU(
        id = "ur",
        displayName = "Urdu",
        nativeLabel = "اردو",
        shortChip = "اردو",
        speechLocaleTag = "ur-PK",
        ttsLocale = Locale.forLanguageTag("ur-PK")
    ),
    ARABIC(
        id = "ar",
        displayName = "Arabic",
        nativeLabel = "العربية",
        shortChip = "عر",
        speechLocaleTag = "ar-SA",
        ttsLocale = Locale.forLanguageTag("ar-SA")
    );

    companion object {
        fun fromId(id: String?): AppLanguage =
            entries.find { it.id.equals(id, ignoreCase = true) } ?: AUTO

        // Distinctive Urdu-only letters not used in standard Arabic
        private val urduSpecificChars = setOf(
            'پ', 'چ', 'ٹ', 'ڈ', 'ڑ', 'ژ', 'گ', 'ں', 'ے', 'ہ', 'ھ', 'ؤ', 'ئ'
        )
        private val arabicHintWords = listOf(
            "من أنت", "من انت", "ما اسمك", "مرحبا", "السلام عليكم", "كيف حالك",
            "شكرا", "الله", "العربية", "بالعربية", "عربي", "صورة", "ارسم", "صباح", "مساء"
        )

        /**
         * Detects script/language directly from user input without translating it to English.
         */
        fun detectFromText(text: String, fallback: AppLanguage = ENGLISH): AppLanguage {
            val trimmed = text.trim()
            if (trimmed.isBlank()) return fallback

            // Devanagari Unicode block (Hindi)
            if (trimmed.any { it in '\u0900'..'\u097F' }) {
                return HINDI
            }

            // Arabic / Urdu Unicode block: distinguish Urdu vs Arabic cleanly
            if (trimmed.any { it in '\u0600'..'\u06FF' || it in '\uFB50'..'\uFDFF' || it in '\uFE70'..'\uFEFF' }) {
                val hasUrduLetters = trimmed.any { it in urduSpecificChars }
                if (hasUrduLetters) return URDU
                val hasArabicMarkers = trimmed.any { it == 'ة' || it == 'ى' || it == 'أ' || it == 'إ' } ||
                    arabicHintWords.any { trimmed.contains(it) }
                if (hasArabicMarkers) return ARABIC
                return URDU
            }

            val q = trimmed.lowercase(Locale.ROOT)
            val arabicRomanHints = listOf(
                "arabic", "arbi", "arabi", "marhaba", "shukran", "kaifa haluk", "kayfa haluk"
            )
            val urduRomanHints = listOf(
                "urdu", "tasweer", "shukriya", "khuda hafiz", "allah hafiz", "assalam",
                "kya haal", "kaise hain", "aap kaise", "mera naam", "mera", "meri", "mere",
                "batao", "bataen", "samjhao", "bana do", "banayen", "mujhse", "aap", "hai?"
            )
            val hindiRomanHints = listOf(
                "hindi", "kaise ho", "kese ho", "kya hai", "kitne hote", "banao", "bataiye",
                "samjhaiye", "tasveer", "namaste", "achha", "accha", "nahi", "haan", "mera naam kya",
                "tum kaun ho", "kisne banaya", "karo", "mujhe", "kardo"
            )

            if ((q.contains("arabic") || q.contains("arbi")) && !q.contains("urdu") && !q.contains("hindi")) {
                return ARABIC
            }
            if (q.contains("hindi") && !q.contains("urdu") && !q.contains("arabic")) return HINDI
            if (q.contains("urdu") && !q.contains("hindi") && !q.contains("arabic")) return URDU

            val arabicScore = arabicRomanHints.count { token ->
                Regex("""\b${Regex.escape(token)}\b""").containsMatchIn(q)
            }
            val hindiScore = hindiRomanHints.count { token ->
                Regex("""\b${Regex.escape(token)}\b""").containsMatchIn(q)
            }
            val urduScore = urduRomanHints.count { token ->
                Regex("""\b${Regex.escape(token)}\b""").containsMatchIn(q)
            }

            return when {
                arabicScore > urduScore && arabicScore > hindiScore && arabicScore > 0 -> ARABIC
                urduScore > hindiScore && urduScore > 0 -> URDU
                hindiScore > 0 -> HINDI
                else -> fallback
            }
        }

        fun resolveResponseLanguage(selected: AppLanguage, userText: String): AppLanguage {
            return if (selected == AUTO) {
                detectFromText(userText, fallback = ENGLISH)
            } else {
                selected
            }
        }
    }
}
