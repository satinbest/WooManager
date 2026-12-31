package com.example.feature.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.AdaptiveChipFlowRow
import com.example.core.designsystem.AdaptiveTwoButtonRow
import com.example.core.designsystem.SingleLineLabel
import com.example.core.designsystem.WooCard
import com.example.core.designsystem.WooMotion
import com.example.core.designsystem.WooRadius
import com.example.core.designsystem.WooSpacing
import com.example.core.designsystem.rememberReducedMotion
import com.example.core.designsystem.rememberWooAnalyticsPalette
import com.example.core.designsystem.shouldStackRow
import com.example.core.localization.AppLanguage
import com.example.core.localization.CalendarType
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.PersianNumbers
import com.example.core.localization.ThemeMode
import com.example.core.security.BiometricLockHelper
import com.example.core.security.UserSettings
import com.example.domain.model.StoreConnection
import com.example.feature.notifications.StoreNotificationHelper
import com.example.ui.WooAppViewModel

@Composable
fun SettingsScreen(
    viewModel: WooAppViewModel,
    onBack: () -> Unit,
    onOpenInvoiceSettings: () -> Unit = {},
    onOpenStoreHealth: (String) -> Unit = {},
    onOpenAppUpdates: () -> Unit = {},
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val activeStore by viewModel.activeStore.collectAsStateWithLifecycle()
    val isFa = settings.language == AppLanguage.FA
    val canUseBiometrics = remember { BiometricLockHelper.canAuthenticate(context) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            val safeInterval = settings.notificationIntervalMinutes.coerceIn(
                StoreNotificationHelper.MIN_INTERVAL_MINUTES,
                StoreNotificationHelper.MAX_INTERVAL_MINUTES,
            )
            viewModel.setNotificationSettings(true, safeInterval)
            StoreNotificationHelper.schedulePeriodicCheck(context, true, safeInterval)
        } else {
            viewModel.emitMessage(if (isFa) "مجوز اعلان داده نشد." else "Notification permission denied.")
        }
    }

    SettingsContent(
        settings = settings,
        activeStore = activeStore,
        canUseBiometrics = canUseBiometrics,
        onBack = onBack,
        onLanguageChange = { viewModel.setLanguage(it) },
        onCalendarChange = { viewModel.setCalendarType(it) },
        onThemeChange = { viewModel.setThemeMode(it) },
        onConvertIrrToTomanChange = { viewModel.setConvertIrrToToman(it) },
        onLowStockThresholdChange = { viewModel.setLowStockThreshold(SettingsMath.clampLowStockThreshold(it)) },
        onBiometricToggle = { enable ->
            if (!enable) {
                viewModel.setBiometricLock(false)
                viewModel.emitMessage(if (isFa) "قفل بیومتریک غیرفعال شد." else "Biometric lock disabled.")
            } else {
                val activity = BiometricLockHelper.findFragmentActivity(context)
                if (activity == null) {
                    viewModel.emitMessage(if (isFa) "امکان اجرای پنجره اثر انگشت وجود ندارد." else "Unable to launch biometric prompt.")
                } else {
                    BiometricLockHelper.authenticate(
                        activity = activity,
                        isFa = isFa,
                        onSuccess = {
                            viewModel.setBiometricLock(true)
                            viewModel.unlockApp()
                            viewModel.emitMessage(if (isFa) "قفل اثر انگشت با موفقیت فعال شد." else "Biometric lock enabled.")
                        },
                        onError = { err -> viewModel.emitMessage(err) },
                    )
                }
            }
        },
        onNotificationsToggle = { enabled ->
            if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                val safeInterval = settings.notificationIntervalMinutes.coerceIn(
                    StoreNotificationHelper.MIN_INTERVAL_MINUTES,
                    StoreNotificationHelper.MAX_INTERVAL_MINUTES,
                )
                viewModel.setNotificationSettings(enabled, safeInterval)
                StoreNotificationHelper.schedulePeriodicCheck(context, enabled, safeInterval)
            }
        },
        onApplyIntervalMinutes = { mins ->
            val safe = mins.coerceIn(
                StoreNotificationHelper.MIN_INTERVAL_MINUTES,
                StoreNotificationHelper.MAX_INTERVAL_MINUTES,
            )
            viewModel.setNotificationSettings(true, safe)
            StoreNotificationHelper.schedulePeriodicCheck(context, true, safe)
            val label = SettingsMath.formatIntervalLabel(safe, isFa)
            viewModel.emitMessage(
                if (isFa) "بررسی دوره‌ای روی $label تنظیم شد." else "Check interval set to $label.",
            )
        },
        onCheckNotificationsNow = {
            StoreNotificationHelper.runImmediateCheck(context)
            viewModel.emitMessage(if (isFa) "بررسی فوری سفارش‌ها و موجودی آغاز شد." else "Immediate check queued.")
        },
        onToggleCategory = { cat, enabled -> viewModel.setNotificationCategoryEnabled(cat, enabled) },
        onRetentionChange = { days, label ->
            viewModel.setNotificationRetentionDays(days)
            viewModel.emitMessage(
                if (isFa) "سیاست نگهداری تاریخچه ذخیره شد: $label" else "Retention updated: $label",
            )
        },
        onOpenInvoiceSettings = onOpenInvoiceSettings,
        onOpenStoreHealth = onOpenStoreHealth,
        onClearActiveStoreCache = { viewModel.clearActiveStoreCache() },
        updateSectionContent = {
            AppUpdateSectionCard(
                viewModel = viewModel,
                onOpenUpdates = onOpenAppUpdates,
            )
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsContent(
    settings: UserSettings,
    activeStore: StoreConnection?,
    canUseBiometrics: Boolean,
    onBack: () -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onCalendarChange: (CalendarType) -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onConvertIrrToTomanChange: (Boolean) -> Unit,
    onLowStockThresholdChange: (Int) -> Unit,
    onBiometricToggle: (Boolean) -> Unit,
    onNotificationsToggle: (Boolean) -> Unit,
    onApplyIntervalMinutes: (Int) -> Unit,
    onCheckNotificationsNow: () -> Unit,
    onToggleCategory: (String, Boolean) -> Unit,
    onRetentionChange: (Int, String) -> Unit,
    onOpenInvoiceSettings: () -> Unit,
    onOpenStoreHealth: (String) -> Unit,
    onClearActiveStoreCache: () -> Unit,
    updateSectionContent: (@Composable () -> Unit)? = null,
) {
    val strings = LocalAppStrings.current
    val palette = rememberWooAnalyticsPalette()
    val reducedMotion = rememberReducedMotion()
    val isFa = settings.language == AppLanguage.FA

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface,
                ),
                title = {
                    Text(
                        text = strings.moreSettings,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = if (isFa) "بازگشت" else "Back",
                        )
                    }
                },
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 820.dp)
                    .testTag("settings_list"),
                contentPadding = PaddingValues(
                    horizontal = WooSpacing.screenHorizontal,
                    vertical = 12.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // 1. Appearance & Localization
                item(key = "settings_appearance") {
                    WooCard {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            SettingsCardHeader(
                                icon = Icons.Outlined.Palette,
                                title = if (isFa) "زبان، تقویم و ظاهر" else "Language, Calendar & Theme",
                            )
                            Text(
                                text = if (isFa) "زبان برنامه" else "Language",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Medium,
                            )
                            AdaptiveChipFlowRow {
                                FilterChip(
                                    selected = settings.language == AppLanguage.FA,
                                    onClick = { onLanguageChange(AppLanguage.FA) },
                                    label = { SingleLineLabel("فارسی (RTL)") },
                                    modifier = Modifier.testTag("settings_lang_fa"),
                                )
                                FilterChip(
                                    selected = settings.language == AppLanguage.EN,
                                    onClick = { onLanguageChange(AppLanguage.EN) },
                                    label = { SingleLineLabel("English (LTR)") },
                                    modifier = Modifier.testTag("settings_lang_en"),
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                            Text(
                                text = if (isFa) "تقویم نمایشی" else "Calendar",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Medium,
                            )
                            AdaptiveChipFlowRow {
                                FilterChip(
                                    selected = settings.calendarType == CalendarType.JALALI,
                                    onClick = { onCalendarChange(CalendarType.JALALI) },
                                    label = { SingleLineLabel(if (isFa) "تقویم شمسی" else "Jalali") },
                                    modifier = Modifier.testTag("settings_cal_jalali"),
                                )
                                FilterChip(
                                    selected = settings.calendarType == CalendarType.GREGORIAN,
                                    onClick = { onCalendarChange(CalendarType.GREGORIAN) },
                                    label = { SingleLineLabel(if (isFa) "تقویم میلادی" else "Gregorian") },
                                    modifier = Modifier.testTag("settings_cal_gregorian"),
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                            Text(
                                text = if (isFa) "پوسته ظاهری" else "Theme",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Medium,
                            )
                            AdaptiveChipFlowRow {
                                FilterChip(
                                    selected = settings.themeMode == ThemeMode.SYSTEM,
                                    onClick = { onThemeChange(ThemeMode.SYSTEM) },
                                    label = { SingleLineLabel(if (isFa) "سیستم" else "System") },
                                    modifier = Modifier.testTag("settings_theme_system"),
                                )
                                FilterChip(
                                    selected = settings.themeMode == ThemeMode.LIGHT,
                                    onClick = { onThemeChange(ThemeMode.LIGHT) },
                                    label = { SingleLineLabel(if (isFa) "روشن" else "Light") },
                                    modifier = Modifier.testTag("settings_theme_light"),
                                )
                                FilterChip(
                                    selected = settings.themeMode == ThemeMode.DARK,
                                    onClick = { onThemeChange(ThemeMode.DARK) },
                                    label = { SingleLineLabel(if (isFa) "تاریک" else "Dark") },
                                    modifier = Modifier.testTag("settings_theme_dark"),
                                )
                            }
                        }
                    }
                }

                // 2. Currency & Inventory
                item(key = "settings_currency") {
                    WooCard {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            SettingsCardHeader(
                                icon = Icons.Outlined.Payments,
                                title = if (isFa) "واحد پول و انبار" else "Currency & Inventory",
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f).padding(end = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = if (isFa) "تبدیل ریال به تومان" else "Display IRR as Toman",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Text(
                                        text = if (isFa) {
                                            "فقط نمایشی است و وقتی ارز واقعی فروشگاه IRR باشد اعمال می‌شود (مقادیر API تغییر نمی‌کنند)."
                                        } else {
                                            "Display-only conversion when store currency is IRR (API values remain unchanged)."
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = settings.convertIrrToToman,
                                    onCheckedChange = onConvertIrrToTomanChange,
                                    modifier = Modifier.testTag("settings_toman_switch"),
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = if (isFa) "آستانه هشدار موجودی کم" else "Low stock threshold",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Text(
                                        text = if (isFa) "برای هشدارهای کمبود موجودی در همگام‌سازی" else "Triggers low-stock alerts during sync",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { onLowStockThresholdChange(settings.lowStockThreshold - 1) },
                                        enabled = settings.lowStockThreshold > 1,
                                        modifier = Modifier.testTag("settings_low_stock_minus"),
                                    ) {
                                        Icon(
                                            Icons.Outlined.Remove,
                                            contentDescription = if (isFa) "کاهش آستانه موجودی" else "Decrease threshold",
                                        )
                                    }
                                    Text(
                                        text = PersianNumbers.formatDigits(settings.lowStockThreshold.toString(), isFa),
                                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 4.dp).testTag("settings_low_stock_value"),
                                    )
                                    IconButton(
                                        onClick = { onLowStockThresholdChange(settings.lowStockThreshold + 1) },
                                        enabled = settings.lowStockThreshold < 999,
                                        modifier = Modifier.testTag("settings_low_stock_plus"),
                                    ) {
                                        Icon(
                                            Icons.Outlined.Add,
                                            contentDescription = if (isFa) "افزایش آستانه موجودی" else "Increase threshold",
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. Security
                item(key = "settings_security") {
                    WooCard {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SettingsCardHeader(
                                icon = Icons.Outlined.Lock,
                                title = if (isFa) "امنیت برنامه" else "Security",
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f).padding(end = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = if (isFa) "قفل با اثر انگشت یا رمز دستگاه" else "Biometric / Device Credential Lock",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    when {
                                        !canUseBiometrics -> {
                                            Text(
                                                text = if (isFa) "روی این دستگاه قفل بیومتریک تنظیم نشده است" else "No biometric/device lock configured on this device",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.testTag("settings_biometric_unavailable"),
                                            )
                                        }
                                        settings.biometricLockEnabled -> {
                                            Text(
                                                text = if (isFa) "فعال — هنگام باز کردن برنامه تأیید هویت می‌شود" else "Active — required when launching the app",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.positive,
                                            )
                                        }
                                        else -> {
                                            Text(
                                                text = if (isFa) "برای فعال‌سازی، تأیید هویت انجام می‌شود" else "Requires verification before enabling",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                                Switch(
                                    checked = settings.biometricLockEnabled,
                                    enabled = canUseBiometrics,
                                    onCheckedChange = onBiometricToggle,
                                    modifier = Modifier.testTag("settings_biometric_switch"),
                                )
                            }
                        }
                    }
                }

                // 4. Notifications & Sync
                item(key = "settings_notifications") {
                    NotificationSettingsCard(
                        settings = settings,
                        isFa = isFa,
                        reducedMotion = reducedMotion,
                        onNotificationsToggle = onNotificationsToggle,
                        onApplyIntervalMinutes = onApplyIntervalMinutes,
                        onCheckNotificationsNow = onCheckNotificationsNow,
                        onToggleCategory = onToggleCategory,
                        onRetentionChange = onRetentionChange,
                    )
                }

                // 5. Additional entries
                item(key = "settings_invoice_entry") {
                    SettingsNavigationCard(
                        icon = Icons.Outlined.ReceiptLong,
                        title = if (isFa) "مدیریت و تنظیمات فاکتور ساز" else "Invoice Builder Settings",
                        subtitle = if (isFa) {
                            "مشخصات فروشنده، عنوان، QR کد، زبان و پیش‌نمایش نمونه فاکتور PDF"
                        } else {
                            "Seller profile, titles, QR code, defaults & live PDF preview"
                        },
                        onClick = onOpenInvoiceSettings,
                        testTag = "settings_open_invoice_builder",
                    )
                }

                activeStore?.let { currentStore ->
                    item(key = "settings_health_entry") {
                        SettingsNavigationCard(
                            icon = Icons.Outlined.NetworkCheck,
                            title = if (isFa) "سلامت اتصال فروشگاه" else "Store Connection Health",
                            subtitle = if (isFa) {
                                "بررسی اتصال API، خطایابی، وضعیت همگام‌سازی و گزارش عیب‌یابی"
                            } else {
                                "Test API connectivity, sync status & sanitized diagnostic report"
                            },
                            onClick = { onOpenStoreHealth(currentStore.id) },
                            testTag = "settings_open_store_health",
                        )
                    }
                }

                if (updateSectionContent != null) {
                    item(key = "settings_app_update") {
                        updateSectionContent()
                    }
                }

                item(key = "settings_clear_cache") {
                    OutlinedButton(
                        onClick = onClearActiveStoreCache,
                        enabled = activeStore != null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("settings_clear_cache_button"),
                    ) {
                        Icon(Icons.Outlined.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        SingleLineLabel(if (isFa) "پاک‌سازی کش فروشگاه" else "Clear Store Cache")
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationSettingsCard(
    settings: UserSettings,
    isFa: Boolean,
    reducedMotion: Boolean,
    onNotificationsToggle: (Boolean) -> Unit,
    onApplyIntervalMinutes: (Int) -> Unit,
    onCheckNotificationsNow: () -> Unit,
    onToggleCategory: (String, Boolean) -> Unit,
    onRetentionChange: (Int, String) -> Unit,
) {
    var customIntervalText by remember(settings.notificationIntervalMinutes) {
        val useHours = settings.notificationIntervalMinutes >= 120 && settings.notificationIntervalMinutes % 60 == 0
        mutableStateOf(
            if (useHours) (settings.notificationIntervalMinutes / 60).toString()
            else settings.notificationIntervalMinutes.toString(),
        )
    }
    var unitIsHours by remember(settings.notificationIntervalMinutes) {
        mutableStateOf(settings.notificationIntervalMinutes >= 120 && settings.notificationIntervalMinutes % 60 == 0)
    }
    var intervalError by remember { mutableStateOf<String?>(null) }

    val currentIntervalFormatted = remember(settings.notificationIntervalMinutes, isFa) {
        SettingsMath.formatIntervalLabel(settings.notificationIntervalMinutes, isFa)
    }

    WooCard(
        modifier = Modifier.animateContentSize(animationSpec = if (reducedMotion) tween(0) else WooMotion.crispSpring()),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SettingsCardHeader(
                icon = Icons.Outlined.NotificationsActive,
                title = if (isFa) "اعلان‌های دوره‌ای (WorkManager)" else "Periodic Alerts (WorkManager)",
            )
            Text(
                text = if (isFa) {
                    "به‌دلیل نبود سرور واسط، بررسی سفارش‌های جدید و موجودی کم به‌صورت دوره‌ای و بهینه انجام می‌شود (Push لحظه‌ای نیست)."
                } else {
                    "Checks run periodically in the background respecting battery limits (not real-time push)."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = if (isFa) "فعال‌سازی اعلان دوره‌ای" else "Enable periodic checks",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    if (settings.notificationsEnabled) {
                        Text(
                            text = if (isFa) "زمان‌بندی فعلی: $currentIntervalFormatted" else "Current: $currentIntervalFormatted",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Switch(
                    checked = settings.notificationsEnabled,
                    onCheckedChange = onNotificationsToggle,
                    modifier = Modifier.testTag("settings_notifications_switch"),
                )
            }

            AnimatedVisibility(
                visible = settings.notificationsEnabled,
                enter = if (reducedMotion) fadeIn(tween(0)) else fadeIn(tween(WooMotion.FAST_MS)) + expandVertically(tween(WooMotion.STANDARD_MS)),
                exit = if (reducedMotion) fadeOut(tween(0)) else fadeOut(tween(110)) + shrinkVertically(tween(WooMotion.FAST_MS)),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AdaptiveChipFlowRow {
                        listOf(15, 30, 60, 120).forEach { mins ->
                            val label = if (mins >= 60 && mins % 60 == 0) {
                                if (isFa) "${PersianNumbers.formatDigits((mins / 60).toString(), true)} ساعت" else "${mins / 60}h"
                            } else {
                                if (isFa) "${PersianNumbers.formatDigits(mins.toString(), true)} دقیقه" else "${mins}m"
                            }
                            FilterChip(
                                selected = settings.notificationIntervalMinutes == mins,
                                onClick = {
                                    intervalError = null
                                    onApplyIntervalMinutes(mins)
                                },
                                label = { SingleLineLabel(label) },
                                modifier = Modifier.testTag("settings_interval_preset_$mins"),
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                    Text(
                        text = if (isFa) "تنظیم دستی بازه بررسی (۱۵ دقیقه تا ۷ روز)" else "Custom interval (15 minutes to 7 days)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    val fontScale = LocalDensity.current.fontScale
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val field: @Composable (Modifier) -> Unit = { m ->
                            OutlinedTextField(
                                value = customIntervalText,
                                onValueChange = { raw ->
                                    customIntervalText = SettingsMath.sanitizePositiveIntegerInput(raw, maxDigits = 5)
                                    intervalError = null
                                },
                                label = { Text(if (isFa) "مدت" else "Value") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                isError = intervalError != null,
                                modifier = m.testTag("custom_interval_input"),
                            )
                        }
                        val minChip: @Composable () -> Unit = {
                            FilterChip(
                                selected = !unitIsHours,
                                onClick = { unitIsHours = false; intervalError = null },
                                label = { SingleLineLabel(if (isFa) "دقیقه" else "Min") },
                                modifier = Modifier.testTag("interval_unit_minutes"),
                            )
                        }
                        val hourChip: @Composable () -> Unit = {
                            FilterChip(
                                selected = unitIsHours,
                                onClick = { unitIsHours = true; intervalError = null },
                                label = { SingleLineLabel(if (isFa) "ساعت" else "Hour") },
                                modifier = Modifier.testTag("interval_unit_hours"),
                            )
                        }
                        if (shouldStackRow(maxWidth, fontScale, 300f)) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                field(Modifier.fillMaxWidth())
                                AdaptiveChipFlowRow {
                                    minChip()
                                    hourChip()
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                field(Modifier.weight(1f))
                                minChip()
                                hourChip()
                            }
                        }
                    }
                    intervalError?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.testTag("settings_interval_error"),
                        )
                    }
                    AdaptiveTwoButtonRow(
                        minEffectivePerButtonDp = 148f,
                        primaryFirstWhenStacked = true,
                        primary = { btnMod ->
                            Button(
                                onClick = {
                                    when (val result = SettingsMath.validateCustomInterval(customIntervalText, unitIsHours)) {
                                        is IntervalValidationResult.Invalid -> {
                                            intervalError = result.message(isFa)
                                        }
                                        is IntervalValidationResult.Valid -> {
                                            intervalError = null
                                            onApplyIntervalMinutes(result.minutes)
                                        }
                                    }
                                },
                                modifier = btnMod.testTag("apply_custom_interval_button"),
                            ) {
                                Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                SingleLineLabel(if (isFa) "ذخیره زمان" else "Apply")
                            }
                        },
                        secondary = { btnMod ->
                            FilledTonalButton(
                                onClick = onCheckNotificationsNow,
                                modifier = btnMod.testTag("check_notifications_now_button"),
                            ) {
                                Icon(Icons.Outlined.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                SingleLineLabel(if (isFa) "بررسی الان" else "Check Now")
                            }
                        },
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
            Text(
                text = if (isFa) "انواع اعلان‌های فعال" else "Monitored event categories",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
            AdaptiveChipFlowRow {
                FilterChip(
                    selected = settings.notifyOrders,
                    onClick = { onToggleCategory("orders", !settings.notifyOrders) },
                    label = { SingleLineLabel(if (isFa) "سفارش‌ها" else "Orders") },
                    modifier = Modifier.testTag("settings_notify_orders_chip"),
                )
                FilterChip(
                    selected = settings.notifyInventory,
                    onClick = { onToggleCategory("inventory", !settings.notifyInventory) },
                    label = { SingleLineLabel(if (isFa) "موجودی" else "Inventory") },
                    modifier = Modifier.testTag("settings_notify_inventory_chip"),
                )
                FilterChip(
                    selected = settings.notifyReviews,
                    onClick = { onToggleCategory("reviews", !settings.notifyReviews) },
                    label = { SingleLineLabel(if (isFa) "دیدگاه‌ها" else "Reviews") },
                    modifier = Modifier.testTag("settings_notify_reviews_chip"),
                )
                FilterChip(
                    selected = settings.notifyConnectionErrors,
                    onClick = { onToggleCategory("connection", !settings.notifyConnectionErrors) },
                    label = { SingleLineLabel(if (isFa) "خطای اتصال" else "Connection") },
                    modifier = Modifier.testTag("settings_notify_connection_chip"),
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
            Text(
                text = if (isFa) "مدت نگهداری تاریخچه اعلان‌ها" else "Notification History Retention",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = if (isFa) {
                    "فعال کردن محدودیت زمانی، اعلان‌های قدیمی‌تر را به‌صورت خودکار حذف می‌کند (بدون ارسال مجدد اعلان‌های قدیمی)."
                } else {
                    "Enabling a retention limit automatically deletes older history records without re-triggering old alerts."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val retentionOptions = listOf(
                0 to (if (isFa) "همه اعلان‌ها" else "Keep all"),
                7 to (if (isFa) "۷ روز" else "7 days"),
                30 to (if (isFa) "۳۰ روز" else "30 days"),
                90 to (if (isFa) "۹۰ روز" else "90 days"),
            )
            AdaptiveChipFlowRow {
                retentionOptions.forEach { (days, label) ->
                    FilterChip(
                        selected = settings.notificationRetentionDays == days,
                        onClick = { onRetentionChange(days, label) },
                        label = { SingleLineLabel(label) },
                        modifier = Modifier.testTag("settings_retention_${days}_chip"),
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsCardHeader(
    icon: ImageVector,
    title: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun SettingsNavigationCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String,
) {
    WooCard(
        onClick = onClick,
        modifier = Modifier.testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(WooRadius.chip))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
