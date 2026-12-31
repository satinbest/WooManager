package com.example.feature.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.core.localization.AppLanguage
import com.example.core.network.DiagnosticReportBuilder
import com.example.feature.notifications.StoreNotificationHelper
import com.example.ui.WooAppViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun StoreHealthScreen(
    storeId: String?,
    viewModel: WooAppViewModel,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val stores by viewModel.stores.collectAsStateWithLifecycle()
    val activeStore by viewModel.activeStore.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val healthStates by viewModel.healthStates.collectAsStateWithLifecycle()
    val checkingStores by viewModel.checkingHealthStores.collectAsStateWithLifecycle()

    val isFa = settings.language == AppLanguage.FA
    val targetStore = remember(storeId, stores, activeStore) {
        if (!storeId.isNullOrBlank()) stores.firstOrNull { it.id == storeId } else activeStore
    }

    LaunchedEffect(targetStore?.id) {
        targetStore?.id?.let { viewModel.loadHealthSnapshot(it) }
    }

    val snapshot = remember(targetStore?.id, healthStates) {
        StoreHealthViewMath.resolveSnapshotForStore(targetStore?.id, healthStates)
    }
    val isChecking = targetStore?.id?.let { checkingStores.contains(it) } == true

    var notifPermissionGranted by remember(targetStore?.id) { mutableStateOf<Boolean?>(null) }
    var bgSyncStatus by remember(targetStore?.id, settings.language) {
        mutableStateOf(if (isFa) "نامشخص" else "Unknown")
    }

    LaunchedEffect(targetStore?.id, settings.notificationsEnabled, settings.language, isChecking) {
        notifPermissionGranted = StoreNotificationHelper.hasNotificationPermission(context)
        bgSyncStatus = withContext(Dispatchers.IO) {
            StoreNotificationHelper.queryBackgroundSyncStatus(
                context = context,
                enabled = settings.notificationsEnabled,
                language = settings.language,
            )
        }
    }

    StoreHealthContent(
        targetStore = targetStore,
        snapshot = snapshot,
        isOnline = isOnline,
        isChecking = isChecking,
        notifPermissionGranted = notifPermissionGranted,
        bgSyncStatus = bgSyncStatus,
        calendarType = settings.calendarType,
        language = settings.language,
        onBack = onBack,
        onTestConnection = {
            targetStore?.let { viewModel.runStoreHealthCheck(it) }
        },
        onCopyReport = {
            val store = targetStore ?: return@StoreHealthContent
            val report = DiagnosticReportBuilder.build(
                snapshot = snapshot,
                storeBaseUrl = store.baseUrl,
                appVersion = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                androidVersion = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
                notificationPermissionGranted = notifPermissionGranted,
                workManagerStatus = bgSyncStatus,
                calendarType = settings.calendarType,
                language = settings.language,
            )
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("WooManager Diagnostic Report", report))
            viewModel.emitMessage(
                if (isFa) "گزارش عیب‌یابی (بدون کلیدهای محرمانه) کپی شد."
                else "Sanitized diagnostic report copied."
            )
        },
    )
}
