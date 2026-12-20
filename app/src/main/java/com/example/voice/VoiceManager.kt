package com.example.voice

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.data.AppLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

enum class VoiceTone(
    val id: String,
    val hindiTitle: String,
    val englishLabel: String,
    val pitch: Float,
    val rate: Float
) {
    BOY("boy", "लड़का (Boy Tone)", "Boy Tone", 1.1f, 1.1f),
    MAN("man", "आदमी (Man Tone)", "Man Tone", 0.7f, 0.9f),
    GIRL("girl", "लड़की (Girl Tone)", "Girl Tone", 1.6f, 1.1f),
    WOMAN("woman", "औरत (Woman Tone)", "Woman Tone", 1.3f, 1.0f);

    companion object {
        fun fromId(id: String?): VoiceTone {
            return entries.find { it.id.equals(id, ignoreCase = true) } ?: BOY
        }
    }
}

enum class NomiVoice(
    val id: String,
    val displayName: String,
    val description: String,
    val pitch: Float,
    val rate: Float,
    val voiceHint: List<String>,
    val systemPrompt: String,
    val sampleHindi: String,
    val sampleEnglish: String
) {
    CHILD(
        id = "child",
        displayName = "बच्चा (Child)",
        description = "उत्साही, छोटा बच्चा",
        pitch = 1.65f,
        rate = 1.15f,
        voiceHint = listOf("en-US", "hi-IN"),
        systemPrompt = "तुम एक 7 साल के बच्चे की तरह मासूम, उत्साही और छोटे वाक्यों में बात करते हो।",
        sampleHindi = "नमस्ते! मैं बच्चा किरदार में हूँ, चलो मज़ेदार बातें करते हैं!",
        sampleEnglish = "Hi! I am speaking in the excited Child voice!"
    ),
    ELDER(
        id = "elder",
        displayName = "बूढ़ा (Elder)",
        description = "शांत, अनुभवी दादा",
        pitch = 0.65f,
        rate = 0.82f,
        voiceHint = listOf("hi-IN", "en-GB"),
        systemPrompt = "तुम एक समझदार और शांत बुज़ुर्ग की तरह धीमे, सम्मानजनक और जीवन के अनुभव वाले अंदाज़ में बात करते हो।",
        sampleHindi = "नमस्ते, मैं शांत और अनुभवी बुज़ुर्ग की आवाज़ में बात कर रहा हूँ।",
        sampleEnglish = "Hello, I am speaking in the calm, wise Elder voice."
    ),
    YOUNG_MALE(
        id = "young_male",
        displayName = "जवान लड़का",
        description = "एनर्जेटिक, सीधा",
        pitch = 0.92f,
        rate = 1.05f,
        voiceHint = listOf("en-IN", "hi-IN"),
        systemPrompt = "तुम एक युवा लड़के की तरह आत्मविश्वास, तेज़ और दोस्ताना अंदाज़ में बात करते हो।",
        sampleHindi = "हे! मैं एनर्जेटिक और दोस्ताना अंदाज़ में जवाब देने के लिए तैयार हूँ।",
        sampleEnglish = "Hey! I am ready to answer in an energetic young male voice."
    ),
    YOUNG_FEMALE(
        id = "young_female",
        displayName = "जवान लड़की",
        description = "साफ़, आधुनिक टोन",
        pitch = 1.25f,
        rate = 1.03f,
        voiceHint = listOf("en-US", "hi-IN"),
        systemPrompt = "तुम एक युवा लड़की की तरह स्पष्ट, मददगार और आधुनिक अंदाज़ में बात करते हो।",
        sampleHindi = "नमस्ते! मैं साफ़ और आधुनिक टोन में आपकी मदद करने के लिए तैयार हूँ।",
        sampleEnglish = "Hello! I am ready to help you in a clear, modern voice."
    ),
    DOCTOR(
        id = "doctor",
        displayName = "डॉक्टर (Doctor)",
        description = "शांत, पेशेवर",
        pitch = 0.98f,
        rate = 0.95f,
        voiceHint = listOf("en-GB", "hi-IN"),
        systemPrompt = "तुम एक डॉक्टर की तरह शांत, स्पष्ट, सावधानीपूर्ण और चरणबद्ध तरीके से सलाह देते हो।",
        sampleHindi = "नमस्ते, मैं डॉक्टर की तरह शांत और चरणबद्ध तरीके से जानकारी दूँगा।",
        sampleEnglish = "Hello, I will guide you calmly and clearly like a Doctor."
    ),
    TEACHER(
        id = "teacher",
        displayName = "टीचर (Teacher)",
        description = "समझाने वाला",
        pitch = 1.05f,
        rate = 0.96f,
        voiceHint = listOf("hi-IN", "en-IN"),
        systemPrompt = "तुम एक शिक्षक की तरह उदाहरण देकर आसान भाषा में समझाते हो।",
        sampleHindi = "नमस्ते! मैं टीचर की तरह उदाहरण देकर आसान भाषा में समझाऊँगा।",
        sampleEnglish = "Hello! Like a Teacher, I will explain clearly with examples."
    ),
    HOST(
        id = "host",
        displayName = "होस्ट (Host)",
        description = "दमदार एंकर",
        pitch = 1.12f,
        rate = 1.12f,
        voiceHint = listOf("en-US", "en-IN"),
        systemPrompt = "तुम एक शो होस्ट की तरह आकर्षक, ऊर्जावान और संक्षेप में बात करते हो।",
        sampleHindi = "स्वागत है! मैं शो होस्ट की दमदार और ऊर्जावान आवाज़ में बात कर रहा हूँ!",
        sampleEnglish = "Welcome! Speaking live in the energetic Show Host voice!"
    );

    fun previewSampleText(language: AppLanguage): String = when (language) {
        AppLanguage.ENGLISH -> sampleEnglish
        else -> sampleHindi
    }

    companion object {
        val DEFAULT: NomiVoice = YOUNG_MALE

        fun fromId(id: String?): NomiVoice {
            return when (id?.trim()?.lowercase(Locale.ROOT)) {
                "child" -> CHILD
                "elder" -> ELDER
                "young_male", "breeze", "ember" -> YOUNG_MALE
                "young_female", "juniper", "maple" -> YOUNG_FEMALE
                "doctor", "cove" -> DOCTOR
                "teacher" -> TEACHER
                "host", "sol", "vale" -> HOST
                else -> DEFAULT
            }
        }
    }
}

