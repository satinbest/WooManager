package com.example

import com.example.core.common.CurrencyFormatter
import com.example.core.common.UrlValidator
import com.example.core.localization.AppLanguage
import com.example.core.localization.CalendarType
import com.example.core.network.DiagnosticSanitizer
import com.example.domain.model.ApiPermission
import com.example.domain.model.DateRangeFilter
import com.example.domain.model.Order
import com.example.domain.model.StoreConnection
import com.example.domain.usecase.AnalyticsCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.ZoneId

/**
 * Deterministic stabilization & regression tests covering financial parsing,
 * BigDecimal analytics integrity, URL security normalization, credential redaction,
 * and store write-permission semantics.
 */
class StabilizationAuditTest {

    @Test
    fun currencyFormatter_parsesPersianArabicAndSeparatorsAccurately() {
        assertEquals(BigDecimal("123456"), CurrencyFormatter.parseAmount("۱۲۳٬۴۵۶"))
        assertEquals(BigDecimal("123456"), CurrencyFormatter.parseAmount("١٢٣,٤٥٦"))
        assertEquals(BigDecimal("1234.50"), CurrencyFormatter.parseAmount("۱۲۳۴٫۵۰"))
        assertEquals(BigDecimal("999999999999"), CurrencyFormatter.parseAmount("999,999,999,999"))
        assertEquals(BigDecimal.ZERO, CurrencyFormatter.parseAmount(""))
        assertEquals(BigDecimal.ZERO, CurrencyFormatter.parseAmount("not-a-number"))
    }

    @Test
    fun currencyFormatter_irrToTomanIsDisplayOnlyAndDoesNotAlterOtherCurrencies() {
        val rawIrr = BigDecimal("250000")
        val asIrrFa = CurrencyFormatter.format(rawIrr, "IRR", convertIrrToToman = false, language = AppLanguage.FA)
        val asTomanFa = CurrencyFormatter.format(rawIrr, "IRR", convertIrrToToman = true, language = AppLanguage.FA)
        assertTrue(asIrrFa.contains("ریال"))
        assertTrue(asTomanFa.contains("تومان"))
        assertTrue(asTomanFa.contains("۲۵,۰۰۰"))
        // Original BigDecimal remains unchanged
        assertEquals(BigDecimal("250000"), rawIrr)

        // IRT must never divide by 10 a second time
        val irtDisplay = CurrencyFormatter.format(BigDecimal("25000"), "IRT", convertIrrToToman = true, language = AppLanguage.EN)
        assertTrue(irtDisplay.contains("25,000"))
        assertTrue(irtDisplay.contains("IRT"))

        // USD must never divide by 10
        val usdDisplay = CurrencyFormatter.format(BigDecimal("19.95"), "USD", convertIrrToToman = true, language = AppLanguage.EN)
        assertEquals("$19.95", usdDisplay)
    }

