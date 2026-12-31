package com.example.core.network

import android.content.Context
import androidx.core.content.edit
import com.example.core.common.AppError
import com.example.core.localization.AppLanguage
import com.example.core.localization.CalendarType
import com.example.core.localization.JalaliCalendar
import com.example.core.localization.PersianNumbers
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.net.URI

/**
 * Overall store connection health status.
 */
enum class ConnectionHealthStatus {
    HEALTHY,
    LIMITED,
    AUTH_REQUIRED,
    FAILED,
    OFFLINE,
    NOT_CHECKED;

    fun label(language: AppLanguage): String {
        val isFa = language == AppLanguage.FA
        return when (this) {
            HEALTHY -> if (isFa) "سالم" else "Healthy"
            LIMITED -> if (isFa) "عملکرد محدود" else "Limited functionality"
            AUTH_REQUIRED -> if (isFa) "نیازمند احراز هویت" else "Authentication required"
            FAILED -> if (isFa) "اتصال ناموفق" else "Connection failed"
            OFFLINE -> if (isFa) "آفلاین" else "Offline"
            NOT_CHECKED -> if (isFa) "بررسی نشده" else "Not checked"
        }
    }
}

/**
 * Conservative, evidence-based error classification categories.
 */
enum class HealthErrorCategory {
    NONE,
    NO_INTERNET,
    DNS_FAILURE,
    TIMEOUT,
    SSL_ERROR,
    HTTP_401_AUTH,
    HTTP_403_FORBIDDEN_OR_FIREWALL,
    HTTP_404_ENDPOINT,
    HTTP_429_RATE_LIMIT,
    HTTP_5XX_SERVER,
    INVALID_JSON,
    UNEXPECTED_HTML,
    INVALID_CREDENTIALS,
    INSUFFICIENT_PERMISSIONS,
    INCORRECT_STORE_URL,
    CDN_OR_FIREWALL,
    UNKNOWN;

    fun label(language: AppLanguage): String {
        val isFa = language == AppLanguage.FA
        return when (this) {
            NONE -> if (isFa) "بدون خطا" else "None"
            NO_INTERNET -> if (isFa) "عدم اتصال به اینترنت" else "No internet connection"
            DNS_FAILURE -> if (isFa) "خطای DNS دامنه" else "DNS resolution failure"
            TIMEOUT -> if (isFa) "وقفه زمانی اتصال (Timeout)" else "Connection timeout"
            SSL_ERROR -> if (isFa) "خطای گواهینامه SSL/TLS" else "SSL/TLS certificate error"
            HTTP_401_AUTH -> if (isFa) "خطای احراز هویت (HTTP 401)" else "Authentication failure (HTTP 401)"
            HTTP_403_FORBIDDEN_OR_FIREWALL -> if (isFa) "محدودیت دسترسی یا فایروال احتمالی (HTTP 403)" else "Possible permission or firewall restriction (HTTP 403)"
            HTTP_404_ENDPOINT -> if (isFa) "یافت نشدن مسیر API یا پیکربندی (HTTP 404)" else "Endpoint or configuration issue (HTTP 404)"
            HTTP_429_RATE_LIMIT -> if (isFa) "محدودیت تعداد درخواست (HTTP 429)" else "Rate limiting (HTTP 429)"
            HTTP_5XX_SERVER -> if (isFa) "خطای سمت سرور (HTTP 5xx)" else "Server-side error (HTTP 5xx)"
            INVALID_JSON -> if (isFa) "پاسخ JSON نامعتبر" else "Invalid JSON response"
            UNEXPECTED_HTML -> if (isFa) "پاسخ غیرمنتظره HTML" else "Unexpected HTML response"
            INVALID_CREDENTIALS -> if (isFa) "اطلاعات احراز هویت نامعتبر" else "Invalid API credentials"
            INSUFFICIENT_PERMISSIONS -> if (isFa) "احتمال محدودیت مجوز API" else "Possible insufficient API permissions"
            INCORRECT_STORE_URL -> if (isFa) "آدرس فروشگاه نامعتبر" else "Incorrect store URL"
            CDN_OR_FIREWALL -> if (isFa) "تداخل احتمالی CDN یا فایروال" else "Possible CDN or firewall interference"
            UNKNOWN -> if (isFa) "خطای نامشخص" else "Unknown error"
        }
    }
}

