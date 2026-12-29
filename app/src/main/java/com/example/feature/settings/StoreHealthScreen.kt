package com.example.feature.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.core.designsystem.AdaptiveTwoButtonRow
import com.example.core.designsystem.SectionHeader
import com.example.core.designsystem.SingleLineLabel
import com.example.core.designsystem.StoreFaviconAvatar
import com.example.core.designsystem.WooCard
import com.example.core.designsystem.shouldStackRow
import com.example.core.localization.AppLanguage
import com.example.core.localization.JalaliCalendar
import com.example.core.localization.PersianNumbers
import com.example.core.network.*
import com.example.feature.notifications.StoreNotificationHelper
import com.example.ui.WooAppViewModel
import com.example.ui.theme.AmberTertiary
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.StatusCompleted
import com.example.ui.theme.StatusOnHold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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

    val snapshot = targetStore?.let { healthStates[it.id] }
        ?: StoreHealthSnapshot(storeId = targetStore?.id.orEmpty())
    val isChecking = targetStore?.id?.let { checkingStores.contains(it) } == true

    var notifPermissionGranted by remember { mutableStateOf<Boolean?>(null) }
    var bgSyncStatus by remember { mutableStateOf(if (isFa) "نامشخص" else "Unknown") }

    LaunchedEffect(settings.notificationsEnabled, settings.language, isChecking) {
        notifPermissionGranted = StoreNotificationHelper.hasNotificationPermission(context)
        bgSyncStatus = withContext(Dispatchers.IO) {
            StoreNotificationHelper.queryBackgroundSyncStatus(
                context = context,
                enabled = settings.notificationsEnabled,
                language = settings.language,
            )
        }
    }

    val statusVisual = statusStyleFor(snapshot.status, MaterialTheme.colorScheme.onSurfaceVariant)
    val unknownText = if (isFa) "نامشخص / بررسی نشده" else "Unknown / Not checked"
    val unavailableText = if (isFa) "در دسترس نیست" else "Unavailable"

    fun formatTs(ts: Long): String {
        return if (ts > 0L) {
            JalaliCalendar.formatTimestamp(
                epochMillis = ts,
                calendarType = settings.calendarType,
                language = settings.language,
            )
        } else {
            unknownText
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(if (isFa) "سلامت اتصال فروشگاه" else "Store Connection Health")
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("health_back_button"),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = if (isFa) "بازگشت" else "Back",
                        )
                    }
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        if (targetStore == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (isFa) "فروشگاه مورد نظر یافت نشد یا حذف شده است." else "Store not found or has been removed.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            return@Scaffold
        }

        val domain = remember(targetStore.baseUrl) { DiagnosticSanitizer.extractDomain(targetStore.baseUrl) }
        val errorText = (if (isFa) snapshot.sanitizedErrorFa else snapshot.sanitizedErrorEn).trim()
        val hintText = (if (isFa) snapshot.hintFa else snapshot.hintEn).trim()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 780.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Header card: Store identity + overall status badge (icon + color + text)
                item {
                    WooCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                StoreFaviconAvatar(
                                    faviconUrl = targetStore.faviconUrl,
                                    contentDescription = targetStore.name,
                                    size = 44.dp,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = targetStore.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = domain,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }

                            Surface(
                                color = statusVisual.color.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("health_overall_status_badge"),
                            ) {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    itemVerticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(statusVisual.color.copy(alpha = 0.18f)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = statusVisual.icon,
                                                contentDescription = snapshot.status.label(settings.language),
                                                tint = statusVisual.color,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                        Column {
                                            Text(
                                                text = if (isFa) "وضعیت کلی اتصال" else "Overall Status",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Text(
                                                text = snapshot.status.label(settings.language),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = statusVisual.color,
                                            )
                                        }
                                    }
                                    if (snapshot.checkedAt > 0L) {
                                        Text(
                                            text = formatTs(snapshot.checkedAt),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }

                            AdaptiveTwoButtonRow(
                                spacing = 8.dp,
                                minEffectivePerButtonDp = 148f,
                                primaryFirstWhenStacked = true,
                                primary = { m ->
                                    Button(
                                        onClick = { viewModel.runStoreHealthCheck(targetStore) },
                                        enabled = !isChecking,
                                        modifier = m.testTag("health_test_connection_button"),
                                    ) {
                                        if (isChecking) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                strokeWidth = 2.dp,
                                                color = MaterialTheme.colorScheme.onPrimary,
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            SingleLineLabel(if (isFa) "در حال بررسی..." else "Testing...")
                                        } else {
                                            Icon(Icons.Outlined.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            SingleLineLabel(if (isFa) "بررسی اتصال" else "Test Connection")
                                        }
                                    }
                                },
                                secondary = { m ->
                                    OutlinedButton(
                                        onClick = {
                                            val report = DiagnosticReportBuilder.build(
                                                snapshot = snapshot,
                                                storeBaseUrl = targetStore.baseUrl,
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
                                        modifier = m.testTag("health_copy_report_button"),
                                    ) {
                                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        SingleLineLabel(if (isFa) "کپی گزارش" else "Copy Report")
                                    }
                                },
                            )
                        }
                    }
                }

                // Error & Troubleshooting guidance (only when present)
                item {
                    AnimatedVisibility(visible = errorText.isNotBlank() || hintText.isNotBlank()) {
                        WooCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                SectionHeader(
                                    title = if (snapshot.errorCategory == HealthErrorCategory.NONE) {
                                        if (isFa) "یادداشت بررسی خواندن API" else "Read-Only Check Note"
                                    } else {
                                        if (isFa) "تشخیص خطا و راهنمای عیب‌یابی" else "Diagnostics & Troubleshooting"
                                    }
                                )
                                if (snapshot.errorCategory != HealthErrorCategory.NONE) {
                                    Surface(
                                        color = statusVisual.color.copy(alpha = 0.12f),
                                        shape = RoundedCornerShape(8.dp),
                                    ) {
                                        FlowRow(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                            itemVerticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(
                                                Icons.Outlined.Info,
                                                contentDescription = null,
                                                tint = statusVisual.color,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Text(
                                                text = snapshot.errorCategory.label(settings.language),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = statusVisual.color,
                                            )
                                            if (snapshot.lastHttpCode != null) {
                                                Text(
                                                    text = "(HTTP ${PersianNumbers.formatDigits(snapshot.lastHttpCode.toString(), isFa)})",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                }
                                if (errorText.isNotBlank()) {
                                    Text(
                                        text = errorText,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                                if (hintText.isNotBlank()) {
                                    Text(
                                        text = hintText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }

                // Detailed Diagnostics Metrics
                item {
                    WooCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            SectionHeader(if (isFa) "جزئیات اتصال و API" else "Connection & API Details")

                            HealthRow(
                                icon = if (isOnline) Icons.Outlined.Wifi else Icons.Outlined.WifiOff,
                                label = if (isFa) "اتصال اینترنت" else "Internet connectivity",
                                value = if (isOnline) (if (isFa) "متصل" else "Connected") else (if (isFa) "آفلاین" else "Offline"),
                                accent = if (isOnline) StatusCompleted else CrimsonError,
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                            HealthRow(
                                icon = Icons.Outlined.Cloud,
                                label = if (isFa) "دسترس‌پذیری WooCommerce API" else "WooCommerce REST API",
                                value = snapshot.apiAvailable.label(settings.language),
                                accent = when (snapshot.apiAvailable) {
                                    CheckState.AVAILABLE -> StatusCompleted
                                    CheckState.LIMITED -> AmberTertiary
                                    CheckState.UNAVAILABLE -> CrimsonError
                                    CheckState.UNKNOWN -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                            HealthRow(
                                icon = Icons.Outlined.Key,
                                label = if (isFa) "وضعیت احراز هویت API" else "API authentication",
                                value = snapshot.authStatus.label(settings.language),
                                accent = when (snapshot.authStatus) {
                                    AuthCheckState.AUTHENTICATED -> StatusCompleted
                                    AuthCheckState.FAILED -> CrimsonError
                                    AuthCheckState.UNKNOWN -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                            HealthRow(
                                icon = Icons.Outlined.VerifiedUser,
                                label = if (isFa) "وضعیت مجوز API" else "API permissions",
                                value = snapshot.permissionStatus.label(settings.language),
                                accent = when (snapshot.permissionStatus) {
                                    PermissionCheckState.READ_VERIFIED_WRITE_UNTESTED -> StatusCompleted
                                    PermissionCheckState.READ_RESTRICTED,
                                    PermissionCheckState.ACCESS_DENIED_OR_FIREWALL -> AmberTertiary
                                    PermissionCheckState.UNKNOWN -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                            HealthRow(
                                icon = Icons.Outlined.Speed,
                                label = if (isFa) "زمان پاسخ API" else "API response time",
                                value = DiagnosticReportBuilder.formatDuration(snapshot.responseTimeMs, settings.language),
                                accent = MaterialTheme.colorScheme.primary,
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                            HealthRow(
                                icon = Icons.Outlined.Schedule,
                                label = if (isFa) "آخرین درخواست موفق API" else "Last successful API request",
                                value = formatTs(snapshot.lastApiSuccessAt),
                                accent = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // Sync & Notification Status
                item {
                    WooCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            SectionHeader(if (isFa) "همگام‌سازی و اعلان‌ها" else "Synchronization & Notifications")

                            HealthRow(
                                icon = Icons.Outlined.CloudDone,
                                label = if (isFa) "آخرین همگام‌سازی موفق" else "Last successful sync",
                                value = formatTs(snapshot.lastSyncSuccessAt),
                                accent = StatusCompleted,
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                            HealthRow(
                                icon = Icons.Outlined.CloudOff,
                                label = if (isFa) "آخرین همگام‌سازی ناموفق" else "Last failed sync",
                                value = if (snapshot.lastSyncFailureAt > 0L) formatTs(snapshot.lastSyncFailureAt)
                                else (if (isFa) "ثبت نشده" else "None recorded"),
                                accent = if (snapshot.lastSyncFailureAt > 0L) CrimsonError else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                            HealthRow(
                                icon = Icons.Outlined.Sync,
                                label = if (isFa) "وضعیت همگام‌سازی پس‌زمینه" else "Background sync status",
                                value = bgSyncStatus,
                                accent = MaterialTheme.colorScheme.primary,
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                            HealthRow(
                                icon = if (notifPermissionGranted == true) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsOff,
                                label = if (isFa) "مجوز اعلان‌های سیستم" else "Notification permission",
                                value = when (notifPermissionGranted) {
                                    true -> if (isFa) "اعطا شده" else "Granted"
                                    false -> if (isFa) "اعطا نشده" else "Not granted"
                                    null -> unavailableText
                                },
                                accent = if (notifPermissionGranted == true) StatusCompleted else AmberTertiary,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = if (isFa) {
                                    "توجه: همگام‌سازی پس‌زمینه از طریق Android WorkManager انجام می‌شود و به دلیل محدودیت‌های باتری و Doze سیستم‌عامل، زمان اجرای دقیق یا اعلان لحظه‌ای تضمین نمی‌شود."
                                } else {
                                    "Note: Background checks run via Android WorkManager. Due to OS battery and Doze limits, exact intervals and real-time push delivery are not guaranteed."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = if (isFa) {
                                    "بررسی اتصال تنها یک درخواست فقط‌خواندنی و سبک ارسال می‌کند و هیچ تغییری در سفارش‌ها، محصولات، قیمت، موجودی یا تنظیمات فروشگاه ایجاد نمی‌کند."
                                } else {
                                    "Test Connection performs a lightweight read-only request and never modifies orders, products, prices, stock, customers, or store settings."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class HealthStatusVisual(
    val icon: ImageVector,
    val color: Color,
)

private fun statusStyleFor(
    status: ConnectionHealthStatus,
    neutralColor: Color,
): HealthStatusVisual = when (status) {
    ConnectionHealthStatus.HEALTHY -> HealthStatusVisual(Icons.Outlined.CheckCircle, StatusCompleted)
    ConnectionHealthStatus.LIMITED -> HealthStatusVisual(Icons.Outlined.WarningAmber, AmberTertiary)
    ConnectionHealthStatus.AUTH_REQUIRED -> HealthStatusVisual(Icons.Outlined.Lock, CrimsonError)
    ConnectionHealthStatus.FAILED -> HealthStatusVisual(Icons.Outlined.ErrorOutline, CrimsonError)
    ConnectionHealthStatus.OFFLINE -> HealthStatusVisual(Icons.Outlined.CloudOff, StatusOnHold)
    ConnectionHealthStatus.NOT_CHECKED -> HealthStatusVisual(Icons.Outlined.HelpOutline, neutralColor)
}

@Composable
private fun HealthRow(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
) {
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        if (shouldStackRow(maxWidth, fontScale, 320f)) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                }
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(start = 28.dp),
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
