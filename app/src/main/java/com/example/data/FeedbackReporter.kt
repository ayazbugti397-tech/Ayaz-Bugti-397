package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

const val FEEDBACK_EMAIL = "ayazbugti100@gmail.com"
private const val DISLIKE_PREFS_NAME = "neon_dislike_logs_prefs"
private const val KEY_DISLIKE_LOGS = "neon_dislike_logs"
private const val MAX_DISLIKE_LOGS = 50

data class DislikeReport(
    val to: String = FEEDBACK_EMAIL,
    val feedbackType: String = "dislike",
    val app: String = "Neon Chat",
    val messageId: Long,
    val userPrompt: String,
    val aiReply: String,
    val issueNote: String = "",
    val timestamp: String = isoNow()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("to", to)
        put("feedbackType", feedbackType)
        put("app", app)
        put("messageId", messageId)
        put("userPrompt", userPrompt)
        put("aiReply", aiReply)
        put("issueNote", issueNote)
        put("timestamp", timestamp)
    }
}

private fun isoNow(): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
    sdf.timeZone = TimeZone.getTimeZone("UTC")
    return sdf.format(Date())
}

/**
 * Persists dislike (thumbs-down) feedback reports locally (last 50 entries) and builds
 * a real ACTION_SENDTO mailto intent targeting ayazbugti100@gmail.com so users can send
 * the report from their email client without any fabricated backend claims.
 */
object FeedbackReporter {

    fun saveDislikeLocally(context: Context, report: DislikeReport): DislikeReport {
        try {
            val prefs = context.applicationContext.getSharedPreferences(
                DISLIKE_PREFS_NAME,
                Context.MODE_PRIVATE
            )
            val existingRaw = prefs.getString(KEY_DISLIKE_LOGS, "[]") ?: "[]"
            val arr = runCatching { JSONArray(existingRaw) }.getOrElse { JSONArray() }
            arr.put(report.toJson())

            val trimmed = JSONArray()
            val startIdx = (arr.length() - MAX_DISLIKE_LOGS).coerceAtLeast(0)
            for (i in startIdx until arr.length()) {
                trimmed.put(arr.get(i))
            }
            prefs.edit().putString(KEY_DISLIKE_LOGS, trimmed.toString()).apply()
        } catch (e: Exception) {
            Log.w("FeedbackReporter", "Unable to persist dislike log locally", e)
        }
        return report
    }

    fun getStoredReportCount(context: Context): Int {
        return try {
            val prefs = context.applicationContext.getSharedPreferences(
                DISLIKE_PREFS_NAME,
                Context.MODE_PRIVATE
            )
            JSONArray(prefs.getString(KEY_DISLIKE_LOGS, "[]") ?: "[]").length()
        } catch (_: Exception) {
            0
        }
    }

    fun buildEmailIntent(report: DislikeReport): Intent {
        val subject = "Neon Chat Feedback (Dislike #${report.messageId})"
        val body = buildString {
            append("App: ${report.app}\n")
            append("Type: ${report.feedbackType}\n")
            append("Message ID: ${report.messageId}\n")
            append("Time: ${report.timestamp}\n\n")
            if (report.userPrompt.isNotBlank()) {
                append("User Prompt:\n${report.userPrompt}\n\n")
            }
            append("AI Reply:\n${report.aiReply}\n\n")
            if (report.issueNote.isNotBlank()) {
                append("Issue Note:\n${report.issueNote}\n")
            }
        }
        val mailtoUri = Uri.parse(
            "mailto:${Uri.encode(report.to)}" +
                "?subject=${Uri.encode(subject)}" +
                "&body=${Uri.encode(body)}"
        )
        return Intent(Intent.ACTION_SENDTO, mailtoUri)
    }
}
