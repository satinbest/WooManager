# Changelog

## 1.0.5 (2026-12-23)
- Redesigned **tablet Dashboard** layout: lowered content-pane breakpoint to `540.dp` (fixing portrait tablets after the NavigationRail), paired the layered ambient-glow **Hero Revenue card** side-by-side with **Financial Breakdown**, paired **Sales Trend** and **Order Status Donut** charts above the fold, kept Today/Yesterday/Week/Month cleanly balanced (4-col on landscape tablets, crisp 2×2 on portrait tablets/phones so Persian currency values never truncate), and fixed the BiDi header status subtitle.
- Upgraded **NavigationRail** with store brand avatar header, soft primary pill indicators, subtle vertical divider, and spring-animated tab icons.
- Introduced **calm, silky transitions** between tabs and screens (`CubicBezierEasing(0.22, 1, 0.36, 1)` cross-fades with gentle scale/drift), smooth `AnimatedContent` crossfades when switching Dashboard date ranges, and gentler chart reveal animations.
- Bumped `versionCode = 6` / `versionName = "1.0.5"`.

## 1.0.4 (2026-12-23)
- Added full **tablet and wide-screen responsive layouts** across all screens: canonical **List-Detail split pane** on Customers (`MEDIUM` 2-column grid, `EXPANDED` live side-by-side profile & order history), 2–3 column grids on Products, 2-column grid on Orders, 2-column split on Order Detail, 4-column KPI strips and side-by-side charts on Dashboard & Reports, side-by-side controls and PDF preview in `InvoicePreviewDialog`, and centered comfortable max widths on Settings, Invoice Builder, Stores, Inventory, Coupons, Categories, Reviews, and About.
- Fixed **Customers screen showing `0 تومان`** for total spent by introducing `CustomerSpendEnricher`, which derives accurate net spend and order counts from cached/snapshot orders matching customer ID, email, or normalized Iranian phone number (`+98`/`0098`/`09xx` & Persian digits), excluding cancelled/failed/trash orders and subtracting refunds, plus a Guest Buyers summary.
- **Optimized networking & server load**: shared OkHttp `ConnectionPool` and dispatcher with cached Retrofit API clients per store, single-snapshot startup hydration (Dashboard snapshot hydrates Orders & Products lists with zero duplicate requests), parallel `async` Dashboard calls, TTL freshness caching + in-flight request deduplication, instant in-memory Dashboard date-range recomputation, lazy loading for Customers & Categories, and longer search debounce (`550ms`).
- Updated About screen to read the app version dynamically from `BuildConfig.VERSION_NAME`.
- Bumped `versionCode = 5` / `versionName = "1.0.4"`.

## 1.0.3 (2026-12-23)
- Added **Iranian province/city/country localization (`IranLocationFormatter`)** translating all 31 WooCommerce Iranian province codes (e.g. `ISF` → `اصفهان`, `THR` → `تهران`, `FRS` → `فارس`, `RKH` → `خراسان رضوی`), English city names, and `IR` → `ایران` across Order Details, Customer profiles, and PDF invoices (with automatic duplicate state/city suppression).
- Added dedicated **Invoice Builder Settings screen (`مدیریت و تنظیمات فاکتور ساز`)** accessible from Settings, supporting seller identity details, default PDF language (`مطابق برنامه` / `فارسی` / `English`), default Rial/Toman display, custom FA/EN invoice titles, footer note, section visibility toggles (QR code, SKU, status badge, payment/shipping, customer note), and a live **Sample Invoice Preview**.
- Added complete customer **PDF Invoice generator (`InvoicePdfGenerator`)** using native A4 vector PDFs with bundled **Vazirmatn** fonts, RTL/LTR layout, multi-page table continuation, store QR code, and zero-permission Share / Save (SAF) / Print (`PrintManager`) / Open actions.
- Bumped `versionCode = 4` / `versionName = "1.0.3"`.

## 1.0.2 (2026-12-22)
- Persistent APK signing in GitHub Actions (reads `DEBUG_KEYSTORE_BASE64` secret first, falls back to `actions/cache@v4` with key `woomanager-debug-keystore-v1`) and bumped `versionCode = 3` / `versionName = "1.0.2"` so updates install cleanly over previous builds.
- Full support for **custom WooCommerce order statuses** via `GET /wp-json/wc/v3/reports/orders/totals` and runtime order discovery (`wc-` prefix normalization, localized labels, deterministic distinct colors, filter chips, status change selector, and dynamic donut charts on Dashboard & Reports).
- Fixed **biometric/fingerprint app lock** startup bypass (now awaits DataStore emission directly via `settingsFlow.first()`), fixed API 26–29 `BiometricPrompt` compatibility (`setDeviceCredentialAllowed(true)` with fallback), ignored cancel error toasts, added window-focus delay, surfaced clear error messages, and required biometric verification when enabling the lock in Settings.
- Added smooth animations across the app: `AnimatedContent` root gate, RTL-aware `NavHost` enter/exit transitions, animated `WooAreaLineChart` / `WooBarChart` / `WooDonutChart` reveals, pulsing fingerprint lock icon, rotating refresh icon, and `animateContentSize()` cards.
- Added **manual custom notification check interval** input (minutes/hours, validated against WorkManager's 15-minute minimum and 7-day maximum) plus an immediate **Check Now** one-time sync trigger.
- Added **GitHub Releases Update Checker** (auto-check on launch & manual check from Settings/About, semantic version comparison, full changelog dialog, APK size display, and safe HTTPS download link via browser intent).

## 1.0.1 (2026-12-19)
- Bundled full Persian/Arabic + Latin static **Vazirmatn** font weights (`Regular`, `Medium`, `SemiBold`, `Bold`, ~120 KB each) replacing the previous Latin-only subset so Persian UI text renders cleanly in Vazirmatn everywhere.
- Dynamically synchronized status bar and navigation bar icon contrast (`SystemBarStyle` + `WindowInsetsControllerCompat`) with Light/Dark theme selection so the clock and status icons are always readable in Light mode.
- Added safe unauthenticated HTTPS `FaviconFetcher` (checking WordPress `/wp-json/` `site_icon_url`, HTML `<link rel="icon">` / `apple-touch-icon`, and `/favicon.ico`) and displayed the store's favicon next to the store name in Dashboard, More, and Manage Stores screens.

## 1.0.0 (2026-12-19)
- Initial native Android release of WooManager (Kotlin, Jetpack Compose, Material Design 3).
- Direct WooCommerce REST API v3 integration over HTTPS with HTTP Basic Auth.
- Android Keystore (AES-256-GCM) credential encryption, multi-store isolation, and BiometricPrompt app lock.
- Full Persian (RTL) and English (LTR) UI, Persian numerals, Jalali/Gregorian calendars, and explicit IRR/Toman toggle.
- Executive dashboard, orders management (with confirmed refunds), products & variations editor (with optional WP Media upload), customers, inventory barcode scanner (CameraX + ZXing), coupons, categories, reviews, CSV reports export, Room offline cache, and WorkManager periodic notifications.
