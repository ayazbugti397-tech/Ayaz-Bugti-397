package com.example.util

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import kotlinx.coroutines.tasks.await

private const val TAG = "AppCheckInit"

private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val APP_CHECK_META_PREFS = "app_check_init_prefs"
private const val KEY_HAS_EXPLICIT_DEBUG_TOKEN = "has_explicit_debug_token"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

enum class AppCheckProviderMode {
    DEBUG_TOKEN,
    RECAPTCHA,
    DEBUG_FALLBACK
}

sealed class AppCheckStatus {
    data object Unknown : AppCheckStatus()
    data object Checking : AppCheckStatus()
    data class Valid(val expiresAtMillis: Long) : AppCheckStatus()
    data class Invalid(
        val message: String,
        val isDebugBuild: Boolean
    ) : AppCheckStatus()
}

internal fun readRecaptchaSiteKey(context: Context): String {
    val resId = context.resources.getIdentifier(
        RECAPTCHA_SITE_KEY_RES,
        "string",
        context.packageName
    )
    if (resId == 0) return ""
    return runCatching { context.getString(resId).trim() }.getOrDefault("")
}

internal fun hasExplicitDebugToken(context: Context): Boolean {
    val metaPrefs = context.getSharedPreferences(APP_CHECK_META_PREFS, Context.MODE_PRIVATE)
    if (!metaPrefs.getBoolean(KEY_HAS_EXPLICIT_DEBUG_TOKEN, false)) {
        return false
    }
    return runCatching {
        val persistenceKey = FirebaseApp.getInstance().persistenceKey
        val debugPrefs = context.getSharedPreferences(
            "$DEBUG_STORE_PREFIX$persistenceKey",
            Context.MODE_PRIVATE
        )
        !debugPrefs.getString(DEBUG_SECRET_KEY, null).isNullOrBlank()
    }.getOrDefault(false)
}

internal fun resolveAppCheckProviderMode(context: Context, intent: Intent?): AppCheckProviderMode {
    val intentToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)?.trim()
    if (BuildConfig.DEBUG && (!intentToken.isNullOrEmpty() || hasExplicitDebugToken(context))) {
        return AppCheckProviderMode.DEBUG_TOKEN
    }
    if (readRecaptchaSiteKey(context).isNotBlank()) {
        return AppCheckProviderMode.RECAPTCHA
    }
    return if (BuildConfig.DEBUG) AppCheckProviderMode.DEBUG_FALLBACK else AppCheckProviderMode.RECAPTCHA
}

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }

        val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)?.trim()
        if (BuildConfig.DEBUG && !debugToken.isNullOrEmpty()) {
            val persistenceKey = FirebaseApp.getInstance().persistenceKey
            val prefs = context.getSharedPreferences(
                "$DEBUG_STORE_PREFIX$persistenceKey",
                Context.MODE_PRIVATE
            )
            // Must use commit() synchronously so DebugAppCheckProviderFactory reads the secret immediately.
            prefs.edit()
                .putString(DEBUG_SECRET_KEY, debugToken)
                .commit()
            context.getSharedPreferences(APP_CHECK_META_PREFS, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_HAS_EXPLICIT_DEBUG_TOKEN, true)
                .commit()
            Log.d(TAG, "App Check debug secret configured from launch Intent.")
        }

        when (resolveAppCheckProviderMode(context, intent)) {
            AppCheckProviderMode.DEBUG_TOKEN -> {
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                Log.d(TAG, "DebugAppCheckProviderFactory installed with explicit debug token.")
            }
            AppCheckProviderMode.RECAPTCHA -> {
                val siteKey = readRecaptchaSiteKey(context)
                if (siteKey.isNotBlank()) {
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                    )
                    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
                } else {
                    Log.e(TAG, "recaptcha_site_key string resource is missing or blank.")
                }
            }
            AppCheckProviderMode.DEBUG_FALLBACK -> {
                Log.w(TAG, "No debug token or recaptcha_site_key found; falling back to DebugAppCheckProviderFactory.")
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}

/**
 * Stores a developer-registered Firebase App Check debug secret synchronously (DEBUG builds only).
 * Does not bypass server verification — the token must be registered in Firebase App Check.
 */
fun saveDebugAppCheckToken(context: Context, token: String): Boolean {
    if (!BuildConfig.DEBUG) return false
    val cleaned = token.trim()
    if (cleaned.isEmpty()) return false
    return try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        val persistenceKey = FirebaseApp.getInstance().persistenceKey
        val prefs = context.getSharedPreferences(
            "$DEBUG_STORE_PREFIX$persistenceKey",
            Context.MODE_PRIVATE
        )
        prefs.edit().putString(DEBUG_SECRET_KEY, cleaned).commit()
        context.getSharedPreferences(APP_CHECK_META_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_HAS_EXPLICIT_DEBUG_TOKEN, true)
            .commit()
        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
            DebugAppCheckProviderFactory.getInstance()
        )
        true
    } catch (e: Exception) {
        Log.e(TAG, "Failed to save App Check debug token", e)
        false
    }
}

/**
 * Safely fetches an App Check token (defaulting to forceRefresh = false to match getToken(appCheck, false))
 * and reports real errors transparently when attestation fails.
 */
suspend fun safeGetAppCheckToken(
    context: Context,
    forceRefresh: Boolean = false
): AppCheckStatus {
    return try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        val result = FirebaseAppCheck.getInstance().getAppCheckToken(forceRefresh).await()
        if (result.token.isBlank()) {
            AppCheckStatus.Invalid(
                message = "Firebase App Check token is empty or invalid.",
                isDebugBuild = BuildConfig.DEBUG
            )
        } else {
            AppCheckStatus.Valid(expiresAtMillis = result.expireTimeMillis)
        }
    } catch (e: Exception) {
        Log.w(TAG, "App Check token fetch failed", e)
        val rawMsg = e.localizedMessage?.trim().orEmpty()
        val displayMsg = when {
            rawMsg.contains("network", ignoreCase = true) ||
                rawMsg.contains("unable to resolve host", ignoreCase = true) -> {
                "Network unavailable while checking App Check token."
            }
            rawMsg.isNotBlank() -> rawMsg
            else -> "Firebase App Check token could not be verified."
        }
        AppCheckStatus.Invalid(message = displayMsg, isDebugBuild = BuildConfig.DEBUG)
    }
}

/**
 * Requests a fresh token from Firebase App Check and reports the real attestation result.
 */
suspend fun checkAndRefreshAppCheckToken(
    context: Context,
    forceRefresh: Boolean = false
): AppCheckStatus = safeGetAppCheckToken(context, forceRefresh = forceRefresh)
