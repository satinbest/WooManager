package com.example.core.security

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.localization.AppLanguage
import com.example.core.localization.CalendarType
import com.example.core.localization.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.appPrefsDataStore by preferencesDataStore(name = "woomanager_prefs")

data class UserSettings(
    val language: AppLanguage = AppLanguage.FA,
    val calendarType: CalendarType = CalendarType.JALALI,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val convertIrrToToman: Boolean = true,
    val biometricLockEnabled: Boolean = false,
    val notificationsEnabled: Boolean = false,
    val notificationIntervalMinutes: Int = 30,
    val notificationRetentionDays: Int = 0, // 0 = Keep all, 7, 30, 90
    val notifyOrders: Boolean = true,
    val notifyInventory: Boolean = true,
    val notifyReviews: Boolean = true,
    val notifyConnectionErrors: Boolean = true,
    val lowStockThreshold: Int = 5,
    val activeStoreId: String = "",
    val githubRepoSlug: String = "", // Legacy preference preserved safely; ignored by fixed-source updater
    val autoCheckUpdates: Boolean = true,
    val dismissedUpdateTag: String = "",
    val lastUpdateCheckAt: Long = 0L,
    val lastSeenUpdateTag: String = "",
    val cachedUpdateJson: String = "",
    val lastUpdateDownloadId: Long = -1L,
    val lastUpdateDownloadTag: String = "",
    val invoiceSellerName: String = "",
    val invoiceSellerPhone: String = "",
    val invoiceSellerAddress: String = "",
    val invoiceSellerPostalCode: String = "",
    val invoiceSellerTaxId: String = "",
    val invoiceFooterNote: String = "",
    val invoiceDefaultLanguage: String = "APP", // APP, FA, EN
    val invoiceDefaultToman: Boolean = true,
    val invoiceTitleFa: String = "",
    val invoiceTitleEn: String = "",
    val invoiceShowQrCode: Boolean = true,
    val invoiceShowSku: Boolean = true,
    val invoiceShowStatus: Boolean = true,
    val invoiceShowCustomerNote: Boolean = true,
    val invoiceShowPaymentShipping: Boolean = true,
    val trackingSmsTemplate: String = com.example.domain.usecase.OrderTrackingHelper.DEFAULT_SMS_TEMPLATE_FA,
)

