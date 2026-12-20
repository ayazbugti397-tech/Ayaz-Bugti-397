package com.example.data

/**
 * Honest runtime status of the configured AI backend & billing plan.
 * Never reports billing as active unless live Gemini calls actually succeed.
 */
enum class BillingStatus(val label: String, val detail: String) {
    UNVERIFIED(
        label = "Ready (Free Tier)",
        detail = "Text chat and vision Q&A use Gemini's free tier (no credit card needed). Send a message to verify live status."
    ),
    ACTIVE_GEMINI(
        label = "Active (Free Tier OK)",
        detail = "Live Gemini text and vision models are responding normally with no billing card needed."
    ),
    BILLING_REQUIRED_ON_PROJECT(
        label = "Spark Free Plan (Chat OK)",
        detail = "Text chat runs free on gemini-4-hydrogen and gemini-3.5-flash-lite without a credit card. Cloud image generation (gemini-nano-banana-2.1) requires Blaze on the Firebase project."
    ),
    QUOTA_EXCEEDED(
        label = "Free rate limit reached",
        detail = "Temporary free-tier rate limit reached. Wait a moment and send your message again."
    ),
    OFFLINE(
        label = "Offline",
        detail = "No internet connection detected. Using local cache and on-device responses."
    ),
    SERVICE_ERROR(
        label = "Service check needed",
        detail = "Cloud AI returned an error. Check your internet or relax App Check enforcement for sideloaded test APKs in Firebase Console."
    )
}

enum class GenerationSource {
    GEMINI_LIVE,
    LOCAL_MEMORY,
    CACHE
}