enum class CheckState {
    UNKNOWN,
    AVAILABLE,
    UNAVAILABLE,
    LIMITED;

    fun label(language: AppLanguage): String {
        val isFa = language == AppLanguage.FA
        return when (this) {
            UNKNOWN -> if (isFa) "نامشخص" else "Unknown"
            AVAILABLE -> if (isFa) "در دسترس" else "Available"
            UNAVAILABLE -> if (isFa) "ناموفق / در دسترس نیست" else "Unavailable"
            LIMITED -> if (isFa) "محدود (فقط خواندن تأیید شد)" else "Limited (read-only verified)"
        }
    }
}

enum class AuthCheckState {
    UNKNOWN,
    AUTHENTICATED,
    FAILED;

    fun label(language: AppLanguage): String {
        val isFa = language == AppLanguage.FA
        return when (this) {
            UNKNOWN -> if (isFa) "نامشخص" else "Unknown"
            AUTHENTICATED -> if (isFa) "تأیید شده" else "Authenticated"
            FAILED -> if (isFa) "ناموفق" else "Failed"
        }
    }
}

/**
 * Important: A successful read-only diagnostic check NEVER claims write permission is verified.
 */
enum class PermissionCheckState {
    UNKNOWN,
    READ_VERIFIED_WRITE_UNTESTED,
    READ_RESTRICTED,
    ACCESS_DENIED_OR_FIREWALL;

    fun label(language: AppLanguage): String {
        val isFa = language == AppLanguage.FA
        return when (this) {
            UNKNOWN -> if (isFa) "نامشخص" else "Unknown"
            READ_VERIFIED_WRITE_UNTESTED -> if (isFa) "خواندن تأیید شد (نوشتن بررسی نشده)" else "Read verified (write untested)"
            READ_RESTRICTED -> if (isFa) "دسترسی خواندن محدود است" else "Read access restricted"
            ACCESS_DENIED_OR_FIREWALL -> if (isFa) "مجوز ناکافی یا مسدودیت احتمالی فایروال" else "Insufficient permission or possible firewall block"
        }
    }
}

@JsonClass(generateAdapter = true)
data class StoreHealthSnapshot(
    val storeId: String,
    val status: ConnectionHealthStatus = ConnectionHealthStatus.NOT_CHECKED,
    val internetAvailable: Boolean? = null,
    val apiAvailable: CheckState = CheckState.UNKNOWN,
    val authStatus: AuthCheckState = AuthCheckState.UNKNOWN,
    val permissionStatus: PermissionCheckState = PermissionCheckState.UNKNOWN,
    val responseTimeMs: Long? = null,
    val lastApiSuccessAt: Long = 0L,
    val lastSyncSuccessAt: Long = 0L,
    val lastSyncFailureAt: Long = 0L,
    val lastHttpCode: Int? = null,
    val errorCategory: HealthErrorCategory = HealthErrorCategory.NONE,
    val sanitizedErrorFa: String = "",
    val sanitizedErrorEn: String = "",
    val hintFa: String = "",
    val hintEn: String = "",
    val checkedAt: Long = 0L,
    val backgroundSyncState: String = "",
)

/**
 * Classifies [AppError] conservatively into [HealthErrorCategory] and safe troubleshooting hints.
 * Never claims definitive root cause when evidence is ambiguous (e.g., 403 / HTML pages).
 */
object ErrorClassifier {
    data class Classification(
        val status: ConnectionHealthStatus,
        val category: HealthErrorCategory,
        val apiState: CheckState,
        val authState: AuthCheckState,
        val permissionState: PermissionCheckState,
        val messageFa: String,
        val messageEn: String,
        val hintFa: String,
        val hintEn: String,
        val httpCode: Int?,
    )