class AppPreferences(private val context: Context) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val CALENDAR_TYPE = stringPreferencesKey("calendar_type")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val CONVERT_IRR_TO_TOMAN = booleanPreferencesKey("convert_irr_to_toman")
        val BIOMETRIC_LOCK = booleanPreferencesKey("biometric_lock")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val NOTIFICATION_INTERVAL = intPreferencesKey("notification_interval_min")
        val NOTIFICATION_RETENTION_DAYS = intPreferencesKey("notification_retention_days")
        val NOTIFY_ORDERS = booleanPreferencesKey("notify_orders")
        val NOTIFY_INVENTORY = booleanPreferencesKey("notify_inventory")
        val NOTIFY_REVIEWS = booleanPreferencesKey("notify_reviews")
        val NOTIFY_CONNECTION_ERRORS = booleanPreferencesKey("notify_connection_errors")
        val LOW_STOCK_THRESHOLD = intPreferencesKey("low_stock_threshold")
        val ACTIVE_STORE_ID = stringPreferencesKey("active_store_id")
        val GITHUB_REPO_SLUG = stringPreferencesKey("github_repo_slug") // Legacy ignored key
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
        val DISMISSED_UPDATE_TAG = stringPreferencesKey("dismissed_update_tag")
        val LAST_UPDATE_CHECK_AT = longPreferencesKey("last_update_check_at")
        val LAST_SEEN_UPDATE_TAG = stringPreferencesKey("last_seen_update_tag")
        val CACHED_UPDATE_JSON = stringPreferencesKey("cached_update_json")
        val LAST_UPDATE_DOWNLOAD_ID = longPreferencesKey("last_update_download_id")
        val LAST_UPDATE_DOWNLOAD_TAG = stringPreferencesKey("last_update_download_tag")
        val INVOICE_SELLER_NAME = stringPreferencesKey("invoice_seller_name")
        val INVOICE_SELLER_PHONE = stringPreferencesKey("invoice_seller_phone")
        val INVOICE_SELLER_ADDRESS = stringPreferencesKey("invoice_seller_address")
        val INVOICE_SELLER_POSTAL_CODE = stringPreferencesKey("invoice_seller_postal_code")
        val INVOICE_SELLER_TAX_ID = stringPreferencesKey("invoice_seller_tax_id")
        val INVOICE_FOOTER_NOTE = stringPreferencesKey("invoice_footer_note")
        val INVOICE_DEFAULT_LANGUAGE = stringPreferencesKey("invoice_default_language")
        val INVOICE_DEFAULT_TOMAN = booleanPreferencesKey("invoice_default_toman")
        val INVOICE_TITLE_FA = stringPreferencesKey("invoice_title_fa")
        val INVOICE_TITLE_EN = stringPreferencesKey("invoice_title_en")
        val INVOICE_SHOW_QR = booleanPreferencesKey("invoice_show_qr")
        val INVOICE_SHOW_SKU = booleanPreferencesKey("invoice_show_sku")
        val INVOICE_SHOW_STATUS = booleanPreferencesKey("invoice_show_status")
        val INVOICE_SHOW_CUSTOMER_NOTE = booleanPreferencesKey("invoice_show_customer_note")
        val INVOICE_SHOW_PAYMENT_SHIPPING = booleanPreferencesKey("invoice_show_payment_shipping")
        val TRACKING_SMS_TEMPLATE = stringPreferencesKey("tracking_sms_template")
    }

    val settingsFlow: Flow<UserSettings> = context.appPrefsDataStore.data.map { prefs ->
        UserSettings(
            language = runCatching {
                AppLanguage.valueOf(prefs[Keys.LANGUAGE] ?: AppLanguage.FA.name)
            }.getOrDefault(AppLanguage.FA),
            calendarType = runCatching {
                CalendarType.valueOf(prefs[Keys.CALENDAR_TYPE] ?: CalendarType.JALALI.name)
            }.getOrDefault(CalendarType.JALALI),
            themeMode = runCatching {
                ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name)
            }.getOrDefault(ThemeMode.SYSTEM),
            convertIrrToToman = prefs[Keys.CONVERT_IRR_TO_TOMAN] ?: true,
            biometricLockEnabled = prefs[Keys.BIOMETRIC_LOCK] ?: false,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: false,
            notificationIntervalMinutes = (prefs[Keys.NOTIFICATION_INTERVAL] ?: 30).coerceAtLeast(15),
            notificationRetentionDays = when (prefs[Keys.NOTIFICATION_RETENTION_DAYS] ?: 0) {
                7, 30, 90 -> prefs[Keys.NOTIFICATION_RETENTION_DAYS] ?: 0
                else -> 0
            },
            notifyOrders = prefs[Keys.NOTIFY_ORDERS] ?: true,
            notifyInventory = prefs[Keys.NOTIFY_INVENTORY] ?: true,
            notifyReviews = prefs[Keys.NOTIFY_REVIEWS] ?: true,
            notifyConnectionErrors = prefs[Keys.NOTIFY_CONNECTION_ERRORS] ?: true,
            lowStockThreshold = (prefs[Keys.LOW_STOCK_THRESHOLD] ?: 5).coerceAtLeast(1),
            activeStoreId = prefs[Keys.ACTIVE_STORE_ID] ?: "",
            githubRepoSlug = prefs[Keys.GITHUB_REPO_SLUG] ?: "",
            autoCheckUpdates = prefs[Keys.AUTO_CHECK_UPDATES] ?: true,
            dismissedUpdateTag = prefs[Keys.DISMISSED_UPDATE_TAG] ?: "",
            lastUpdateCheckAt = (prefs[Keys.LAST_UPDATE_CHECK_AT] ?: 0L).coerceAtLeast(0L),
            lastSeenUpdateTag = prefs[Keys.LAST_SEEN_UPDATE_TAG] ?: "",
            cachedUpdateJson = prefs[Keys.CACHED_UPDATE_JSON] ?: "",
            lastUpdateDownloadId = prefs[Keys.LAST_UPDATE_DOWNLOAD_ID] ?: -1L,
            lastUpdateDownloadTag = prefs[Keys.LAST_UPDATE_DOWNLOAD_TAG] ?: "",
            invoiceSellerName = prefs[Keys.INVOICE_SELLER_NAME] ?: "",
            invoiceSellerPhone = prefs[Keys.INVOICE_SELLER_PHONE] ?: "",
            invoiceSellerAddress = prefs[Keys.INVOICE_SELLER_ADDRESS] ?: "",
            invoiceSellerPostalCode = prefs[Keys.INVOICE_SELLER_POSTAL_CODE] ?: "",
            invoiceSellerTaxId = prefs[Keys.INVOICE_SELLER_TAX_ID] ?: "",
            invoiceFooterNote = prefs[Keys.INVOICE_FOOTER_NOTE] ?: "",
            invoiceDefaultLanguage = prefs[Keys.INVOICE_DEFAULT_LANGUAGE] ?: "APP",
            invoiceDefaultToman = prefs[Keys.INVOICE_DEFAULT_TOMAN] ?: true,
            invoiceTitleFa = prefs[Keys.INVOICE_TITLE_FA] ?: "",
            invoiceTitleEn = prefs[Keys.INVOICE_TITLE_EN] ?: "",
            invoiceShowQrCode = prefs[Keys.INVOICE_SHOW_QR] ?: true,
            invoiceShowSku = prefs[Keys.INVOICE_SHOW_SKU] ?: true,
            invoiceShowStatus = prefs[Keys.INVOICE_SHOW_STATUS] ?: true,
            invoiceShowCustomerNote = prefs[Keys.INVOICE_SHOW_CUSTOMER_NOTE] ?: true,
            invoiceShowPaymentShipping = prefs[Keys.INVOICE_SHOW_PAYMENT_SHIPPING] ?: true,
            trackingSmsTemplate = prefs[Keys.TRACKING_SMS_TEMPLATE]
                ?.takeIf { it.isNotBlank() }
                ?: com.example.domain.usecase.OrderTrackingHelper.DEFAULT_SMS_TEMPLATE_FA,
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.appPrefsDataStore.edit { it[Keys.LANGUAGE] = language.name }
    }

    suspend fun setCalendarType(type: CalendarType) {
        context.appPrefsDataStore.edit { it[Keys.CALENDAR_TYPE] = type.name }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.appPrefsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setConvertIrrToToman(enabled: Boolean) {
        context.appPrefsDataStore.edit { it[Keys.CONVERT_IRR_TO_TOMAN] = enabled }
    }

    suspend fun setBiometricLockEnabled(enabled: Boolean) {
        context.appPrefsDataStore.edit { it[Keys.BIOMETRIC_LOCK] = enabled }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.appPrefsDataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setNotificationIntervalMinutes(minutes: Int) {
        context.appPrefsDataStore.edit { it[Keys.NOTIFICATION_INTERVAL] = minutes.coerceAtLeast(15) }
    }

    suspend fun setNotificationRetentionDays(days: Int) {
        val allowed = if (days in setOf(7, 30, 90)) days else 0
        context.appPrefsDataStore.edit { it[Keys.NOTIFICATION_RETENTION_DAYS] = allowed }
    }

    suspend fun setNotificationCategoryEnabled(category: String, enabled: Boolean) {
        context.appPrefsDataStore.edit { prefs ->
            when (category) {
                "orders" -> prefs[Keys.NOTIFY_ORDERS] = enabled
                "inventory" -> prefs[Keys.NOTIFY_INVENTORY] = enabled
                "reviews" -> prefs[Keys.NOTIFY_REVIEWS] = enabled
                "connection" -> prefs[Keys.NOTIFY_CONNECTION_ERRORS] = enabled
            }
        }
    }

    suspend fun setLowStockThreshold(threshold: Int) {
        context.appPrefsDataStore.edit { it[Keys.LOW_STOCK_THRESHOLD] = threshold.coerceAtLeast(1) }
    }

    suspend fun setActiveStoreId(storeId: String) {
        context.appPrefsDataStore.edit { it[Keys.ACTIVE_STORE_ID] = storeId }
    }

    suspend fun setGithubRepoSlug(slug: String) {
        context.appPrefsDataStore.edit { it[Keys.GITHUB_REPO_SLUG] = slug.trim() }
    }

    suspend fun setAutoCheckUpdates(enabled: Boolean) {
        context.appPrefsDataStore.edit { it[Keys.AUTO_CHECK_UPDATES] = enabled }
    }

    suspend fun setDismissedUpdateTag(tag: String) {
        context.appPrefsDataStore.edit { it[Keys.DISMISSED_UPDATE_TAG] = tag.trim() }
    }

    suspend fun setLastUpdateCheckAt(timestampMs: Long) {
        context.appPrefsDataStore.edit { it[Keys.LAST_UPDATE_CHECK_AT] = timestampMs.coerceAtLeast(0L) }
    }

    suspend fun setLastSeenUpdateTag(tag: String) {
        context.appPrefsDataStore.edit { it[Keys.LAST_SEEN_UPDATE_TAG] = tag.trim() }
    }

    suspend fun setCachedUpdateJson(json: String) {
        context.appPrefsDataStore.edit { it[Keys.CACHED_UPDATE_JSON] = json }
    }

    suspend fun setLastUpdateDownload(downloadId: Long, tag: String) {
        context.appPrefsDataStore.edit { prefs ->
            prefs[Keys.LAST_UPDATE_DOWNLOAD_ID] = downloadId
            prefs[Keys.LAST_UPDATE_DOWNLOAD_TAG] = tag.trim()
        }
    }

    suspend fun setInvoiceSellerProfile(
        sellerName: String,
        phone: String,
        address: String,
        postalCode: String,
        taxId: String,
        footerNote: String,
    ) {
        context.appPrefsDataStore.edit { prefs ->
            prefs[Keys.INVOICE_SELLER_NAME] = sellerName.trim()
            prefs[Keys.INVOICE_SELLER_PHONE] = phone.trim()
            prefs[Keys.INVOICE_SELLER_ADDRESS] = address.trim()
            prefs[Keys.INVOICE_SELLER_POSTAL_CODE] = postalCode.trim()
            prefs[Keys.INVOICE_SELLER_TAX_ID] = taxId.trim()
            prefs[Keys.INVOICE_FOOTER_NOTE] = footerNote.trim()
        }
    }

    suspend fun setInvoiceBuilderSettings(
        sellerName: String,
        phone: String,
        address: String,
        postalCode: String,
        taxId: String,
        footerNote: String,
        defaultLanguage: String,
        defaultToman: Boolean,
        titleFa: String,
        titleEn: String,
        showQrCode: Boolean,
        showSku: Boolean,
        showStatus: Boolean,
        showCustomerNote: Boolean,
        showPaymentShipping: Boolean,
    ) {
        context.appPrefsDataStore.edit { prefs ->
            prefs[Keys.INVOICE_SELLER_NAME] = sellerName.trim()
            prefs[Keys.INVOICE_SELLER_PHONE] = phone.trim()
            prefs[Keys.INVOICE_SELLER_ADDRESS] = address.trim()
            prefs[Keys.INVOICE_SELLER_POSTAL_CODE] = postalCode.trim()
            prefs[Keys.INVOICE_SELLER_TAX_ID] = taxId.trim()
            prefs[Keys.INVOICE_FOOTER_NOTE] = footerNote.trim()
            prefs[Keys.INVOICE_DEFAULT_LANGUAGE] = defaultLanguage
            prefs[Keys.INVOICE_DEFAULT_TOMAN] = defaultToman
            prefs[Keys.INVOICE_TITLE_FA] = titleFa.trim()
            prefs[Keys.INVOICE_TITLE_EN] = titleEn.trim()
            prefs[Keys.INVOICE_SHOW_QR] = showQrCode
            prefs[Keys.INVOICE_SHOW_SKU] = showSku
            prefs[Keys.INVOICE_SHOW_STATUS] = showStatus
            prefs[Keys.INVOICE_SHOW_CUSTOMER_NOTE] = showCustomerNote
            prefs[Keys.INVOICE_SHOW_PAYMENT_SHIPPING] = showPaymentShipping
        }
    }

    suspend fun setTrackingSmsTemplate(template: String) {
        val cleaned = template.trim().ifBlank {
            com.example.domain.usecase.OrderTrackingHelper.DEFAULT_SMS_TEMPLATE_FA
        }
        context.appPrefsDataStore.edit { it[Keys.TRACKING_SMS_TEMPLATE] = cleaned }
    }
}
