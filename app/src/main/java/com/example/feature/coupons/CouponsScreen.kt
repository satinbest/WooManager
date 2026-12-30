package com.example.feature.coupons

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.common.AppResult
import com.example.core.designsystem.ConfirmActionDialog
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalAppStrings
import com.example.domain.model.Coupon
import com.example.ui.WooAppViewModel
import kotlinx.coroutines.launch

@Composable
fun CouponsScreen(
    viewModel: WooAppViewModel,
    onBack: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val store by viewModel.activeStore.collectAsStateWithLifecycle()
    val state by viewModel.couponsState.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val isFa = settings.language == AppLanguage.FA
    val scope = rememberCoroutineScope()
    val activeStoreId = store?.id

    var editingCoupon by remember(activeStoreId) { mutableStateOf<Coupon?>(null) }
    var editorStoreId by remember(activeStoreId) { mutableStateOf<String?>(null) }
    var showEditor by remember(activeStoreId) { mutableStateOf(false) }
    var toDelete by remember(activeStoreId) { mutableStateOf<Coupon?>(null) }
    var deleteStoreId by remember(activeStoreId) { mutableStateOf<String?>(null) }
    var isMutating by remember(activeStoreId) { mutableStateOf(false) }
    val submissionGate = remember(activeStoreId) { CouponSubmissionGate() }

    LaunchedEffect(activeStoreId) {
        viewModel.loadCoupons()
    }

    CouponsDirectoryContent(
        settings = settings,
        store = store,
        state = state,
        isOnline = isOnline,
        isMutating = isMutating,
        onBack = onBack,
        onRefresh = { viewModel.loadCoupons(force = true) },
        onCreateCoupon = {
            if (CouponsStateMath.isMutationAllowed(activeStoreId, activeStoreId, isOnline, store?.canWrite != false)) {
                editingCoupon = null
                editorStoreId = activeStoreId
                showEditor = true
            }
        },
        onEditCoupon = { coupon ->
            if (CouponsStateMath.isMutationAllowed(activeStoreId, activeStoreId, isOnline, store?.canWrite != false)) {
                editingCoupon = coupon
                editorStoreId = activeStoreId
                showEditor = true
            }
        },
        onDeleteCoupon = { coupon ->
            if (CouponsStateMath.isMutationAllowed(activeStoreId, activeStoreId, isOnline, store?.canWrite != false)) {
                toDelete = coupon
                deleteStoreId = activeStoreId
            }
        },
    )

    val currentStore = store
    if (showEditor && currentStore != null && editorStoreId == currentStore.id) {
        val targetStore = currentStore
        val targetCouponId = editingCoupon?.id
        CouponEditorDialog(
            storeId = targetStore.id,
            coupon = editingCoupon,
            currencyCode = targetStore.currencyCode.ifBlank { "IRR" },
            isFa = isFa,
            isSaving = isMutating,
            onDismiss = {
                if (!isMutating) {
                    showEditor = false
                    editingCoupon = null
                    editorStoreId = null
                }
            },
            onSave = { payload ->
                val allowed = CouponsStateMath.isMutationAllowed(
                    targetStoreId = targetStore.id,
                    activeStoreId = viewModel.activeStore.value?.id,
                    isOnline = viewModel.isOnline.value,
                    canWrite = targetStore.canWrite,
                )
                if (!allowed) {
                    viewModel.emitMessage(
                        if (isFa) "امکان ذخیره کد تخفیف در وضعیت فعلی وجود ندارد." else "Cannot save coupon in current state.",
                    )
                    return@CouponEditorDialog
                }
                if (!submissionGate.tryAcquire()) return@CouponEditorDialog
                isMutating = true
                scope.launch {
                    try {
                        when (val res = viewModel.container.repository.saveCoupon(targetStore, targetCouponId, payload)) {
                            is AppResult.Success -> {
                                if (viewModel.activeStore.value?.id == targetStore.id) {
                                    showEditor = false
                                    editingCoupon = null
                                    editorStoreId = null
                                    viewModel.emitMessage(if (isFa) "کد تخفیف ذخیره شد." else "Coupon saved.")
                                    viewModel.loadCoupons(force = true)
                                }
                            }
                            is AppResult.Error -> {
                                if (viewModel.activeStore.value?.id == targetStore.id) {
                                    viewModel.emitMessage(res.error.message(settings.language))
                                }
                            }
                        }
                    } finally {
                        submissionGate.release()
                        isMutating = false
                    }
                }
            },
        )
    }

    val pendingDelete = toDelete
    if (pendingDelete != null && currentStore != null && deleteStoreId == currentStore.id) {
        val targetStore = currentStore
        ConfirmActionDialog(
            title = if (isFa) "حذف کد تخفیف" else "Delete Coupon",
            message = if (isFa) "آیا کد ${pendingDelete.code} حذف شود؟" else "Delete coupon ${pendingDelete.code}?",
            confirmText = strings.delete,
            isDestructive = true,
            onConfirm = {
                val allowed = CouponsStateMath.isMutationAllowed(
                    targetStoreId = targetStore.id,
                    activeStoreId = viewModel.activeStore.value?.id,
                    isOnline = viewModel.isOnline.value,
                    canWrite = targetStore.canWrite,
                )
                if (!allowed) {
                    toDelete = null
                    deleteStoreId = null
                    return@ConfirmActionDialog
                }
                if (!submissionGate.tryAcquire()) return@ConfirmActionDialog
                toDelete = null
                deleteStoreId = null
                isMutating = true
                scope.launch {
                    try {
                        when (val res = viewModel.container.repository.deleteCoupon(targetStore, pendingDelete.id)) {
                            is AppResult.Success -> {
                                if (viewModel.activeStore.value?.id == targetStore.id) {
                                    viewModel.emitMessage(if (isFa) "کد تخفیف حذف شد." else "Coupon deleted.")
                                    viewModel.loadCoupons(force = true)
                                }
                            }
                            is AppResult.Error -> {
                                if (viewModel.activeStore.value?.id == targetStore.id) {
                                    viewModel.emitMessage(res.error.message(settings.language))
                                }
                            }
                        }
                    } finally {
                        submissionGate.release()
                        isMutating = false
                    }
                }
            },
            onDismiss = {
                toDelete = null
                deleteStoreId = null
            },
        )
    }
}