    @Test
    fun analyticsCalculator_preservesExactBigDecimalTotalsForDiscountsAndRefunds() {
        val emptyAddress = com.example.domain.model.Address()
        fun testOrder(
            id: Long,
            number: String,
            status: String,
            dateCreated: String,
            total: BigDecimal,
            discountTotal: BigDecimal = BigDecimal.ZERO,
            shippingTotal: BigDecimal = BigDecimal.ZERO,
            totalTax: BigDecimal = BigDecimal.ZERO,
            totalRefunded: BigDecimal = BigDecimal.ZERO,
        ) = Order(
            id = id,
            number = number,
            status = status,
            currency = "IRR",
            dateCreated = dateCreated,
            dateModified = dateCreated,
            total = total,
            subtotal = total + discountTotal,
            discountTotal = discountTotal,
            shippingTotal = shippingTotal,
            totalTax = totalTax,
            customerId = 0L,
            billing = emptyAddress,
            shipping = emptyAddress,
            paymentMethod = "",
            paymentMethodTitle = "",
            shippingMethodTitle = "",
            customerNote = "",
            lineItems = emptyList(),
            refunds = emptyList(),
            totalRefunded = totalRefunded,
        )

        val orders = listOf(
            testOrder(
                id = 1L,
                number = "1001",
                status = "completed",
                dateCreated = "2026-12-30T10:00:00Z",
                total = BigDecimal("1000000"),
                discountTotal = BigDecimal("150000"),
                shippingTotal = BigDecimal("50000"),
                totalTax = BigDecimal("90000"),
                totalRefunded = BigDecimal("200000"),
            ),
            testOrder(
                id = 2L,
                number = "1002",
                status = "refunded",
                dateCreated = "2026-12-30T11:00:00Z",
                total = BigDecimal("300000"),
                totalRefunded = BigDecimal("300000"),
            ),
            testOrder(
                id = 3L,
                number = "1003",
                status = "cancelled",
                dateCreated = "2026-12-30T12:00:00Z",
                total = BigDecimal("500000"),
            ),
        )

        val metrics = AnalyticsCalculator.computeDashboard(
            orders = orders,
            productsCount = 0,
            outOfStockCount = 0,
            lowStockCount = 0,
            customersCount = 0,
            filter = DateRangeFilter.TODAY,
            zoneId = ZoneId.of("UTC"),
            calendarType = CalendarType.GREGORIAN,
            language = AppLanguage.EN,
            nowDate = java.time.LocalDate.of(2026, 12, 30),
        )

        assertEquals(0, metrics.refundsTotal.compareTo(BigDecimal("500000")))
        assertEquals(0, metrics.discountTotal.compareTo(BigDecimal("150000")))
        assertEquals(0, metrics.grossSales.compareTo(BigDecimal("1000000")))
        assertEquals(0, metrics.netSales.compareTo(BigDecimal("660000")))
        assertEquals(1, metrics.statusCounts["completed"])
        assertEquals(1, metrics.statusCounts["refunded"])
        assertEquals(1, metrics.statusCounts["cancelled"])
    }

    @Test
    fun urlValidator_enforcesHttpsAndRejectsPrivateHosts() {
        assertFalse(UrlValidator.normalizeStoreUrl("http://myshop.com").isValid)
        assertFalse(UrlValidator.normalizeStoreUrl("https://localhost/shop").isValid)
        assertFalse(UrlValidator.normalizeStoreUrl("https://127.0.0.1/shop").isValid)
        assertFalse(UrlValidator.normalizeStoreUrl("https://10.0.0.5/shop").isValid)
        assertFalse(UrlValidator.normalizeStoreUrl("   ").isValid)

        val valid = UrlValidator.normalizeStoreUrl("  https://myshop.com/store/wp-json/wc/v3/orders  ")
        assertTrue(valid.isValid)
        assertEquals("https://myshop.com/store/", valid.normalizedBaseUrl)
    }

    @Test
    fun storePermissions_distinguishReadOnlyFromReadWrite() {
        val ro = StoreConnection(
            id = "s-ro",
            name = "RO",
            baseUrl = "https://ro.example.com",
            consumerKey = "ck_1",
            consumerSecret = "cs_1",
            permission = ApiPermission.READ_ONLY,
        )
        val rw = ro.copy(id = "s-rw", permission = ApiPermission.READ_WRITE)
        assertFalse(ro.canWrite)
        assertTrue(rw.canWrite)
    }

    @Test
    fun diagnosticSanitizer_redactsKeysWithUnderscoresHeadersAndEmails() {
        val raw = "GET ?consumer_key=ck_prod_abc123&consumer_secret=cs_prod_xyz789 " +
            "Authorization: Bearer eyJhbGciOiJIUzI1NiJ9 Basic dXNlcjpwYXNz owner@shop.example"
        val clean = DiagnosticSanitizer.sanitize(raw)
        assertFalse(clean.contains("ck_prod_abc123"))
        assertFalse(clean.contains("cs_prod_xyz789"))
        assertFalse(clean.contains("eyJhbGciOiJIUzI1NiJ9"))
        assertFalse(clean.contains("dXNlcjpwYXNz"))
        assertFalse(clean.contains("owner@shop.example"))
    }
}
