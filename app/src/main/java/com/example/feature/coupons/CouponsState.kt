package com.example.feature.coupons

import com.example.domain.model.Coupon
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit
import java.util.concurrent.atomic.AtomicBoolean

data class CouponFormState(
    val code: String = "",
    val discountType: String = "percent",
    val amount: String = "",
    val description: String = "",
    val dateExpires: String = "",
    val usageLimit: String = "",
    val usageLimitPerUser: String = "",
    val minimumAmount: String = "",
    val maximumAmount: String = "",
) {
    companion object {
        fun fromCoupon(coupon: Coupon?): CouponFormState = if (coupon == null) {
            CouponFormState()
        } else {
            CouponFormState(
                code = coupon.code,
                discountType = coupon.discountType.ifBlank { "percent" },
                amount = coupon.amount,
                description = coupon.description,
                dateExpires = coupon.dateExpires?.take(10).orEmpty(),
                usageLimit = coupon.usageLimit?.toString().orEmpty(),
                usageLimitPerUser = coupon.usageLimitPerUser?.toString().orEmpty(),
                minimumAmount = coupon.minimumAmount,
                maximumAmount = coupon.maximumAmount,
            )
        }
    }
}

data class CouponValidationErrors(
    val codeErrorFa: String? = null,
    val codeErrorEn: String? = null,
    val amountErrorFa: String? = null,
    val amountErrorEn: String? = null,
    val expiryErrorFa: String? = null,
    val expiryErrorEn: String? = null,
    val usageLimitErrorFa: String? = null,
    val usageLimitErrorEn: String? = null,
    val perUserLimitErrorFa: String? = null,
    val perUserLimitErrorEn: String? = null,
    val minAmountErrorFa: String? = null,
    val minAmountErrorEn: String? = null,
    val maxAmountErrorFa: String? = null,
    val maxAmountErrorEn: String? = null,
) {
    val hasErrors: Boolean
        get() = listOf(
            codeErrorEn,
            amountErrorEn,
            expiryErrorEn,
            usageLimitErrorEn,
            perUserLimitErrorEn,
            minAmountErrorEn,
            maxAmountErrorEn,
        ).any { it != null }
}

enum class CouponExpiryState {
    NONE,
    ACTIVE,
    EXPIRING_SOON,
    EXPIRED,
    UNKNOWN,
}

/**
 * Synchronous single-flight submission guard preventing duplicate create/update/delete calls.
 */
class CouponSubmissionGate {
    private val inFlight = AtomicBoolean(false)

    val isBusy: Boolean get() = inFlight.get()

    fun tryAcquire(): Boolean = inFlight.compareAndSet(false, true)

    fun release() {
        inFlight.set(false)
    }

    suspend fun <T> runExclusive(block: suspend () -> T): T? {
        if (!tryAcquire()) return null
        return try {
            block()
        } finally {
            release()
        }
    }
}

object CouponsStateMath {
    val supportedDiscountTypes = listOf("percent", "fixed_cart", "fixed_product")
    private val dateRegex = Regex("^\\d{4}-\\d{2}-\\d{2}$")
    private val hundred = BigDecimal("100")

    fun normalizeDigits(raw: String): String = buildString(raw.length) {
        for (ch in raw) {
            when (ch) {
                in '۰'..'۹' -> append('0' + (ch - '۰'))
                in '٠'..'٩' -> append('0' + (ch - '٠'))
                '٫' -> append('.')
                else -> append(ch)
            }
        }
    }

    private fun parseDecimal(raw: String): BigDecimal? {
        val cleaned = normalizeDigits(raw.trim())
        if (cleaned.isEmpty()) return null
        return cleaned.toBigDecimalOrNull()
    }

    private fun parseInt(raw: String): Int? {
        val cleaned = normalizeDigits(raw.trim())
        if (cleaned.isEmpty()) return null
        return cleaned.toIntOrNull()
    }

