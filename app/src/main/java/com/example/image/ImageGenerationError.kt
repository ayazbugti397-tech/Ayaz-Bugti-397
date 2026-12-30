package com.example.image

import com.example.data.AppLanguage
import kotlinx.coroutines.TimeoutCancellationException
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * Typed error model for image generation, reference editing, voice, and AI service failures.
 * Ensures the UI always displays honest, actionable causes and never shows fake success messages.
 */
sealed class ImageGenerationError(val code: String, val diagnostic: String) {
    data class MissingApiConfiguration(val detail: String = "Image generation service is not configured.") :
        ImageGenerationError("MISSING_API_CONFIG", detail)

    data class InvalidApiKey(val detail: String = "API key is invalid or unauthorized.") :
        ImageGenerationError("INVALID_API_KEY", detail)

    data class NetworkFailure(val detail: String = "Network connection failed.") :
        ImageGenerationError("NETWORK_FAILURE", detail)

    data class UnsupportedImageModel(val detail: String = "Configured image model is unsupported or not found.") :
        ImageGenerationError("UNSUPPORTED_MODEL", detail)

    data class Timeout(val detail: String = "Image generation timed out.") :
        ImageGenerationError("TIMEOUT", detail)

    data class InvalidImageResponse(val detail: String = "The service returned an empty or invalid image.") :
        ImageGenerationError("INVALID_IMAGE_RESPONSE", detail)

    data class PermissionError(val detail: String = "Permission denied for the requested resource.") :
        ImageGenerationError("PERMISSION_ERROR", detail)

    data class ReferenceImageError(val detail: String = "Unable to read the uploaded reference photo.") :
        ImageGenerationError("REFERENCE_IMAGE_ERROR", detail)

    data class DuplicateRequest(val detail: String = "A generation request is already in progress.") :
        ImageGenerationError("DUPLICATE_REQUEST", detail)

    data class QuotaOrLimitReached(val detail: String = "Image generation limit reached.") :
        ImageGenerationError("QUOTA_LIMIT", detail)

    data class BillingRequired(val detail: String = "Billing is not active on this AI project.") :
        ImageGenerationError("BILLING_REQUIRED", detail)

    data class Unknown(val detail: String) :
        ImageGenerationError("UNKNOWN", detail)

    fun toUserMessage(language: AppLanguage = AppLanguage.ENGLISH): String = when (this) {
        is MissingApiConfiguration -> when (language) {
            AppLanguage.HINDI -> "API कॉन्फ़िगरेशन उपलब्ध नहीं है: $detail"
            AppLanguage.URDU -> "API کنفیگریشن موجود نہیں ہے: $detail"
            AppLanguage.ARABIC -> "إعدادات API غير مكتملة: $detail"
            else -> "Missing API configuration: $detail"
        }
        is InvalidApiKey -> when (language) {
            AppLanguage.HINDI -> "API कुंजी अमान्य या अनधिकृत है। ($detail)"
            AppLanguage.URDU -> "API کلید غلط یا غیر مجاز ہے۔ ($detail)"
            AppLanguage.ARABIC -> "مفتاح API غير صالح أو غير مصرح به. ($detail)"
            else -> "Invalid API key or unauthorized request. ($detail)"
        }
        is NetworkFailure -> when (language) {
            AppLanguage.HINDI -> "इंटरनेट कनेक्शन टूट गया या नेटवर्क त्रुटि हुई। कृपया कनेक्शन जांचें और दोबारा प्रयास करें।"
            AppLanguage.URDU -> "انٹرنیٹ کنکشن میں مسئلہ ہے۔ براہ کرم اپنا کنکشن چیک کریں اور دوبارہ کوشش کریں۔"
            AppLanguage.ARABIC -> "فشل الاتصال بالشبكة. يرجى التحقق من الإنترنت والمحاولة مرة أخرى."
            else -> "Network failure. Please check your internet connection and try again."
        }
        is UnsupportedImageModel -> when (language) {
            AppLanguage.HINDI -> "इमेज मॉडल समर्थित नहीं है या उपलब्ध नहीं है: $detail"
            AppLanguage.URDU -> "امیج ماڈل تعاون یافتہ نہیں یا دستیاب نہیں ہے: $detail"
            AppLanguage.ARABIC -> "نموذج إنشاء الصور غير مدعوم أو غير متاح: $detail"
            else -> "Unsupported image model: $detail"
        }
        is Timeout -> when (language) {
            AppLanguage.HINDI -> "इमेज बनाने में समय सीमा समाप्त हो गई। कृपया दोबारा प्रयास करें।"
            AppLanguage.URDU -> "تصویر بنانے کا وقت ختم ہو گیا۔ براہ کرم دوبارہ کوشش کریں۔"
            AppLanguage.ARABIC -> "انتهت مهلة إنشاء الصورة. يرجى المحاولة مرة أخرى."
            else -> "Image generation timed out. Please try again."
        }
        is InvalidImageResponse -> when (language) {
            AppLanguage.HINDI -> "सेवा से वैध इमेज नहीं मिली: $detail"
            AppLanguage.URDU -> "سروس سے درست تصویر موصول نہیں ہوئی: $detail"
            AppLanguage.ARABIC -> "لم تُرجع الخدمة صورة صالحة: $detail"
            else -> "Invalid image response received: $detail"
        }
        is PermissionError -> when (language) {
            AppLanguage.HINDI -> "अभी इस अनुरोध की अनुमति सत्यापित नहीं हो सकी। कृपया कुछ देर बाद दोबारा प्रयास करें।"
            AppLanguage.URDU -> "اس وقت اس درخواست کی اجازت کی تصدیق نہیں ہو سکی۔ براہ کرم تھوڑی دیر بعد دوبارہ کوشش کریں۔"
            AppLanguage.ARABIC -> "تعذر التحقق من صلاحية هذا الطلب حالياً. يرجى المحاولة لاحقاً."
            else -> "Cloud verification didn't pass for this request. Text chat and saved answers stay available."
        }
        is ReferenceImageError -> when (language) {
            AppLanguage.HINDI -> "अपलोड की गई संदर्भ फ़ोटो पढ़ी नहीं जा सकी: ${sanitizeForUser(detail)}"
            AppLanguage.URDU -> "اپ لوڈ کی گئی تصویر پڑھی نہیں جا سکی: ${sanitizeForUser(detail)}"
            AppLanguage.ARABIC -> "تعذر قراءة الصورة المرجعية المرفوعة: ${sanitizeForUser(detail)}"
            else -> "Reference image error: ${sanitizeForUser(detail)}"
        }
        is DuplicateRequest -> when (language) {
            AppLanguage.HINDI -> "एक अनुरोध पहले से चल रहा है। कृपया प्रतीक्षा करें।"
            AppLanguage.URDU -> "ایک درخواست پہلے سے جاری ہے۔ براہ کرم انتظار کریں۔"
            AppLanguage.ARABIC -> "يوجد طلب قيد المعالجة بالفعل. يرجى الانتظار."
            else -> "A request is already processing. Please wait until it finishes."
        }
        is QuotaOrLimitReached -> sanitizeForUser(detail)
        is BillingRequired -> when (language) {
            AppLanguage.HINDI -> "फ़्री प्लान में संदर्भ फ़ोटो एडिटिंग उपलब्ध नहीं है। आप टेक्स्ट से फ़्री फ़ोटो बना सकते हैं और टेक्स्ट चैट व सवाल-जवाब जारी रख सकते हैं।"
            AppLanguage.URDU -> "فری پلان میں تصویر ایڈیٹنگ دستیاب نہیں ہے۔ آپ ٹیکسٹ سے فری تصویر بنا سکتے ہیں اور ٹیکسٹ چیٹ و سوال و جواب جاری رکھ سکتے ہیں۔"
            AppLanguage.ARABIC -> "تعديل الصور المرجعية غير متاح حالياً في الخطة المجانية. يمكنك إنشاء صور مجانية من النص والاستمرار في الدردشة النصية وطرح الأسئلة."
            else -> "Reference photo editing isn't available on the current free plan. Free text-to-image, text chat and Q&A are still available."
        }
        is Unknown -> when (language) {
            AppLanguage.HINDI -> "अभी इमेज नहीं बन सकी। कृपया कुछ देर बाद दोबारा प्रयास करें।"
            AppLanguage.URDU -> "فی الحال تصویر نہیں بن سکی۔ براہ کرم تھوڑی دیر بعد دوبارہ کوشش کریں۔"
            AppLanguage.ARABIC -> "تعذر إنشاء الصورة حالياً. يرجى المحاولة مرة أخرى."
            else -> "Couldn't generate that image right now: ${sanitizeForUser(detail)}"
        }
    }

