package com.example.feature.settings

import com.example.domain.model.StoreConnection
import com.example.feature.notifications.StoreNotificationHelper
import java.math.BigInteger

sealed class IntervalValidationResult {
    data class Valid(val minutes: Int) : IntervalValidationResult()
    data class Invalid(val messageFa: String, val messageEn: String) : IntervalValidationResult() {
        fun message(isFa: Boolean): String = if (isFa) messageFa else messageEn
    }
}

/**
 * Pure validation and multi-store reconciliation helpers for Settings and Store Management.
 *
 * Uses arbitrary-precision parsing and checked conversion so numeric interval input can NEVER
 * silently overflow `Int` when converting hours to minutes or handling pasted huge strings.
 */
object SettingsMath {

    fun normalizeDigits(raw: String): String = buildString(raw.length) {
        for (ch in raw) {
            when (ch) {
                in '۰'..'۹' -> append('0' + (ch - '۰'))
                in '٠'..'٩' -> append('0' + (ch - '٠'))
                else -> append(ch)
            }
        }
    }

    /**
     * Filters numeric input to ASCII/Persian/Arabic digits and normalizes to ASCII,
     * keeping at most [maxDigits] digits to prevent runaway text entry.
     */
    fun sanitizePositiveIntegerInput(raw: String, maxDigits: Int = 5): String =
        normalizeDigits(raw)
            .filter { it in '0'..'9' }
            .take(maxDigits)

    /**
     * Safely validates a custom notification interval string in either minutes or hours.
     * Guarantees the returned minute value lies within
     * [StoreNotificationHelper.MIN_INTERVAL_MINUTES]..[StoreNotificationHelper.MAX_INTERVAL_MINUTES]
     * without ever overflowing Int or Long arithmetic.
     */
    fun validateCustomInterval(
        rawValue: String,
        unitIsHours: Boolean,
        minMinutes: Int = StoreNotificationHelper.MIN_INTERVAL_MINUTES,
        maxMinutes: Int = StoreNotificationHelper.MAX_INTERVAL_MINUTES,
    ): IntervalValidationResult {
        val cleaned = normalizeDigits(rawValue.trim())
        if (cleaned.isEmpty() || !cleaned.all { it in '0'..'9' }) {
            return IntervalValidationResult.Invalid(
                messageFa = "لطفاً یک عدد صحیح معتبر وارد کنید.",
                messageEn = "Enter a valid whole number.",
            )
        }

        val bigValue = cleaned.toBigIntegerOrNull()
            ?: return IntervalValidationResult.Invalid(
                messageFa = "لطفاً یک عدد صحیح معتبر وارد کنید.",
                messageEn = "Enter a valid whole number.",
            )

        if (bigValue <= BigInteger.ZERO) {
            return IntervalValidationResult.Invalid(
                messageFa = "بازه زمانی باید بزرگ‌تر از صفر باشد.",
                messageEn = "Interval must be greater than zero.",
            )
        }

        val totalMinutesBig = if (unitIsHours) {
            bigValue.multiply(BigInteger.valueOf(60L))
        } else {
            bigValue
        }

        val minBig = BigInteger.valueOf(minMinutes.toLong())
        val maxBig = BigInteger.valueOf(maxMinutes.toLong())

        if (totalMinutesBig < minBig) {
            return IntervalValidationResult.Invalid(
                messageFa = "محدودیت سیستم اندروید: حداقل بازه بررسی $minMinutes دقیقه است.",
                messageEn = "Android WorkManager minimum interval is $minMinutes minutes.",
            )
        }
        if (totalMinutesBig > maxBig) {
            return IntervalValidationResult.Invalid(
                messageFa = "حداکثر بازه مجاز ۷ روز (۱۰٬۰۸۰ دقیقه) است.",
                messageEn = "Maximum interval is 7 days (10,080 minutes).",
            )
        }

        return IntervalValidationResult.Valid(totalMinutesBig.intValueExact())
    }

    fun formatIntervalLabel(minutes: Int, isFa: Boolean): String {
        val safeMinutes = minutes.coerceAtLeast(1)
        return if (safeMinutes >= 60 && safeMinutes % 60 == 0) {
            val hours = safeMinutes / 60
            val digits = com.example.core.localization.PersianNumbers.formatDigits(hours.toString(), isFa)
            if (isFa) "هر $digits ساعت" else "every ${hours}h"
        } else {
            val digits = com.example.core.localization.PersianNumbers.formatDigits(safeMinutes.toString(), isFa)
            if (isFa) "هر $digits دقیقه" else "every ${safeMinutes}m"
        }
    }

    fun clampLowStockThreshold(value: Int): Int = value.coerceIn(1, 999)

    /**
     * Resolves a pending store-removal confirmation target against the current live store list.
     * Prevents stale confirmation dialogs from deleting or describing a store that was already removed.
     */
    fun reconcilePendingStore(
        pending: StoreConnection?,
        liveStores: List<StoreConnection>,
    ): StoreConnection? {
        val targetId = pending?.id ?: return null
        return liveStores.firstOrNull { it.id == targetId }
    }
}
