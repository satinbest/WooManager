package com.example.core.security

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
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
    val lowStockThreshold: Int = 5,
    val activeStoreId: String = "",
    val githubRepoSlug: String = "",
    val autoCheckUpdates: Boolean = true,
    val dismissedUpdateTag: String = "",
    val invoiceSellerName: String = "",
    val invoiceSellerPhone: String = "",
    val invoiceSellerAddress: String = "",
    val invoiceSellerPostalCode: String = "",
    val invoiceSellerTaxId: String = "",
    val invoiceFooterNote: String = "",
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
        val LOW_STOCK_THRESHOLD = intPreferencesKey("low_stock_threshold")
        val ACTIVE_STORE_ID = stringPreferencesKey("active_store_id")
        val GITHUB_REPO_SLUG = stringPreferencesKey("github_repo_slug")
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
        val DISMISSED_UPDATE_TAG = stringPreferencesKey("dismissed_update_tag")
        val INVOICE_SELLER_NAME = stringPreferencesKey("invoice_seller_name")
        val INVOICE_SELLER_PHONE = stringPreferencesKey("invoice_seller_phone")
        val INVOICE_SELLER_ADDRESS = stringPreferencesKey("invoice_seller_address")
        val INVOICE_SELLER_POSTAL_CODE = stringPreferencesKey("invoice_seller_postal_code")
        val INVOICE_SELLER_TAX_ID = stringPreferencesKey("invoice_seller_tax_id")
        val INVOICE_FOOTER_NOTE = stringPreferencesKey("invoice_footer_note")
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
            lowStockThreshold = (prefs[Keys.LOW_STOCK_THRESHOLD] ?: 5).coerceAtLeast(1),
            activeStoreId = prefs[Keys.ACTIVE_STORE_ID] ?: "",
            githubRepoSlug = prefs[Keys.GITHUB_REPO_SLUG] ?: "",
            autoCheckUpdates = prefs[Keys.AUTO_CHECK_UPDATES] ?: true,
            dismissedUpdateTag = prefs[Keys.DISMISSED_UPDATE_TAG] ?: "",
            invoiceSellerName = prefs[Keys.INVOICE_SELLER_NAME] ?: "",
            invoiceSellerPhone = prefs[Keys.INVOICE_SELLER_PHONE] ?: "",
            invoiceSellerAddress = prefs[Keys.INVOICE_SELLER_ADDRESS] ?: "",
            invoiceSellerPostalCode = prefs[Keys.INVOICE_SELLER_POSTAL_CODE] ?: "",
            invoiceSellerTaxId = prefs[Keys.INVOICE_SELLER_TAX_ID] ?: "",
            invoiceFooterNote = prefs[Keys.INVOICE_FOOTER_NOTE] ?: "",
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
}
