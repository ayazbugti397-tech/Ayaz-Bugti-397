package com.example.data

/**
 * Honest runtime status of the configured AI backend & billing plan.
 * Never reports billing as active unless live Gemini calls actually succeed.
 */
enum class BillingStatus(val label: String, val detail: String) {
    UNVERIFIED(
        label = "Ready (Free Tier)",
        detail = "Text chat and free realistic photo generation work without a credit card."
    ),
    ACTIVE_GEMINI(
        label = "Active (Free Tier)",
        detail = "Live AI chat and Q&A are responding normally."
    ),
    BILLING_REQUIRED_ON_PROJECT(
        label = "Free Plan (Cloud Edit Unavailable)",
        detail = "Text chat and free text-to-image work on the free plan with no card required. Reference photo editing requires cloud billing."
    ),
    QUOTA_EXCEEDED(
        label = "Rate limit reached",
        detail = "Temporary limit reached. Please wait a moment and try again."
    ),
    OFFLINE(
        label = "Offline",
        detail = "No internet connection detected. Using local cache and on-device responses."
    ),
    SERVICE_ERROR(
        label = "Service check needed",
        detail = "Cloud AI could not be reached right now. Please check your connection or try again later."
    )
}

enum class GenerationSource {
    GEMINI_LIVE,
    FREE_POLLINATIONS,
    LOCAL_MEMORY,
    CACHE
}
