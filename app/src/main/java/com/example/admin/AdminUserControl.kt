package com.example.admin

enum class ManagedAccountStatus(val id: String, val label: String) {
    ACTIVE("active", "Active (चालू)"),
    BLOCKED("blocked", "Blocked (बंद)");

    companion object {
        fun fromId(id: String?): ManagedAccountStatus {
            return if (id.equals(BLOCKED.id, ignoreCase = true)) BLOCKED else ACTIVE
        }
    }
}

object AdminQuotaBounds {
    const val MAX_IMAGE_LIMIT = 500
    const val MAX_CHAT_LIMIT = 5000
    const val MAX_VOICE_LIMIT_MINUTES = 300
}

/**
 * Real Google Sign-In user quota model synced directly from Cloud Firestore.
 * Contains zero dummy/seed users.
 */
data class ManagedUserAccount(
    val id: Int,
    val userId: String,
    val name: String,
    val email: String,
    val photoUrl: String = "",
    val imageLimit: Int,
    val imageUsed: Int,
    val chatLimit: Int,
    val chatUsed: Int = 0,
    val voiceLimitMinutes: Int,
    val voiceUsedMinutes: Int = 0,
    val status: ManagedAccountStatus
) {
    val isImageLimitReached: Boolean get() = imageUsed >= imageLimit
    val isChatLimitReached: Boolean get() = chatUsed >= chatLimit
    val hasRedAlert: Boolean
        get() = status == ManagedAccountStatus.BLOCKED || isImageLimitReached || isChatLimitReached
}
