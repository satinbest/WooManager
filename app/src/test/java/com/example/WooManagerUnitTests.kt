package com.example

import com.example.core.common.AppResult
import com.example.core.common.CurrencyFormatter
import com.example.core.common.UrlValidator
import com.example.core.localization.AppLanguage
import com.example.core.localization.CalendarType
import com.example.core.localization.JalaliCalendar
import com.example.core.localization.PersianNumbers
import com.example.core.network.WooNetworkFactory
import com.example.core.network.safeGetCall
import com.example.domain.model.Address
import com.example.domain.model.DateRangeFilter
import com.example.domain.model.Order
import com.example.domain.model.OrderLineItem
import com.example.domain.usecase.AnalyticsCalculator
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.*
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.time.ZoneId

class WooManagerUnitTests {

    @Test
    fun urlValidator_rejectsHttpAndLocalhost_andNormalizesHttps() {
        assertFalse(UrlValidator.normalizeStoreUrl("http://shop.example.com").isValid)
        assertFalse(UrlValidator.normalizeStoreUrl("https://localhost/shop").isValid)
        assertFalse(UrlValidator.normalizeStoreUrl("https://127.0.0.1/shop").isValid)
        assertFalse(UrlValidator.normalizeStoreUrl("").isValid)

        val valid = UrlValidator.normalizeStoreUrl("shop.example.com/wp-json/wc/v3/")
        assertTrue(valid.isValid)
        assertEquals("https://shop.example.com/", valid.normalizedBaseUrl)
    }

    @Test
    fun urlValidator_sameOriginCheck_protectsCredentials() {
        assertTrue(UrlValidator.isSameOrigin("https://myshop.com/", "https://myshop.com/wp-json/wc/v3/orders"))
        assertFalse(UrlValidator.isSameOrigin("https://myshop.com/", "https://evil.com/wp-json/wc/v3/orders"))
        assertFalse(UrlValidator.isSameOrigin("https://myshop.com/", "http://myshop.com/wp-json/wc/v3/orders"))
    }

    @Test
    fun currencyFormatter_handlesIrrToTomanExplicitly() {
        val irrAsToman = CurrencyFormatter.format(
            amount = BigDecimal("2500000"),
            storeCurrencyCode = "IRR",
            convertIrrToToman = true,
            language = AppLanguage.FA,
        )
        assertEquals("۲۵۰,۰۰۰ تومان", irrAsToman)

        val irrRaw = CurrencyFormatter.format(
            amount = BigDecimal("2500000"),
            storeCurrencyCode = "IRR",
            convertIrrToToman = false,
            language = AppLanguage.FA,
        )
        assertEquals("۲,۵۰۰,۰۰۰ ریال", irrRaw)

        val usd = CurrencyFormatter.format(
            amount = BigDecimal("49.50"),
            storeCurrencyCode = "USD",
            convertIrrToToman = true,
            language = AppLanguage.EN,
        )
        assertEquals("$49.50", usd)
    }

    @Test
    fun jalaliCalendar_convertsKnownDateAccurately() {
        // 2025-03-21 is 1 Farvardin 1404
        val j = JalaliCalendar.gregorianToJalali(2025, 3, 21)
        assertEquals(1404, j.year)
        assertEquals(1, j.month)
        assertEquals(1, j.day)

        val formatted = JalaliCalendar.format(LocalDate.of(2025, 3, 21), CalendarType.JALALI, AppLanguage.FA)
        assertTrue(formatted.contains("فروردین"))
        assertEquals("۱۲۳۴", PersianNumbers.toPersian("1234"))
    }