    fun classify(error: AppError, baseUrl: String = ""): Classification {
        val sanitizedMsgFa = DiagnosticSanitizer.sanitize(error.messageFa)
        val sanitizedMsgEn = DiagnosticSanitizer.sanitize(error.messageEn)
        val sanitizedHintFa = DiagnosticSanitizer.sanitize(error.hintFa)
        val sanitizedHintEn = DiagnosticSanitizer.sanitize(error.hintEn)

        return when (error) {
            is AppError.NoInternet -> Classification(
                status = ConnectionHealthStatus.OFFLINE,
                category = HealthErrorCategory.NO_INTERNET,
                apiState = CheckState.UNKNOWN,
                authState = AuthCheckState.UNKNOWN,
                permissionState = PermissionCheckState.UNKNOWN,
                messageFa = sanitizedMsgFa,
                messageEn = sanitizedMsgEn,
                hintFa = sanitizedHintFa,
                hintEn = sanitizedHintEn,
                httpCode = null,
            )
            is AppError.OfflineBlocked -> Classification(
                status = ConnectionHealthStatus.OFFLINE,
                category = HealthErrorCategory.NO_INTERNET,
                apiState = CheckState.UNKNOWN,
                authState = AuthCheckState.UNKNOWN,
                permissionState = PermissionCheckState.UNKNOWN,
                messageFa = sanitizedMsgFa,
                messageEn = sanitizedMsgEn,
                hintFa = sanitizedHintFa,
                hintEn = sanitizedHintEn,
                httpCode = null,
            )
            is AppError.DnsError -> {
                val urlHint = if (baseUrl.isBlank() || !baseUrl.startsWith("https://")) {
                    HealthErrorCategory.INCORRECT_STORE_URL
                } else {
                    HealthErrorCategory.DNS_FAILURE
                }
                Classification(
                    status = ConnectionHealthStatus.FAILED,
                    category = urlHint,
                    apiState = CheckState.UNAVAILABLE,
                    authState = AuthCheckState.UNKNOWN,
                    permissionState = PermissionCheckState.UNKNOWN,
                    messageFa = sanitizedMsgFa,
                    messageEn = sanitizedMsgEn,
                    hintFa = "املای دامنه فروشگاه، DNS و وضعیت سرویس هاست را بررسی کنید. همچنین ممکن است فیلترشکن یا شبکه محلی مانع دسترسی شده باشد.",
                    hintEn = "Verify the store URL spelling, DNS configuration, and hosting availability. Local network or VPN rules may also interfere.",
                    httpCode = null,
                )
            }
            is AppError.Timeout -> Classification(
                status = ConnectionHealthStatus.FAILED,
                category = HealthErrorCategory.TIMEOUT,
                apiState = CheckState.UNAVAILABLE,
                authState = AuthCheckState.UNKNOWN,
                permissionState = PermissionCheckState.UNKNOWN,
                messageFa = sanitizedMsgFa,
                messageEn = sanitizedMsgEn,
                hintFa = "پاسخ‌دهی هاست وردپرس، ترافیک سرور یا کیفیت اتصال اینترنت را بررسی کرده و مجدداً تلاش کنید.",
                hintEn = "Check WordPress host responsiveness, server load, or network quality and retry.",
                httpCode = null,
            )
            is AppError.SslError -> Classification(
                status = ConnectionHealthStatus.FAILED,
                category = HealthErrorCategory.SSL_ERROR,
                apiState = CheckState.UNAVAILABLE,
                authState = AuthCheckState.UNKNOWN,
                permissionState = PermissionCheckState.UNKNOWN,
                messageFa = sanitizedMsgFa,
                messageEn = sanitizedMsgEn,
                hintFa = "تاریخ انقضا و زنجیره گواهینامه SSL/TLS دامنه را بررسی کنید. برنامه به‌دلایل امنیتی اعتبارسنجی SSL را غیرفعال نمی‌کند.",
                hintEn = "Check the domain SSL/TLS certificate chain and expiration date. WooManager never disables SSL verification.",
                httpCode = null,
            )
            is AppError.InvalidJson -> Classification(
                status = ConnectionHealthStatus.FAILED,
                category = HealthErrorCategory.INVALID_JSON,
                apiState = CheckState.UNAVAILABLE,
                authState = AuthCheckState.UNKNOWN,
                permissionState = PermissionCheckState.UNKNOWN,
                messageFa = sanitizedMsgFa,
                messageEn = sanitizedMsgEn,
                hintFa = "ممکن است خطاهای PHP یا خروجی اضافی یک افزونه وردپرس ساختار JSON پاسخ REST API را مختل کرده باشد.",
                hintEn = "PHP notices/warnings or plugin output may be corrupting the REST API JSON response.",
                httpCode = error.httpCode,
            )
            is AppError.Http -> {
                val code = error.httpCode
                when {
                    error.htmlDetected -> Classification(
                        status = ConnectionHealthStatus.FAILED,
                        category = if (code == 403 || code == 503) HealthErrorCategory.CDN_OR_FIREWALL else HealthErrorCategory.UNEXPECTED_HTML,
                        apiState = CheckState.UNAVAILABLE,
                        authState = AuthCheckState.UNKNOWN,
                        permissionState = PermissionCheckState.UNKNOWN,
                        messageFa = sanitizedMsgFa,
                        messageEn = sanitizedMsgEn,
                        hintFa = "سرور به‌جای JSON صفحه HTML برگرداند. این حالت می‌تواند ناشی از صفحه خطای وردپرس، تغییر مسیر، CDN (مثل Cloudflare) یا فایروال (مثل ModSecurity/Wordfence) باشد.",
                        hintEn = "The server returned HTML instead of JSON. This may be caused by a WordPress error page, redirect, CDN (e.g., Cloudflare), or firewall (e.g., ModSecurity/Wordfence).",
                        httpCode = code,
                    )
                    code == 401 -> Classification(
                        status = ConnectionHealthStatus.AUTH_REQUIRED,
                        category = HealthErrorCategory.HTTP_401_AUTH,
                        apiState = CheckState.AVAILABLE,
                        authState = AuthCheckState.FAILED,
                        permissionState = PermissionCheckState.UNKNOWN,
                        messageFa = sanitizedMsgFa,
                        messageEn = sanitizedMsgEn,
                        hintFa = "کلیدهای Consumer Key/Secret را در تنظیمات فروشگاه بررسی کنید. همچنین ممکن است سرور هدر Authorization را حذف کند.",
                        hintEn = "Verify your Consumer Key/Secret in store settings. Some server setups may also strip the Authorization header.",
                        httpCode = code,
                    )
                    code == 403 -> Classification(
                        status = ConnectionHealthStatus.LIMITED,
                        category = HealthErrorCategory.HTTP_403_FORBIDDEN_OR_FIREWALL,
                        apiState = CheckState.LIMITED,
                        authState = AuthCheckState.UNKNOWN,
                        permissionState = PermissionCheckState.ACCESS_DENIED_OR_FIREWALL,
                        messageFa = sanitizedMsgFa,
                        messageEn = sanitizedMsgEn,
                        hintFa = "خطای ۴۰۳ می‌تواند ناشی از محدودیت مجوز کلید API یا مسدودیت احتمالی توسط فایروال/CDN باشد (قطعاً قابل تفکیک نیست). مجوز کلید در ووکامرس و لاگ‌های امنیتی سرور را بررسی کنید.",
                        hintEn = "HTTP 403 may indicate insufficient API key permissions or a possible firewall/CDN restriction (cannot be determined definitively). Check key permissions and server security logs.",
                        httpCode = code,
                    )
                    code == 404 -> Classification(
                        status = ConnectionHealthStatus.FAILED,
                        category = HealthErrorCategory.HTTP_404_ENDPOINT,
                        apiState = CheckState.UNAVAILABLE,
                        authState = AuthCheckState.UNKNOWN,
                        permissionState = PermissionCheckState.UNKNOWN,
                        messageFa = sanitizedMsgFa,
                        messageEn = sanitizedMsgEn,
                        hintFa = "آدرس فروشگاه، فعال بودن WooCommerce REST API و ساختار پیوندهای یکتا (Permalinks) در وردپرس را بررسی کنید (نباید روی ساده/Plain باشد).",
                        hintEn = "Check the store URL, verify WooCommerce REST API is enabled, and ensure WordPress Permalinks are not set to Plain.",
                        httpCode = code,
                    )
                    code == 429 -> Classification(
                        status = ConnectionHealthStatus.LIMITED,
                        category = HealthErrorCategory.HTTP_429_RATE_LIMIT,
                        apiState = CheckState.LIMITED,
                        authState = AuthCheckState.UNKNOWN,
                        permissionState = PermissionCheckState.UNKNOWN,
                        messageFa = sanitizedMsgFa,
                        messageEn = sanitizedMsgEn,
                        hintFa = "تعداد درخواست‌ها به‌صورت موقت محدود شده است. چند لحظه صبر کنید و دوباره امتحان کنید.",
                        hintEn = "Requests are temporarily rate-limited by the server or CDN. Wait briefly before retrying.",
                        httpCode = code,
                    )
                    code != null && code in 500..599 -> Classification(
                        status = ConnectionHealthStatus.FAILED,
                        category = HealthErrorCategory.HTTP_5XX_SERVER,
                        apiState = CheckState.UNAVAILABLE,
                        authState = AuthCheckState.UNKNOWN,
                        permissionState = PermissionCheckState.UNKNOWN,
                        messageFa = sanitizedMsgFa,
                        messageEn = sanitizedMsgEn,
                        hintFa = "مشکل احتمالی در سرور فروشگاه یا PHP رخ داده است. وضعیت هاست و لاگ خطای سرور را بررسی کنید.",
                        hintEn = "A server-side or PHP issue occurred on the store host. Review hosting status and PHP error logs.",
                        httpCode = code,
                    )
                    else -> Classification(
                        status = ConnectionHealthStatus.FAILED,
                        category = HealthErrorCategory.UNKNOWN,
                        apiState = CheckState.UNAVAILABLE,
                        authState = AuthCheckState.UNKNOWN,
                        permissionState = PermissionCheckState.UNKNOWN,
                        messageFa = sanitizedMsgFa,
                        messageEn = sanitizedMsgEn,
                        hintFa = sanitizedHintFa,
                        hintEn = sanitizedHintEn,
                        httpCode = code,
                    )
                }
            }
            is AppError.Unknown -> Classification(
                status = ConnectionHealthStatus.FAILED,
                category = HealthErrorCategory.UNKNOWN,
                apiState = CheckState.UNAVAILABLE,
                authState = AuthCheckState.UNKNOWN,
                permissionState = PermissionCheckState.UNKNOWN,
                messageFa = sanitizedMsgFa,
                messageEn = sanitizedMsgEn,
                hintFa = sanitizedHintFa,
                hintEn = sanitizedHintEn,
                httpCode = error.httpCode,
            )
        }
    }
}

