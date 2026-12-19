# Changelog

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