    @Test
    fun analyticsCalculator_separatesGrossNetTaxShippingDiscountRefund() {
        val now = LocalDate.of(2026, 12, 19)
        val orders = listOf(
            Order(
                id = 1, number = "101", status = "completed", currency = "IRR",
                dateCreated = "2026-12-19T10:00:00", dateModified = "",
                total = BigDecimal("120000"), subtotal = BigDecimal("100000"),
                discountTotal = BigDecimal("10000"), shippingTotal = BigDecimal("15000"),
                totalTax = BigDecimal("5000"), customerId = 10,
                billing = Address(), shipping = Address(),
                paymentMethod = "zarinpal", paymentMethodTitle = "ZarinPal",
                shippingMethodTitle = "Post", customerNote = "",
                lineItems = listOf(OrderLineItem(name = "Item A", productId = 1, quantity = 2, total = BigDecimal("100000"))),
                refunds = emptyList(), totalRefunded = BigDecimal.ZERO,
            ),
            Order(
                id = 2, number = "102", status = "cancelled", currency = "IRR",
                dateCreated = "2026-12-19T12:00:00", dateModified = "",
                total = BigDecimal("999999"), subtotal = BigDecimal("999999"),
                discountTotal = BigDecimal.ZERO, shippingTotal = BigDecimal.ZERO,
                totalTax = BigDecimal.ZERO, customerId = 0,
                billing = Address(), shipping = Address(),
                paymentMethod = "", paymentMethodTitle = "", shippingMethodTitle = "",
                customerNote = "", lineItems = emptyList(), refunds = emptyList(), totalRefunded = BigDecimal.ZERO,
            ),
        )
        val metrics = AnalyticsCalculator.computeDashboard(
            orders = orders,
            productsCount = 10,
            outOfStockCount = 2,
            lowStockCount = 1,
            customersCount = 5,
            filter = DateRangeFilter.TODAY,
            zoneId = ZoneId.of("UTC"),
            calendarType = CalendarType.GREGORIAN,
            language = AppLanguage.EN,
            nowDate = now,
        )
        assertEquals(BigDecimal("120000"), metrics.grossSales)
        assertEquals(BigDecimal("100000"), metrics.netSales)
        assertEquals(BigDecimal("5000"), metrics.taxTotal)
        assertEquals(BigDecimal("15000"), metrics.shippingTotal)
        assertEquals(BigDecimal("10000"), metrics.discountTotal)
        assertEquals(1, metrics.completedCount)
        assertEquals(1, metrics.cancelledCount)
        assertEquals(2, metrics.ordersCount)
    }

