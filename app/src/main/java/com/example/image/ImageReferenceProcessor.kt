package com.example.image

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.example.util.ImageUtils
import java.security.MessageDigest

private const val TAG = "ImageReferenceProcessor"
private const val MAX_REFERENCE_DIMENSION = 1280

data class ProcessedReferenceImage(
    val bitmap: Bitmap,
    val persistedUri: String?,
    val width: Int,
    val height: Int,
    val sha256: String
)

sealed interface ReferenceImageResult {
    data class Ready(val reference: ProcessedReferenceImage) : ReferenceImageResult
    data class Failed(val error: ImageGenerationError.ReferenceImageError) : ReferenceImageResult
}

/**
 * Processes uploaded reference photographs safely for multimodal editing & vision Q&A.
 * Never substitutes a person's name for an actual uploaded photo and always returns an
 * explicit error when an image cannot be decoded instead of silently dropping it.
 */
object ImageReferenceProcessor {

    fun processUri(
        context: Context,
        uri: Uri,
        maxDimension: Int = MAX_REFERENCE_DIMENSION
    ): ReferenceImageResult {
        return try {
            val bitmap = decodeAndValidate(context, uri, maxDimension)
                ?: return ReferenceImageResult.Failed(
                    ImageGenerationError.ReferenceImageError(
                        "Selected photo could not be decoded. Please choose a valid JPG, PNG, or WebP image."
                    )
                )

            val persisted = ImageUtils.saveBitmapToInternalStorage(context, bitmap)
            val hash = sha256OfBitmap(bitmap)

            ReferenceImageResult.Ready(
                ProcessedReferenceImage(
                    bitmap = bitmap,
                    persistedUri = persisted,
                    width = bitmap.width,
                    height = bitmap.height,
                    sha256 = hash
                )
            )
        } catch (e: SecurityException) {
            Log.e(TAG, "Permission error reading reference photo: $uri", e)
            ReferenceImageResult.Failed(
                ImageGenerationError.ReferenceImageError(
                    "Permission denied while reading the selected photo. Please pick the image again."
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to process reference photo: $uri", e)
            ReferenceImageResult.Failed(
                ImageGenerationError.ReferenceImageError(
                    e.localizedMessage ?: "Failed to load the uploaded reference photograph."
                )
            )
        }
    }

    /**
     * Validates an in-memory reference Bitmap before passing it directly to an image-editing model.
     */
    fun validateBitmap(bitmap: Bitmap): ReferenceImageResult {
        if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) {
            return ReferenceImageResult.Failed(
                ImageGenerationError.ReferenceImageError("Reference image is empty or recycled.")
            )
        }
        val scaled = ImageUtils.scaleBitmap(bitmap, MAX_REFERENCE_DIMENSION)
        return ReferenceImageResult.Ready(
            ProcessedReferenceImage(
                bitmap = scaled,
                persistedUri = null,
                width = scaled.width,
                height = scaled.height,
                sha256 = sha256OfBitmap(scaled)
            )
        )
    }

    /**
     * Builds an identity-preserving instruction block when passing an actual uploaded photograph
     * to a multimodal image-editing model.
     */
    fun buildReferenceEditInstruction(userInstruction: String, preserveRealism: Boolean): String {
        val clean = userInstruction.trim()
        val realismClause = if (preserveRealism) {
            "Maintain photorealistic quality, natural human facial proportions, realistic skin texture, natural lighting, and a realistic background. Avoid cartoon, anime, illustration, painting, or 3D character styles."
        } else {
            "Apply only the exact visual style explicitly requested by the user."
        }
        return buildString {
            append("Edit the provided reference photograph directly. ")
            append("Preserve the original person's exact face, identity, facial proportions, hair, and likeness as closely as possible. ")
            append("Do NOT replace the person with a different or random face, and do NOT add extra people or unrequested objects. ")
            append("User editing instructions: ")
            append(clean.ifBlank { "Enhance this photograph naturally while keeping the exact same person and scene." })
            append(". ")
            append(realismClause)
        }
    }

    private fun decodeAndValidate(context: Context, uri: Uri, maxDimension: Int): Bitmap? {
        val hasBytes = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val probe = ByteArray(16)
                stream.read(probe) > 0
            } ?: false
        }.getOrDefault(false)
        if (!hasBytes) return null

        val decoded = ImageUtils.decodeScaledBitmap(context, uri, maxDimension)
        if (decoded != null && !decoded.isRecycled && decoded.width > 0 && decoded.height > 0) {
            return decoded
        }
        // Fallback direct stream read for providers that don't support two-pass bounds decoding
        return context.contentResolver.openInputStream(uri)?.use { stream ->
            val raw = BitmapFactory.decodeStream(stream) ?: return null
            if (raw.width <= 0 || raw.height <= 0) null else ImageUtils.scaleBitmap(raw, maxDimension)
        }
    }

    private fun sha256OfBitmap(bitmap: Bitmap): String {
        return GenerationRequestManager.computeBitmapFingerprint(bitmap)
            ?: "${bitmap.width}x${bitmap.height}:${bitmap.generationId}"
    }
}