class VoiceManager(private val context: Context) : TextToSpeech.OnInitListener {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("nomi_settings", Context.MODE_PRIVATE)

    private var tts: TextToSpeech? = null
    private var isTtsReady = false

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _partialText = MutableStateFlow("")
    val partialText: StateFlow<String> = _partialText.asStateFlow()

    private val _recognizedText = MutableStateFlow<String?>(null)
    val recognizedText: StateFlow<String?> = _recognizedText.asStateFlow()

    private val _speechError = MutableStateFlow<String?>(null)
    val speechError: StateFlow<String?> = _speechError.asStateFlow()

    private val _lastConfidence = MutableStateFlow<Float?>(null)
    val lastConfidence: StateFlow<Float?> = _lastConfidence.asStateFlow()

    private var activeRecognitionLanguage: AppLanguage = AppLanguage.AUTO

    private val _selectedTone = MutableStateFlow(VoiceTone.fromId(prefs.getString("nomi_voice_tone", "boy")))
    val selectedTone: StateFlow<VoiceTone> = _selectedTone.asStateFlow()

    private val _selectedVoice = MutableStateFlow(NomiVoice.fromId(prefs.getString("nomi_voice_7", NomiVoice.DEFAULT.id)))
    val selectedVoice: StateFlow<NomiVoice> = _selectedVoice.asStateFlow()

    private val _isAutoSpeakEnabled = MutableStateFlow(prefs.getBoolean("nomi_auto_speak_v2", false))
    val isAutoSpeakEnabled: StateFlow<Boolean> = _isAutoSpeakEnabled.asStateFlow()

    private var speechRecognizer: SpeechRecognizer? = null
    private var latestPartial = ""

