package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray

private const val MEMORY_PREFS_NAME = "nomi_persistent_memory"
private const val KEY_USER_NAME = "memory_user_name"
private const val KEY_FACTS_JSON = "memory_facts_json"
private const val KEY_GENERATED_PHOTO_COUNT = "generated_photo_count"
private const val KEY_TOTAL_PROMPTS_COUNT = "total_prompts_count"
private const val KEY_PREFERRED_LANGUAGE = "preferred_language_id"
private const val KEY_DETAIL_LEVEL = "detail_level_pref"
private const val KEY_USE_SEARCH_CONTEXT = "use_search_context_pref"
private const val DEFAULT_USER_NAME = ""
private const val MAX_MEMORY_FACTS = 30
const val MAX_GENERATED_PHOTOS = 10

/**
 * Persistent on-device memory storing the user's name and learned facts/preferences
 * across app restarts, injected into both online Gemini system instructions and
 * offline recall responses.
 */
class MemoryStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        MEMORY_PREFS_NAME,
        Context.MODE_PRIVATE
    )

    private val _userName = MutableStateFlow(
        prefs.getString(KEY_USER_NAME, DEFAULT_USER_NAME)?.trim().orEmpty()
    )
    val userName: StateFlow<String> = _userName.asStateFlow()

    private val _facts = MutableStateFlow(loadFacts())
    val facts: StateFlow<List<String>> = _facts.asStateFlow()

    private val _preferredLanguage = MutableStateFlow(
        AppLanguage.fromId(prefs.getString(KEY_PREFERRED_LANGUAGE, AppLanguage.AUTO.id))
    )
    val preferredLanguage: StateFlow<AppLanguage> = _preferredLanguage.asStateFlow()

    private val _detailLevel = MutableStateFlow(
        prefs.getString(KEY_DETAIL_LEVEL, "long")?.takeIf { it == "long" || it == "short" } ?: "long"
    )
    val detailLevel: StateFlow<String> = _detailLevel.asStateFlow()

    private val _useSearchContext = MutableStateFlow(
        prefs.getBoolean(KEY_USE_SEARCH_CONTEXT, true)
    )
    val useSearchContext: StateFlow<Boolean> = _useSearchContext.asStateFlow()

    private val _generatedPhotoCount = MutableStateFlow(
        prefs.getInt(KEY_GENERATED_PHOTO_COUNT, 0).coerceIn(0, MAX_GENERATED_PHOTOS)
    )
    val generatedPhotoCount: StateFlow<Int> = _generatedPhotoCount.asStateFlow()

    private val _totalPromptsCount = MutableStateFlow(
        prefs.getInt(KEY_TOTAL_PROMPTS_COUNT, 0).coerceAtLeast(0)
    )
    val totalPromptsCount: StateFlow<Int> = _totalPromptsCount.asStateFlow()

    fun setPreferredLanguage(language: AppLanguage) {
        prefs.edit().putString(KEY_PREFERRED_LANGUAGE, language.id).commit()
        _preferredLanguage.value = language
    }

    fun setDetailLevel(level: String) {
        val clean = if (level.equals("short", ignoreCase = true)) "short" else "long"
        prefs.edit().putString(KEY_DETAIL_LEVEL, clean).apply()
        _detailLevel.value = clean
    }

    fun setUseSearchContext(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_USE_SEARCH_CONTEXT, enabled).apply()
        _useSearchContext.value = enabled
    }

    fun remainingPhotos(): Int = (MAX_GENERATED_PHOTOS - _generatedPhotoCount.value).coerceAtLeast(0)

    fun canGenerateMorePhotos(): Boolean = _generatedPhotoCount.value < MAX_GENERATED_PHOTOS

    @Synchronized
    fun incrementGeneratedPhotoCount(): Int {
        val next = (_generatedPhotoCount.value + 1).coerceAtMost(MAX_GENERATED_PHOTOS)
        prefs.edit().putInt(KEY_GENERATED_PHOTO_COUNT, next).commit()
        _generatedPhotoCount.value = next
        return next
    }

    @Synchronized
    fun incrementTotalPromptsCount(): Int {
        val next = _totalPromptsCount.value + 1
        prefs.edit().putInt(KEY_TOTAL_PROMPTS_COUNT, next).commit()
        _totalPromptsCount.value = next
        return next
    }

    fun resetPhotoLimitForTesting() {
        prefs.edit().putInt(KEY_GENERATED_PHOTO_COUNT, 0).commit()
        _generatedPhotoCount.value = 0
    }

    private fun loadFacts(): List<String> {
        val raw = prefs.getString(KEY_FACTS_JSON, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                arr.optString(idx)?.trim()?.takeIf { it.isNotEmpty() }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveFacts(list: List<String>) {
        val clean = list.distinct().takeLast(MAX_MEMORY_FACTS)
        val arr = JSONArray()
        clean.forEach { arr.put(it) }
        prefs.edit().putString(KEY_FACTS_JSON, arr.toString()).apply()
        _facts.value = clean
    }

    fun setUserName(name: String) {
        val clean = name.trim()
        prefs.edit().putString(KEY_USER_NAME, clean).apply()
        _userName.value = clean
    }

    fun addFact(fact: String) {
        val clean = fact.trim().take(180)
        if (clean.length < 3) return
        val current = _facts.value.toMutableList()
        if (current.none { it.equals(clean, ignoreCase = true) }) {
            current.add(clean)
            saveFacts(current)
        }
    }

    fun removeFact(fact: String) {
        saveFacts(_facts.value.filterNot { it == fact })
    }

    fun clearFacts() {
        saveFacts(emptyList())
    }

    /**
     * Automatically learns simple user statements (name, location, preferences, explicit
     * "remember that..." cues) in English, Hindi, or Roman Urdu.
     */
    fun learnFromUserMessage(message: String): String? {
        val text = message.trim()
        if (text.isBlank()) return null

        val namePatterns = listOf(
            Regex("""(?i)\bmy name is\s+([A-Za-z][A-Za-z\s'.-]{1,40})"""),
            Regex("""(?i)\bmera naam\s+([A-Za-z][A-Za-z\s'.-]{1,40})\s*(?:hai|h\b|$)"""),
            Regex("""मेरा नाम\s+([^\s।,.!?]+(?:\s+[^\s।,.!?]+)?)\s*(?:है|$)"""),
            Regex("""(?i)\bcall me\s+([A-Za-z][A-Za-z\s'.-]{1,30})""")
        )
        for (pattern in namePatterns) {
            val match = pattern.find(text)
            if (match != null) {
                val learned = match.groupValues[1].trim().trimEnd('.', ',', '!', '?')
                if (learned.length in 2..40) {
                    setUserName(learned)
                    addFact("User's name is $learned.")
                    return "Saved name: $learned"
                }
            }
        }

        val factPatterns = listOf(
            Regex("""(?i)\bremember that\s+(.{3,140})"""),
            Regex("""(?i)\bremember\s+my\s+(.{3,140})"""),
            Regex("""(?i)\byaad rakhna\s+(.{3,140})"""),
            Regex("""याद रखना\s+(.{3,140})"""),
            Regex("""(?i)\bi live in\s+([A-Za-z][A-Za-z\s,.-]{1,50})"""),
            Regex("""(?i)\bi am from\s+([A-Za-z][A-Za-z\s,.-]{1,50})"""),
            Regex("""(?i)\bmy favorite\s+(.{3,100})"""),
            Regex("""(?i)\bi like\s+(.{3,100})""")
        )
        for (pattern in factPatterns) {
            val match = pattern.find(text)
            if (match != null) {
                addFact(text)
                return "Saved to memory"
            }
        }
        return null
    }

    fun buildMemoryContextPrompt(): String {
        val name = _userName.value
        val savedFacts = _facts.value
        val builder = StringBuilder()
        builder.append("Persistent user profile & memory:\n")
        if (name.isNotBlank()) {
            builder.append("- User's name: $name. Always remember and naturally use their name when appropriate.\n")
        }
        if (savedFacts.isNotEmpty()) {
            savedFacts.forEach { fact ->
                builder.append("- Remembered fact: $fact\n")
            }
        }
        builder.append("Use this memory and the conversation history accurately so you always understand context across messages.")
        return builder.toString()
    }
}