    fun validateForm(form: CouponFormState): CouponValidationErrors {
        val codeTrim = form.code.trim()
        val codeErrFa = if (codeTrim.isEmpty()) "کد تخفیف الزامی است." else null
        val codeErrEn = if (codeTrim.isEmpty()) "Coupon code is required." else null

        val amountTrim = form.amount.trim()
        val amountParsed = parseDecimal(amountTrim)
        val (amountErrFa, amountErrEn) = when {
            amountTrim.isEmpty() -> "مقدار تخفیف الزامی است." to "Discount amount is required."
            amountParsed == null -> "مقدار تخفیف باید یک عدد معتبر باشد." to "Enter a valid numeric amount."
            amountParsed < BigDecimal.ZERO -> "مقدار تخفیف نمی‌تواند منفی باشد." to "Discount amount cannot be negative."
            form.discountType == "percent" && amountParsed > hundred ->
                "درصد تخفیف نمی‌تواند بیشتر از ۱۰۰ باشد." to "Percentage cannot exceed 100."
            else -> null to null
        }

        val expiryTrim = normalizeDigits(form.dateExpires.trim())
        val (expiryErrFa, expiryErrEn) = if (expiryTrim.isNotEmpty()) {
            val parsed = if (dateRegex.matches(expiryTrim)) {
                try {
                    LocalDate.parse(expiryTrim)
                } catch (_: DateTimeParseException) {
                    null
                }
            } else {
                null
            }
            if (parsed == null) {
                "تاریخ را با قالب YYYY-MM-DD معتبر وارد کنید." to "Use a valid YYYY-MM-DD date."
            } else {
                null to null
            }
        } else {
            null to null
        }

        val usageTrim = form.usageLimit.trim()
        val usageParsed = parseInt(usageTrim)
        val (usageErrFa, usageErrEn) = when {
            usageTrim.isEmpty() -> null to null
            usageParsed == null -> "عدد صحیح معتبر وارد کنید." to "Enter a valid whole number."
            usageParsed < 0 -> "محدودیت استفاده نمی‌تواند منفی باشد." to "Usage limit cannot be negative."
            else -> null to null
        }

        val perUserTrim = form.usageLimitPerUser.trim()
        val perUserParsed = parseInt(perUserTrim)
        val (perUserErrFa, perUserErrEn) = when {
            perUserTrim.isEmpty() -> null to null
            perUserParsed == null -> "عدد صحیح معتبر وارد کنید." to "Enter a valid whole number."
            perUserParsed < 0 -> "محدودیت هر مشتری نمی‌تواند منفی باشد." to "Per-customer limit cannot be negative."
            else -> null to null
        }

        val minTrim = form.minimumAmount.trim()
        val minParsed = parseDecimal(minTrim)
        var (minErrFa, minErrEn) = when {
            minTrim.isEmpty() -> null to null
            minParsed == null -> "مبلغ حداقل خرید نامعتبر است." to "Enter a valid minimum amount."
            minParsed < BigDecimal.ZERO -> "حداقل خرید نمی‌تواند منفی باشد." to "Minimum spend cannot be negative."
            else -> null to null
        }

        val maxTrim = form.maximumAmount.trim()
        val maxParsed = parseDecimal(maxTrim)
        var (maxErrFa, maxErrEn) = when {
            maxTrim.isEmpty() -> null to null
            maxParsed == null -> "مبلغ حداکثر خرید نامعتبر است." to "Enter a valid maximum amount."
            maxParsed < BigDecimal.ZERO -> "حداکثر خرید نمی‌تواند منفی باشد." to "Maximum spend cannot be negative."
            else -> null to null
        }

        if (minErrEn == null && maxErrEn == null &&
            minParsed != null && maxParsed != null &&
            maxParsed > BigDecimal.ZERO && minParsed > maxParsed
        ) {
            maxErrFa = "حداکثر خرید نباید کمتر از حداقل خرید باشد."
            maxErrEn = "Maximum spend cannot be less than minimum spend."
        }

        return CouponValidationErrors(
            codeErrorFa = codeErrFa,
            codeErrorEn = codeErrEn,
            amountErrorFa = amountErrFa,
            amountErrorEn = amountErrEn,
            expiryErrorFa = expiryErrFa,
            expiryErrorEn = expiryErrEn,
            usageLimitErrorFa = usageErrFa,
            usageLimitErrorEn = usageErrEn,
            perUserLimitErrorFa = perUserErrFa,
            perUserLimitErrorEn = perUserErrEn,
            minAmountErrorFa = minErrFa,
            minAmountErrorEn = minErrEn,
            maxAmountErrorFa = maxErrFa,
            maxAmountErrorEn = maxErrEn,
        )
    }