    companion object {
        internal fun sanitizeForUser(raw: String): String {
            val cleaned = raw
                .replace(Regex("""https?://\S+"""), "")
                .replace(Regex("""\s+"""), " ")
                .trim()
                .trimEnd('.', ',', ';', ':')
            return cleaned.ifBlank { "Service temporarily unavailable." }
        }

        fun classify(error: Throwable): ImageGenerationError {
            val raw = error.message?.trim().orEmpty()
            val msg = raw.lowercase()
            return when {
                error is TimeoutCancellationException ||
                    error is SocketTimeoutException ||
                    "timed out" in msg ||
                    "timeout" in msg ||
                    "deadline exceeded" in msg ->
                    Timeout(raw.ifBlank { "Request timed out." })

                error is SecurityException ||
                    "permission denied" in msg ||
                    "insufficient permission" in msg ||
                    "app check" in msg ||
                    ("403" in msg && "api key" !in msg) ->
                    PermissionError(raw.ifBlank { "Access permission denied." })

                "api_key_invalid" in msg ||
                    "invalid api key" in msg ||
                    "api key not valid" in msg ||
                    "unauthenticated" in msg ||
                    "401" in msg ->
                    InvalidApiKey(raw.ifBlank { "Invalid API key." })

                "not configured" in msg ||
                    "missing api" in msg ||
                    "default_web_client_id" in msg ||
                    "firebaseapp is not initialized" in msg ->
                    MissingApiConfiguration(raw.ifBlank { "Missing API configuration." })

                "free tier is not available" in msg ||
                    "set up billing" in msg ||
                    "paid tier" in msg ||
                    "billing" in msg ->
                    BillingRequired(raw.ifBlank { "Billing is required on this project." })

                "model not found" in msg ||
                    "unsupported model" in msg ||
                    "is not supported" in msg ||
                    "model_not_found" in msg ||
                    "404" in msg ->
                    UnsupportedImageModel(raw.ifBlank { "The selected image model is unsupported." })

                "quota" in msg ||
                    "rate limit" in msg ||
                    "resource_exhausted" in msg ||
                    "429" in msg ->
                    QuotaOrLimitReached(raw.ifBlank { "Quota or rate limit exceeded." })

                error is UnknownHostException ||
                    error is IOException ||
                    "unable to resolve host" in msg ||
                    "network" in msg ||
                    "connection" in msg ||
                    "offline" in msg ->
                    NetworkFailure(raw.ifBlank { "Network error." })

                "invalid image" in msg ||
                    "empty response" in msg ||
                    "decode" in msg ||
                    "content-type" in msg ->
                    InvalidImageResponse(raw.ifBlank { "Invalid image payload." })

                else -> Unknown(raw.ifBlank { error.javaClass.simpleName })
            }
        }
    }
}
