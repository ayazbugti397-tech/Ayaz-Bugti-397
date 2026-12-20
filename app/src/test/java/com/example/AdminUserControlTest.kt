package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.admin.ManagedAccountStatus
import com.example.admin.ManagedUserAccount
import com.example.data.ADMIN_EMAIL
import com.example.data.FirestoreUserQuota
import com.example.data.checkAdminAccess
import com.example.util.AppCheckStatus
import com.example.util.safeGetAppCheckToken
import com.example.voice.NomiVoice
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AdminUserControlTest {

    @Test
    fun `admin access is strictly locked to ayazbugti100 gmail`() {
        assertTrue(checkAdminAccess(ADMIN_EMAIL))
        assertTrue(checkAdminAccess("  AyazBugti100@GMAIL.com "))
        assertFalse(checkAdminAccess("nawazbugtiofficial@gmail.com"))
        assertFalse(checkAdminAccess("user1@gmail.com"))
        assertFalse(checkAdminAccess(""))
        assertFalse(checkAdminAccess(null))
    }

    @Test
    fun `firestore user quota triggers red alert when limits reached or blocked`() {
        val healthy = FirestoreUserQuota(
            userId = "u1",
            email = "alice@gmail.com",
            photoUrl = "https://lh3.googleusercontent.com/a/alice",
            imageLimit = 10,
            imageUsed = 3,
            chatLimit = 50,
            chatUsed = 12,
            status = "active"
        )
        assertFalse(healthy.hasRedAlert)

        val managed: ManagedUserAccount = healthy.toManagedUserAccount(indexFallback = 1)
        assertEquals("https://lh3.googleusercontent.com/a/alice", managed.photoUrl)
        assertEquals(ManagedAccountStatus.ACTIVE, managed.status)

        val imageExhausted = healthy.copy(imageUsed = 10)
        assertTrue(imageExhausted.isImageLimitReached)
        assertTrue(imageExhausted.hasRedAlert)

        val chatExhausted = healthy.copy(chatUsed = 50)
        assertTrue(chatExhausted.isChatLimitReached)
        assertTrue(chatExhausted.hasRedAlert)

        val blockedUser = healthy.copy(status = "blocked")
        assertTrue(blockedUser.isBlocked)
        assertTrue(blockedUser.hasRedAlert)
    }

    @Test
    fun `app check status reports invalid state honestly`() {
        val status: AppCheckStatus = AppCheckStatus.Invalid(
            message = "Token rejected by Firebase.",
            isDebugBuild = true
        )
        assertTrue(status is AppCheckStatus.Invalid)
        assertEquals("Token rejected by Firebase.", (status as AppCheckStatus.Invalid).message)
    }

    @Test
    fun `seven voice personas define distinct pitch rate voice hints and system prompts`() {
        assertEquals(7, NomiVoice.entries.size)
        assertEquals(1.65f, NomiVoice.CHILD.pitch, 0.001f)
        assertEquals(1.15f, NomiVoice.CHILD.rate, 0.001f)
        assertEquals(0.65f, NomiVoice.ELDER.pitch, 0.001f)
        assertEquals(0.82f, NomiVoice.ELDER.rate, 0.001f)
        assertEquals(NomiVoice.DOCTOR, NomiVoice.fromId("doctor"))
        assertEquals(NomiVoice.TEACHER, NomiVoice.fromId("teacher"))
        assertEquals(NomiVoice.HOST, NomiVoice.fromId("host"))
        assertEquals(NomiVoice.YOUNG_FEMALE, NomiVoice.fromId("young_female"))
        assertTrue(NomiVoice.entries.all { it.systemPrompt.isNotBlank() && it.voiceHint.isNotEmpty() })
    }

    @Test
    fun `safeGetAppCheckToken handles unavailable attestation gracefully without crashing`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val result = safeGetAppCheckToken(context, forceRefresh = false)
        assertTrue(result is AppCheckStatus.Valid || result is AppCheckStatus.Invalid)
        if (result is AppCheckStatus.Invalid) {
            assertTrue(result.message.isNotBlank())
        }
    }
}