/**
 * Strips credentials, API keys, tokens, headers, and potential customer PII from any diagnostic string.
 */
object DiagnosticSanitizer {
    private val secretPatterns = listOf(
        Regex("ck_[a-zA-Z0-9_]{6,}", RegexOption.IGNORE_CASE) to "[REDACTED_KEY]",
        Regex("cs_[a-zA-Z0-9_]{6,}", RegexOption.IGNORE_CASE) to "[REDACTED_SECRET]",
        Regex("Basic\\s+[A-Za-z0-9+/=]{6,}", RegexOption.IGNORE_CASE) to "Basic [REDACTED]",
        Regex("Bearer\\s+[A-Za-z0-9._\\-]{6,}", RegexOption.IGNORE_CASE) to "Bearer [REDACTED]",
        Regex("(consumer_key|consumer_secret|password|app_password|authorization|token)=[^&\\s]+", RegexOption.IGNORE_CASE) to "$1=[REDACTED]",
        Regex("[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}") to "[REDACTED_EMAIL]",
    )

    fun sanitize(raw: String): String {
        if (raw.isBlank()) return ""
        var result = raw.trim()
        for ((regex, replacement) in secretPatterns) {
            result = regex.replace(result, replacement)
        }
        return result.take(280)
    }

    fun extractDomain(baseUrl: String): String {
        val cleaned = baseUrl.trim()
        val uri = runCatching { URI(cleaned) }.getOrNull()
        val host = uri?.host
        return if (!host.isNullOrBlank()) host else cleaned.substringBefore('?').substringBefore('#').take(100)
    }
}

