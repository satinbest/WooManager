# WooManager Architecture Notes (v1.0.6)

## 1. Notification Deep-Linking Pipeline
- **`NotificationRouter`** (`app/src/main/java/com/example/feature/notifications/NotificationRouter.kt`):
  - Centralized, extensible destination registry supporting `NEW_ORDER`, `ORDER_STATUS_CHANGE`, `LOW_STOCK`, `OUT_OF_STOCK`, and `PRODUCT_REVIEW`.
  - Uses deterministic positive 31-bit **SHA-256** IDs scoped by `(storeId, eventKey)` so identical entity IDs across different stores never collide.
  - Builds separate body and action `PendingIntent`s using unique `woomanager://notification/...` data `Uri`s, distinct request codes, explicit `MainActivity` targeting, and `PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT`.
  - Validates incoming intents strictly (action, internal source marker, known type, safe bounded `storeId`, positive entity ID) and strips extras after consumption via `clearIntentExtras`.
- **Activity & Auth Gate (`MainActivity` + `WooAppViewModel`)**:
  - `MainActivity` uses `android:launchMode="singleTop"` and overrides `onNewIntent(...)` to handle cold starts, warm starts, foreground, and background taps without duplicate Activity instances.
  - Parsed targets are stored in `WooAppViewModel.pendingNotificationTarget` backed by `SavedStateHandle`, surviving biometric prompts and process recreation.
  - Navigation executes **only inside `WooMainShell` after unlock** — notification intents never bypass authentication.
  - Event deduplication (`lastHandledNotificationEventId`) prevents Compose recomposition from re-triggering navigation.

## 2. Store Connection Health Center
- **`ConnectionHealth.kt`** (`app/src/main/java/com/example/core/network/ConnectionHealth.kt`):
  - Tracks 6 overall states (`HEALTHY`, `LIMITED`, `AUTH_REQUIRED`, `FAILED`, `OFFLINE`, `NOT_CHECKED`) and 17 error categories with conservative, evidence-based hints (e.g. HTTP 403 notes it may be permissions OR firewall/CDN without definitive claims).
  - `WooRepository.runHealthCheck` performs lightweight, authenticated, **strictly read-only** `GET` requests (`products?page=1&per_page=1`, plus optional `settings/general`). It never writes store data and never reports write permission as verified (`READ_VERIFIED_WRITE_UNTESTED`).
  - `DiagnosticSanitizer` redacts `ck_`, `cs_`, `Basic`, `Bearer`, credential query params, and emails before persistence or report generation.
  - `StoreHealthStore` persists non-sensitive per-store diagnostics in private `SharedPreferences` keyed by `storeId`, deleted cleanly when a store is removed.

## 3. Background Synchronization (`StoreSyncWorker`)
- Uses **Android WorkManager** with `BackoffPolicy.EXPONENTIAL` (30s base, max 4 retry attempts), `ExistingPeriodicWorkPolicy.UPDATE` for periodic jobs, and `ExistingWorkPolicy.KEEP` for manual immediate checks.
- `SyncCoordinator.mutex` serializes runs so manual and periodic checks never overlap.
- Loops independently across **all** connected stores so one unreachable store does not interrupt others.
- Deduplicates alerts per `(storeId, eventKey)` in Room (`notified_events`) and records sync success/failure timestamps in `StoreHealthStore`.
- **Platform Limitation:** Subject to Android Doze, App Standby Buckets, and OEM battery limits; exact intervals and real-time push delivery are not guaranteed.
