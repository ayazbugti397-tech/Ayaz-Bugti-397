package com.example

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.brain.AiBrain
import com.example.data.AppLanguage
import com.example.data.ChatMessage
import com.example.data.NomiBrain
import com.example.data.PromptIntentParser
import com.example.data.PromptSource
import com.example.data.RequestKind
import com.example.image.GenerationRequestManager
import com.example.image.ImageGenerationError
import com.example.image.ImageGenerationRequest
import com.example.image.ImageGenerationService
import com.example.image.ImageReferenceProcessor
import com.example.image.ImageServiceResponse
import com.example.image.ReferenceImageResult
import com.example.util.AppCheckProviderMode
import com.example.util.resolveAppCheckProviderMode
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GenerationLogicTest {

    private fun makeBitmap(color: Int, size: Int = 32): Bitmap {
        return Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).apply {
            eraseColor(color)
        }
    }

    private fun unusedModel(): GenerativeModel {
        throw AssertionError("Live Firebase model must not be called in unit test with custom fetcher")
    }

    @Test
    fun `prompt understanding separates text voice image and reference edit requests accurately`() {
        val textChat = PromptIntentParser.analyze("What is the weather in Quetta?", source = PromptSource.TEXT)
        assertEquals(RequestKind.GENERAL_KNOWLEDGE, textChat.kind)
        assertEquals(1, textChat.requestedCount)

        val voiceText = PromptIntentParser.analyze("What time is it right now?", source = PromptSource.VOICE)
        assertEquals(RequestKind.VOICE_CONVERSATION, voiceText.kind)
        assertFalse(voiceText.kind == RequestKind.VOICE_IMAGE_REQUEST)

        val voiceImage = PromptIntentParser.analyze("create a realistic red car photo", source = PromptSource.VOICE)
        assertEquals(RequestKind.VOICE_IMAGE_REQUEST, voiceImage.kind)
        assertTrue(voiceImage.isRealistic)
        assertEquals(1, voiceImage.requestedCount)

        val refEdit = PromptIntentParser.analyze(
            "change background to a sunset beach and keep my face",
            source = PromptSource.TEXT,
            hasReferenceImage = true
        )
        assertEquals(RequestKind.IMAGE_EDIT, refEdit.kind)
        assertTrue(refEdit.hasReferenceImage)
        assertTrue(refEdit.isRealistic)

        val refQuestion = PromptIntentParser.analyze(
            "Who is in this photo?",
            source = PromptSource.TEXT,
            hasReferenceImage = true
        )
        assertEquals(RequestKind.TEXT_CHAT, refQuestion.kind)
        assertTrue(refQuestion.hasReferenceImage)
    }

    @Test
    fun `prompt understanding preserves exact clothing background style and explicit image count`() {
        // Default single image even when plural word "photos" is used without a number
        assertEquals(1, PromptIntentParser.extractRequestedImageCount("Ronaldo photos create"))
        assertEquals(2, PromptIntentParser.extractRequestedImageCount("create 2 photos of a mountain lake"))
        assertEquals(3, PromptIntentParser.extractRequestedImageCount("generate three images of a red car"))
        assertEquals(2, PromptIntentParser.extractRequestedImageCount("दो फोटो बनाओ एक सफेद घोड़े की"))

        // Explicit clothing and background details must be preserved
        val ronaldoCustom = PromptIntentParser.buildEnrichedImagePrompt(
            "Ronaldo wearing a black suit in Paris at night"
        )
        assertTrue(ronaldoCustom.contains("Cristiano Ronaldo"))
        assertTrue(ronaldoCustom.contains("black suit"))
        assertTrue(ronaldoCustom.contains("Paris at night"))
        assertTrue(ronaldoCustom.contains("no cartoon"))
        assertTrue(ronaldoCustom.contains("no extra people"))

        // Explicit cartoon style must NOT force DSLR realism
        val cartoonPrompt = PromptIntentParser.buildEnrichedImagePrompt(
            "create a cartoon cat wearing glasses"
        )
        assertTrue(cartoonPrompt.contains("cartoon"))
        assertFalse(cartoonPrompt.contains("8K DSLR photo"))
        assertFalse(PromptIntentParser.buildNegativePrompt("create a cartoon cat").contains("cartoon"))

        // Non-Dubai prompt must never silently substitute Dubai
        val horsePrompt = PromptIntentParser.applySubjectLock("create a realistic white horse in a desert")
        assertTrue(horsePrompt.contains("white horse"))
        assertFalse(horsePrompt.contains("Dubai", ignoreCase = true))
    }

    @Test
    fun `nomi brain does not hijack factual questions about Ayaz Bugti or Pakistan`() {
        val whoIsAyaz = NomiBrain.getDirectAnswerIfAvailable("Who is Ayaz Bugti?")
        assertNull("Factual query 'Who is Ayaz Bugti?' must not return creator blurb", whoIsAyaz)

        val whoIsPakistan = NomiBrain.getDirectAnswerIfAvailable("Who is Pakistan?")
        assertNull("Compound query 'Who is Pakistan?' must not return canned summary", whoIsPakistan)

        val pakistanCricket = NomiBrain.getDirectAnswerIfAvailable("Pakistan cricket team history")
        assertNull(pakistanCricket)

        // Direct assistant identity questions still work
        val whoMadeYou = NomiBrain.getDirectAnswerIfAvailable("Who made you?")
        assertNotNull(whoMadeYou)
        assertTrue(whoMadeYou!!.contains("Neon Chat") && whoMadeYou.contains("Ayaz Bugti"))
    }

    @Test
    fun `request manager enforces unique IDs blocks double clicks and prevents duplicate bitmaps`() {
        val manager = GenerationRequestManager(duplicateCooldownMs = 1_500L)
        val first = manager.beginJob("red sports car", isReferenceEdit = false, requestedCount = 1, nowMs = 10_000L)
        assertNotNull(first)

        // Concurrent double-click must be blocked
        val concurrent = manager.beginJob("red sports car", isReferenceEdit = false, requestedCount = 1, nowMs = 10_050L)
        assertNull(concurrent)
        assertTrue(manager.isBusy())

        // Finish first job, immediate duplicate within cooldown is blocked
        manager.finishJob(first!!.requestId, succeeded = true, nowMs = 10_500L)
        assertFalse(manager.isBusy())
        val rapidRepeat = manager.beginJob("red sports car", isReferenceEdit = false, requestedCount = 1, nowMs = 11_000L)
        assertNull(rapidRepeat)

        // After cooldown, a new job gets a unique requestId
        val next = manager.beginJob("red sports car", isReferenceEdit = false, requestedCount = 1, nowMs = 12_500L)
        assertNotNull(next)
        assertNotEquals(first.requestId, next!!.requestId)
        manager.finishJob(next.requestId, succeeded = true, nowMs = 12_600L)

        // Duplicate request display prevention
        assertTrue(manager.markRequestDisplayed(first.requestId))
        assertFalse(manager.markRequestDisplayed(first.requestId))

        // Duplicate bitmap fingerprint prevention
        val bmpA = makeBitmap(Color.RED)
        val bmpADup = makeBitmap(Color.RED)
        val bmpB = makeBitmap(Color.BLUE)
        assertTrue(manager.registerUniqueBitmap(bmpA))
        assertFalse(manager.registerUniqueBitmap(bmpADup))
        assertTrue(manager.registerUniqueBitmap(bmpB))
    }

    @Test
    fun `image generation service produces exactly one image per request and supports explicit multi count`() = runBlocking {
        val manager = GenerationRequestManager(duplicateCooldownMs = 0L)
        var calls = 0
        val colors = listOf(Color.RED, Color.GREEN, Color.BLUE)
        val service = ImageGenerationService(
            imageModelProvider = ::unusedModel,
            requestManager = manager,
            customImageFetcher = {
                val bmp = makeBitmap(colors[calls % colors.size])
                calls++
                bmp
            }
        )

        // Single request -> strictly 1 API call and 1 image
        val singleRes = service.generate(
            ImageGenerationRequest(
                requestId = "req_single_1",
                rawPrompt = "realistic red sports car",
                visualPrompt = "realistic red sports car",
                requestedCount = 1
            )
        )
        assertTrue(singleRes is ImageServiceResponse.Success)
        assertEquals(1, calls)
        assertEquals(1, (singleRes as ImageServiceResponse.Success).images.size)

        // Explicit 2-image request -> 2 unique images
        calls = 0
        manager.resetDeduplicationCache()
        val multiRes = service.generate(
            ImageGenerationRequest(
                requestId = "req_multi_2",
                rawPrompt = "create 2 photos of a mountain lake",
                visualPrompt = "mountain lake",
                requestedCount = 2
            )
        )
        assertTrue(multiRes is ImageServiceResponse.Success)
        assertEquals(2, calls)
        assertEquals(2, (multiRes as ImageServiceResponse.Success).images.size)
    }

    @Test
    fun `image reference processor preserves edit instructions and fails honestly on invalid uri`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val badResult = ImageReferenceProcessor.processUri(context, Uri.parse("content://invalid.provider/missing.jpg"))
        assertTrue(badResult is ReferenceImageResult.Failed)

        val instruction = ImageReferenceProcessor.buildReferenceEditInstruction(
            userInstruction = "Change the background to a sunny park",
            preserveRealism = true
        )
        assertTrue(instruction.contains("Preserve the original person's exact face"))
        assertTrue(instruction.contains("Do NOT replace the person"))
        assertTrue(instruction.contains("sunny park"))
        assertTrue(instruction.contains("photorealistic"))

        // Missing reference bitmap in edit mode must fail explicitly instead of falling back to random generation
        val manager = GenerationRequestManager()
        val service = ImageGenerationService(
            imageModelProvider = ::unusedModel,
            requestManager = manager,
            customImageFetcher = { makeBitmap(Color.YELLOW) }
        )
        val missingRef = service.generate(
            ImageGenerationRequest(
                requestId = "req_ref_missing",
                rawPrompt = "put me in a white suit",
                visualPrompt = "white suit",
                referenceBitmap = null,
                isReferenceEdit = true
            )
        )
        assertTrue(missingRef is ImageServiceResponse.Failure)
        assertTrue((missingRef as ImageServiceResponse.Failure).error is ImageGenerationError.ReferenceImageError)
    }

    @Test
    fun `typed error classifier maps every required failure category accurately`() {
        assertTrue(
            ImageGenerationError.classify(RuntimeException("Missing API configuration"))
                is ImageGenerationError.MissingApiConfiguration
        )
        assertTrue(
            ImageGenerationError.classify(RuntimeException("API_KEY_INVALID: API key not valid"))
                is ImageGenerationError.InvalidApiKey
        )
        assertTrue(
            ImageGenerationError.classify(UnknownHostException("Unable to resolve host"))
                is ImageGenerationError.NetworkFailure
        )
        assertTrue(
            ImageGenerationError.classify(IOException("Connection reset"))
                is ImageGenerationError.NetworkFailure
        )
        assertTrue(
            ImageGenerationError.classify(RuntimeException("HTTP 404: model not found"))
                is ImageGenerationError.UnsupportedImageModel
        )
        assertTrue(
            ImageGenerationError.classify(SocketTimeoutException("Read timed out"))
                is ImageGenerationError.Timeout
        )
        assertTrue(
            ImageGenerationError.classify(RuntimeException("Invalid image Content-Type: text/html"))
                is ImageGenerationError.InvalidImageResponse
        )
        assertTrue(
            ImageGenerationError.classify(SecurityException("Permission denied"))
                is ImageGenerationError.PermissionError
        )
        assertTrue(
            ImageGenerationError.classify(RuntimeException("free tier is not available. Please set up billing"))
                is ImageGenerationError.BillingRequired
        )

        val timeoutMsg = ImageGenerationError.Timeout().toUserMessage(AppLanguage.ENGLISH)
        assertTrue(timeoutMsg.contains("timed out", ignoreCase = true))
    }

    @Test
    fun `app check uses recaptcha for sideloaded debug apk without intent token and debug provider when token supplied`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        context.getSharedPreferences("app_check_init_prefs", Context.MODE_PRIVATE)
            .edit().clear().commit()

        val plainLaunchMode = resolveAppCheckProviderMode(context, Intent())
        assertEquals(AppCheckProviderMode.RECAPTCHA, plainLaunchMode)

        val previewIntent = Intent().putExtra("FIREBASE_APPCHECK_DEBUG_TOKEN", "test-debug-secret-uuid")
        val previewMode = resolveAppCheckProviderMode(context, previewIntent)
        assertEquals(AppCheckProviderMode.DEBUG_TOKEN, previewMode)
    }

    @Test
    fun `image service fails honestly on model error without falling back to stock images`() = runBlocking {
        val manager = GenerationRequestManager(duplicateCooldownMs = 0L)
        val service = ImageGenerationService(
            imageModelProvider = ::unusedModel,
            requestManager = manager,
            customImageFetcher = {
                throw SecurityException("Firebase App Check token is invalid (403)")
            }
        )
        val res = service.generate(
            ImageGenerationRequest(
                requestId = "req_403_test",
                rawPrompt = "Ronaldo photos create",
                visualPrompt = "Ronaldo",
                requestedCount = 1
            )
        )
        assertTrue(res is ImageServiceResponse.Failure)
        val err = (res as ImageServiceResponse.Failure).error
        assertTrue(err is ImageGenerationError.PermissionError)
    }

    @Test
    fun `normal questions do not trigger image edit upload prompt or non-visual image generation`() {
        assertEquals(RequestKind.GENERAL_KNOWLEDGE, PromptIntentParser.analyze("How do I edit my photo background?").kind)
        assertEquals(RequestKind.TEXT_CHAT, PromptIntentParser.analyze("Create a workout routine for beginners").kind)

        val sessionWithImage = listOf(
            ChatMessage(id = 1, text = "Create a mountain photo", isUser = true),
            ChatMessage(id = 2, text = "Done", isUser = false, imageUri = "file:///mountain.png")
        )
        val decision = AiBrain.analyzeRequest(
            rawInput = "What is the weather in it today?",
            source = PromptSource.TEXT,
            preferredLanguage = AppLanguage.ENGLISH,
            pendingUploadedImageUri = null,
            sessionMessages = sessionWithImage
        )
        assertFalse(decision.isFollowUpReference)
        assertNotEquals(RequestKind.IMAGE_EDIT, decision.intentKind)
        assertNull(decision.resolvedReferenceImageUri)
    }

    @Test
    fun `free tier status and error messages do not push credit cards or billing popups`() {
        val rawGoogleError = "The Gemini API free tier is not available for this project. " +
            "To use the Gemini API, please set up billing to upgrade to the paid tier at " +
            "https://aistudio.google.com/billing. For more information, see " +
            "https://aistudio.google.com/docs/troubleshooting#project-unavailable."
        val billingErr = ImageGenerationError.BillingRequired(rawGoogleError)
        val enMsg = billingErr.toUserMessage(AppLanguage.ENGLISH)
        assertTrue(enMsg.contains("free plan", ignoreCase = true))
        assertTrue(enMsg.contains("Text chat and Q&A", ignoreCase = true))
        assertFalse(enMsg.contains("aistudio.google.com"))
        assertFalse(enMsg.contains("project-unavailable"))
        assertFalse(enMsg.contains("set up billing", ignoreCase = true))

        val hiMsg = billingErr.toUserMessage(AppLanguage.HINDI)
        assertTrue(hiMsg.contains("फ़्री प्लान"))
        assertFalse(hiMsg.contains("aistudio.google.com"))

        val limitHi = NomiBrain.photoLimitReachedMessage(AppLanguage.HINDI, limit = 10)
        assertFalse(limitHi.contains("बिलिंग सेटअप"))
        val limitUr = NomiBrain.photoLimitReachedMessage(AppLanguage.URDU, limit = 10)
        assertFalse(limitUr.contains("بلنگ سیٹ اپ"))

        assertTrue(com.example.data.BillingStatus.UNVERIFIED.label.contains("Free Tier"))
        assertTrue(com.example.data.BillingStatus.BILLING_REQUIRED_ON_PROJECT.detail.contains("free plan"))
    }

    @Test
    fun `pollinations client builds encoded realistic url with seed and nologo and respects cartoon requests`() {
        val realisticUrl = com.example.image.PollinationsImageClient.buildImageUrl(
            userText = "A boy in a car",
            isRealistic = true,
            width = 512,
            height = 512,
            seed = 42123
        )
        assertTrue(realisticUrl.startsWith("https://image.pollinations.ai/prompt/"))
        assertTrue(realisticUrl.contains("A%20boy%20in%20a%20car"))
        assertTrue(realisticUrl.contains("ultra%20realistic%20real%20life%20photo"))
        assertTrue(realisticUrl.contains("no%20cartoon"))
        assertTrue(realisticUrl.contains("width=512&height=512&seed=42123&nologo=true"))
        assertFalse(realisticUrl.contains("+"))

        val cartoonPrompt = com.example.image.PollinationsImageClient.buildPrompt(
            userText = "a cute cartoon cat",
            isRealistic = false
        )
        assertEquals("a cute cartoon cat", cartoonPrompt)
    }

    @Test
    fun `image generation service routes text to image to free pollinations source and surfaces errors honestly`() = runBlocking {
        val manager = GenerationRequestManager(duplicateCooldownMs = 0L)
        val capturedArgs = mutableListOf<Triple<String, Boolean, Int>>()
        val service = ImageGenerationService(
            imageModelProvider = ::unusedModel,
            requestManager = manager,
            customImageFetcher = null,
            freeImageFetcher = { prompt, isRealistic, seed ->
                capturedArgs.add(Triple(prompt, isRealistic, seed))
                makeBitmap(Color.CYAN)
            }
        )

        val result = service.generate(
            ImageGenerationRequest(
                requestId = "req_pollinations_1",
                rawPrompt = "create a photo of a boy in a car",
                visualPrompt = "a boy in a car",
                requestedCount = 1,
                isRealistic = true
            )
        )
        assertTrue(result is ImageServiceResponse.Success)
        val success = result as ImageServiceResponse.Success
        assertEquals(com.example.data.GenerationSource.FREE_POLLINATIONS, success.source)
        assertEquals(1, success.images.size)
        assertEquals("a boy in a car", capturedArgs.first().first)
        assertTrue(capturedArgs.first().second)

        val failingService = ImageGenerationService(
            imageModelProvider = ::unusedModel,
            requestManager = manager,
            customImageFetcher = null,
            freeImageFetcher = { _, _, _ ->
                throw IOException("Rate limit exceeded (429). Please wait a moment and try again.")
            }
        )
        val failRes = failingService.generate(
            ImageGenerationRequest(
                requestId = "req_pollinations_429",
                rawPrompt = "mountain sunset",
                visualPrompt = "mountain sunset",
                requestedCount = 1
            )
        )
        assertTrue(failRes is ImageServiceResponse.Failure)
        assertTrue((failRes as ImageServiceResponse.Failure).error is ImageGenerationError.QuotaOrLimitReached)
    }
}