    /**
     * Builds the WooCommerce REST API v3 coupon payload while preserving raw currency strings
     * (never converting IRR↔Toman).
     *
     * Because [com.example.core.network.WooNetworkFactory.moshi] does not enable serializeNulls(),
     * cleared previously-configured optional fields on updates are sent explicitly with
     * WooCommerce-accepted clearing values: `""` for string/date fields and `0` (unlimited) for
     * integer usage limits. For newly created coupons, blank optional fields are omitted.
     */
    fun buildCouponPayload(form: CouponFormState, initial: Coupon?): Map<String, Any?> {
        val isUpdate = initial != null
        val payload = mutableMapOf<String, Any?>(
            "code" to form.code.trim(),
            "discount_type" to form.discountType,
            "amount" to normalizeDigits(form.amount.trim()),
            "description" to form.description.trim(),
        )

        val expiryTrim = normalizeDigits(form.dateExpires.trim())
        if (expiryTrim.isNotEmpty()) {
            payload["date_expires"] = expiryTrim
        } else if (isUpdate && !initial.dateExpires.isNullOrBlank()) {
            payload["date_expires"] = ""
        }

        val usageTrim = form.usageLimit.trim()
        val usageParsed = parseInt(usageTrim)
        if (usageParsed != null) {
            payload["usage_limit"] = usageParsed
        } else if (isUpdate && initial.usageLimit != null) {
            payload["usage_limit"] = 0
        }

        val perUserTrim = form.usageLimitPerUser.trim()
        val perUserParsed = parseInt(perUserTrim)
        if (perUserParsed != null) {
            payload["usage_limit_per_user"] = perUserParsed
        } else if (isUpdate && initial.usageLimitPerUser != null) {
            payload["usage_limit_per_user"] = 0
        }

        val minTrim = normalizeDigits(form.minimumAmount.trim())
        if (minTrim.isNotEmpty()) {
            payload["minimum_amount"] = minTrim
        } else if (isUpdate && initial.minimumAmount.isNotBlank()) {
            payload["minimum_amount"] = ""
        }

        val maxTrim = normalizeDigits(form.maximumAmount.trim())
        if (maxTrim.isNotEmpty()) {
            payload["maximum_amount"] = maxTrim
        } else if (isUpdate && initial.maximumAmount.isNotBlank()) {
            payload["maximum_amount"] = ""
        }

        return payload
    }

    fun classifyExpiry(dateExpires: String?, today: LocalDate = LocalDate.now()): Pair<CouponExpiryState, String?> {
        val raw = dateExpires?.trim().orEmpty()
        if (raw.isEmpty()) return CouponExpiryState.NONE to null
        val isoDate = raw.take(10)
        return try {
            val parsed = LocalDate.parse(isoDate)
            val days = ChronoUnit.DAYS.between(today, parsed)
            when {
                days < 0 -> CouponExpiryState.EXPIRED to isoDate
                days <= 7 -> CouponExpiryState.EXPIRING_SOON to isoDate
                else -> CouponExpiryState.ACTIVE to isoDate
            }
        } catch (_: DateTimeParseException) {
            CouponExpiryState.UNKNOWN to isoDate
        }
    }

    fun usageProgress(usageCount: Int, usageLimit: Int?): Float? {
        if (usageLimit == null || usageLimit <= 0) return null
        return (usageCount.coerceAtLeast(0).toFloat() / usageLimit.toFloat()).coerceIn(0f, 1f)
    }

    fun isMutationAllowed(
        targetStoreId: String?,
        activeStoreId: String?,
        isOnline: Boolean,
        canWrite: Boolean,
    ): Boolean = isOnline && canWrite && !targetStoreId.isNullOrBlank() && targetStoreId == activeStoreId
}
