package com.example.image

import android.graphics.Bitmap
import android.util.Log
import com.example.data.AppLanguage
import com.example.data.GenerationSource
import com.example.data.PromptIntentParser
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeout
import kotlin.random.Random

private const val TAG = "ImageGenerationService"

data class ImageGenerationRequest(
    val requestId: String,
    val rawPrompt: String,
    val visualPrompt: String,
    val requestedCount: Int = 1,
    val isRealistic: Boolean = true,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val searchContext: String = "",
    val referenceBitmap: Bitmap? = null,
    val isReferenceEdit: Boolean = referenceBitmap != null
)

data class GeneratedImageItem(
    val requestId: String,
    val index: Int,
    val bitmap: Bitmap,
    val source: GenerationSource,
    val fingerprint: String?
)

sealed interface ImageServiceResponse {
    data class Success(
        val requestId: String,
        val images: List<GeneratedImageItem>,
        val source: GenerationSource
    ) : ImageServiceResponse

    data class Failure(
        val requestId: String,
        val error: ImageGenerationError
    ) : ImageServiceResponse
}

/**
 * Dedicated image generation & reference-editing service.
 * - Uses the free, no-billing Pollinations.ai photorealistic endpoint for text-to-image requests.
 * - For reference-photo edits, ALWAYS passes the actual uploaded Bitmap to `imageModel`
 *   and NEVER silently substitutes a random face or text-only fallback.
 * - Never masks failures with stock photos, Wikimedia results, or cartoon fallbacks.
 * - Deduplicates results via [GenerationRequestManager] and guarantees 1 request -> 1 image
 *   unless `requestedCount > 1` was explicitly asked by the user.
 */
