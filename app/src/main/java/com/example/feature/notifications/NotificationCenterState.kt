package com.example.feature.notifications

import com.example.core.localization.AppLanguage
import com.example.core.localization.CalendarType
import com.example.domain.model.StoreConnection
import java.time.ZoneId

data class NotificationDateSection(
    val dateKey: String,
    val label: String,
    val items: List<NotificationRecord>,
)

/**
 * Pure filtering, grouping, and set-based selection helpers for the Notification Center.
 *
 * Guarantees explicit set-equality semantics for Select All and ensures hidden, filtered-out,
 * or removed records can never linger in selection state or be deleted accidentally.
 */
object NotificationCenterMath {

    val supportedCategories: List<NotificationCategory> = listOf(
        NotificationCategory.ORDERS,
        NotificationCategory.INVENTORY,
        NotificationCategory.REVIEWS,
        NotificationCategory.CONNECTION,
        NotificationCategory.SYSTEM,
    )

    fun filterRecords(
        allRecords: List<NotificationRecord>,
        filter: NotificationFilterState,
    ): List<NotificationRecord> = allRecords.filter { rec ->
        val matchesRead = when (filter.readFilter) {
            NotificationReadFilter.ALL -> true
            NotificationReadFilter.UNREAD -> !rec.isRead
            NotificationReadFilter.READ -> rec.isRead
        }
        val isAppLevel = rec.storeId == NotificationRouter.APP_SCOPE_STORE_ID
        val matchesStore = when {
            filter.storeId.isNullOrBlank() -> true
            filter.category == NotificationCategory.SYSTEM && isAppLevel -> true
            else -> rec.storeId == filter.storeId
        }
        val matchesCategory = filter.category == null || rec.category == filter.category
        matchesRead && matchesStore && matchesCategory
    }

    fun groupByDate(
        records: List<NotificationRecord>,
        calendarType: CalendarType,
        language: AppLanguage,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): List<NotificationDateSection> = records
        .groupBy { NotificationFormatter.dateGroupKey(it.createdAt, zoneId) }
        .entries
        .sortedByDescending { it.key }
        .map { (date, items) ->
            val headerLabel = NotificationFormatter.formatDateSection(
                epochMillis = items.first().createdAt,
                calendarType = calendarType,
                language = language,
                nowMillis = nowMillis,
                zoneId = zoneId,
            )
            NotificationDateSection(
                dateKey = date.toString(),
                label = headerLabel,
                items = items,
            )
        }

    fun hasActiveFilter(filter: NotificationFilterState): Boolean =
        filter.readFilter != NotificationReadFilter.ALL ||
            !filter.storeId.isNullOrBlank() ||
            filter.category != null

    /**
     * Keeps only selected IDs that are currently visible under the active filter and still exist.
     */
    fun reconcileSelection(selectedIds: Set<Long>, visibleIds: Set<Long>): Set<Long> {
        if (selectedIds.isEmpty() || visibleIds.isEmpty()) return emptySet()
        return selectedIds.intersect(visibleIds)
    }

    /**
     * True iff there is at least one visible record and the exact visible set is selected.
     */
    fun areAllVisibleSelected(selectedIds: Set<Long>, visibleIds: Set<Long>): Boolean {
        if (visibleIds.isEmpty()) return false
        val effective = reconcileSelection(selectedIds, visibleIds)
        return effective == visibleIds
    }

    /**
     * Explicit set-based Select All / Deselect All toggle.
     * Fixes the size-only comparison defect where selecting hidden IDs of equal cardinality
     * previously cleared the selection instead of selecting all visible records.
     */
    fun toggleSelectAll(selectedIds: Set<Long>, visibleIds: Set<Long>): Set<Long> {
        if (visibleIds.isEmpty()) return emptySet()
        return if (areAllVisibleSelected(selectedIds, visibleIds)) emptySet() else visibleIds
    }

    fun toggleItemSelection(selectedIds: Set<Long>, targetId: Long, visibleIds: Set<Long>): Set<Long> {
        val base = reconcileSelection(selectedIds, visibleIds)
        if (targetId !in visibleIds) return base
        return if (targetId in base) base - targetId else base + targetId
    }

    fun affectedRecordsForSelection(
        selectedIds: Set<Long>,
        visibleRecords: List<NotificationRecord>,
    ): List<NotificationRecord> {
        if (selectedIds.isEmpty() || visibleRecords.isEmpty()) return emptyList()
        return visibleRecords.filter { it.id in selectedIds }
    }

    fun distinctStoreLabels(records: List<NotificationRecord>): List<String> =
        records
            .map { rec ->
                if (rec.storeId == NotificationRouter.APP_SCOPE_STORE_ID) "WooManager"
                else rec.storeName.ifBlank { rec.storeId }
            }
            .distinct()

    fun buildStoreOptions(
        stores: List<StoreConnection>,
        allRecords: List<NotificationRecord>,
    ): List<Pair<String, String>> {
        val map = linkedMapOf<String, String>()
        stores.forEach { map[it.id] = it.name }
        allRecords.forEach { rec ->
            if (rec.storeId != NotificationRouter.APP_SCOPE_STORE_ID && rec.storeId !in map) {
                map[rec.storeId] = rec.storeName.ifBlank { rec.storeId }
            }
        }
        return map.entries.map { it.key to it.value }
    }

    fun activeFilterStoreName(
        storeId: String?,
        stores: List<StoreConnection>,
        allRecords: List<NotificationRecord>,
    ): String? {
        val sid = storeId?.takeIf { it.isNotBlank() } ?: return null
        if (sid == NotificationRouter.APP_SCOPE_STORE_ID) return null
        return stores.firstOrNull { it.id == sid }?.name
            ?: allRecords.firstOrNull { it.storeId == sid }?.storeName?.takeIf { it.isNotBlank() }
            ?: sid
    }

    fun unreadCountForStore(allRecords: List<NotificationRecord>, storeId: String?): Int =
        if (storeId.isNullOrBlank()) {
            allRecords.count { !it.isRead }
        } else {
            allRecords.count { it.storeId == storeId && !it.isRead }
        }

    fun formatBulkDeleteScopeSummary(
        affected: List<NotificationRecord>,
        isFa: Boolean,
    ): String {
        val storeLabels = distinctStoreLabels(affected)
        return when {
            storeLabels.isEmpty() -> ""
            storeLabels.size == 1 ->
                if (isFa) "فروشگاه: ${storeLabels.first()}" else "Store: ${storeLabels.first()}"
            storeLabels.size == 2 ->
                if (isFa) "فروشگاه‌ها: ${storeLabels.joinToString("، ")}" else "Stores: ${storeLabels.joinToString(", ")}"
            else -> {
                val extra = storeLabels.size - 2
                val head = storeLabels.take(2).joinToString(if (isFa) "، " else ", ")
                if (isFa) "فروشگاه‌ها: $head و $extra فروشگاه دیگر" else "Stores: $head + $extra more"
            }
        }
    }
}
