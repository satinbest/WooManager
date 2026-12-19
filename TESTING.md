# Testing Guide

## Test Suites
- `WooManagerUnitTests.kt`:
  - `UrlValidator` HTTPS enforcement, normalization, localhost rejection, and same-origin redirect credential guard.
  - `CurrencyFormatter` explicit IRR-to-Toman conversion and multi-currency formatting.
  - `JalaliCalendar` solar hijri conversion and Persian numeral formatting.
  - `AnalyticsCalculator` exact separation of gross sales, net sales, tax, shipping, discount, and refunds.
  - `MockWebServer` integration test verifying HTTP Basic Auth headers, `X-WP-Total`/`X-WP-TotalPages` pagination headers, and HTML firewall error detection.
- `WooManagerDatabaseTest.kt` (Robolectric SDK 36):
  - Multi-store isolated Room Database cache verification (`store_a` vs `store_b`).
  - Resource validation (`app_name`).

## Running Tests
```bash
./gradlew :app:testDebugUnitTest
```
Note: Traditional Android Emulator / Espresso instrumented tests are not executed in the cloud container; Robolectric is used for local JVM Android component tests.
