package com.example.feature.reviews

import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.localization.AppLanguage
import com.example.domain.model.ProductReview
import com.example.ui.WooAppViewModel
import kotlinx.coroutines.launch

@Composable
fun ReviewsScreen(
    viewModel: WooAppViewModel,
    onBack: () -> Unit,
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val store by viewModel.activeStore.collectAsStateWithLifecycle()
    val state by viewModel.reviewsState.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val isFa = settings.language == AppLanguage.FA
    val scope = rememberCoroutineScope()
    val activeStoreId = store?.id

    // Scope all dialog & mutation state strictly to activeStoreId
    var pendingDelete by remember(activeStoreId) { mutableStateOf<ProductReview?>(null) }
    var deleteStoreId by remember(activeStoreId) { mutableStateOf<String?>(null) }
    var isMutating by remember(activeStoreId) { mutableStateOf(false) }
    var mutatingReviewId by remember(activeStoreId) { mutableStateOf<Long?>(null) }
    val submissionGate = remember(activeStoreId) { ReviewSubmissionGate() }

    LaunchedEffect(activeStoreId) {
        viewModel.loadReviews()
    }

    val livePendingDelete = remember(pendingDelete, state.items) {
        ReviewsStateMath.reconcilePendingDelete(pendingDelete, state.items)
    }
    LaunchedEffect(livePendingDelete, pendingDelete) {
        if (pendingDelete != null && livePendingDelete == null && !isMutating) {
            pendingDelete = null
            deleteStoreId = null
        }
    }

    ReviewsContent(
        store = store,
        state = state,
        language = settings.language,
        calendarType = settings.calendarType,
        isOnline = isOnline,
        isMutating = isMutating,
        mutatingReviewId = mutatingReviewId,
        onBack = onBack,
        onSelectFilter = { filterKey ->
            viewModel.loadReviews(ReviewsStateMath.normalizeFilter(filterKey))
        },
        onRefresh = {
            viewModel.loadReviews(ReviewsStateMath.normalizeFilter(state.statusFilter), force = true)
        },
        onModerateClick = { review, targetStatus ->
            val targetStore = store ?: return@ReviewsContent
            val currentFilter = ReviewsStateMath.normalizeFilter(state.statusFilter)
            mutatingReviewId = review.id
            scope.launch {
                runGuardedReviewMutation(
                    gate = submissionGate,
                    targetStoreId = targetStore.id,
                    activeStoreIdProvider = { viewModel.activeStore.value?.id },
                    isOnlineProvider = { viewModel.isOnline.value },
                    canWrite = targetStore.canWrite,
                    action = {
                        viewModel.container.repository.updateReviewStatus(targetStore, review.id, targetStatus)
                    },
                    onBusyChange = { busy ->
                        isMutating = busy
                        if (!busy) mutatingReviewId = null
                    },
                    onBlocked = {
                        viewModel.emitMessage(
                            if (isFa) {
                                "امکان تغییر وضعیت دیدگاه در وضعیت فعلی وجود ندارد."
                            } else {
                                "Cannot update review in the current store state."
                            }
                        )
                    },
                    onSuccess = {
                        viewModel.emitMessage(
                            if (targetStatus == "approved") {
                                if (isFa) "دیدگاه تأیید شد." else "Review approved."
                            } else {
                                if (isFa) "دیدگاه در صف بررسی قرار گرفت." else "Review moved to hold."
                            }
                        )
                        viewModel.loadReviews(currentFilter, force = true)
                    },
                    onError = { err ->
                        viewModel.emitMessage(err.error.message(settings.language))
                    },
                )
            }
        },
        onDeleteClick = { review ->
            if (ReviewsStateMath.isMutationAllowed(activeStoreId, activeStoreId, isOnline, store?.canWrite != false)) {
                pendingDelete = review
                deleteStoreId = activeStoreId
            }
        },
    )

    val targetDeleteReview = livePendingDelete
    val currentStore = store
    if (targetDeleteReview != null && currentStore != null && deleteStoreId == currentStore.id) {
        val targetStore = currentStore
        val currentFilter = ReviewsStateMath.normalizeFilter(state.statusFilter)
        ReviewDeleteDialog(
            review = targetDeleteReview,
            isFa = isFa,
            isDeleting = isMutating && mutatingReviewId == targetDeleteReview.id,
            onDismiss = {
                if (!isMutating) {
                    pendingDelete = null
                    deleteStoreId = null
                }
            },
            onConfirm = {
                mutatingReviewId = targetDeleteReview.id
                scope.launch {
                    runGuardedReviewMutation(
                        gate = submissionGate,
                        targetStoreId = targetStore.id,
                        activeStoreIdProvider = { viewModel.activeStore.value?.id },
                        isOnlineProvider = { viewModel.isOnline.value },
                        canWrite = targetStore.canWrite,
                        action = {
                            viewModel.container.repository.deleteReview(targetStore, targetDeleteReview.id)
                        },
                        onBusyChange = { busy ->
                            isMutating = busy
                            if (!busy) mutatingReviewId = null
                        },
                        onBlocked = {
                            pendingDelete = null
                            deleteStoreId = null
                            viewModel.emitMessage(
                                if (isFa) {
                                    "امکان حذف دیدگاه در وضعیت فعلی وجود ندارد."
                                } else {
                                    "Cannot delete review in the current store state."
                                }
                            )
                        },
                        onSuccess = {
                            pendingDelete = null
                            deleteStoreId = null
                            viewModel.emitMessage(
                                if (isFa) "دیدگاه حذف شد." else "Review deleted."
                            )
                            viewModel.loadReviews(currentFilter, force = true)
                        },
                        onError = { err ->
                            pendingDelete = null
                            deleteStoreId = null
                            viewModel.emitMessage(err.error.message(settings.language))
                        },
                    )
                }
            },
        )
    }
}
