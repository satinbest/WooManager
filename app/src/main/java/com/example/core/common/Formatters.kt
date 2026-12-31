package com.example.core.common

import com.example.core.localization.AppLanguage
import com.example.core.localization.PersianNumbers
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * Currency formatting and explicit IRR <-> Toman (IRT) conversion strictly controlled
 * by the store's actual currency code and user preference.
 */
object CurrencyFormatter {
    private val decimalFormatSymbols = DecimalFormatSymbols(Locale.US).apply {
        groupingSeparator = ','
        decimalSeparator = '.'
    }

    fun format(
        amount: BigDecimal,
        storeCurrencyCode: String,
        convertIrrToToman: Boolean,
        language: AppLanguage,
        showSymbol: Boolean = true,
    ): String {
        val code = storeCurrencyCode.uppercase(Locale.US).ifBlank { "IRR" }
        val isIrr = code == "IRR"
        val isIrt = code == "IRT"
        val convertedAmount = if (isIrr && convertIrrToToman) {
            amount.divide(BigDecimal.TEN, 0, RoundingMode.HALF_UP)
        } else {
            amount
        }

        val scale = when {
            isIrr || isIrt -> 0
            convertedAmount.stripTrailingZeros().scale() <= 0 -> 0
            else -> 2
        }

        val pattern = if (scale == 0) "#,##0" else "#,##0.00"
        val formattedNumber = DecimalFormat(pattern, decimalFormatSymbols).format(
            convertedAmount.setScale(scale, RoundingMode.HALF_UP)
        )
        val localizedNumber = PersianNumbers.formatDigits(formattedNumber, language == AppLanguage.FA)

        if (!showSymbol) return localizedNumber

        val unit = when {
            isIrt || (isIrr && convertIrrToToman) -> if (language == AppLanguage.FA) "تومان" else "IRT"
            isIrr -> if (language == AppLanguage.FA) "ریال" else "IRR"
            code == "USD" -> "$"
            code == "EUR" -> "€"
            code == "GBP" -> "£"
            code == "AED" -> if (language == AppLanguage.FA) "درهم" else "AED"
            code == "TRY" -> "₺"
            else -> code
        }

        return if (code in setOf("USD", "EUR", "GBP", "TRY") && language == AppLanguage.EN) {
            "$unit$localizedNumber"
        } else {
            "$localizedNumber $unit"
        }
    }

    fun formatRaw(
        amountRaw: String?,
        storeCurrencyCode: String,
        convertIrrToToman: Boolean,
        language: AppLanguage,
    ): String = format(
        amount = parseAmount(amountRaw),
        storeCurrencyCode = storeCurrencyCode,
        convertIrrToToman = convertIrrToToman,
        language = language,
    )

    fun parseAmount(raw: String?): BigDecimal {
        if (raw.isNullOrBlank()) return BigDecimal.ZERO
        val cleaned = buildString(raw.length) {
            for (ch in raw) {
                when (ch) {
                    ',' , '٬' -> Unit
                    '٫' -> append('.')
                    in '۰'..'۹' -> append('0' + (ch - '۰'))
                    in '٠'..'٩' -> append('0' + (ch - '٠'))
                    else -> append(ch)
                }
            }
        }.trim()
        return cleaned.toBigDecimalOrNull() ?: BigDecimal.ZERO
    }
}

object UrlValidator {
    data class ValidationResult(
        val isValid: Boolean,
        val normalizedBaseUrl: String = "",
        val errorMessageFa: String = "",
        val errorMessageEn: String = "",
    )

    fun normalizeStoreUrl(rawInput: String): ValidationResult {
        var cleaned = rawInput.trim()
        if (cleaned.isEmpty()) {
            return ValidationResult(
                isValid = false,
                errorMessageFa = "آدرس فروشگاه نمی‌تواند خالی باشد.",
                errorMessageEn = "Store URL cannot be empty.",
            )
        }
        // Reject explicit insecure HTTP schemes
        if (cleaned.startsWith("http://", ignoreCase = true)) {
            return ValidationResult(
                isValid = false,
                errorMessageFa = "برای امنیت کلیدهای API، استفاده از HTTPS الزامی است. آدرس را با https:// وارد کنید.",
                errorMessageEn = "HTTPS is required to protect your API keys. Please use https://",
            )
        }
        if (!cleaned.startsWith("https://", ignoreCase = true)) {
            cleaned = "https://$cleaned"
        }
        // Remove trailing wp-json paths if user pasted them directly
        cleaned = cleaned.replace(Regex("/wp-json.*$", RegexOption.IGNORE_CASE), "")
        cleaned = cleaned.trimEnd('/')

        val uri = runCatching { java.net.URI(cleaned) }.getOrNull()
        val host = uri?.host
        if (uri == null || host.isNullOrBlank() || !host.contains(".")) {
            return ValidationResult(
                isValid = false,
                errorMessageFa = "ساختار آدرس فروشگاه معتبر نیست. مثال: https://myshop.com",
                errorMessageEn = "Invalid store URL format. Example: https://myshop.com",
            )
        }
        if (uri.scheme?.equals("https", ignoreCase = true) != true) {
            return ValidationResult(
                isValid = false,
                errorMessageFa = "تنها پروتکل امن HTTPS پشتیبانی می‌شود.",
                errorMessageEn = "Only HTTPS protocol is supported.",
            )
        }
        if (host.equals("localhost", ignoreCase = true) || host.startsWith("127.") || host.startsWith("10.")) {
            return ValidationResult(
                isValid = false,
                errorMessageFa = "آدرس داخلی/محلی برای اتصال امن مجاز نیست.",
                errorMessageEn = "Local/private host addresses are not allowed.",
            )
        }
        return ValidationResult(
            isValid = true,
            normalizedBaseUrl = "$cleaned/",
        )
    }

    fun isSameOrigin(originBaseUrl: String, targetUrl: String): Boolean {
        val origin = runCatching { java.net.URI(originBaseUrl) }.getOrNull() ?: return false
        val target = runCatching { java.net.URI(targetUrl) }.getOrNull() ?: return false
        val originPort = if (origin.port == -1) 443 else origin.port
        val targetPort = if (target.port == -1) 443 else target.port
        return origin.scheme.equals(target.scheme, ignoreCase = true) &&
            origin.host.equals(target.host, ignoreCase = true) &&
            originPort == targetPort
    }
}