    @Test
    fun mockWebServer_parsesPaginationHeadersAndHtmlError() = runTest {
        val server = MockWebServer()
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "application/json")
                .addHeader("X-WP-Total", "42")
                .addHeader("X-WP-TotalPages", "3")
                .setBody("""[{"id":1,"number":"1001","status":"processing","total":"50000"}]""")
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(403)
                .addHeader("Content-Type", "text/html")
                .setBody("<!doctype html><html><body>Firewall Blocked</body></html>")
        )
        server.start()
        try {
            val api = WooNetworkFactory.createWooApiForTesting(server.url("/").toString(), "ck_test", "cs_test")

            val ok = safeGetCall(maxRetries = 0) { api.getOrders(page = 1, perPage = 20) }
            assertTrue(ok is AppResult.Success)
            val success = ok as AppResult.Success
            assertEquals(42, success.totalItems)
            assertEquals(3, success.totalPages)
            assertEquals("1001", success.data.first().number)
            val sentAuth = server.takeRequest().getHeader("Authorization")
            assertNotNull(sentAuth)
            assertTrue(sentAuth!!.startsWith("Basic "))

            val htmlErr = safeGetCall(maxRetries = 0) { api.getOrders(page = 1, perPage = 20) }
            assertTrue(htmlErr is AppResult.Error)
            val err = (htmlErr as AppResult.Error).error
            assertTrue(err.messageFa.contains("HTML"))
            assertTrue(err.hintFa.contains("ModSecurity"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun orderStatusHelper_mergesCustomPluginStatusesAndStripsWcPrefix() {
        val remote = listOf(
            com.example.domain.model.OrderStatusOption(
                slug = "wc-awaiting-shipment",
                label = "آماده ارسال",
                count = 7,
                isCustom = true,
            ),
            com.example.domain.model.OrderStatusOption(
                slug = "wc-processing",
                label = "Processing",
                count = 4,
                isCustom = false,
            ),
        )
        val merged = com.example.domain.model.OrderStatusHelper.mergeStatuses(
            remote = remote,
            extraOrderSlugs = listOf("wc-packed-vip", "completed"),
            isFa = true,
        )
        val awaiting = merged.firstOrNull { it.slug == "awaiting-shipment" }
        assertNotNull(awaiting)
        assertEquals("آماده ارسال", awaiting?.label)
        assertEquals(7, awaiting?.count)
        assertTrue(awaiting?.isCustom == true)

        val processing = merged.firstOrNull { it.slug == "processing" }
        assertEquals("در حال انجام", processing?.label)
        assertEquals(4, processing?.count)
        assertFalse(processing?.isCustom == true)

        val extra = merged.firstOrNull { it.slug == "packed-vip" }
        assertNotNull(extra)
        assertEquals("Packed Vip", extra?.label)
        assertTrue(extra?.isCustom == true)
    }

    @Test
    fun notificationInterval_clampsToWorkManagerBounds() {
        assertEquals(15, com.example.feature.notifications.StoreNotificationHelper.clampIntervalMinutes(1))
        assertEquals(15, com.example.feature.notifications.StoreNotificationHelper.clampIntervalMinutes(15))
        assertEquals(45, com.example.feature.notifications.StoreNotificationHelper.clampIntervalMinutes(45))
        assertEquals(10_080, com.example.feature.notifications.StoreNotificationHelper.clampIntervalMinutes(99_999))
    }

    @Test
    fun githubUpdateChecker_normalizesSlugsAndRejectsInvalidHosts() {
        assertEquals("ali/WooManager", com.example.core.network.GitHubUpdateChecker.normalizeRepoSlug("ali/WooManager"))
        assertEquals("ali/WooManager", com.example.core.network.GitHubUpdateChecker.normalizeRepoSlug("https://github.com/ali/WooManager"))
        assertEquals("ali/WooManager", com.example.core.network.GitHubUpdateChecker.normalizeRepoSlug("https://github.com/ali/WooManager/releases"))
        assertEquals("ali/WooManager", com.example.core.network.GitHubUpdateChecker.normalizeRepoSlug("github.com/ali/WooManager.git"))
        assertNull(com.example.core.network.GitHubUpdateChecker.normalizeRepoSlug("https://evil.com/ali/WooManager"))
        assertNull(com.example.core.network.GitHubUpdateChecker.normalizeRepoSlug("only-owner"))
        assertNull(com.example.core.network.GitHubUpdateChecker.normalizeRepoSlug(""))
    }

    @Test
    fun githubUpdateChecker_comparesSemanticVersionsAccurately() {
        assertTrue(com.example.core.network.GitHubUpdateChecker.isNewerVersion("v1.0.3", "1.0.2"))
        assertTrue(com.example.core.network.GitHubUpdateChecker.isNewerVersion("v1.0.10", "1.0.2"))
        assertTrue(com.example.core.network.GitHubUpdateChecker.isNewerVersion("2.0.0", "1.9.9"))
        assertFalse(com.example.core.network.GitHubUpdateChecker.isNewerVersion("v1.0.2", "1.0.2"))
        assertFalse(com.example.core.network.GitHubUpdateChecker.isNewerVersion("v1.0.1", "1.0.2"))
    }

    @Test
    fun githubUpdateChecker_parsesReleaseJsonAndPrefersHttpsApkAsset() {
        val sampleJson = """
            {
              "tag_name": "v1.0.3",
              "name": "WooManager v1.0.3",
              "body": "- رفع باگ‌ها\n- بهبود سرعت",
              "html_url": "https://github.com/ali/WooManager/releases/tag/v1.0.3",
              "published_at": "2026-12-22T10:00:00Z",
              "assets": [
                {
                  "name": "insecure.apk",
                  "size": 1000,
                  "browser_download_url": "http://example.com/insecure.apk"
                },
                {
                  "name": "WooManager-v1.0.3-debug.apk",
                  "size": 28311552,
                  "browser_download_url": "https://github.com/ali/WooManager/releases/download/v1.0.3/WooManager-v1.0.3-debug.apk",
                  "content_type": "application/vnd.android.package-archive"
                }
              ]
            }
        """.trimIndent()
        val parsed = com.example.core.network.GitHubUpdateChecker.parseReleaseJson(sampleJson)
        assertNotNull(parsed)
        assertEquals("v1.0.3", parsed?.tagName)
        assertEquals("1.0.3", parsed?.versionName)
        assertEquals("WooManager-v1.0.3-debug.apk", parsed?.apkFileName)
        assertEquals("27.0 MB", parsed?.formattedApkSizeMb)
        assertTrue(parsed?.changelog?.contains("بهبود سرعت") == true)
        assertTrue(parsed?.preferredDownloadUrl?.startsWith("https://github.com/") == true)
    }

    @Test
    fun githubUpdateChecker_rejectsBinAssetsAndEnforcesApkExtension() {
        val binOnlyJson = """
            {
              "tag_name": "v1.0.5",
              "name": "WooManager v1.0.5",
              "body": "Notes",
              "html_url": "https://github.com/ali/WooManager/releases/tag/v1.0.5",
              "assets": [
                {
                  "name": "WooManager-v1.0.5.bin",
                  "size": 123456,
                  "browser_download_url": "https://github.com/ali/WooManager/releases/download/v1.0.5/WooManager-v1.0.5.bin",
                  "content_type": "application/vnd.android.package-archive"
                }
              ]
            }
        """.trimIndent()
        val parsed = com.example.core.network.GitHubUpdateChecker.parseReleaseJson(binOnlyJson)
        assertNotNull(parsed)
        assertFalse(parsed!!.hasApkAsset)
        assertNull(parsed.apkDownloadUrl)
        assertTrue(parsed.safeApkFileName.endsWith(".apk"))
    }

    @Test
    fun invoicePdfGenerator_buildsAccurateTotalsAndSanitizesFileName() {
        assertEquals("Invoice-WC_1042.pdf", com.example.core.common.InvoicePdfGenerator.sanitizeFileName("WC/1042"))
        assertEquals("Invoice-order.pdf", com.example.core.common.InvoicePdfGenerator.sanitizeFileName("   "))

        val billing = com.example.domain.model.Address(
            firstName = "سارا",
            lastName = "رضایی",
            address1 = "تهران، خیابان ولیعصر",
            city = "تهران",
            phone = "09120000000",
            email = "sara@example.com",
        )
        val order = com.example.domain.model.Order(
            id = 42,
            number = "1042",
            status = "processing",
            currency = "IRR",
            dateCreated = "2026-12-22T10:00:00",
            dateModified = "2026-12-22T10:00:00",
            total = java.math.BigDecimal("1050000"),
            subtotal = java.math.BigDecimal.ZERO, // triggers line-item subtotal derivation
            discountTotal = java.math.BigDecimal("50000"),
            shippingTotal = java.math.BigDecimal("100000"),
            totalTax = java.math.BigDecimal.ZERO,
            customerId = 7,
            billing = billing,
            shipping = billing, // identical — should be hidden as duplicate
            paymentMethod = "zarinpal",
            paymentMethodTitle = "درگاه زرین‌پال",
            shippingMethodTitle = "پست پیشتاز",
            customerNote = "لطفاً زنگ دوم را بزنید",
            lineItems = listOf(
                com.example.domain.model.OrderLineItem(
                    id = 1,
                    name = "کفش ورزشی",
                    productId = 10,
                    quantity = 2,
                    subtotal = java.math.BigDecimal("1000000"),
                    total = java.math.BigDecimal("1000000"),
                    sku = "SHOE-01",
                    price = java.math.BigDecimal.ZERO, // should derive 500,000 unit price
                ),
            ),
            refunds = emptyList(),
            totalRefunded = java.math.BigDecimal("200000"),
        )
        val store = com.example.domain.model.StoreConnection(
            id = "s1",
            name = "فروشگاه نمونه",
            baseUrl = "https://myshop.ir/",
            consumerKey = "ck_test",
            consumerSecret = "cs_test",
            currencyCode = "IRR",
            timezone = "Asia/Tehran",
        )
        val profile = com.example.core.common.InvoiceSellerProfile(
            name = "", // falls back to store name
            phone = "02188888888",
        )

        val data = com.example.core.common.InvoicePdfGenerator.buildInvoiceData(
            order = order,
            store = store,
            sellerProfile = profile,
            customStatusLabel = null,
            calendarType = com.example.core.localization.CalendarType.JALALI,
            language = com.example.core.localization.AppLanguage.FA,
            convertIrrToToman = true,
        )

        assertEquals("Invoice-1042.pdf", data.safeFileName)
        assertEquals("فروشگاه نمونه", data.sellerName)
        assertEquals("myshop.ir", data.sellerWebsite)
        assertEquals("https://myshop.ir", data.sellerQrUrl)
        assertNull(data.shippingAddress) // deduplicated against identical billing
        assertEquals(java.math.BigDecimal("1000000"), data.subtotal)
        assertEquals(java.math.BigDecimal("500000.00"), data.lines.first().unitPrice)
        assertEquals(java.math.BigDecimal("850000"), data.netPayable)
        assertEquals("در حال انجام", data.statusLabel)
    }

    @Test
    fun iranLocationFormatter_resolvesProvinceCityAndCountryCodes() {
        assertEquals("اصفهان", com.example.core.localization.IranLocationFormatter.formatState("ISF", true))
        assertEquals("اصفهان", com.example.core.localization.IranLocationFormatter.formatState("IR-ESF", true))
        assertEquals("Isfahan", com.example.core.localization.IranLocationFormatter.formatState("ISF", false))
        assertEquals("تهران", com.example.core.localization.IranLocationFormatter.formatState("THR", true))
        assertEquals("خراسان رضوی", com.example.core.localization.IranLocationFormatter.formatState("RKH", true))
        assertEquals("آذربایجان شرقی", com.example.core.localization.IranLocationFormatter.formatState("EAZ", true))
        assertEquals("فارس", com.example.core.localization.IranLocationFormatter.formatState("FRS", true))
        assertEquals("شیراز", com.example.core.localization.IranLocationFormatter.formatCity("Shiraz", true))
        assertEquals("ایران", com.example.core.localization.IranLocationFormatter.formatCountry("IR", true))

        val addr = com.example.domain.model.Address(
            address1 = "خیابان چهارباغ",
            city = "ISF",
            state = "ISF",
            country = "IR",
        )
        assertEquals("خیابان چهارباغ، اصفهان، ایران", addr.formatLocalized(true))
    }

    @Test
    fun invoicePdfGenerator_respectsDisplayOptions() {
        val addr = com.example.domain.model.Address(
            firstName = "علی",
            lastName = "محمدی",
            address1 = "خیابان آزادی",
            city = "Tehran",
            state = "THR",
            country = "IR",
        )
        val order = com.example.domain.model.Order(
            id = 99,
            number = "2099",
            status = "completed",
            currency = "IRR",
            dateCreated = "2026-12-23T12:00:00",
            dateModified = "2026-12-23T12:00:00",
            total = java.math.BigDecimal("500000"),
            subtotal = java.math.BigDecimal("500000"),
            discountTotal = java.math.BigDecimal.ZERO,
            shippingTotal = java.math.BigDecimal.ZERO,
            totalTax = java.math.BigDecimal.ZERO,
            customerId = 1,
            billing = addr,
            shipping = addr,
            paymentMethod = "cod",
            paymentMethodTitle = "پرداخت در محل",
            shippingMethodTitle = "پیک موتوری",
            customerNote = "فوری",
            lineItems = listOf(
                com.example.domain.model.OrderLineItem(
                    id = 1,
                    name = "کتاب",
                    productId = 5,
                    quantity = 1,
                    subtotal = java.math.BigDecimal("500000"),
                    total = java.math.BigDecimal("500000"),
                    sku = "BOOK-1",
                    price = java.math.BigDecimal("500000"),
                ),
            ),
            refunds = emptyList(),
            totalRefunded = java.math.BigDecimal.ZERO,
        )
        val data = com.example.core.common.InvoicePdfGenerator.buildInvoiceData(
            order = order,
            store = null,
            sellerProfile = com.example.core.common.InvoiceSellerProfile(name = "کتابفروشی"),
            customStatusLabel = null,
            calendarType = com.example.core.localization.CalendarType.JALALI,
            language = com.example.core.localization.AppLanguage.FA,
            convertIrrToToman = true,
            displayOptions = com.example.core.common.InvoiceDisplayOptions(
                titleFa = "پیش‌فاکتور فروش",
                showQrCode = false,
                showSku = false,
                showStatus = false,
                showCustomerNote = false,
                showPaymentShipping = false,
            ),
        )
        assertEquals("پیش‌فاکتور فروش", data.invoiceTitle)
        assertFalse(data.showQrCode)
        assertFalse(data.showStatus)
        assertEquals("", data.lines.first().sku)
        assertEquals("", data.customerNote)
        assertEquals("", data.paymentMethod)
        assertEquals("", data.shippingMethod)
        assertEquals("خیابان آزادی، تهران، ایران", data.billingAddress)
    }

    @Test
    fun customerSpendEnricher_derivesSpendByIdEmailAndIranianPhone_andSubtractsRefunds() {
        val customers = listOf(
            com.example.domain.model.Customer(
                id = 10,
                email = "Sara@Example.com",
                firstName = "سارا",
                lastName = "رضایی",
                username = "sara",
                billing = Address(phone = "۰۹۱۲۳۴۵۶۷۸۹"),
                shipping = Address(),
                ordersCount = 0,
                totalSpent = BigDecimal.ZERO,
                dateCreated = "2026-12-01T00:00:00",
            ),
            com.example.domain.model.Customer(
                id = 20,
                email = "ali@example.com",
                firstName = "علی",
                lastName = "کریمی",
                username = "ali",
                billing = Address(),
                shipping = Address(),
                ordersCount = 5,
                totalSpent = BigDecimal("9000000"),
                dateCreated = "2026-12-01T00:00:00",
            ),
        )
        val orders = listOf(
            // Match by customerId, subtract partial refund
            Order(
                id = 1, number = "1", status = "completed", currency = "IRR",
                dateCreated = "2026-12-10T10:00:00", dateModified = "",
                total = BigDecimal("500000"), subtotal = BigDecimal("500000"),
                discountTotal = BigDecimal.ZERO, shippingTotal = BigDecimal.ZERO, totalTax = BigDecimal.ZERO,
                customerId = 10, billing = Address(), shipping = Address(),
                paymentMethod = "", paymentMethodTitle = "", shippingMethodTitle = "", customerNote = "",
                lineItems = emptyList(), refunds = emptyList(), totalRefunded = BigDecimal("100000"),
            ),
            // Match by normalized email (lowercase)
            Order(
                id = 2, number = "2", status = "processing", currency = "IRR",
                dateCreated = "2026-12-11T10:00:00", dateModified = "",
                total = BigDecimal("300000"), subtotal = BigDecimal("300000"),
                discountTotal = BigDecimal.ZERO, shippingTotal = BigDecimal.ZERO, totalTax = BigDecimal.ZERO,
                customerId = 0, billing = Address(email = "sara@example.com"), shipping = Address(),
                paymentMethod = "", paymentMethodTitle = "", shippingMethodTitle = "", customerNote = "",
                lineItems = emptyList(), refunds = emptyList(), totalRefunded = BigDecimal.ZERO,
            ),
            // Match by normalized +98 Iranian phone
            Order(
                id = 3, number = "3", status = "completed", currency = "IRR",
                dateCreated = "2026-12-12T10:00:00", dateModified = "",
                total = BigDecimal("200000"), subtotal = BigDecimal("200000"),
                discountTotal = BigDecimal.ZERO, shippingTotal = BigDecimal.ZERO, totalTax = BigDecimal.ZERO,
                customerId = 0, billing = Address(phone = "+989123456789"), shipping = Address(),
                paymentMethod = "", paymentMethodTitle = "", shippingMethodTitle = "", customerNote = "",
                lineItems = emptyList(), refunds = emptyList(), totalRefunded = BigDecimal.ZERO,
            ),
            // Cancelled order must be excluded
            Order(
                id = 4, number = "4", status = "cancelled", currency = "IRR",
                dateCreated = "2026-12-13T10:00:00", dateModified = "",
                total = BigDecimal("888888"), subtotal = BigDecimal("888888"),
                discountTotal = BigDecimal.ZERO, shippingTotal = BigDecimal.ZERO, totalTax = BigDecimal.ZERO,
                customerId = 10, billing = Address(), shipping = Address(),
                paymentMethod = "", paymentMethodTitle = "", shippingMethodTitle = "", customerNote = "",
                lineItems = emptyList(), refunds = emptyList(), totalRefunded = BigDecimal.ZERO,
            ),
            // Smaller order for customer 20 must NOT downgrade higher WooCommerce totalSpent/ordersCount
            Order(
                id = 5, number = "5", status = "completed", currency = "IRR",
                dateCreated = "2026-12-14T10:00:00", dateModified = "",
                total = BigDecimal("100000"), subtotal = BigDecimal("100000"),
                discountTotal = BigDecimal.ZERO, shippingTotal = BigDecimal.ZERO, totalTax = BigDecimal.ZERO,
                customerId = 20, billing = Address(), shipping = Address(),
                paymentMethod = "", paymentMethodTitle = "", shippingMethodTitle = "", customerNote = "",
                lineItems = emptyList(), refunds = emptyList(), totalRefunded = BigDecimal.ZERO,
            ),
        )

        val enriched = com.example.domain.usecase.CustomerSpendEnricher.enrichCustomers(customers, orders)
        val sara = enriched.first { it.id == 10L }
        assertEquals(3, sara.ordersCount)
        assertEquals(BigDecimal("900000"), sara.totalSpent)

        val ali = enriched.first { it.id == 20L }
        assertEquals(5, ali.ordersCount)
        assertEquals(BigDecimal("9000000"), ali.totalSpent)
    }

    @Test
    fun customerSpendEnricher_summarizesGuestBuyersGroupedByPhone() {
        val guestOrders = listOf(
            Order(
                id = 11, number = "101", status = "completed", currency = "IRR",
                dateCreated = "2026-12-10T10:00:00", dateModified = "",
                total = BigDecimal("400000"), subtotal = BigDecimal("400000"),
                discountTotal = BigDecimal.ZERO, shippingTotal = BigDecimal.ZERO, totalTax = BigDecimal.ZERO,
                customerId = 0, billing = Address(firstName = "مریم", lastName = "نوری", phone = "09131112233"), shipping = Address(),
                paymentMethod = "", paymentMethodTitle = "", shippingMethodTitle = "", customerNote = "",
                lineItems = emptyList(), refunds = emptyList(), totalRefunded = BigDecimal.ZERO,
            ),
            Order(
                id = 12, number = "102", status = "processing", currency = "IRR",
                dateCreated = "2026-12-15T10:00:00", dateModified = "",
                total = BigDecimal("600000"), subtotal = BigDecimal("600000"),
                discountTotal = BigDecimal.ZERO, shippingTotal = BigDecimal.ZERO, totalTax = BigDecimal.ZERO,
                customerId = 0, billing = Address(firstName = "مریم", lastName = "نوری", phone = "+989131112233"), shipping = Address(),
                paymentMethod = "", paymentMethodTitle = "", shippingMethodTitle = "", customerNote = "",
                lineItems = emptyList(), refunds = emptyList(), totalRefunded = BigDecimal("50000"),
            ),
            Order(
                id = 13, number = "103", status = "failed", currency = "IRR",
                dateCreated = "2026-12-16T10:00:00", dateModified = "",
                total = BigDecimal("999000"), subtotal = BigDecimal("999000"),
                discountTotal = BigDecimal.ZERO, shippingTotal = BigDecimal.ZERO, totalTax = BigDecimal.ZERO,
                customerId = 0, billing = Address(phone = "09131112233"), shipping = Address(),
                paymentMethod = "", paymentMethodTitle = "", shippingMethodTitle = "", customerNote = "",
                lineItems = emptyList(), refunds = emptyList(), totalRefunded = BigDecimal.ZERO,
            ),
        )

        val summaries = com.example.domain.usecase.CustomerSpendEnricher.summarizeGuestBuyers(guestOrders)
        assertEquals(1, summaries.size)
        assertEquals(2, summaries.first().ordersCount)
        assertEquals(BigDecimal("950000"), summaries.first().totalSpent)
        assertEquals(12L, summaries.first().latestOrder.id)
    }
}



