package com.example.feature.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.AdaptiveTwoButtonRow
import com.example.core.designsystem.EmptyStateView
import com.example.core.designsystem.SectionHeader
import com.example.core.designsystem.SingleLineLabel
import com.example.core.designsystem.StoreFaviconAvatar
import com.example.core.designsystem.WooAnalyticsPalette
import com.example.core.designsystem.WooCard
import com.example.core.designsystem.rememberReducedMotion
import com.example.core.designsystem.rememberWooAnalyticsPalette
import com.example.core.designsystem.shouldStackRow
import com.example.core.localization.AppLanguage
import com.example.core.localization.CalendarType
import com.example.core.localization.JalaliCalendar
import com.example.core.localization.PersianNumbers
import com.example.core.network.AuthCheckState
import com.example.core.network.CheckState
import com.example.core.network.ConnectionHealthStatus
import com.example.core.network.DiagnosticReportBuilder
import com.example.core.network.DiagnosticSanitizer
import com.example.core.network.HealthErrorCategory
import com.example.core.network.PermissionCheckState
import com.example.core.network.StoreHealthSnapshot
import com.example.domain.model.StoreConnection

enum class HealthTone {
    POSITIVE,
    WARNING,
    ERROR,
    NEUTRAL,
}

/**
 * Pure diagnostic presentation helpers guaranteeing:
 * - Unknown / Not checked / Unavailable states are NEVER classified as positive/healthy.
 * - Snapshot lookup strictly isolates results to the requested storeId.
 */
object StoreHealthViewMath {
    fun resolveStatusTone(status: ConnectionHealthStatus): HealthTone = when (status) {
        ConnectionHealthStatus.HEALTHY -> HealthTone.POSITIVE
        ConnectionHealthStatus.LIMITED -> HealthTone.WARNING
        ConnectionHealthStatus.AUTH_REQUIRED -> HealthTone.ERROR
        ConnectionHealthStatus.FAILED -> HealthTone.ERROR
        ConnectionHealthStatus.OFFLINE -> HealthTone.WARNING
        ConnectionHealthStatus.NOT_CHECKED -> HealthTone.NEUTRAL
    }

    fun resolveApiTone(state: CheckState): HealthTone = when (state) {
        CheckState.AVAILABLE -> HealthTone.POSITIVE
        CheckState.LIMITED -> HealthTone.WARNING
        CheckState.UNAVAILABLE -> HealthTone.ERROR
        CheckState.UNKNOWN -> HealthTone.NEUTRAL
    }

    fun resolveAuthTone(state: AuthCheckState): HealthTone = when (state) {
        AuthCheckState.AUTHENTICATED -> HealthTone.POSITIVE
        AuthCheckState.FAILED -> HealthTone.ERROR
        AuthCheckState.UNKNOWN -> HealthTone.NEUTRAL
    }

    fun resolvePermissionTone(state: PermissionCheckState): HealthTone = when (state) {
        PermissionCheckState.READ_VERIFIED_WRITE_UNTESTED -> HealthTone.POSITIVE
        PermissionCheckState.READ_RESTRICTED,
        PermissionCheckState.ACCESS_DENIED_OR_FIREWALL -> HealthTone.WARNING
        PermissionCheckState.UNKNOWN -> HealthTone.NEUTRAL
    }

    fun resolveSyncSuccessTone(lastSyncSuccessAt: Long): HealthTone =
        if (lastSyncSuccessAt > 0L) HealthTone.POSITIVE else HealthTone.NEUTRAL

    fun resolveSyncFailureTone(lastSyncFailureAt: Long): HealthTone =
        if (lastSyncFailureAt > 0L) HealthTone.ERROR else HealthTone.NEUTRAL

    fun resolveNotificationPermissionTone(granted: Boolean?): HealthTone = when (granted) {
        true -> HealthTone.POSITIVE
        false -> HealthTone.WARNING
        null -> HealthTone.NEUTRAL
    }

    fun resolveSnapshotForStore(
        storeId: String?,
        healthStates: Map<String, StoreHealthSnapshot>,
    ): StoreHealthSnapshot {
        if (storeId.isNullOrBlank()) return StoreHealthSnapshot(storeId = "")
        val candidate = healthStates[storeId]
        return if (candidate != null && candidate.storeId == storeId) {
            candidate
        } else {
            StoreHealthSnapshot(storeId = storeId)
        }
    }

