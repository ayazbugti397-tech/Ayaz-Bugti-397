package com.example.image

import android.graphics.Bitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

data class GenerationJob(
    val requestId: String,
    val promptKey: String,
    val isReferenceEdit: Boolean,
    val requestedCount: Int,
    val startedAtMs: Long = System.currentTimeMillis()
)

/**
 * Manages active generation jobs and enforces strict duplicate prevention:
 * - Every request receives a unique requestId.
 * - Only one active submission runs at a time (blocks double-clicks & duplicate API calls).
 * - Tracks generated image fingerprints so the exact same image is never emitted/displayed twice.
 * - Exposes activeJob StateFlow so UI disables Generate/Send while processing.
 */
class GenerationRequestManager(
    private val duplicateCooldownMs: Long = 1_500L
) {
    private val inFlight = AtomicBoolean(false)
    private val _activeJob = MutableStateFlow<GenerationJob?>(null)
    val activeJob: StateFlow<GenerationJob?> = _activeJob.asStateFlow()

    private val seenResultFingerprints = ConcurrentHashMap.newKeySet<String>()
    private val completedRequestIds = ConcurrentHashMap.newKeySet<String>()
    private var lastCompletedPromptKey: String? = null
    private var lastCompletedAtMs: Long = 0L

    /**
     * Attempts to start a new unique job. Returns null if another job is currently running
     * or if the exact same prompt was just submitted within the double-click cooldown window.
     */
    @Synchronized
    fun beginJob(
        prompt: String,
        isReferenceEdit: Boolean,
        requestedCount: Int = 1,
        nowMs: Long = System.currentTimeMillis()
    ): GenerationJob? {
        val normalizedKey = normalizePromptKey(prompt, isReferenceEdit, requestedCount)
        if (!inFlight.compareAndSet(false, true)) {
            return null
        }
        if (lastCompletedPromptKey == normalizedKey && (nowMs - lastCompletedAtMs) in 0 until duplicateCooldownMs) {
            inFlight.set(false)
            return null
        }
        val job = GenerationJob(
            requestId = "req_${UUID.randomUUID().toString().replace("-", "").take(16)}",
            promptKey = normalizedKey,
            isReferenceEdit = isReferenceEdit,
            requestedCount = requestedCount.coerceIn(1, 4),
            startedAtMs = nowMs
        )
        _activeJob.value = job
        return job
    }

    /**
     * Finishes an active job and releases the submission lock.
     */
    @Synchronized
    fun finishJob(
        requestId: String,
        succeeded: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val current = _activeJob.value
        if (current != null && current.requestId == requestId) {
            if (succeeded) {
                lastCompletedPromptKey = current.promptKey
                lastCompletedAtMs = nowMs
                completedRequestIds.add(requestId)
            }
            _activeJob.value = null
            inFlight.set(false)
        } else if (current == null) {
            inFlight.set(false)
        }
    }

    fun isBusy(): Boolean = inFlight.get()

    /**
     * Checks whether a requestId has already been displayed/persisted to prevent double rendering.
     */
    fun markRequestDisplayed(requestId: String): Boolean {
        return completedRequestIds.add("displayed:$requestId")
    }

    /**
     * Computes a stable SHA-256 fingerprint of a Bitmap and registers it.
     * Returns true if this image is new (unique), or false if an identical image was already shown.
     */
    fun registerUniqueBitmap(bitmap: Bitmap): Boolean {
        val fp = computeBitmapFingerprint(bitmap) ?: return true
        return seenResultFingerprints.add(fp)
    }

    fun hasSeenFingerprint(fingerprint: String): Boolean = seenResultFingerprints.contains(fingerprint)

    fun resetDeduplicationCache() {
        seenResultFingerprints.clear()
        completedRequestIds.clear()
        lastCompletedPromptKey = null
        lastCompletedAtMs = 0L
    }

    companion object {
        fun normalizePromptKey(
            prompt: String,
            isReferenceEdit: Boolean,
            requestedCount: Int
        ): String = "${if (isReferenceEdit) "edit" else "gen"}::$requestedCount::${prompt.trim().lowercase()}"

        fun computeBitmapFingerprint(bitmap: Bitmap): String? {
            return try {
                val stream = ByteArrayOutputStream()
                val ok = bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
                if (!ok) return null
                val bytes = stream.toByteArray()
                val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
                digest.joinToString("") { "%02x".format(it) }
            } catch (_: Exception) {
                null
            }
        }
    }
}
