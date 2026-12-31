package com.example.feature.categories

import com.example.core.common.AppResult
import com.example.domain.model.ProductCategory
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Synchronous single-flight mutation guard preventing duplicate create/delete requests.
 */
class CategorySubmissionGate {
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

data class CategoryNameValidation(
    val isValid: Boolean,
    val errorFa: String? = null,
    val errorEn: String? = null,
) {
    fun error(isFa: Boolean): String? = if (isFa) errorFa else errorEn
}

/**
 * Pure state, validation, and multi-store mutation safety helpers for Product Categories.
 */
object CategoriesStateMath {
    const val LOADED_PAGE_LIMIT = 100

    fun validateName(rawName: String): CategoryNameValidation {
        val trimmed = rawName.trim()
        return if (trimmed.isEmpty()) {
            CategoryNameValidation(
                isValid = false,
                errorFa = "نام دسته‌بندی الزامی است.",
                errorEn = "Category name is required.",
            )
        } else {
            CategoryNameValidation(isValid = true)
        }
    }

    fun isMutationAllowed(
        targetStoreId: String?,
        activeStoreId: String?,
        isOnline: Boolean,
        canWrite: Boolean,
    ): Boolean = isOnline && canWrite && !targetStoreId.isNullOrBlank() && targetStoreId == activeStoreId

    fun buildParentNameLookup(categories: List<ProductCategory>): Map<Long, String> =
        categories.associate { it.id to it.name }

    fun reconcilePendingDelete(
        pending: ProductCategory?,
        liveCategories: List<ProductCategory>,
    ): ProductCategory? {
        if (pending == null) return null
        return liveCategories.firstOrNull { it.id == pending.id }
    }
}

/**
 * Executes a single-flight category mutation with strict pre-dispatch and post-response
 * store identity guards. Never calls [onSuccess] unless the server confirmed success AND
 * the active store still matches [targetStoreId].
 */
suspend fun <T> runGuardedCategoryMutation(
    gate: CategorySubmissionGate,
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
    if (!CategoriesStateMath.isMutationAllowed(targetStoreId, activeStoreIdProvider(), isOnlineProvider(), canWrite)) {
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
