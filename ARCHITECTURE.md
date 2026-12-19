# Architecture

WooManager follows **Clean Architecture + MVVM** with unidirectional state flow using Kotlin Coroutines, `StateFlow`, and Jetpack Compose.

## Package Structure
- `core/network`: Hardened OkHttp + Retrofit client (`WooNetworkFactory`), same-origin redirect credential stripping, HTML response detection, bounded GET retry, non-retried write operations.
- `core/security`: `AndroidKeystoreCrypto` (AES-256-GCM), `StoreCredentialStore` (multi-store encrypted storage), `AppPreferences` (DataStore), `BiometricLockHelper`.
- `core/localization`: Bundled `Vazirmatn` font, `AppStrings` (FA/EN), `PersianNumbers`, `JalaliCalendar`.
- `core/common`: `CurrencyFormatter` (explicit IRR/Toman toggle), `UrlValidator` (HTTPS enforcement), `NetworkMonitor`, `ExternalActions` (zero-permission Intents, CSV FileProvider, image compression), `AppError`.
- `core/designsystem`: Reusable M3 components, skeletons, empty/error states, Canvas charts.
- `data/remote`: Official WooCommerce REST API v3 Retrofit interface + Moshi DTOs + optional WP Media API.
- `data/local`: Multi-store isolated Room Database (`cached_orders`, `cached_products`, `cached_customers`, `cached_reports`, `notified_events`).
- `data/mapper`: Pure DTO → Domain mappers.
- `data/repository`: `WooRepository` coordinating live API calls with offline cache fallback and blocking sensitive writes offline.
- `domain/model`: Immutable domain models.
- `domain/usecase`: `AnalyticsCalculator` (financial metrics, date ranges, CSV generation).
- `feature/*`: `authentication`, `dashboard`, `orders`, `products`, `customers`, `inventory`, `coupons`, `reports`, `notifications`, `settings`.
- `ui`: `WooAppViewModel`, `theme/*`.

## Dependency Injection
Uses lightweight, zero-overhead Constructor Injection (`AppContainer` instantiated in `WooManagerApp`) instead of heavy annotation processing plugins to guarantee fast and stable builds with AGP 9.1.1 / Kotlin 2.4.21.

## Serialization
Uses **Moshi** with KSP code generation (`@JsonClass(generateAdapter = true)`), strictly separating API DTOs from Room entities and domain models.