class ImageGenerationService(
    private val imageModelProvider: () -> GenerativeModel,
    private val requestManager: GenerationRequestManager,
    private val timeoutMs: Long = 60_000L,
    private val customImageFetcher: (suspend (String) -> Bitmap?)? = null,
    private val freeImageFetcher: (suspend (prompt: String, isRealistic: Boolean, seed: Int) -> Bitmap)? = { prompt, isRealistic, seed ->
        PollinationsImageClient.generateImage(
            userText = prompt,
            isRealistic = isRealistic,
            seed = seed
        )
    }
) {

    suspend fun generate(request: ImageGenerationRequest): ImageServiceResponse {
        val targetCount = request.requestedCount.coerceIn(1, 4)

        if (request.isReferenceEdit) {
            return generateFromReference(request)
        }

        val collected = mutableListOf<GeneratedImageItem>()
        var lastError: ImageGenerationError? = null
        var primarySource = GenerationSource.GEMINI_LIVE

        for (idx in 0 until targetCount) {
            val singlePrompt = if (targetCount > 1) {
                "${request.rawPrompt} (variation ${idx + 1} of $targetCount)"
            } else {
                request.rawPrompt
            }
            val singleResult = generateSingleTextToImage(
                request = request,
                promptText = singlePrompt
            )
            when (singleResult) {
                is SingleAttempt.Success -> {
                    val bitmap = singleResult.bitmap
                    val fp = GenerationRequestManager.computeBitmapFingerprint(bitmap)
                    val isUnique = requestManager.registerUniqueBitmap(bitmap)
                    if (!isUnique && collected.isNotEmpty()) {
                        Log.w(TAG, "Skipped duplicate image result for requestId=${request.requestId}, index=$idx")
                        lastError = ImageGenerationError.InvalidImageResponse("Duplicate image returned by model.")
                        continue
                    }
                    collected.add(
                        GeneratedImageItem(
                            requestId = request.requestId,
                            index = idx,
                            bitmap = bitmap,
                            source = singleResult.source,
                            fingerprint = fp
                        )
                    )
                    primarySource = singleResult.source
                }
                is SingleAttempt.Error -> {
                    lastError = singleResult.error
                }
            }
        }

        return if (collected.isNotEmpty()) {
            ImageServiceResponse.Success(
                requestId = request.requestId,
                images = collected,
                source = primarySource
            )
        } else {
            ImageServiceResponse.Failure(
                requestId = request.requestId,
                error = lastError ?: ImageGenerationError.InvalidImageResponse()
            )
        }
    }

    private suspend fun generateFromReference(request: ImageGenerationRequest): ImageServiceResponse {
        val refBitmap = request.referenceBitmap
            ?: return ImageServiceResponse.Failure(
                requestId = request.requestId,
                error = ImageGenerationError.ReferenceImageError(
                    "No reference image was provided for editing."
                )
            )

        val validation = ImageReferenceProcessor.validateBitmap(refBitmap)
        val validRef = when (validation) {
            is ReferenceImageResult.Ready -> validation.reference.bitmap
            is ReferenceImageResult.Failed -> return ImageServiceResponse.Failure(
                requestId = request.requestId,
                error = validation.error
            )
        }

        val editInstruction = ImageReferenceProcessor.buildReferenceEditInstruction(
            userInstruction = request.rawPrompt,
            preserveRealism = request.isRealistic
        )

        return try {
            val resultBitmap = if (customImageFetcher != null) {
                customImageFetcher.invoke(editInstruction)
            } else {
                withTimeout(timeoutMs) {
                    val promptContent = content {
                        image(validRef)
                        text(editInstruction)
                    }
                    val response = imageModelProvider().generateContent(promptContent)
                    response.candidates.firstOrNull()
                        ?.content?.parts
                        ?.filterIsInstance<ImagePart>()
                        ?.firstOrNull()
                        ?.image
                }
            }

            if (resultBitmap == null || resultBitmap.isRecycled || resultBitmap.width <= 0 || resultBitmap.height <= 0) {
                ImageServiceResponse.Failure(
                    requestId = request.requestId,
                    error = ImageGenerationError.InvalidImageResponse(
                        "The image-editing model did not return an edited photograph."
                    )
                )
            } else {
                val fp = GenerationRequestManager.computeBitmapFingerprint(resultBitmap)
                requestManager.registerUniqueBitmap(resultBitmap)
                ImageServiceResponse.Success(
                    requestId = request.requestId,
                    images = listOf(
                        GeneratedImageItem(
                            requestId = request.requestId,
                            index = 0,
                            bitmap = resultBitmap,
                            source = GenerationSource.GEMINI_LIVE,
                            fingerprint = fp
                        )
                    ),
                    source = GenerationSource.GEMINI_LIVE
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Reference image editing failed for requestId=${request.requestId}", e)
            ImageServiceResponse.Failure(
                requestId = request.requestId,
                error = ImageGenerationError.classify(e)
            )
        }
    }

    private sealed interface SingleAttempt {
        data class Success(val bitmap: Bitmap, val source: GenerationSource) : SingleAttempt
        data class Error(val error: ImageGenerationError) : SingleAttempt
    }

    private suspend fun generateSingleTextToImage(
        request: ImageGenerationRequest,
        promptText: String
    ): SingleAttempt {
        val enrichedPrompt = PromptIntentParser.buildEnrichedImagePrompt(
            rawInput = promptText,
            searchContext = request.searchContext
        )

        if (customImageFetcher != null) {
            return try {
                val bitmap = customImageFetcher.invoke(enrichedPrompt)
                if (bitmap != null && !bitmap.isRecycled && bitmap.width > 0 && bitmap.height > 0) {
                    SingleAttempt.Success(bitmap = bitmap, source = GenerationSource.GEMINI_LIVE)
                } else {
                    SingleAttempt.Error(
                        ImageGenerationError.InvalidImageResponse("Image generator returned no image data.")
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val err = ImageGenerationError.classify(e)
                Log.w(TAG, "Custom image fetcher failed (${err.code}) for requestId=${request.requestId}", e)
                SingleAttempt.Error(err)
            }
        }

        val fetcher = freeImageFetcher
            ?: return SingleAttempt.Error(
                ImageGenerationError.MissingApiConfiguration("Free image generator is not configured.")
            )

        val cleanPrompt = request.visualPrompt.ifBlank { promptText }.trim()
        val seed = Random.nextInt(100_000)

        return try {
            val bitmap = withTimeout(timeoutMs) {
                fetcher.invoke(cleanPrompt, request.isRealistic, seed)
            }
            if (!bitmap.isRecycled && bitmap.width > 0 && bitmap.height > 0) {
                SingleAttempt.Success(bitmap = bitmap, source = GenerationSource.FREE_POLLINATIONS)
            } else {
                SingleAttempt.Error(
                    ImageGenerationError.InvalidImageResponse("Image service returned no valid image data.")
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val err = ImageGenerationError.classify(e)
            Log.w(TAG, "Pollinations image generation failed (${err.code}) for requestId=${request.requestId}", e)
            SingleAttempt.Error(err)
        }
    }
}