/**
 * Builds a shareable/copyable diagnostic report guaranteed to contain zero secrets or PII.
 */
object DiagnosticReportBuilder {
    fun build(
        snapshot: StoreHealthSnapshot,
        storeBaseUrl: String,
        appVersion: String,
        androidVersion: String,
        notificationPermissionGranted: Boolean?,
        workManagerStatus: String,
        calendarType: CalendarType,
        language: AppLanguage,
        nowMillis: Long = System.currentTimeMillis(),
    ): String {
        val isFa = language == AppLanguage.FA
        val domain = DiagnosticSanitizer.extractDomain(storeBaseUrl)
        val ts = JalaliCalendar.formatTimestamp(nowMillis, calendarType = calendarType, language = AppLanguage.EN)
        val lastSync = if (snapshot.lastSyncSuccessAt > 0L) {
            JalaliCalendar.formatTimestamp(snapshot.lastSyncSuccessAt, calendarType = calendarType, language = AppLanguage.EN)
        } else {
            if (isFa) "نامشخص / انجام نشده" else "Unknown / Never"
        }
        val duration = snapshot.responseTimeMs?.let { "${it} ms" } ?: if (isFa) "نامشخص" else "Unknown"
        val httpCode = snapshot.lastHttpCode?.toString() ?: if (isFa) "نامشخص" else "N/A"
        val notifStatus = when (notificationPermissionGranted) {
            true -> if (isFa) "اعطا شده" else "Granted"
            false -> if (isFa) "اعطا نشده" else "Not granted"
            null -> if (isFa) "نامشخص" else "Unknown"
        }
        val errorSummary = DiagnosticSanitizer.sanitize(
            if (isFa) snapshot.sanitizedErrorFa else snapshot.sanitizedErrorEn
        ).ifBlank { if (isFa) "ندارد" else "None" }

        val lines = listOf(
            "WooManager Diagnostic Report",
            "----------------------------",
            "App Version: $appVersion",
            "Android Version: $androidVersion",
            "Timestamp: $ts",
            "Store Domain: $domain",
            "Connection Status: ${snapshot.status.name} (${snapshot.status.label(AppLanguage.EN)})",
            "HTTP Status: $httpCode",
            "Error Category: ${snapshot.errorCategory.name}",
            "Error Detail: $errorSummary",
            "Response Duration: $duration",
            "Last Successful Sync: $lastSync",
            "Notification Permission: $notifStatus",
            "Background Sync Status: ${DiagnosticSanitizer.sanitize(workManagerStatus).ifBlank { "Unknown" }}",
        )
        return lines.joinToString("\n") { line -> DiagnosticSanitizer.sanitize(line) }
    }

