# WooManager Architecture & Migration Notes (v1.0.7)

## 1. Notification Center & Unified Pipeline
- **Room Schema (`WooDatabase` v2 + `MIGRATION_1_2`)**:
  - Added `notifications` table (`NotificationRecordEntity`) with indexes on `storeId`, `createdAt`, `isRead`, `type`, and UNIQUE `(storeId, eventKey)`.
  - Added `index_notified_events_notifiedAt` index on `notified_events` for bounded ledger maintenance.
  - Non-destructive migration preserves 100% of existing cached orders, products, customers, reports, and deduplication records.
  - `fallbackToDestructiveMigration` is explicitly disabled.
- **Logical Separation of History vs Deduplication**:
  - `notifications` stores user-manageable history records with minimized, structured JSON payloads (`NotificationPayload`) so titles and descriptions dynamically localize in FA/EN and Jalali/Gregorian calendars.
  - `notified_events` is the deduplication ledger. Deleting, clearing, or retention-pruning history NEVER resets `notified_events`, ensuring previously processed events never re-alert during subsequent WorkManager runs.
  - Retention cleanup (`applyRetentionPolicy`) runs inline once per sync or when opening Notification Center / changing retention settings (minimum deduplication retention floor: 180 days).
- **Unified Dispatch (`StoreSyncWorker.dispatchEvent`)**:
  1. Checks per-category monitoring toggle (`notifyOrders`, `notifyInventory`, `notifyReviews`, `notifyConnectionErrors`).
  2. Computes deterministic positive 31-bit SHA-256 `systemNotificationId`.
  3. Atomically checks `notified_events` and inserts into `notifications` (works even when Android notification permission is denied).
  4. Posts Android system notification (`VISIBILITY_PRIVATE`) only when notifications are enabled and OS permission is granted.
  5. Reactive Room `Flow` updates the Dashboard Notification Bell badge (`hidden` at `0`, `99+`/`۹۹+` above 99).
  6. Store connection errors emit hourly category-throttled `STORE_CONNECTION_ERROR` records opening `StoreHealthScreen`.

## 2. Shared Deep-Linking Router (`NotificationRouter`)
- Supports `NEW_ORDER`, `ORDER_STATUS_CHANGE`, `LOW_STOCK`, `OUT_OF_STOCK`, `PRODUCT_REVIEW`, and `STORE_CONNECTION_ERROR` (`NotificationTarget.StoreHealth`).
- Both Android system notifications and in-app Notification Center items dispatch through the **exact same** `WooAppViewModel.pendingNotificationTarget` → `MainActivity` `LaunchedEffect` router.
- Opening a system notification automatically marks the matching in-app history record as read (`markNotificationReadByEvent`).
- `MainActivity` uses `android:launchMode="singleTop"` + `onNewIntent(...)`; targets persist in `SavedStateHandle` across biometric prompts and process recreation and execute strictly **after unlock** inside `WooMainShell`.
- All `PendingIntent`s are explicit, immutable (`FLAG_IMMUTABLE | FLAG_UPDATE_CURRENT`), and uniquely keyed by URI and request code per `(storeId, eventId, isAction)`.

## 3. Store Connection Health Center
- `ConnectionHealth.kt` defines 6 statuses (`HEALTHY`, `LIMITED`, `AUTH_REQUIRED`, `FAILED`, `OFFLINE`, `NOT_CHECKED`) and 17 conservative error categories.
- `WooRepository.runHealthCheck` performs lightweight, authenticated, strictly read-only `GET` probes (`products?page=1&per_page=1`, optional `settings/general`) and never claims write permissions.
- `DiagnosticSanitizer` redacts `ck_`, `cs_`, `Basic`, `Bearer`, credential query params, and email addresses before persistence or report export.

## 4. Background Synchronization (`StoreSyncWorker`)
- Uses **Android WorkManager** (`BackoffPolicy.EXPONENTIAL`, 30s base, max 4 attempts), `ExistingPeriodicWorkPolicy.UPDATE` for periodic jobs, and `ExistingWorkPolicy.KEEP` for manual checks.
- `SyncCoordinator.mutex` serializes manual and background runs.
- Syncs all connected stores independently so one unreachable store cannot block others.
- **Platform Limitation:** Subject to Android Doze, App Standby Buckets, battery saver, and OEM restrictions; exact intervals and real-time push delivery are not guaranteed.

## 5. Testing Coverage (v1.0.6)
- `NotificationCenterTest` (Robolectric API 36 + Room + SQLite `MIGRATION_1_2`): persistence, migration data preservation, indexes, unread counters, badge formatting, read/unread/bulk updates, delete + Undo restore, store-scoped vs global clear, non-recreation after delete/clear, retention pruning, category toggles, payload sanitization, 250-item history, and filter persistence.
- `NotificationRoutingTest` (Robolectric API 36): intent parsing for all 6 types, cross-store collision prevention, immutable body/action `PendingIntent`s, tampered payload rejection, config-change extra clearing, FA/EN resources, retry cap, mutex overlap, and biometric-lock preservation.
- `ConnectionHealthTest` (Robolectric API 36 + `MockWebServer`): read-only probe, offline handling, HTTP 403 limited state, 17-category classification, sanitization/report builder, and multi-store health isolation.
- Live device/emulator UI testing (physical notification shade taps, biometric prompt UI, OEM Doze behavior) requires a physical Android device or external emulator.
