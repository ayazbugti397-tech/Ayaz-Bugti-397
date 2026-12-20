package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.brain.AiBrain
import com.example.data.AnswerResult
import com.example.data.AppLanguage
import com.example.data.ChatMessage
import com.example.data.NomiBrain
import com.example.data.NomiRepository
import com.example.data.PromptIntentParser
import com.example.data.PromptSource
import com.example.data.RequestKind
import com.example.image.GenerationRequestManager
import com.example.image.ImageGenerationRequest
import com.example.image.ImageGenerationService
import com.example.image.ImageServiceResponse
import com.example.util.NetworkUtils
import com.example.voice.VoiceManager
import com.google.firebase.ai.GenerativeModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AiBrainSystemTest {

    private fun makeBitmap(color: Int, size: Int = 24): Bitmap =
        Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).apply { eraseColor(color) }

    private fun unusedModel(): GenerativeModel {
        throw AssertionError("Live Firebase model must not be called in unit test")
    }

    // Test 1: User speaks Hindi -> AI locks & responds in standard Hindi
    @Test
    fun `test1 hindi voice and language lock respond strictly in hindi`() {
        val decision = AiBrain.analyzeRequest(
            rawInput = "मुझसे हिंदी में बात करो।",
            source = PromptSource.VOICE,
            preferredLanguage = AppLanguage.AUTO,
            pendingUploadedImageUri = null,
            sessionMessages = emptyList()
        )
        assertEquals(RequestKind.LANGUAGE_SWITCH, decision.intentKind)
        assertEquals(AppLanguage.HINDI, decision.targetLanguage)
        assertFalse(decision.shouldSearchWeb)
        assertFalse(decision.shouldActivateLiveVideo)

        val confirm = NomiBrain.languageSwitchConfirmation(AppLanguage.HINDI, "")
        assertTrue(confirm.any { it in '\u0900'..'\u097F' })

        val lockedReply = NomiBrain.getDirectAnswerIfAvailable(
            rawInput = "how are you",
            preferredLanguage = AppLanguage.HINDI
        )
        assertNotNull(lockedReply)
        assertTrue(lockedReply!!.any { it in '\u0900'..'\u097F' })
        assertFalse(lockedReply.any { it in '\u0600'..'\u06FF' })
    }

    // Test 2: User requests Urdu -> AI responds strictly in Urdu
    @Test
    fun `test2 urdu request responds strictly in urdu`() {
        val decision = AiBrain.analyzeRequest(
            rawInput = "Urdu mein baat karo",
            source = PromptSource.TEXT,
            preferredLanguage = AppLanguage.AUTO,
            pendingUploadedImageUri = null,
            sessionMessages = emptyList()
        )
        assertEquals(RequestKind.LANGUAGE_SWITCH, decision.intentKind)
        assertEquals(AppLanguage.URDU, decision.targetLanguage)

        val reply = NomiBrain.getDirectAnswerIfAvailable(
            rawInput = "hello",
            preferredLanguage = AppLanguage.URDU
        )
        assertNotNull(reply)
        assertTrue(reply!!.any { it in '\u0600'..'\u06FF' })
        assertFalse(reply.any { it in '\u0900'..'\u097F' })
    }

    // Test 3: User requests English -> AI responds strictly in English (even offline)
    @Test
    fun `test3 english request responds strictly in english`() {
        val decision = AiBrain.analyzeRequest(
            rawInput = "Speak English",
            source = PromptSource.TEXT,
            preferredLanguage = AppLanguage.HINDI,
            pendingUploadedImageUri = null,
            sessionMessages = emptyList()
        )
        assertEquals(RequestKind.LANGUAGE_SWITCH, decision.intentKind)
        assertEquals(AppLanguage.ENGLISH, decision.targetLanguage)

        val offlineMsg = NomiBrain.offlineMissingMessage(AppLanguage.ENGLISH)
        assertFalse(offlineMsg.any { it in '\u0900'..'\u097F' })
        assertTrue(offlineMsg.contains("offline", ignoreCase = true))

        val namasteEn = NomiBrain.getDirectAnswerIfAvailable("namaste", preferredLanguage = AppLanguage.ENGLISH)
        assertNotNull(namasteEn)
        assertFalse(namasteEn!!.any { it in '\u0900'..'\u097F' })
    }

    // Test 4: User requests one realistic photograph -> AI generates strictly 1 realistic photo
    @Test
    fun `test4 single realistic photograph request generates one image without cartoon style`() = runBlocking {
        val decision = AiBrain.analyzeRequest(
            rawInput = "मुझे एक सुंदर फोटो बनाकर दो।",
            source = PromptSource.TEXT,
            preferredLanguage = AppLanguage.HINDI,
            pendingUploadedImageUri = null,
            sessionMessages = emptyList()
        )
        assertEquals(RequestKind.IMAGE_GENERATION, decision.intentKind)
        assertEquals(1, decision.requestedImageCount)
        assertTrue(decision.isRealisticImage)
        assertFalse(decision.shouldSearchWeb)

        val manager = GenerationRequestManager(duplicateCooldownMs = 0L)
        var calls = 0
        val service = ImageGenerationService(
            imageModelProvider = ::unusedModel,
            requestManager = manager,
            customImageFetcher = { prompt ->
                assertTrue(prompt.contains("no cartoon"))
                calls++
                makeBitmap(Color.CYAN)
            }
        )
        val res = service.generate(
            ImageGenerationRequest(
                requestId = "req_one_photo",
                rawPrompt = decision.originalText,
                visualPrompt = "सुंदर",
                requestedCount = decision.requestedImageCount,
                isRealistic = decision.isRealisticImage
            )
        )
        assertTrue(res is ImageServiceResponse.Success)
        assertEquals(1, calls)
        assertEquals(1, (res as ImageServiceResponse.Success).images.size)
    }

    // Test 5: Normal question about live video answers without activating live video
    @Test
    fun `test5 live video question answers without activating live video`() {
        val decision = AiBrain.analyzeRequest(
            rawInput = "मुझे लाइव वीडियो के बारे में समझाओ।",
            source = PromptSource.TEXT,
            preferredLanguage = AppLanguage.HINDI,
            pendingUploadedImageUri = null,
            sessionMessages = emptyList()
        )
        assertEquals(RequestKind.GENERAL_KNOWLEDGE, decision.intentKind)
        assertFalse(decision.shouldActivateLiveVideo)
        assertFalse(decision.shouldSearchWeb)
    }

    // Test 6: Google search only triggers on explicit search or current info; honest offline error
    @Test
    fun `test6 google search intent gating and honest offline handling`() = runBlocking {
        val explicit = AiBrain.analyzeRequest(
            rawInput = "मुझे Google पर इसके बारे में जानकारी खोजकर दो।",
            source = PromptSource.TEXT,
            preferredLanguage = AppLanguage.HINDI,
            pendingUploadedImageUri = null,
            sessionMessages = emptyList()
        )
        assertEquals(RequestKind.WEB_SEARCH, explicit.intentKind)
        assertTrue(explicit.shouldSearchWeb)

        // Ordinary conversation must NOT trigger web search
        assertFalse(PromptIntentParser.needsWebSearch("How are you?"))
        assertFalse(PromptIntentParser.needsWebSearch("Hello friend"))
        assertTrue(PromptIntentParser.needsWebSearch("latest news today 2026"))

        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = NomiRepository(context)
        NetworkUtils.forceOnlineStateForTesting = false
        try {
            val offlineResult = repo.getAnswerResult("Search Google for SpaceX launch today")
            assertTrue(offlineResult is AnswerResult.Error)
            assertTrue((offlineResult as AnswerResult.Error).message.contains("web search", ignoreCase = true))
        } finally {
            NetworkUtils.forceOnlineStateForTesting = null
        }
    }

    // Test 7: Follow-up conversation understands previous generated image ("Make its background green.")
    @Test
    fun `test7 follow up image edit resolves previous session image and isolates cleared chats`() {
        val session = listOf(
            ChatMessage(id = 1, text = "Make a photo of a beautiful house.", isUser = true),
            ChatMessage(id = 2, text = "Here is your image", isUser = false, imageUri = "file:///house_1.png")
        )
        val followUp = AiBrain.analyzeRequest(
            rawInput = "Make its background green.",
            source = PromptSource.TEXT,
            preferredLanguage = AppLanguage.ENGLISH,
            pendingUploadedImageUri = null,
            sessionMessages = session
        )
        assertEquals(RequestKind.IMAGE_EDIT, followUp.intentKind)
        assertTrue(followUp.isFollowUpReference)
        assertEquals("file:///house_1.png", followUp.resolvedReferenceImageUri)

        // Empty/new session must never leak old images
        val clearedFollowUp = AiBrain.analyzeRequest(
            rawInput = "Make its background green.",
            source = PromptSource.TEXT,
            preferredLanguage = AppLanguage.ENGLISH,
            pendingUploadedImageUri = null,
            sessionMessages = emptyList()
        )
        assertNull(clearedFollowUp.resolvedReferenceImageUri)
        assertFalse(clearedFollowUp.isFollowUpReference)
    }

    // Test 8: One image request must never produce duplicate jobs or duplicate results
    @Test
    fun `test8 duplicate request prevention blocks double click and duplicate bitmap`() {
        val manager = GenerationRequestManager(duplicateCooldownMs = 1_500L)
        val job1 = manager.beginJob("beautiful house", isReferenceEdit = false, requestedCount = 1, nowMs = 1_000L)
        assertNotNull(job1)
        assertNull(manager.beginJob("beautiful house", isReferenceEdit = false, requestedCount = 1, nowMs = 1_050L))
        manager.finishJob(job1!!.requestId, succeeded = true, nowMs = 1_200L)
        assertNull(manager.beginJob("beautiful house", isReferenceEdit = false, requestedCount = 1, nowMs = 2_000L))

        val bmp1 = makeBitmap(Color.GREEN)
        val bmp2 = makeBitmap(Color.GREEN)
        assertTrue(manager.registerUniqueBitmap(bmp1))
        assertFalse(manager.registerUniqueBitmap(bmp2))
    }

    @Test
    fun `additional classification voice confidence and response validator checks pass`() {
        assertEquals(RequestKind.CODING, PromptIntentParser.analyze("Write a Kotlin function to sort a list").kind)
        assertEquals(RequestKind.TRANSLATION, PromptIntentParser.analyze("Translate good morning to Urdu").kind)
        assertEquals(RequestKind.IMAGE_EDIT, PromptIntentParser.analyze("मेरी फोटो का बैकग्राउंड बदल दो।").kind)

        // Low-confidence voice rejection
        assertFalse(VoiceManager.isConfidenceAcceptable(0.25f))
        assertTrue(VoiceManager.isConfidenceAcceptable(0.85f))
        assertTrue(VoiceManager.isConfidenceAcceptable(null))
        assertTrue(VoiceManager.lowConfidencePrompt(AppLanguage.HINDI).contains("दोबारा"))

        // Response validator catches mismatched factual creator blurb and wrong locked language
        val factualDecision = AiBrain.analyzeRequest(
            rawInput = "Who is Ayaz Bugti?",
            source = PromptSource.TEXT,
            preferredLanguage = AppLanguage.ENGLISH,
            pendingUploadedImageUri = null,
            sessionMessages = emptyList()
        )
        val caught = AiBrain.validateResponse(
            decision = factualDecision,
            replyText = "My name is **Neon Chat**, and I was created by **Ayaz Bugti**.",
            preferredLanguage = AppLanguage.ENGLISH
        )
        assertFalse(caught.isRelevanceValid)
        assertTrue(caught.correctionApplied)

        val wrongLang = AiBrain.validateResponse(
            decision = factualDecision,
            replyText = "यह हिंदी में जवाब है।",
            preferredLanguage = AppLanguage.ENGLISH
        )
        assertFalse(wrongLang.isLanguageValid)
    }
}
