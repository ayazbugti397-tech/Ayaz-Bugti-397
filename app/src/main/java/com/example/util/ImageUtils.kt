package com.example.util

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

private const val TAG = "ImageUtils"
private const val MAX_IMAGE_DIMENSION = 1280

object ImageUtils {

    /**
     * Copies a picked photo URI into app-private storage so chat bubbles can reliably display it
     * across app restarts without needing broad storage permissions.
     */
    fun copyUriToInternalStorage(context: Context, sourceUri: Uri): String? {
        return try {
            val bitmap = decodeScaledBitmap(context, sourceUri, MAX_IMAGE_DIMENSION) ?: return null
            val dir = File(context.filesDir, "chat_images").apply { mkdirs() }
            val file = File(dir, "img_${System.currentTimeMillis()}.jpg")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
            }
            Uri.fromFile(file).toString()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to persist picked image", e)
            null
        }
    }

    /**
     * Persists a generated Bitmap to app-private storage and returns its file URI string.
     */
    fun saveBitmapToInternalStorage(context: Context, bitmap: Bitmap): String? {
        return try {
            val dir = File(context.filesDir, "chat_images").apply { mkdirs() }
            val file = File(dir, "gen_${System.currentTimeMillis()}.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            Uri.fromFile(file).toString()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to persist generated image", e)
            null
        }
    }

    /**
     * Saves a photo directly into the device Gallery (Pictures/NomiAsk) using MediaStore
     * with zero broad storage permissions required on Android 10+.
     */
    fun saveImageToGallery(context: Context, imageUriString: String): Boolean {
        return try {
            val bitmap = decodeScaledBitmap(context, Uri.parse(imageUriString), 2048) ?: return false
            val fileName = "NomiAsk_${System.currentTimeMillis()}.jpg"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/NomiAsk")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val targetUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return false
            resolver.openOutputStream(targetUri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
            } ?: return false

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val doneValues = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                resolver.update(targetUri, doneValues, null, null)
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save image to gallery", e)
            false
        }
    }

    /**
     * Decodes a scaled Bitmap safely under 20MB for Gemini multimodal inline input.
     */
    fun decodeScaledBitmap(
        context: Context,
        uri: Uri,
        maxDimension: Int = MAX_IMAGE_DIMENSION
    ): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            val origW = bounds.outWidth
            val origH = bounds.outHeight
            if (origW <= 0 || origH <= 0) return null

            var sampleSize = 1
            val largest = max(origW, origH)
            while (largest / sampleSize > maxDimension * 2) {
                sampleSize *= 2
            }

            val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, options)
            } ?: return null

            scaleBitmap(raw, maxDimension)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decode bitmap from URI: $uri", e)
            null
        }
    }

    /**
     * Scales an in-memory Bitmap down so its longest side does not exceed maxDimension.
     */
    fun scaleBitmap(source: Bitmap, maxDimension: Int = MAX_IMAGE_DIMENSION): Bitmap {
        val maxSide = max(source.width, source.height)
        if (maxSide <= maxDimension) return source
        val scale = maxDimension.toFloat() / maxSide.toFloat()
        val newW = (source.width * scale).toInt().coerceAtLeast(1)
        val newH = (source.height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, newW, newH, true)
    }
}
