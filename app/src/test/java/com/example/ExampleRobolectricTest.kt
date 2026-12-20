package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.AnswerResult
import com.example.data.ChatMessage
import com.example.data.NomiBrain
import com.example.data.NomiRepository
import com.example.util.NetworkUtils
import com.example.voice.VoiceTone
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Neon Chat", appName)
    }

    @Test
    fun `nomi brain responds to universal ai knowledge`() {
        val replyCreatorEn = NomiBrain.generateReply("who are you")
        assertTrue(replyCreatorEn.contains("Neon Chat") && replyCreatorEn.contains("Ayaz Bugti"))

        val replyCreatorHi = NomiBrain.generateReply(
            "who are you",
            preferredLanguage = com.example.data.AppLanguage.HINDI
        )
        assertTrue(replyCreatorHi.contains("अयाज़"))

        val replyWhoAreWe = NomiBrain.generateReply("हम कौन हैं")
        assertTrue(replyWhoAreWe.contains("मुसलमान") && replyWhoAreWe.contains("अल्लाह"))

        val replyMath = NomiBrain.generateReply("1 + 1 kitne hote hain")
        assertTrue(replyMath.contains("2"))

        val replyQuranHi = NomiBrain.generateReply("quran pak", preferredLanguage = com.example.data.AppLanguage.HINDI)
        assertTrue(replyQuranHi.contains("कुरान पाक") && replyQuranHi.contains("अल्लाह"))

        val replyQuranEn = NomiBrain.generateReply("quran pak")
        assertTrue(replyQuranEn.contains("Holy Quran") && replyQuranEn.contains("Allah"))

        val replyMan = NomiBrain.generateReply("man", preferredLanguage = com.example.data.AppLanguage.HINDI)
        assertTrue(replyMan.contains("वयस्क मानव") || replyMan.contains("Man"))

        val replyCar = NomiBrain.generateReply("car", preferredLanguage = com.example.data.AppLanguage.HINDI)
        assertTrue(replyCar.contains("चार पहियों") || replyCar.contains("Car"))

        val testHistory = listOf(
            ChatMessage(id = 1, text = "What is the capital of France?", isUser = true),
            ChatMessage(id = 2, text = "Paris is the capital of France.", isUser = false),
            ChatMessage(id = 3, text = "क्या बोला था मैंने?", isUser = true)
        )
        val replyRecall = NomiBrain.generateReply("क्या बोला था", history = testHistory)
        assertTrue(replyRecall.contains("Capital of France") || replyRecall.contains("याद"))
    }

    @Test
    fun `voice tones configuration is valid`() {
        assertEquals("boy", VoiceTone.BOY.id)
        assertEquals("man", VoiceTone.MAN.id)
        assertEquals("girl", VoiceTone.GIRL.id)
        assertEquals("woman", VoiceTone.WOMAN.id)
    }

    @Test
    fun `getAnswer returns saved answer immediately from local cache`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = NomiRepository(context)

        val query = "who is ayaz"
        val answer = "Ayaz is the creator of Nomi Ask."
        repo.localStorage.setItem(query, answer)

        NetworkUtils.forceOnlineStateForTesting = false
        try {
            val result = repo.getAnswerResult(query)
            assertTrue(result is AnswerResult.Success)
            assertEquals(answer, (result as AnswerResult.Success).text)
            assertTrue(result.fromCache)
        } finally {
            NetworkUtils.forceOnlineStateForTesting = null
        }
    }

    @Test
    fun `getAnswer returns offline error when offline and query not in cache`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = NomiRepository(context)

        NetworkUtils.forceOnlineStateForTesting = false
        val unknownQuery = "what is quantum cryptography in 2099"
        repo.localStorage.removeItem(unknownQuery)

        try {
            val result = repo.getAnswer(unknownQuery)
            assertEquals("You're offline and there is no saved answer for this question yet.", result)
        } finally {
            NetworkUtils.forceOnlineStateForTesting = null
        }
    }

    @Test
    fun `getAnswer returns slow connection error when network fails`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = NomiRepository(
            context = context,
            customAiFetcher = { _, _, _, _, _ ->
                throw IOException("Simulated network timeout")
            }
        )

        NetworkUtils.forceOnlineStateForTesting = true
        val query = "new live weather report"
        repo.localStorage.removeItem(query)

        try {
            val result = repo.getAnswer(query)
            assertEquals("इंटरनेट स्लो है या कनेक्शन टूट गया।", result)
        } finally {
            NetworkUtils.forceOnlineStateForTesting = null
        }
    }

    @Test
    fun `getAnswer caches online answer and serves offline subsequently`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val expectedAnswer = "Photosynthesis converts sunlight, water, and carbon dioxide into glucose and oxygen."
        var fetchCalls = 0
        val repo = NomiRepository(
            context = context,
            customAiFetcher = { _, _, _, _, onStream ->
                fetchCalls++
                onStream("Photosynthesis converts ")
                onStream(expectedAnswer)
                expectedAnswer
            }
        )

        val query = "explain photosynthesis detailed"
        repo.localStorage.removeItem(query)

        try {
            // 1. Online: fetches from AI and streams + caches locally
            NetworkUtils.forceOnlineStateForTesting = true
            val streamedChunks = mutableListOf<String>()
            val onlineResult = repo.getAnswerResult(query, onStreamUpdate = { streamedChunks.add(it) })
            assertTrue(onlineResult is AnswerResult.Success)
            assertEquals(expectedAnswer, (onlineResult as AnswerResult.Success).text)
            assertEquals(false, onlineResult.fromCache)
            assertEquals(1, fetchCalls)
            assertTrue(streamedChunks.isNotEmpty())

            // 2. Offline: served directly from local cache without invoking AI fetcher again
            NetworkUtils.forceOnlineStateForTesting = false
            val cachedResult = repo.getAnswerResult(query)
            assertTrue(cachedResult is AnswerResult.Success)
            assertEquals(expectedAnswer, (cachedResult as AnswerResult.Success).text)
            assertTrue(cachedResult.fromCache)
            assertEquals(1, fetchCalls)
        } finally {
            NetworkUtils.forceOnlineStateForTesting = null
        }
    }

    @Test
    fun `getAnswer surfaces real billing error instead of masking Gemini failures`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = NomiRepository(
            context = context,
            customAiFetcher = { _, _, _, _, _ ->
                throw RuntimeException(
                    "The Gemini API free tier is not available for this project. To use the Gemini API, please set up billing to upgrade to the paid tier at https://aistudio.google.com/billing."
                )
            }
        )

        NetworkUtils.forceOnlineStateForTesting = true
        val query = "ho"
        repo.localStorage.removeItem(query)

        try {
            val result = repo.getAnswerResult(query)
            assertTrue(result is AnswerResult.Error)
            val errMsg = (result as AnswerResult.Error).message
            assertTrue(errMsg.contains("free plan", ignoreCase = true))
            assertTrue(!errMsg.contains("aistudio.google.com"))
            assertTrue(!errMsg.contains("set up billing", ignoreCase = true))
            assertTrue(!errMsg.contains("project-unavailable", ignoreCase = true))
            assertEquals(
                com.example.data.BillingStatus.BILLING_REQUIRED_ON_PROJECT,
                repo.billingStatus.value
            )
        } finally {
            NetworkUtils.forceOnlineStateForTesting = null
        }
    }

    @Test
    fun `nomi brain greets warmly on short typo ho with remembered user name`() {
        val reply = NomiBrain.getDirectAnswerIfAvailable(
            rawInput = "ho",
            userName = "Ayaz Bugti"
        )
        assertTrue(reply != null && reply.contains("Ayaz Bugti") && reply.contains("Hello"))
    }

    @Test
    fun `photo generation strictly enforces 10 photo limit per user`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val memory = com.example.data.MemoryStore(context)
        context.applicationContext
            .getSharedPreferences("nomi_persistent_memory", Context.MODE_PRIVATE)
            .edit()
            .putInt("generated_photo_count", 0)
            .commit()
        val freshMemory = com.example.data.MemoryStore(context)
        assertEquals(10, freshMemory.remainingPhotos())
        assertTrue(freshMemory.canGenerateMorePhotos())

        repeat(10) {
            freshMemory.incrementGeneratedPhotoCount()
        }
        assertEquals(10, freshMemory.generatedPhotoCount.value)
        assertEquals(0, freshMemory.remainingPhotos())
        assertEquals(false, freshMemory.canGenerateMorePhotos())

        // Further increments must stay capped at 10
        freshMemory.incrementGeneratedPhotoCount()
        assertEquals(10, freshMemory.generatedPhotoCount.value)

        val repo = NomiRepository(context = context, memoryStore = freshMemory)
        NetworkUtils.forceOnlineStateForTesting = true
        try {
            val genResult = repo.generateImage("sunset over mountains") { null }
            assertTrue(genResult is com.example.data.ImageGenResult.Error)
            assertTrue((genResult as com.example.data.ImageGenResult.Error).message.contains("10"))
        } finally {
            NetworkUtils.forceOnlineStateForTesting = null
        }
    }

    @Test
    fun `button color palette offers 14 colors and memory recalls user name`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertTrue(com.example.ui.theme.AccentColorOption.entries.size in 12..15)
        assertEquals(
            com.example.ui.theme.AccentColorOption.ORANGE,
            com.example.ui.theme.AccentColorOption.fromId("apricot")
        )

        val memory = com.example.data.MemoryStore(context)
        memory.setUserName("Ayaz Bugti")
        memory.clearFacts()
        memory.learnFromUserMessage("remember that I love coding Android apps")
        assertTrue(memory.facts.value.any { it.contains("coding Android apps", ignoreCase = true) })

        val reply = NomiBrain.getDirectAnswerIfAvailable(
            rawInput = "what is my name",
            userName = memory.userName.value,
            memoryFacts = memory.facts.value
        )
        assertTrue(reply != null && reply.contains("Ayaz Bugti"))
    }

    @Test
    fun `intent parser accurately routes image prompts in English Hindi and Urdu`() {
        val imageInputs = listOf(
            "Create a photo.",
            "car photo create",
            "Generate a car image.",
            "Create a beautiful nature image.",
            "Make a realistic portrait.",
            "Create a realistic red sports car.",
            "Create a beautiful white luxury car.",
            "लाल कार की फोटो बनाओ",
            "एक खूबसूरत बगीचे की तस्वीर बनाओ",
            "ایک خوبصورت سفید لگژری کار کی تصویر بنائیں",
            "ek car ki photo banao"
        )
        imageInputs.forEach { input ->
            val intent = com.example.data.PromptIntentParser.parse(input)
            assertTrue(
                "Expected ImageRequest for '$input', got $intent",
                intent is com.example.data.PromptIntent.ImageRequest
            )
        }

        // Clean visual prompt extraction preserves subject and strips command verbs
        assertEquals(
            "red sports car",
            com.example.data.PromptIntentParser.extractVisualPrompt("Create a red sports car.")
        )
        assertEquals(
            "car",
            com.example.data.PromptIntentParser.extractVisualPrompt("car photo create")
        )
        assertEquals(
            "realistic portrait",
            com.example.data.PromptIntentParser.extractVisualPrompt("Make a realistic portrait.")
        )
        assertEquals(
            "white luxury car",
            com.example.data.PromptIntentParser.extractVisualPrompt("Create a white luxury car.")
        )

        // Hindi/Urdu visual translation helper produces English descriptors
        val hindiVisual = com.example.data.PromptIntentParser.toEnglishVisualPrompt("लाल स्पोर्ट्स कार")
        assertTrue(hindiVisual.contains("red") && hindiVisual.contains("sports car"))
        val urduVisual = com.example.data.PromptIntentParser.toEnglishVisualPrompt("سفید لگژری کار")
        assertTrue(urduVisual.contains("white") && urduVisual.contains("luxury car"))

        // Non-image text questions must NOT trigger image generation
        val textInputs = listOf(
            "What is a photo?",
            "Create a poem about rain",
            "Generate a list of healthy foods",
            "Who made you?",
            "How are you?"
        )
        textInputs.forEach { input ->
            val intent = com.example.data.PromptIntentParser.parse(input)
            assertTrue(
                "Expected TextQuestion for '$input', got $intent",
                intent is com.example.data.PromptIntent.TextQuestion
            )
        }
    }

    @Test
    fun `three language switching and consistent English Hindi Urdu replies work`() {
        val hiSwitch = com.example.data.PromptIntentParser.parse("Hindi mein baat karo.")
        assertEquals(
            com.example.data.AppLanguage.HINDI,
            (hiSwitch as com.example.data.PromptIntent.LanguageSwitch).language
        )
        val enSwitch = com.example.data.PromptIntentParser.parse("Speak in English.")
        assertEquals(
            com.example.data.AppLanguage.ENGLISH,
            (enSwitch as com.example.data.PromptIntent.LanguageSwitch).language
        )
        val urSwitch = com.example.data.PromptIntentParser.parse("اردو میں بات کرو۔")
        assertEquals(
            com.example.data.AppLanguage.URDU,
            (urSwitch as com.example.data.PromptIntent.LanguageSwitch).language
        )

        // Verify speech locales match all 3 languages
        assertEquals("en-US", com.example.data.AppLanguage.ENGLISH.speechLocaleTag)
        assertEquals("hi-IN", com.example.data.AppLanguage.HINDI.speechLocaleTag)
        assertEquals("ur-PK", com.example.data.AppLanguage.URDU.speechLocaleTag)

        // Hindi reply writes Devanagari script
        val hiReply = NomiBrain.getDirectAnswerIfAvailable(
            rawInput = "kaise ho",
            userName = "Ayaz Bugti",
            preferredLanguage = com.example.data.AppLanguage.HINDI
        )
        assertTrue(hiReply != null && hiReply.any { it in '\u0900'..'\u097F' })

        // Urdu reply writes Urdu Nastaliq script
        val urReply = NomiBrain.getDirectAnswerIfAvailable(
            rawInput = "kaise ho",
            userName = "Ayaz Bugti",
            preferredLanguage = com.example.data.AppLanguage.URDU
        )
        assertTrue(urReply != null && urReply.any { it in '\u0600'..'\u06FF' })

        // Auto-detect on Roman Hindi "kaise ho" does NOT reply in English
        val autoRomanHi = NomiBrain.getDirectAnswerIfAvailable(
            rawInput = "kaise ho",
            userName = "Ayaz Bugti",
            preferredLanguage = com.example.data.AppLanguage.AUTO
        )
        assertTrue(autoRomanHi != null && autoRomanHi.any { it in '\u0900'..'\u097F' })

        // English reply stays in English
        val enReply = NomiBrain.getDirectAnswerIfAvailable(
            rawInput = "how are you",
            userName = "Ayaz Bugti",
            preferredLanguage = com.example.data.AppLanguage.ENGLISH
        )
        assertTrue(enReply != null && enReply.contains("doing great", ignoreCase = true))
    }

    @Test
    fun `repository honestly records BillingStatus when Gemini billing is unavailable or succeeds`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val billingRepo = NomiRepository(
            context = context,
            customAiFetcher = { _, _, _, _, _ ->
                throw RuntimeException(
                    "The Gemini API free tier is not available for this project. Please set up billing."
                )
            }
        )
        NetworkUtils.forceOnlineStateForTesting = true
        try {
            billingRepo.clearOfflineCache()
            billingRepo.getAnswerResult("ho")
            assertEquals(
                com.example.data.BillingStatus.BILLING_REQUIRED_ON_PROJECT,
                billingRepo.billingStatus.value
            )

            // Live success updates status to ACTIVE_GEMINI honestly
            val liveRepo = NomiRepository(
                context = context,
                customAiFetcher = { _, _, _, _, _ -> "Live Gemini answer" }
            )
            val liveKey = "unique live status check query"
            liveRepo.localStorage.removeItem(liveKey)
            val res = liveRepo.getAnswerResult(liveKey)
            assertTrue(res is AnswerResult.Success)
            assertEquals(
                com.example.data.BillingStatus.ACTIVE_GEMINI,
                liveRepo.billingStatus.value
            )
        } finally {
            NetworkUtils.forceOnlineStateForTesting = null
        }
    }

    @Test
    fun `failed image generation does not consume photo quota`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val memory = com.example.data.MemoryStore(context)
        memory.resetPhotoLimitForTesting()

        val repo = NomiRepository(context = context, memoryStore = memory)
        NetworkUtils.forceOnlineStateForTesting = true
        try {
            val failResult = repo.generateImage("red sports car") { null }
            assertTrue(failResult is com.example.data.ImageGenResult.Error)
            assertEquals(0, memory.generatedPhotoCount.value)
            assertEquals(10, memory.remainingPhotos())
        } finally {
            NetworkUtils.forceOnlineStateForTesting = null
        }
    }

    @Test
    fun `arabic language switching script detection and neon chat identity work`() {
        val arSwitch = com.example.data.PromptIntentParser.parse("Arabic")
        assertEquals(
            com.example.data.AppLanguage.ARABIC,
            (arSwitch as com.example.data.PromptIntent.LanguageSwitch).language
        )
        val arCommand = com.example.data.PromptIntentParser.parse("تحدث بالعربية")
        assertEquals(
            com.example.data.AppLanguage.ARABIC,
            (arCommand as com.example.data.PromptIntent.LanguageSwitch).language
        )
        val detectedArabic = com.example.data.AppLanguage.detectFromText("من أنت؟")
        assertEquals(com.example.data.AppLanguage.ARABIC, detectedArabic)

        val enIdentity = NomiBrain.getDirectAnswerIfAvailable(
            rawInput = "who are you",
            preferredLanguage = com.example.data.AppLanguage.ENGLISH
        )
        assertTrue(enIdentity != null && enIdentity.contains("Neon Chat") && enIdentity.contains("Ayaz Bugti"))

        val arIdentity = NomiBrain.getDirectAnswerIfAvailable(
            rawInput = "من أنت؟",
            preferredLanguage = com.example.data.AppLanguage.ARABIC
        )
        assertTrue(arIdentity != null && arIdentity.contains("Neon Chat") && arIdentity.contains("Ayaz Bugti"))
        assertEquals("ar-SA", com.example.data.AppLanguage.ARABIC.speechLocaleTag)

        // Short natural switch commands work without falsely matching factual questions
        assertEquals(
            com.example.data.AppLanguage.HINDI,
            (com.example.data.PromptIntentParser.parse("speak hindi") as com.example.data.PromptIntent.LanguageSwitch).language
        )
        assertEquals(
            com.example.data.AppLanguage.ARABIC,
            (com.example.data.PromptIntentParser.parse("arabic please") as com.example.data.PromptIntent.LanguageSwitch).language
        )
        assertTrue(
            com.example.data.PromptIntentParser.parse("what is Hindi?") is com.example.data.PromptIntent.TextQuestion
        )
    }

    @Test
    fun `text and image pipelines apply language lock search detection and dubai hd subject lock`() {
        val hiBolo = com.example.data.PromptIntentParser.parse("Hindi bolo")
        assertEquals(
            com.example.data.AppLanguage.HINDI,
            (hiBolo as com.example.data.PromptIntent.LanguageSwitch).language
        )
        val hiConfirm = NomiBrain.languageSwitchConfirmation(com.example.data.AppLanguage.HINDI, "")
        assertTrue(hiConfirm.contains("हिंदी") && !hiConfirm.contains("**"))

        assertTrue(com.example.data.PromptIntentParser.needsWebSearch("latest news 2026"))
        assertTrue(!com.example.data.PromptIntentParser.needsWebSearch("What is AI?"))
        assertTrue(com.example.data.PromptIntentParser.needsWebSearch("Search Google for AI"))
        assertTrue(!com.example.data.PromptIntentParser.needsWebSearch("hello there"))

        val dubaiPrompt = com.example.data.PromptIntentParser.buildEnrichedImagePrompt(
            rawInput = "Dubai photo create",
            searchContext = "Tallest building is Burj Khalifa"
        )
        assertTrue(dubaiPrompt.contains("Burj Khalifa"))
        assertTrue(dubaiPrompt.contains("8K DSLR photo"))
        assertTrue(dubaiPrompt.contains("Reference facts: Tallest building is Burj Khalifa"))
        assertTrue(!dubaiPrompt.contains("photo create", ignoreCase = true))

        val dubaiNeg = com.example.data.PromptIntentParser.buildNegativePrompt("Dubai photo create")
        assertTrue(dubaiNeg.contains("cartoon") && dubaiNeg.contains("split screen") && dubaiNeg.contains("two faces"))

        // Ronaldo prompts go straight through AI prompt enrichment with zero Wikimedia bypass
        assertEquals("Ronaldo", com.example.data.PromptIntentParser.extractVisualPrompt("Ronaldo photos create"))
        val ronaldoPrompt = com.example.data.PromptIntentParser.buildEnrichedImagePrompt("Ronaldo photos create")
        assertTrue(ronaldoPrompt.contains("Cristiano Ronaldo"))
        assertTrue(ronaldoPrompt.contains("single subject"))
        assertTrue(ronaldoPrompt.contains("no duplicate faces"))
        assertTrue(ronaldoPrompt.contains("no split screen"))

        // Auto-speak must default to OFF so replies only speak on speaker button tap
        val context = ApplicationProvider.getApplicationContext<Context>()
        val freshVm = com.example.voice.VoiceManager(context)
        assertTrue(!freshVm.isAutoSpeakEnabled.value)
        freshVm.destroy()

        // Dislike feedback logs locally with FEEDBACK_EMAIL
        val report = com.example.data.DislikeReport(
            messageId = 42L,
            userPrompt = "Ronaldo photos create",
            aiReply = "Generated image"
        )
        com.example.data.FeedbackReporter.saveDislikeLocally(context, report)
        assertEquals("ayazbugti100@gmail.com", report.to)
        assertTrue(com.example.data.FeedbackReporter.getStoredReportCount(context) >= 1)
    }
}
