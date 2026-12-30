package com.example.image

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/**
 * Free, no-billing, no-API-key photorealistic text-to-image client using
 * Pollinations.ai's classic URL endpoint as explicitly requested for Neon Chat.
 *
 * No Wikimedia, no stock photos, and no cartoon/placeholder fallbacks:
 * if the endpoint fails or rate-limits, a real exception is thrown so callers
 * can display an honest error.
 */
object PollinationsImageClient {

    private const val BASE_URL = "https://image.pollinations.ai/prompt/"
    private const val REALISTIC_SUFFIX =
        ", ultra realistic real life photo, photorealistic, 8k, DSLR camera, no cartoon, no anime, no drawing"
    private const val MAX_IMAGE_BYTES = 12 * 1024 * 1024 // 12 MiB safety cap
    private const val DEFAULT_DIMENSION = 512

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .callTimeout(55, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    /**
     * Appends photorealistic camera keywords when [isRealistic] is true,
     * unless the user explicitly requested a non-realistic style or already
     * included those cues.
     */
    fun buildPrompt(userText: String, isRealistic: Boolean = true): String {
        val cleaned = userText.trim()
        if (cleaned.isEmpty()) return ""
        if (!isRealistic) return cleaned
        val lower = cleaned.lowercase()
        return if ("no cartoon" in lower && "photorealistic" in lower) {
            cleaned
        } else {
            cleaned + REALISTIC_SUFFIX
        }
    }

    /**
     * Builds the URL matching JavaScript `encodeURIComponent` behavior for path segments.
     */
    fun buildImageUrl(
        userText: String,
        isRealistic: Boolean = true,
        width: Int = DEFAULT_DIMENSION,
        height: Int = DEFAULT_DIMENSION,
        seed: Int = Random.nextInt(100_000)
    ): String {
        val fullPrompt = buildPrompt(userText, isRealistic)
        val encodedPrompt = URLEncoder.encode(fullPrompt, StandardCharsets.UTF_8.name())
            .replace("+", "%20")
            .replace("%21", "!")
            .replace("%27", "'")
            .replace("%28", "(")
            .replace("%29", ")")
            .replace("%7E", "~")
        val safeWidth = width.coerceIn(256, 1024)
        val safeHeight = height.coerceIn(256, 1024)
        val safeSeed = seed.coerceIn(0, 999_999)
        return "$BASE_URL$encodedPrompt?width=$safeWidth&height=$safeHeight&seed=$safeSeed&nologo=true"
    }

    /**
     * Fetches a generated bitmap from Pollinations.ai. Throws on HTTP errors,
     * rate limits (429), non-image responses, or decode failures.
     */
    fun generateImage(
        userText: String,
        isRealistic: Boolean = true,
        width: Int = DEFAULT_DIMENSION,
        height: Int = DEFAULT_DIMENSION,
        seed: Int = Random.nextInt(100_000),
        httpClient: OkHttpClient = client
    ): Bitmap {
        val trimmed = userText.trim()
        if (trimmed.isEmpty()) {
            throw IllegalArgumentException("Please type a description first.")
        }
        val url = buildImageUrl(
            userText = trimmed,
            isRealistic = isRealistic,
            width = width,
            height = height,
            seed = seed
        )
        val request = Request.Builder()
            .url(url)
            .get()
            .header("Accept", "image/*")
            .header("User-Agent", "NeonChat-Android/2.4")
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw when (response.code) {
                    429 -> IOException("Rate limit exceeded (429). Please wait a moment and try again.")
                    else -> IOException("Error loading image (HTTP ${response.code}). Please try again.")
                }
            }
            val body = response.body
                ?: throw IOException("Empty response received from image service.")
            val contentType = response.header("Content-Type")?.lowercase().orEmpty()
            if (contentType.isNotBlank() && !contentType.startsWith("image/")) {
                throw IOException("Invalid image Content-Type: $contentType")
            }
            val contentLength = body.contentLength()
            if (contentLength > MAX_IMAGE_BYTES) {
                throw IOException("Invalid image response: file exceeded size limit.")
            }
            val bytes = body.bytes()
            if (bytes.isEmpty() || bytes.size > MAX_IMAGE_BYTES) {
                throw IOException("Empty response or oversized image payload.")
            }
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                ?: throw IOException("Failed to decode image bytes returned by server.")
            if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) {
                throw IOException("Invalid image dimensions returned by server.")
            }
            return bitmap
        }
    }
}