    init {
        try {
            tts = TextToSpeech(context.applicationContext, this)
        } catch (e: Exception) {
            Log.e("VoiceManager", "Error initializing TTS", e)
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            isTtsReady = true
            tts?.language = Locale.getDefault()
            applyVoice(_selectedVoice.value)
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    _isSpeaking.value = true
                }

                override fun onDone(utteranceId: String?) {
                    _isSpeaking.value = false
                }

                override fun onError(utteranceId: String?) {
                    _isSpeaking.value = false
                }
            })
        } else {
            isTtsReady = false
        }
    }

    fun setVoiceTone(tone: VoiceTone) {
        _selectedTone.value = tone
        prefs.edit().putString("nomi_voice_tone", tone.id).apply()
        tts?.setPitch(tone.pitch)
        tts?.setSpeechRate(tone.rate)
    }

    fun setVoice(voice: NomiVoice) {
        _selectedVoice.value = voice
        prefs.edit().putString("nomi_voice_7", voice.id).apply()
        applyVoice(voice)
    }

    fun setAutoSpeak(enabled: Boolean) {
        _isAutoSpeakEnabled.value = enabled
        prefs.edit().putBoolean("nomi_auto_speak_v2", enabled).apply()
    }

    private fun pickTtsVoice(persona: NomiVoice, targetLocale: Locale): android.speech.tts.Voice? {
        val voices = try {
            tts?.voices?.filter { !it.isNetworkConnectionRequired }?.ifEmpty { tts?.voices?.toList() }
        } catch (_: Exception) {
            null
        } ?: return null

        val targetLang = targetLocale.language.lowercase(Locale.ROOT)
        val sameLangVoices = voices.filter {
            it.locale?.language?.equals(targetLang, ignoreCase = true) == true
        }
        for (hint in persona.voiceHint) {
            val hintLower = hint.lowercase(Locale.ROOT)
            val matchSameLang = sameLangVoices.firstOrNull { v ->
                val tag = v.locale?.toLanguageTag()?.lowercase(Locale.ROOT).orEmpty()
                tag == hintLower || tag.contains(hintLower)
            }
            if (matchSameLang != null) return matchSameLang
        }
        if (sameLangVoices.isNotEmpty()) {
            return sameLangVoices.firstOrNull()
        }
        for (hint in persona.voiceHint) {
            val hintLower = hint.lowercase(Locale.ROOT)
            val matchAny = voices.firstOrNull { v ->
                val tag = v.locale?.toLanguageTag()?.lowercase(Locale.ROOT).orEmpty()
                tag == hintLower || tag.contains(hintLower)
            }
            if (matchAny != null) return matchAny
        }
        return voices.firstOrNull()
    }

    private fun applyVoice(voice: NomiVoice, targetLocale: Locale? = null) {
        tts?.setPitch(voice.pitch)
        tts?.setSpeechRate(voice.rate)
        if (targetLocale != null) {
            pickTtsVoice(voice, targetLocale)?.let { picked ->
                try {
                    tts?.voice = picked
                } catch (_: Exception) {
                }
            }
        }
    }

    fun speak(
        text: String,
        voice: NomiVoice = _selectedVoice.value,
        language: AppLanguage = AppLanguage.AUTO
    ) {
        if (!isTtsReady || tts == null) return
        stopSpeaking()

        val resolvedLang = AppLanguage.resolveResponseLanguage(language, text)
        val targetLocale = resolvedLang.ttsLocale
        try {
            val langResult = tts?.setLanguage(targetLocale)
            if (langResult == TextToSpeech.LANG_MISSING_DATA ||
                langResult == TextToSpeech.LANG_NOT_SUPPORTED
            ) {
                tts?.language = Locale.getDefault()
            }
        } catch (_: Exception) {
            tts?.language = Locale.getDefault()
        }
        applyVoice(voice, targetLocale)

        val cleanText = text.replace(Regex("[*#_~`>]"), "").trim()
        if (cleanText.isBlank()) return
        tts?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, "nomi_tts_${System.currentTimeMillis()}")
        _isSpeaking.value = true
    }

    fun stopSpeaking() {
        tts?.stop()
        _isSpeaking.value = false
    }

    fun startListening(
        language: AppLanguage = AppLanguage.AUTO,
        onResult: (String) -> Unit
    ) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _speechError.value = "Speech recognition is not available on this device. Please install or enable Google Speech Services."
            return
        }

        stopListening()
        stopSpeaking()
        latestPartial = ""
        activeRecognitionLanguage = language
        _partialText.value = ""
        _lastConfidence.value = null
        _speechError.value = null

        val localeTag = when (language) {
            AppLanguage.HINDI -> AppLanguage.HINDI.speechLocaleTag
            AppLanguage.URDU -> AppLanguage.URDU.speechLocaleTag
            AppLanguage.ARABIC -> AppLanguage.ARABIC.speechLocaleTag
            AppLanguage.ENGLISH -> AppLanguage.ENGLISH.speechLocaleTag
            AppLanguage.AUTO -> {
                val deviceLang = Locale.getDefault().language
                when (deviceLang) {
                    "hi" -> "hi-IN"
                    "ur" -> "ur-PK"
                    "ar" -> "ar-SA"
                    else -> "en-US"
                }
            }
        }

        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _isListening.value = true
                    _speechError.value = null
                    latestPartial = ""
                    _partialText.value = ""
                }

                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    _isListening.value = false
                }

                override fun onError(error: Int) {
                    _isListening.value = false
                    // If user spoke words captured in partial results before timeout, recover them!
                    if ((error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) &&
                        latestPartial.isNotBlank()
                    ) {
                        val recovered = latestPartial.trim()
                        _recognizedText.value = recovered
                        _partialText.value = ""
                        latestPartial = ""
                        onResult(recovered)
                        return
                    }

                    val errorMsg = when (error) {
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                            "Microphone permission denied. Please allow Microphone permission in Settings."
                        SpeechRecognizer.ERROR_NO_MATCH ->
                            "No speech recognized. Please speak clearly and try again."
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                            "Didn't catch any speech. Tap the mic and speak clearly."
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "Network error during voice recognition. Check your internet connection."
                        SpeechRecognizer.ERROR_AUDIO ->
                            "Audio recording error. Make sure no other app is using the microphone."
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
                            "Voice recognizer is busy. Wait a moment and try again."
                        SpeechRecognizer.ERROR_SERVER ->
                            "Speech service is temporarily unavailable. Try again."
                        SpeechRecognizer.ERROR_CLIENT ->
                            "Voice input cancelled."
                        else -> "Voice recognition error ($error). Please try again."
                    }
                    if (error != SpeechRecognizer.ERROR_CLIENT) {
                        _speechError.value = errorMsg
                    }
                    _partialText.value = ""
                    latestPartial = ""
                }

                override fun onResults(results: Bundle?) {
                    _isListening.value = false
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val scores = results?.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES)
                    val topScore = scores?.firstOrNull()?.takeIf { it >= 0f }
                    _lastConfidence.value = topScore

                    val heard = matches?.firstOrNull()?.trim()
                        ?.ifBlank { latestPartial.trim() }
                        ?: latestPartial.trim()
                    _partialText.value = ""
                    latestPartial = ""

                    // If recognition confidence is genuinely low (< 0.45), ask the user to repeat
                    if (topScore != null && topScore < MIN_SPEECH_CONFIDENCE) {
                        _speechError.value = lowConfidencePrompt(activeRecognitionLanguage)
                        return
                    }

                    if (heard.isNotBlank()) {
                        _recognizedText.value = heard
                        onResult(heard)
                    } else {
                        _speechError.value = "No speech recognized. Please try again."
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    if (partial.isNotBlank()) {
                        latestPartial = partial
                        _partialText.value = partial
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, localeTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(
                RecognizerIntent.EXTRA_PROMPT,
                when (language) {
                    AppLanguage.HINDI -> "Neon Chat से हिंदी में बोलिए…"
                    AppLanguage.URDU -> "Neon Chat سے اردو میں بولیں…"
                    AppLanguage.ARABIC -> "تحدث مع Neon Chat باللغة العربية…"
                    else -> "Speak in English, Hindi, Urdu or Arabic…"
                }
            )
        }

        try {
            _isListening.value = true
            speechRecognizer?.startListening(intent)
        } catch (e: SecurityException) {
            _isListening.value = false
            _speechError.value = "Microphone permission is required for voice input."
        } catch (e: Exception) {
            _isListening.value = false
            _speechError.value = e.localizedMessage ?: "Couldn't start voice input."
        }
    }

    /**
     * Stops listening and delivers any already-captured partial transcript immediately.
     */
    fun finishListeningAndUsePartial(onResult: (String) -> Unit) {
        val captured = latestPartial.trim()
        stopListening()
        if (captured.isNotBlank()) {
            _recognizedText.value = captured
            onResult(captured)
        }
    }

    fun stopListening() {
        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }
        speechRecognizer = null
        _isListening.value = false
        _partialText.value = ""
        latestPartial = ""
    }

    fun clearSpeechError() {
        _speechError.value = null
    }

    fun destroy() {
        stopSpeaking()
        stopListening()
        tts?.shutdown()
        tts = null
    }

    companion object {
        const val MIN_SPEECH_CONFIDENCE = 0.45f

        fun isConfidenceAcceptable(score: Float?): Boolean {
            return score == null || score < 0f || score >= MIN_SPEECH_CONFIDENCE
        }

        fun lowConfidencePrompt(language: AppLanguage): String = when (language) {
            AppLanguage.HINDI -> "आपकी आवाज़ साफ़ समझ नहीं आई। कृपया अपना वाक्य दोबारा साफ़ बोलिए।"
            AppLanguage.URDU -> "آپ کی آواز واضح طور پر سمجھ نہیں آئی۔ براہ کرم اپنا جملہ دوبارہ دہرائیں۔"
            AppLanguage.ARABIC -> "لم أتمكن من فهم كلامك بوضوح. يرجى إعادة الجملة بوضوح."
            else -> "I didn't catch that clearly. Please repeat your sentence."
        }
    }
}
