package com.example.core.security

import android.content.Context
import androidx.core.content.edit
import com.example.domain.model.ApiPermission
import com.example.domain.model.StoreConnection
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

@JsonClass(generateAdapter = true)
data class StoredStoreRecord(
    val id: String,
    val name: String,
    val baseUrl: String,
    val encryptedConsumerKey: String,
    val encryptedConsumerSecret: String,
    val encryptedWpUsername: String = "",
    val encryptedWpAppPassword: String = "",
    val permissionLevel: String = ApiPermission.READ_WRITE.name,
    val currencyCode: String = "IRR",
    val timezone: String = "UTC",
    val storeVersion: String = "",
    val lastSyncTimestamp: Long = 0L,
    val wpMediaEnabled: Boolean = false,
    val faviconUrl: String = "",
)

/**
 * Stores multiple WooCommerce store credentials encrypted with Android Keystore AES-256-GCM.
 * Never persists raw Consumer Key, Consumer Secret, or WordPress Application Password in plaintext.
 */
class StoreCredentialStore(
    context: Context,
    private val crypto: SecretCrypto = AndroidKeystoreCrypto(),
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val listType = Types.newParameterizedType(List::class.java, StoredStoreRecord::class.java)
    private val adapter = moshi.adapter<List<StoredStoreRecord>>(listType)

    private val _stores = MutableStateFlow(loadAll())
    val storesFlow: Flow<List<StoreConnection>> = _stores.asStateFlow()

    fun getAll(): List<StoreConnection> = _stores.value

    fun getById(id: String): StoreConnection? = _stores.value.firstOrNull { it.id == id }

    fun save(connection: StoreConnection): Boolean {
        val existing = loadRawRecordsOrNull() ?: return false
        val current = existing.filterNot { it.id == connection.id }.toMutableList()
        current.add(
            StoredStoreRecord(
                id = connection.id,
                name = connection.name,
                baseUrl = connection.baseUrl,
                encryptedConsumerKey = crypto.encrypt(connection.consumerKey),
                encryptedConsumerSecret = crypto.encrypt(connection.consumerSecret),
                encryptedWpUsername = if (connection.wpUsername.isNotEmpty()) crypto.encrypt(connection.wpUsername) else "",
                encryptedWpAppPassword = if (connection.wpAppPassword.isNotEmpty()) crypto.encrypt(connection.wpAppPassword) else "",
                permissionLevel = connection.permission.name,
                currencyCode = connection.currencyCode,
                timezone = connection.timezone,
                storeVersion = connection.wcVersion,
                lastSyncTimestamp = connection.lastSyncTimestamp,
                wpMediaEnabled = connection.wpUsername.isNotBlank() && connection.wpAppPassword.isNotBlank(),
                faviconUrl = connection.faviconUrl,
            )
        )
        persistRawRecords(current)
        _stores.value = current.mapNotNull(::decryptRecord)
        return true
    }

    fun updateLastSync(storeId: String, timestamp: Long) {
        val existing = loadRawRecordsOrNull() ?: return
        val current = existing.map { record ->
            if (record.id == storeId) record.copy(lastSyncTimestamp = timestamp) else record
        }
        persistRawRecords(current)
        _stores.value = current.mapNotNull(::decryptRecord)
    }

    fun updateFaviconUrl(storeId: String, faviconUrl: String) {
        if (faviconUrl.isBlank()) return
        val existing = loadRawRecordsOrNull() ?: return
        val current = existing.map { record ->
            if (record.id == storeId) record.copy(faviconUrl = faviconUrl) else record
        }
        persistRawRecords(current)
        _stores.value = current.mapNotNull(::decryptRecord)
    }

    fun delete(storeId: String): Boolean {
        val existing = loadRawRecordsOrNull() ?: return false
        val current = existing.filterNot { it.id == storeId }
        persistRawRecords(current)
        _stores.value = current.mapNotNull(::decryptRecord)
        return true
    }

    fun clearAll() {
        prefs.edit { remove(KEY_RECORDS) }
        _stores.value = emptyList()
    }

    /**
     * Returns emptyList() when storage is genuinely empty/blank, or null when non-blank JSON
     * cannot be parsed so callers never silently overwrite and destroy unreadable user records.
     */
    private fun loadRawRecordsOrNull(): List<StoredStoreRecord>? {
        val json = prefs.getString(KEY_RECORDS, null)
        if (json.isNullOrBlank()) return emptyList()
        return runCatching { adapter.fromJson(json) }.getOrNull()
    }

    private fun loadRawRecords(): List<StoredStoreRecord> = loadRawRecordsOrNull().orEmpty()

    private fun persistRawRecords(records: List<StoredStoreRecord>) {
        prefs.edit { putString(KEY_RECORDS, adapter.toJson(records)) }
    }

    private fun loadAll(): List<StoreConnection> = loadRawRecords().mapNotNull(::decryptRecord)

    private fun decryptRecord(record: StoredStoreRecord): StoreConnection? = runCatching {
        StoreConnection(
            id = record.id,
            name = record.name,
            baseUrl = record.baseUrl,
            consumerKey = crypto.decrypt(record.encryptedConsumerKey),
            consumerSecret = crypto.decrypt(record.encryptedConsumerSecret),
            wpUsername = if (record.encryptedWpUsername.isNotEmpty()) crypto.decrypt(record.encryptedWpUsername) else "",
            wpAppPassword = if (record.encryptedWpAppPassword.isNotEmpty()) crypto.decrypt(record.encryptedWpAppPassword) else "",
            permission = runCatching { ApiPermission.valueOf(record.permissionLevel) }
                .getOrDefault(ApiPermission.READ_WRITE),
            currencyCode = record.currencyCode,
            timezone = record.timezone,
            wcVersion = record.storeVersion,
            lastSyncTimestamp = record.lastSyncTimestamp,
            faviconUrl = record.faviconUrl,
        )
    }.getOrNull()

    companion object {
        private const val PREFS_NAME = "woomanager_encrypted_stores"
        private const val KEY_RECORDS = "encrypted_store_records_v1"
    }
}
