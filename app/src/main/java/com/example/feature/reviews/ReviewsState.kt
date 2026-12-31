package com.example.feature.reviews

import com.example.core.common.AppResult
import com.example.domain.model.ProductReview
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Synchronous single-flight mutation guard preventing duplicate approve/hold/delete requests.
 */
class ReviewSubmissionGate {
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

enum class ReviewStatusTone {
    APPROVED,
    HOLD,
    NEGATIVE,
    UNKNOWN,
}

/**
 * Pure moderation, formatting, and multi-store mutation safety helpers for Product Reviews.
 */
object ReviewsStateMath {
    const val LOADED_PAGE_LIMIT = 30
    val supportedFilters = listOf("any", "approved", "hold")

    fun normalizeFilter(raw: String?): String =
        raw?.takeIf { it in supportedFilters } ?: "any"

    /**
     * Preserves the existing WooManager moderation transitions:
     * any non-approved review can be approved; an approved review can be placed on hold.
     */
    fun nextModerationStatus(currentStatus: String): String =
        if (currentStatus == "approved") "hold" else "approved"

    fun statusTone(status: String): ReviewStatusTone = when (status.lowercase()) {
        "approved" -> ReviewStatusTone.APPROVED
        "hold" -> ReviewStatusTone.HOLD
        "spam", "trash" -> ReviewStatusTone.NEGATIVE
        else -> ReviewStatusTone.UNKNOWN
    }

    fun statusLabel(status: String, isFa: Boolean): String = when (status.lowercase()) {
        "approved" -> if (isFa) "تأییدشده" else "Approved"
        "hold" -> if (isFa) "در انتظار بررسی" else "Hold"
        "spam" -> if (isFa) "هرزنامه" else "Spam"
        "trash" -> if (isFa) "زباله‌دان" else "Trash"
        else -> if (isFa) "نامشخص" else "Unknown"
    }

    fun clampRating(rating: Int): Int = rating.coerceIn(0, 5)

    fun ratingContentDescription(rating: Int, isFa: Boolean): String {
        val safe = clampRating(rating)
        return if (isFa) {
            "امتیاز $safe از ۵ ستاره"
        } else {
            "Rated $safe out of 5 stars"
        }
    }

    fun isMutationAllowed(
        targetStoreId: String?,
        activeStoreId: String?,
        isOnline: Boolean,
        canWrite: Boolean,
    ): Boolean = isOnline && canWrite && !targetStoreId.isNullOrBlank() && targetStoreId == activeStoreId

    fun reconcilePendingDelete(
        pending: ProductReview?,
        liveReviews: List<ProductReview>,
    ): ProductReview? {
        if (pending == null) return null
        return liveReviews.firstOrNull { it.id == pending.id }
    }
}

/**
 * Executes a single-flight review mutation with strict pre-dispatch and post-response
 * store identity guards. Never calls [onSuccess] unless the server confirmed success AND
 * the active store still matches [targetStoreId].
 */
suspend fun <T> runGuardedReviewMutation(
    gate: ReviewSubmissionGate,
    targetStoreId: String,
    activeStoreIdProvider: () -> String?,
    isOnlineProvider: () -> Boolean,
    canWrite: Boolean,
    action: suspend () -> AppResult<T>,
    onBusyChange: (Boolean) -> Unit,
    onBlocked: () -> Unit,
    onSuccess: (T) -> Unit,
    onError: (AppResult.Error) -> Unit,
): Boolean {
    if (!ReviewsStateMath.isMutationAllowed(targetStoreId, activeStoreIdProvider(), isOnlineProvider(), canWrite)) {
        onBlocked()
        return false
    }
    if (!gate.tryAcquire()) return false
    onBusyChange(true)
    return try {
        val res = action()
        if (activeStoreIdProvider() == targetStoreId) {
            when (res) {
                is AppResult.Success -> onSuccess(res.data)
                is AppResult.Error -> onError(res)
            }
        }
        res is AppResult.Success
    } finally {
        gate.release()
        onBusyChange(false)
    }
}
