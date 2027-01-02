package com.example.core.common

import com.example.core.localization.AppLanguage
import com.example.core.localization.PersianNumbers

sealed class AppError(
    val messageFa: String,
    val messageEn: String,
    val hintFa: String = "",
    val hintEn: String = "",
    val httpCode: Int? = null,
    val isRetryable: Boolean = false,
) {
    fun message(language: AppLanguage): String = if (language == AppLanguage.FA) messageFa else messageEn
    fun hint(language: AppLanguage): String = if (language == AppLanguage.FA) hintFa else hintEn

    class NoInternet : AppError(
        messageFa = "اتصال اینترنت برقرار نیست.",
        messageEn = "No internet connection.",
        hintFa = "لطفاً اتصال وای‌فای یا اینترنت همراه خود را بررسی کنید.",
        hintEn = "Please check your Wi-Fi or mobile data connection.",
        isRetryable = true,
    )

    class Timeout(isRead: Boolean) : AppError(
        messageFa = if (isRead) "پاسخ از سرور فروشگاه بیش از حد طول کشید." else "زمان برقراری اتصال با سرور فروشگاه به پایان رسید.",
        messageEn = if (isRead) "Store server took too long to respond." else "Connection to the store server timed out.",
        hintFa = "سرعت اینترنت یا پاسخ‌دهی هاست وردپرس را بررسی کنید و دوباره تلاش کنید.",
        hintEn = "Check your internet or WordPress host responsiveness and retry.",
        isRetryable = true,
    )

    class DnsError : AppError(
        messageFa = "دامنه فروشگاه پیدا نشد.",
        messageEn = "Store domain could not be resolved.",
        hintFa = "املای آدرس فروشگاه و تنظیمات DNS را بررسی کنید.",
        hintEn = "Verify your store URL spelling and DNS settings.",
        isRetryable = false,
    )

    class SslError : AppError(
        messageFa = "گواهینامه امنیتی SSL فروشگاه معتبر نیست.",
        messageEn = "The store's SSL security certificate is invalid.",
        hintFa = "اپلیکیشن به دلایل امنیتی به گواهینامه‌های نامعتبر یا منقضی متصل نمی‌شود.",
        hintEn = "For security reasons, invalid or expired certificates are rejected.",
        isRetryable = false,
    )

    class Http(
        code: Int,
        serverMessage: String? = null,
        val htmlDetected: Boolean = false,
        val retryAfterSeconds: Long? = null,
    ) : AppError(
        messageFa = when {
            htmlDetected -> "سرور به‌جای JSON پاسخ HTML برگرداند."
            code == 400 -> "درخواست ارسالی نامعتبر است (خطای ۴۰۰)."
            code == 401 -> "کلید یا رمز API نامعتبر است یا دسترسی غیرمجاز است (۴۰۱)."
            code == 403 -> "دسترسی رد شد (۴۰۳). ممکن است کلید فقط Read باشد یا فایروال سرور درخواست را مسدود کرده باشد."
            code == 404 -> "مسیر REST API ووکامرس پیدا نشد (۴۰۴)."
            code == 429 -> "تعداد درخواست‌ها بیش از حد مجاز است (۴۲۹)."
            code in 500..504 -> "خطای داخلی یا موقت سرور فروشگاه ($code)."
            else -> "خطای سرور فروشگاه ($code)"
        } + (if (!serverMessage.isNullOrBlank()) "\n$serverMessage" else ""),
        messageEn = when {
            htmlDetected -> "Server returned HTML instead of JSON."
            code == 400 -> "Bad request (HTTP 400)."
            code == 401 -> "Invalid API credentials or unauthorized (HTTP 401)."
            code == 403 -> "Access forbidden (HTTP 403). Key may lack write permission or firewall/ModSecurity blocked the request."
            code == 404 -> "WooCommerce REST API endpoint not found (HTTP 404)."
            code == 429 -> "Too many requests (HTTP 429)."
            code in 500..504 -> "Store server error (HTTP $code)."
            else -> "Store server error (HTTP $code)"
        } + (if (!serverMessage.isNullOrBlank()) "\n$serverMessage" else ""),
        hintFa = when {
            htmlDetected -> "ممکن است افزونه‌های امنیتی، Cloudflare، ModSecurity یا صفحه خطای وردپرس پاسخ API را مسدود کرده باشند."
            code == 401 -> "مطمئن شوید کلید با ck_ و رمز با cs_ شروع می‌شوند و هاست هدر Authorization را حذف نمی‌کند."
            code == 403 -> "در ووکامرس مجوز کلید را روی Read/Write قرار دهید و قوانین ModSecurity/Wordfence را بررسی کنید."
            code == 404 -> "ساختار پیوندهای یکتا (Permalinks) وردپرس را بررسی کنید و مطمئن شوید روی ساده (Plain) نباشد."
            code == 429 -> if (retryAfterSeconds != null && retryAfterSeconds > 0L) {
                "حداقل ${PersianNumbers.toPersian(retryAfterSeconds.toString())} ثانیه صبر کنید و دوباره تلاش کنید."
            } else {
                "چند لحظه صبر کنید و سپس دوباره تلاش کنید."
            }
            code in 500..504 -> if (code == 503 && retryAfterSeconds != null && retryAfterSeconds > 0L) {
                "سرور موقتاً در دسترس نیست؛ حدود ${PersianNumbers.toPersian(retryAfterSeconds.toString())} ثانیه دیگر تلاش کنید."
            } else {
                "گزارش خطای سرور (PHP Error Log) یا وضعیت هاست را بررسی کنید."
            }
            else -> ""
        },
        hintEn = when {
            htmlDetected -> "A security plugin, Cloudflare, ModSecurity, or WordPress error page may be intercepting REST API requests."
            code == 401 -> "Ensure the key starts with ck_ and secret with cs_, and verify your host passes Authorization headers."
            code == 403 -> "Check Read/Write key permissions in WooCommerce and review ModSecurity/Wordfence firewall rules."
            code == 404 -> "Verify WordPress Permalinks are not set to Plain and WooCommerce REST API is enabled."
            code == 429 -> if (retryAfterSeconds != null && retryAfterSeconds > 0L) {
                "Wait at least $retryAfterSeconds seconds before retrying."
            } else {
                "Wait a moment before retrying."
            }
            code in 500..504 -> if (code == 503 && retryAfterSeconds != null && retryAfterSeconds > 0L) {
                "Server temporarily unavailable; retry in about $retryAfterSeconds seconds."
            } else {
                "Check server PHP error logs or hosting availability."
            }
            else -> ""
        },
        httpCode = code,
        isRetryable = code in setOf(429, 502, 503, 504),
    )

    class InvalidJson : AppError(
        messageFa = "ساختار پاسخ دریافت‌شده از فروشگاه نامعتبر است.",
        messageEn = "Invalid JSON response received from the store.",
        hintFa = "ممکن است خطاهای PHP یا تداخل افزونه‌ای خروجی JSON را خراب کرده باشد.",
        hintEn = "PHP warnings or plugin output may be corrupting the REST API JSON.",
    )

    class OfflineBlocked : AppError(
        messageFa = "این عملیات حساس در حالت آفلاین امکان‌پذیر نیست.",
        messageEn = "This sensitive operation is blocked while offline.",
        hintFa = "لطفاً اتصال اینترنت را برقرار کرده و دوباره تلاش کنید.",
        hintEn = "Please reconnect to the internet and try again.",
    )

    class Unknown(detail: String) : AppError(
        messageFa = "خطای غیرمنتظره در ارتباط با فروشگاه: $detail",
        messageEn = "Unexpected error communicating with store: $detail",
    )
}

sealed interface AppResult<out T> {
    data class Success<T>(
        val data: T,
        val totalItems: Int = 0,
        val totalPages: Int = 1,
        val hasTotalPagesHeader: Boolean = false,
    ) : AppResult<T>
    data class Error(val error: AppError) : AppResult<Nothing>
}