    fun formatDuration(ms: Long?, language: AppLanguage): String {
        val isFa = language == AppLanguage.FA
        if (ms == null || ms < 0L) return if (isFa) "نامشخص" else "Unknown"
        return if (isFa) "${PersianNumbers.toPersian(ms.toString())} میلی‌ثانیه" else "$ms ms"
    }
}

/**
 * Lightweight, non-sensitive persistence store for per-store connection health snapshots.
 * Never stores API keys, secrets, authorization headers, or customer data.
 */
class StoreHealthStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val adapter = moshi.adapter(StoreHealthSnapshot::class.java)

    fun get(storeId: String): StoreHealthSnapshot {
        if (storeId.isBlank()) return StoreHealthSnapshot(storeId = "")
        val raw = prefs.getString(keyFor(storeId), null)
            ?: return StoreHealthSnapshot(storeId = storeId)
        return runCatching { adapter.fromJson(raw) }.getOrNull()
            ?: StoreHealthSnapshot(storeId = storeId)
    }

    fun save(snapshot: StoreHealthSnapshot) {
        if (snapshot.storeId.isBlank()) return
        val sanitized = snapshot.copy(
            sanitizedErrorFa = DiagnosticSanitizer.sanitize(snapshot.sanitizedErrorFa),
            sanitizedErrorEn = DiagnosticSanitizer.sanitize(snapshot.sanitizedErrorEn),
            hintFa = DiagnosticSanitizer.sanitize(snapshot.hintFa),
            hintEn = DiagnosticSanitizer.sanitize(snapshot.hintEn),
        )
        prefs.edit { putString(keyFor(sanitized.storeId), adapter.toJson(sanitized)) }
    }

    fun recordApiSuccess(storeId: String, responseTimeMs: Long? = null, timestamp: Long = System.currentTimeMillis()) {
        val current = get(storeId)
        save(
            current.copy(
                lastApiSuccessAt = maxOf(current.lastApiSuccessAt, timestamp),
                responseTimeMs = responseTimeMs ?: current.responseTimeMs,
                internetAvailable = true,
                apiAvailable = if (current.apiAvailable == CheckState.UNKNOWN) CheckState.AVAILABLE else current.apiAvailable,
            )
        )
    }

    fun recordSyncSuccess(storeId: String, timestamp: Long = System.currentTimeMillis()) {
        val current = get(storeId)
        save(
            current.copy(
                lastSyncSuccessAt = maxOf(current.lastSyncSuccessAt, timestamp),
                lastApiSuccessAt = maxOf(current.lastApiSuccessAt, timestamp),
                internetAvailable = true,
                apiAvailable = CheckState.AVAILABLE,
                authStatus = AuthCheckState.AUTHENTICATED,
                status = if (current.status == ConnectionHealthStatus.LIMITED) ConnectionHealthStatus.LIMITED else ConnectionHealthStatus.HEALTHY,
                errorCategory = if (current.status == ConnectionHealthStatus.LIMITED) current.errorCategory else HealthErrorCategory.NONE,
                sanitizedErrorFa = if (current.status == ConnectionHealthStatus.LIMITED) current.sanitizedErrorFa else "",
                sanitizedErrorEn = if (current.status == ConnectionHealthStatus.LIMITED) current.sanitizedErrorEn else "",
            )
        )
    }

    fun recordSyncFailure(storeId: String, error: AppError, baseUrl: String, timestamp: Long = System.currentTimeMillis()) {
        val current = get(storeId)
        val c = ErrorClassifier.classify(error, baseUrl)
        save(
            current.copy(
                status = c.status,
                internetAvailable = if (c.category == HealthErrorCategory.NO_INTERNET) false else current.internetAvailable,
                apiAvailable = c.apiState,
                authStatus = c.authState,
                permissionStatus = if (c.permissionState != PermissionCheckState.UNKNOWN) c.permissionState else current.permissionStatus,
                lastSyncFailureAt = maxOf(current.lastSyncFailureAt, timestamp),
                lastHttpCode = c.httpCode,
                errorCategory = c.category,
                sanitizedErrorFa = c.messageFa,
                sanitizedErrorEn = c.messageEn,
                hintFa = c.hintFa,
                hintEn = c.hintEn,
                checkedAt = timestamp,
            )
        )
    }

    fun delete(storeId: String) {
        if (storeId.isBlank()) return
        prefs.edit { remove(keyFor(storeId)) }
    }

    fun clearAll() {
        prefs.edit { clear() }
    }

    private fun keyFor(storeId: String): String = "health_$storeId"

    companion object {
        private const val PREFS_NAME = "woomanager_store_health"
    }
}