    fun formatHttpBadge(code: Int?, isFa: Boolean): String? =
        code?.takeIf { it in 100..599 }?.let {
            "HTTP ${PersianNumbers.formatDigits(it.toString(), isFa)}"
        }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StoreHealthContent(
    targetStore: StoreConnection?,
    snapshot: StoreHealthSnapshot,
    isOnline: Boolean,
    isChecking: Boolean,
    notifPermissionGranted: Boolean?,
    bgSyncStatus: String,
    calendarType: CalendarType,
    language: AppLanguage,
    onBack: () -> Unit,
    onTestConnection: () -> Unit,
    onCopyReport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = rememberWooAnalyticsPalette()
    val colorScheme = MaterialTheme.colorScheme
    val reducedMotion = rememberReducedMotion()
    val isFa = language == AppLanguage.FA

    val statusTone = StoreHealthViewMath.resolveStatusTone(snapshot.status)
    val statusColor = toneColor(statusTone, palette, colorScheme)
    val statusIcon = statusIconFor(snapshot.status)
    val unknownText = if (isFa) "نامشخص / بررسی نشده" else "Unknown / Not checked"
    val unavailableText = if (isFa) "در دسترس نیست" else "Unavailable"

    fun formatTs(ts: Long): String {
        return if (ts > 0L) {
            JalaliCalendar.formatTimestamp(
                epochMillis = ts,
                calendarType = calendarType,
                language = language,
            )
        } else {
            unknownText
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (isFa) "سلامت اتصال فروشگاه" else "Store Connection Health",
                        modifier = Modifier.semantics { heading() },
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("health_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = if (isFa) "بازگشت" else "Back",
                        )
                    }
                },
            )
        },
        containerColor = colorScheme.background,
    ) { padding ->
        if (targetStore == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp)
                    .testTag("health_missing_store_state"),
                contentAlignment = Alignment.Center,
            ) {
                EmptyStateView(
                    title = if (isFa) "فروشگاه یافت نشد" else "Store not found",
                    subtitle = if (isFa) {
                        "فروشگاه مورد نظر یافت نشد یا ممکن است حذف شده باشد."
                    } else {
                        "The selected store could not be found or has been removed."
                    },
                    actionLabel = if (isFa) "بازگشت" else "Go back",
                    onAction = onBack,
                    showIllustration = false,
                )
            }
            return@Scaffold
        }

        val domain = remember(targetStore.baseUrl) {
            DiagnosticSanitizer.extractDomain(targetStore.baseUrl)
        }
        val errorText = (if (isFa) snapshot.sanitizedErrorFa else snapshot.sanitizedErrorEn).trim()
        val hintText = (if (isFa) snapshot.hintFa else snapshot.hintEn).trim()
        val httpBadge = StoreHealthViewMath.formatHttpBadge(snapshot.lastHttpCode, isFa)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 780.dp)
                    .testTag("health_list"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Hero Store Identity + Overall Status + Actions
                item(key = "health_hero") {
                    WooCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                StoreFaviconAvatar(
                                    faviconUrl = targetStore.faviconUrl,
                                    contentDescription = targetStore.name,
                                    size = 46.dp,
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
                                        color = colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }

                            Surface(
                                color = statusColor.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("health_overall_status_badge"),
                            ) {
                                FlowRow(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    itemVerticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .background(statusColor.copy(alpha = 0.18f)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = statusIcon,
                                                contentDescription = snapshot.status.label(language),
                                                tint = statusColor,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                        Column {
                                            Text(
                                                text = if (isFa) "وضعیت کلی اتصال" else "Overall Status",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colorScheme.onSurfaceVariant,
                                            )
                                            Text(
                                                text = snapshot.status.label(language),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = statusColor,
                                            )
                                        }
                                    }
                                    if (snapshot.checkedAt > 0L) {
                                        Text(
                                            text = formatTs(snapshot.checkedAt),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFeatureSettings = "tnum",
                                            ),
                                            color = colorScheme.onSurfaceVariant,
                                        )
                                    } else {
                                        Text(
                                            text = if (isFa) "هنوز بررسی نشده" else "Not yet checked",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }

                            AdaptiveTwoButtonRow(
                                spacing = 10.dp,
                                minEffectivePerButtonDp = 148f,
                                primaryFirstWhenStacked = true,
                                primary = { m ->
                                    Button(
                                        onClick = onTestConnection,
                                        enabled = !isChecking,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = m
                                            .heightIn(min = 48.dp)
                                            .testTag("health_test_connection_button"),
                                    ) {
                                        if (isChecking) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                strokeWidth = 2.dp,
                                                color = colorScheme.onPrimary,
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            SingleLineLabel(if (isFa) "در حال بررسی..." else "Testing...")
                                        } else {
                                            Icon(
                                                imageVector = Icons.Outlined.NetworkCheck,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            SingleLineLabel(if (isFa) "بررسی اتصال" else "Test Connection")
                                        }
                                    }
                                },
                                secondary = { m ->
                                    OutlinedButton(
                                        onClick = onCopyReport,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = m
                                            .heightIn(min = 48.dp)
                                            .testTag("health_copy_report_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.ContentCopy,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        SingleLineLabel(if (isFa) "کپی گزارش" else "Copy Report")
                                    }
                                },
                            )
                        }
                    }
                }

                // Diagnostics & Troubleshooting Guidance Card
                val showGuidance = errorText.isNotBlank() || hintText.isNotBlank()
                item(key = "health_guidance") {
                    val guidanceCard: @Composable () -> Unit = {
                        WooCard(modifier = Modifier.testTag("health_guidance_card")) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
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
                                        color = statusColor.copy(alpha = 0.12f),
                                        shape = RoundedCornerShape(10.dp),
                                    ) {
                                        FlowRow(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                            itemVerticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Info,
                                                contentDescription = null,
                                                tint = statusColor,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Text(
                                                text = snapshot.errorCategory.label(language),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = statusColor,
                                            )
                                            if (httpBadge != null) {
                                                Surface(
                                                    color = colorScheme.surface.copy(alpha = 0.7f),
                                                    shape = RoundedCornerShape(6.dp),
                                                ) {
                                                    Text(
                                                        text = httpBadge,
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontFeatureSettings = "tnum",
                                                        ),
                                                        color = colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                if (errorText.isNotBlank()) {
                                    Text(
                                        text = errorText,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        color = colorScheme.onSurface,
                                    )
                                }
                                if (hintText.isNotBlank()) {
                                    Text(
                                        text = hintText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                    if (reducedMotion) {
                        if (showGuidance) guidanceCard()
                    } else {
                        AnimatedVisibility(visible = showGuidance) {
                            guidanceCard()
                        }
                    }
                }

                // Connection & API Details Card
                item(key = "health_api_details") {
                    WooCard(modifier = Modifier.testTag("health_api_details")) {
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
                                accent = if (isOnline) palette.positive else colorScheme.error,
                            )
                            HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.55f))
                            HealthRow(
                                icon = Icons.Outlined.Cloud,
                                label = if (isFa) "دسترس‌پذیری WooCommerce API" else "WooCommerce REST API",
                                value = snapshot.apiAvailable.label(language),
                                accent = toneColor(StoreHealthViewMath.resolveApiTone(snapshot.apiAvailable), palette, colorScheme),
                            )
                            HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.55f))
                            HealthRow(
                                icon = Icons.Outlined.Key,
                                label = if (isFa) "وضعیت احراز هویت API" else "API authentication",
                                value = snapshot.authStatus.label(language),
                                accent = toneColor(StoreHealthViewMath.resolveAuthTone(snapshot.authStatus), palette, colorScheme),
                            )
                            HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.55f))
                            HealthRow(
                                icon = Icons.Outlined.VerifiedUser,
                                label = if (isFa) "وضعیت مجوز API" else "API permissions",
                                value = snapshot.permissionStatus.label(language),
                                accent = toneColor(StoreHealthViewMath.resolvePermissionTone(snapshot.permissionStatus), palette, colorScheme),
                            )
                            HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.55f))
                            HealthRow(
                                icon = Icons.Outlined.Speed,
                                label = if (isFa) "زمان پاسخ API" else "API response time",
                                value = DiagnosticReportBuilder.formatDuration(snapshot.responseTimeMs, language),
                                accent = colorScheme.primary,
                                tabularNumbers = true,
                            )
                            HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.55f))
                            HealthRow(
                                icon = Icons.Outlined.Schedule,
                                label = if (isFa) "آخرین درخواست موفق API" else "Last successful API request",
                                value = formatTs(snapshot.lastApiSuccessAt),
                                accent = if (snapshot.lastApiSuccessAt > 0L) palette.positive else colorScheme.onSurfaceVariant,
                                tabularNumbers = true,
                            )
                        }
                    }
                }

                // Synchronization & Notification Status Card
                item(key = "health_sync_notifications") {
                    WooCard(modifier = Modifier.testTag("health_sync_notifications")) {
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
                                accent = toneColor(StoreHealthViewMath.resolveSyncSuccessTone(snapshot.lastSyncSuccessAt), palette, colorScheme),
                                tabularNumbers = true,
                            )
                            HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.55f))
                            HealthRow(
                                icon = Icons.Outlined.CloudOff,
                                label = if (isFa) "آخرین همگام‌سازی ناموفق" else "Last failed sync",
                                value = if (snapshot.lastSyncFailureAt > 0L) formatTs(snapshot.lastSyncFailureAt)
                                else (if (isFa) "ثبت نشده" else "None recorded"),
                                accent = toneColor(StoreHealthViewMath.resolveSyncFailureTone(snapshot.lastSyncFailureAt), palette, colorScheme),
                                tabularNumbers = true,
                            )
                            HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.55f))
                            HealthRow(
                                icon = Icons.Outlined.Sync,
                                label = if (isFa) "وضعیت همگام‌سازی پس‌زمینه" else "Background sync status",
                                value = bgSyncStatus,
                                accent = colorScheme.primary,
                            )
                            HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.55f))
                            HealthRow(
                                icon = if (notifPermissionGranted == true) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsOff,
                                label = if (isFa) "مجوز اعلان‌های سیستم" else "Notification permission",
                                value = when (notifPermissionGranted) {
                                    true -> if (isFa) "اعطا شده" else "Granted"
                                    false -> if (isFa) "اعطا نشده" else "Not granted"
                                    null -> unavailableText
                                },
                                accent = toneColor(StoreHealthViewMath.resolveNotificationPermissionTone(notifPermissionGranted), palette, colorScheme),
                            )
                        }
                    }
                }

                // Read-Only Guarantee & Battery Notice Card
                item(key = "health_notices") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Shield,
                                    contentDescription = null,
                                    tint = palette.positive,
                                    modifier = Modifier.size(16.dp).padding(top = 1.dp),
                                )
                                Text(
                                    text = if (isFa) {
                                        "بررسی اتصال تنها یک درخواست فقط‌خواندنی و سبک ارسال می‌کند و هیچ تغییری در سفارش‌ها، محصولات، قیمت، موجودی یا تنظیمات فروشگاه ایجاد نمی‌کند."
                                    } else {
                                        "Test Connection performs a lightweight read-only request and never modifies orders, products, prices, stock, customers, or store settings."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colorScheme.onSurfaceVariant,
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.BatterySaver,
                                    contentDescription = null,
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp).padding(top = 1.dp),
                                )
                                Text(
                                    text = if (isFa) {
                                        "توجه: همگام‌سازی پس‌زمینه از طریق Android WorkManager انجام می‌شود و به دلیل محدودیت‌های باتری و Doze سیستم‌عامل، زمان اجرای دقیق یا اعلان لحظه‌ای تضمین نمی‌شود."
                                    } else {
                                        "Note: Background checks run via Android WorkManager. Due to OS battery and Doze limits, exact intervals and real-time push delivery are not guaranteed."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun toneColor(
    tone: HealthTone,
    palette: WooAnalyticsPalette,
    colorScheme: ColorScheme,
): Color = when (tone) {
    HealthTone.POSITIVE -> palette.positive
    HealthTone.WARNING -> palette.warning
    HealthTone.ERROR -> colorScheme.error
    HealthTone.NEUTRAL -> colorScheme.onSurfaceVariant
}

private fun statusIconFor(status: ConnectionHealthStatus): ImageVector = when (status) {
    ConnectionHealthStatus.HEALTHY -> Icons.Outlined.CheckCircle
    ConnectionHealthStatus.LIMITED -> Icons.Outlined.WarningAmber
    ConnectionHealthStatus.AUTH_REQUIRED -> Icons.Outlined.Lock
    ConnectionHealthStatus.FAILED -> Icons.Outlined.ErrorOutline
    ConnectionHealthStatus.OFFLINE -> Icons.Outlined.CloudOff
    ConnectionHealthStatus.NOT_CHECKED -> Icons.AutoMirrored.Outlined.HelpOutline
}

@Composable
private fun HealthRow(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    tabularNumbers: Boolean = false,
) {
    val fontScale = LocalDensity.current.fontScale
    val valueStyle = if (tabularNumbers) {
        MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum")
    } else {
        MaterialTheme.typography.bodySmall
    }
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
                    style = valueStyle,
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
                    style = valueStyle,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
