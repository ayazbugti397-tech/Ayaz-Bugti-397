package com.example.data

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import com.example.R
import com.example.admin.ManagedAccountStatus
import com.example.admin.ManagedUserAccount
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

const val ADMIN_EMAIL = "ayazbugti100@gmail.com"
const val DEFAULT_USER_IMAGE_LIMIT = 10
const val DEFAULT_USER_CHAT_LIMIT = 50
const val DEFAULT_USER_VOICE_LIMIT = 10

/**
 * Admin Lock: only ayazbugti100@gmail.com gets access to the Admin Panel.
 */
fun checkAdminAccess(userEmail: String?): Boolean {
    return (userEmail ?: "").trim().equals(ADMIN_EMAIL, ignoreCase = true)
}

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val auth = FirebaseAuth.getInstance()
    val currentUser = auth.currentUser

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

@Keep
@IgnoreExtraProperties
data class FirestoreUserQuota(
    val userId: String = "",
    val name: String = "",
    val email: String = "",
    val photoUrl: String = "",
    val imageLimit: Long = DEFAULT_USER_IMAGE_LIMIT.toLong(),
    val imageUsed: Long = 0L,
    val chatLimit: Long = DEFAULT_USER_CHAT_LIMIT.toLong(),
    val chatUsed: Long = 0L,
    val voiceLimit: Long = DEFAULT_USER_VOICE_LIMIT.toLong(),
    val voiceUsed: Long = 0L,
    val status: String = ManagedAccountStatus.ACTIVE.id,
    val updatedBy: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val isImageLimitReached: Boolean
        get() = imageUsed >= imageLimit

    val isChatLimitReached: Boolean
        get() = chatUsed >= chatLimit

    val isBlocked: Boolean
        get() = status.equals(ManagedAccountStatus.BLOCKED.id, ignoreCase = true)

    val hasRedAlert: Boolean
        get() = isBlocked || isImageLimitReached || isChatLimitReached

    fun toManagedUserAccount(indexFallback: Int = 1): ManagedUserAccount {
        return ManagedUserAccount(
            id = indexFallback,
            userId = userId,
            name = name.ifBlank { email.substringBefore("@").ifBlank { "Gmail User" } },
            email = email,
            photoUrl = photoUrl,
            imageLimit = imageLimit.toInt().coerceIn(0, 500),
            imageUsed = imageUsed.toInt().coerceAtLeast(0),
            chatLimit = chatLimit.toInt().coerceIn(0, 5000),
            chatUsed = chatUsed.toInt().coerceAtLeast(0),
            voiceLimitMinutes = voiceLimit.toInt().coerceIn(0, 300),
            voiceUsedMinutes = voiceUsed.toInt().coerceAtLeast(0),
            status = ManagedAccountStatus.fromId(status)
        )
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreFeedbackItem(
    val id: String = "",
    val userId: String = "",
    val userEmail: String = "",
    val userName: String = "",
    val feedbackType: String = "dislike",
    val messageId: Long = 0L,
    val userPrompt: String = "",
    val aiReply: String = "",
    val createdAt: Timestamp? = null
)

class FirestoreAdminRepository(private val db: FirebaseFirestore) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth get() = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        }
        return uid
    }

    private fun requireAdmin() {
        val email = auth.currentUser?.email
        if (!checkAdminAccess(email)) {
            throw SecurityException("Admin access restricted to $ADMIN_EMAIL")
        }
    }

    private suspend fun ensureUserDocument(
        user: FirebaseUser,
        initialImageUsed: Long = 0L,
        initialChatUsed: Long = 0L
    ) {
        val uid = user.uid
        if (uid.isBlank()) return
        val docRef = db.collection("users").document(uid)
        val snap = docRef.get().await()
        val safeName = (user.displayName?.takeIf { it.isNotBlank() }
            ?: user.email?.substringBefore("@")
            ?: "Gmail User").take(100)
        val safeEmail = (user.email ?: "").trim().lowercase()
            .ifBlank { "user@gmail.com" }
            .let { if (it.length < 3) "user@gmail.com" else it }
            .take(150)
        val safePhoto = (user.photoUrl?.toString() ?: "").take(500)
        if (!snap.exists()) {
            val createPayload = hashMapOf(
                "userId" to uid,
                "name" to safeName,
                "email" to safeEmail,
                "photoUrl" to safePhoto,
                "imageLimit" to DEFAULT_USER_IMAGE_LIMIT,
                "imageUsed" to initialImageUsed.coerceAtLeast(0L),
                "chatLimit" to DEFAULT_USER_CHAT_LIMIT,
                "chatUsed" to initialChatUsed.coerceAtLeast(0L),
                "voiceLimit" to DEFAULT_USER_VOICE_LIMIT,
                "voiceUsed" to 0L,
                "status" to ManagedAccountStatus.ACTIVE.id,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(createPayload).await()
        } else {
            val refreshPayload = hashMapOf<String, Any>(
                "name" to safeName,
                "email" to safeEmail,
                "photoUrl" to safePhoto,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (initialImageUsed > 0L) {
                refreshPayload["imageUsed"] = FieldValue.increment(initialImageUsed)
            }
            if (initialChatUsed > 0L) {
                refreshPayload["chatUsed"] = FieldValue.increment(initialChatUsed)
            }
            docRef.update(refreshPayload).await()
        }
    }

    /**
     * Ensures the signed-in Google user has a synced /users/{uid} document and observes it live
     * so changes saved by ayazbugti100@gmail.com apply immediately.
     */
    fun ensureAndObserveCurrentUser(user: FirebaseUser): Flow<FirestoreUserQuota?> = flow {
        val uid = user.uid
        if (uid.isBlank()) {
            emit(null)
            return@flow
        }
        val docRef = db.collection("users").document(uid)
        try {
            ensureUserDocument(user)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
        }

        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        FirestoreUserQuota::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    handleFirestoreError(error, OperationType.GET, docRef.path)
                    emit(null)
                }
        )
    }

    suspend fun incrementCurrentUserUsage(imageDelta: Long = 0L, chatDelta: Long = 0L): Result<Unit> {
        return try {
            val currentUser = auth.currentUser
                ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
            val uid = requireUserId()
            val path = "users/$uid"
            val updates = hashMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (imageDelta > 0L) updates["imageUsed"] = FieldValue.increment(imageDelta)
            if (chatDelta > 0L) updates["chatUsed"] = FieldValue.increment(chatDelta)
            try {
                db.document(path).update(updates).await()
            } catch (e: FirebaseFirestoreException) {
                if (e.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                    ensureUserDocument(
                        user = currentUser,
                        initialImageUsed = imageDelta.coerceAtLeast(0L),
                        initialChatUsed = chatDelta.coerceAtLeast(0L)
                    )
                } else {
                    throw e
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/${auth.currentUser?.uid}")
            Result.failure(e)
        }
    }

    /**
     * Submits a Like or Dislike reaction to Firestore /feedback/{docId} when signed in.
     */
    suspend fun submitFeedback(
        user: FirebaseUser,
        feedbackType: String,
        messageId: Long,
        userPrompt: String,
        aiReply: String
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            val safeType = if (feedbackType.equals("like", ignoreCase = true)) "like" else "dislike"
            val docId = "fb_${UUID.randomUUID().toString().replace("-", "_")}"
            val docRef = db.collection("feedback").document(docId)
            val payload = hashMapOf(
                "userId" to uid,
                "userEmail" to (user.email ?: "").take(150),
                "userName" to (user.displayName ?: user.email?.substringBefore("@") ?: "User").take(100),
                "feedbackType" to safeType,
                "messageId" to messageId.coerceAtLeast(0L),
                "userPrompt" to userPrompt.take(1000),
                "aiReply" to aiReply.ifBlank { "AI reply" }.take(4000),
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "feedback")
            Result.failure(e)
        }
    }

    /**
     * 1. Live list of all accounts for admin (ayazbugti100@gmail.com only).
     */
    fun observeAllUsersForAdmin(): Flow<Result<List<FirestoreUserQuota>>> = flow {
        requireAdmin()
        val path = "users"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    val list = snapshot.documents.mapNotNull { doc ->
                        doc.toObject(
                            FirestoreUserQuota::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )?.let { item ->
                            if (item.userId.isBlank()) item.copy(userId = doc.id) else item
                        }
                    }.sortedWith(
                        compareByDescending<FirestoreUserQuota> { it.hasRedAlert }
                            .thenBy { it.email.lowercase() }
                    )
                    Result.success(list)
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    handleFirestoreError(error, OperationType.LIST, path)
                    emit(Result.failure(error))
                }
        )
    }.catch { error ->
        if (error is CancellationException) throw error
        handleFirestoreError(error, OperationType.LIST, "users")
        emit(Result.failure(error))
    }

    /**
     * 2. Live Like / Dislike feedback feed ordered newest first (ayazbugti100@gmail.com only).
     */
    fun observeFeedbackForAdmin(): Flow<Result<List<FirestoreFeedbackItem>>> = flow {
        requireAdmin()
        val path = "feedback"
        emitAll(
            db.collection(path)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    val list = snapshot.documents.mapNotNull { doc ->
                        doc.toObject(
                            FirestoreFeedbackItem::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )?.copy(id = doc.id)
                    }
                    Result.success(list)
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    handleFirestoreError(error, OperationType.LIST, path)
                    emit(Result.failure(error))
                }
        )
    }.catch { error ->
        if (error is CancellationException) throw error
        handleFirestoreError(error, OperationType.LIST, "feedback")
        emit(Result.failure(error))
    }

    suspend fun fetchAllUsersForAdminOnce(): Result<List<FirestoreUserQuota>> {
        return try {
            requireAdmin()
            val snapshot = db.collection("users").get().await()
            val list = snapshot.documents.mapNotNull { doc ->
                doc.toObject(
                    FirestoreUserQuota::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )?.let { item ->
                    if (item.userId.isBlank()) item.copy(userId = doc.id) else item
                }
            }.sortedWith(
                compareByDescending<FirestoreUserQuota> { it.hasRedAlert }
                    .thenBy { it.email.lowercase() }
            )
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "users")
            Result.failure(e)
        }
    }

    suspend fun fetchFeedbackForAdminOnce(): Result<List<FirestoreFeedbackItem>> {
        return try {
            requireAdmin()
            val snapshot = db.collection("feedback")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .get()
                .await()
            val list = snapshot.documents.mapNotNull { doc ->
                doc.toObject(
                    FirestoreFeedbackItem::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )?.copy(id = doc.id)
            }
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "feedback")
            Result.failure(e)
        }
    }

    /**
     * 3. Syncs updated limits from the admin popup directly to /users/{targetUserId}.
     */
    suspend fun syncUserLimits(
        targetUserId: String,
        imageLimit: Int,
        chatLimit: Int,
        voiceLimit: Int,
        status: ManagedAccountStatus
    ): Result<Unit> {
        return try {
            requireAdmin()
            val cleanId = targetUserId.trim()
            require(cleanId.isNotEmpty() && cleanId.matches(Regex("^[a-zA-Z0-9_\\-]+$"))) {
                "Invalid target user ID"
            }
            val path = "users/$cleanId"
            val updates = hashMapOf<String, Any>(
                "imageLimit" to imageLimit.coerceIn(0, 500),
                "chatLimit" to chatLimit.coerceIn(0, 5000),
                "voiceLimit" to voiceLimit.coerceIn(0, 300),
                "status" to status.id,
                "updatedBy" to ADMIN_EMAIL,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.document(path).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$targetUserId")
            Result.failure(e)
        }
    }
}
