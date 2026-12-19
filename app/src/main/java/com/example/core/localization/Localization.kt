package com.example.core.localization

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class AppLanguage(val code: String, val isRtl: Boolean) {
    FA("fa", true),
    EN("en", false),
}

enum class CalendarType {
    JALALI,
    GREGORIAN,
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

object PersianNumbers {
    private val persianDigits = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

    fun toPersian(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '0'..'9') {
                sb.append(persianDigits[ch - '0'])
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun formatDigits(input: String, usePersian: Boolean): String =
        if (usePersian) toPersian(input) else input
}

/**
 * Accurate Gregorian <-> Jalali (Solar Hijri) converter without third-party dependencies.
 */
object JalaliCalendar {
    data class JalaliDate(val year: Int, val month: Int, val day: Int)

    private val persianMonths = arrayOf(
        "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"
    )

    private val latinMonths = arrayOf(
        "Farvardin", "Ordibehesht", "Khordad", "Tir", "Mordad", "Shahrivar",
        "Mehr", "Aban", "Azar", "Dey", "Bahman", "Esfand"
    )

    fun gregorianToJalali(gy: Int, gm: Int, gd: Int): JalaliDate {
        val gdm = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val gy2 = if (gm > 2) gy + 1 else gy
        var days = 355666 + (365 * gy) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100) + ((gy2 + 399) / 400) + gd + gdm[gm - 1]
        var jy = -1595 + (33 * (days / 12053))
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        val jm = if (days < 186) 1 + (days / 31) else 7 + ((days - 186) / 30)
        val jd = 1 + (if (days < 186) days % 31 else (days - 186) % 30)
        return JalaliDate(jy, jm, jd)
    }

    fun format(date: LocalDate, calendarType: CalendarType, language: AppLanguage): String {
        return when (calendarType) {
            CalendarType.JALALI -> {
                val j = gregorianToJalali(date.year, date.monthValue, date.dayOfMonth)
                val raw = if (language == AppLanguage.FA) {
                    "${j.day} ${persianMonths[j.month - 1]} ${j.year}"
                } else {
                    "${j.day} ${latinMonths[j.month - 1]} ${j.year}"
                }
                PersianNumbers.formatDigits(raw, language == AppLanguage.FA)
            }
            CalendarType.GREGORIAN -> {
                val formatter = DateTimeFormatter.ofPattern("yyyy/MM/dd", Locale.US)
                PersianNumbers.formatDigits(date.format(formatter), language == AppLanguage.FA)
            }
        }
    }

    fun formatShort(date: LocalDate, calendarType: CalendarType, language: AppLanguage): String {
        return when (calendarType) {
            CalendarType.JALALI -> {
                val j = gregorianToJalali(date.year, date.monthValue, date.dayOfMonth)
                val raw = "${j.month}/${j.day}"
                PersianNumbers.formatDigits(raw, language == AppLanguage.FA)
            }
            CalendarType.GREGORIAN -> {
                val raw = "${date.monthValue}/${date.dayOfMonth}"
                PersianNumbers.formatDigits(raw, language == AppLanguage.FA)
            }
        }
    }

    fun formatDateTime(
        isoString: String,
        zoneId: ZoneId,
        calendarType: CalendarType,
        language: AppLanguage,
    ): String {
        val localDateTime = runCatching {
            when {
                isoString.endsWith("Z") || isoString.contains("+") ->
                    Instant.parse(isoString).atZone(zoneId).toLocalDateTime()
                isoString.contains("T") ->
                    java.time.LocalDateTime.parse(isoString.take(19))
                else -> return isoString
            }
        }.getOrNull() ?: return isoString
        val datePart = format(localDateTime.toLocalDate(), calendarType, language)
        val timePart = PersianNumbers.formatDigits(
            String.format(Locale.US, "%02d:%02d", localDateTime.hour, localDateTime.minute),
            language == AppLanguage.FA
        )
        return "$datePart • $timePart"
    }

    fun formatTimestamp(
        epochMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
        calendarType: CalendarType,
        language: AppLanguage,
    ): String {
        val ldt = Instant.ofEpochMilli(epochMillis).atZone(zoneId).toLocalDateTime()
        val datePart = format(ldt.toLocalDate(), calendarType, language)
        val timePart = PersianNumbers.formatDigits(
            String.format(Locale.US, "%02d:%02d", ldt.hour, ldt.minute),
            language == AppLanguage.FA
        )
        return "$datePart • $timePart"
    }
}

@Immutable
data class AppStrings(
    val language: AppLanguage,
    val appName: String,
    val navDashboard: String,
    val navOrders: String,
    val navProducts: String,
    val navCustomers: String,
    val navMore: String,
    val connectStoreTitle: String,
    val connectStoreSubtitle: String,
    val storeName: String,
    val storeUrl: String,
    val consumerKey: String,
    val consumerSecret: String,
    val wpUsernameOptional: String,
    val wpAppPasswordOptional: String,
    val connectAndTest: String,
    val apiGuideTitle: String,
    val retry: String,
    val cancel: String,
    val confirm: String,
    val save: String,
    val delete: String,
    val edit: String,
    val search: String,
    val all: String,
    val offlineBanner: String,
    val lastSyncPrefix: String,
    val grossSales: String,
    val netSales: String,
    val tax: String,
    val shipping: String,
    val discount: String,
    val refunds: String,
    val ordersCount: String,
    val avgOrderValue: String,
    val productsCount: String,
    val outOfStock: String,
    val lowStock: String,
    val customersCount: String,
    val latestOrders: String,
    val topProducts: String,
    val salesTrend: String,
    val moreReports: String,
    val moreInventory: String,
    val moreCoupons: String,
    val moreCategories: String,
    val moreReviews: String,
    val moreStores: String,
    val moreSettings: String,
    val moreAbout: String,
    val offlineBlockedAction: String,
) {
    fun isRtl(): Boolean = language.isRtl

    companion object {
        val Persian = AppStrings(
            language = AppLanguage.FA,
            appName = "WooManager",
            navDashboard = "داشبورد",
            navOrders = "سفارش‌ها",
            navProducts = "محصولات",
            navCustomers = "مشتریان",
            navMore = "بیشتر",
            connectStoreTitle = "اتصال به فروشگاه ووکامرس",
            connectStoreSubtitle = "اتصال مستقیم و رمزنگاری‌شده با WooCommerce REST API v3 بدون سرور واسط",
            storeName = "نام فروشگاه",
            storeUrl = "آدرس فروشگاه (https://...)",
            consumerKey = "کلید مشتری (Consumer Key)",
            consumerSecret = "رمز مشتری (Consumer Secret)",
            wpUsernameOptional = "نام کاربری وردپرس (اختیاری برای آپلود تصویر)",
            wpAppPasswordOptional = "رمز برنامه وردپرس (Application Password - اختیاری)",
            connectAndTest = "بررسی و اتصال امن",
            apiGuideTitle = "راهنمای ساخت کلید API در ووکامرس",
            retry = "تلاش مجدد",
            cancel = "انصراف",
            confirm = "تأیید",
            save = "ذخیره",
            delete = "حذف",
            edit = "ویرایش",
            search = "جستجو...",
            all = "همه",
            offlineBanner = "حالت آفلاین • اطلاعات از حافظه محلی نمایش داده می‌شوند",
            lastSyncPrefix = "آخرین همگام‌سازی:",
            grossSales = "فروش ناخالص",
            netSales = "فروش خالص",
            tax = "مالیات",
            shipping = "هزینه ارسال",
            discount = "تخفیف",
            refunds = "بازپرداخت",
            ordersCount = "سفارش‌ها",
            avgOrderValue = "میانگین سفارش",
            productsCount = "محصولات",
            outOfStock = "ناموجود",
            lowStock = "موجودی کم",
            customersCount = "مشتریان",
            latestOrders = "آخرین سفارش‌ها",
            topProducts = "پرفروش‌ترین محصولات",
            salesTrend = "نمودار روند فروش",
            moreReports = "گزارش‌ها و تحلیل",
            moreInventory = "مدیریت انبار و بارکد",
            moreCoupons = "کدهای تخفیف",
            moreCategories = "دسته‌بندی‌ها",
            moreReviews = "دیدگاه‌های محصولات",
            moreStores = "مدیریت فروشگاه‌ها",
            moreSettings = "تنظیمات برنامه",
            moreAbout = "درباره WooManager",
            offlineBlockedAction = "این عملیات حساس در حالت آفلاین مجاز نیست. لطفاً اتصال اینترنت را بررسی کنید.",
        )

        val English = AppStrings(
            language = AppLanguage.EN,
            appName = "WooManager",
            navDashboard = "Dashboard",
            navOrders = "Orders",
            navProducts = "Products",
            navCustomers = "Customers",
            navMore = "More",
            connectStoreTitle = "Connect WooCommerce Store",
            connectStoreSubtitle = "Direct encrypted connection via WooCommerce REST API v3 with no proxy server",
            storeName = "Store Name",
            storeUrl = "Store URL (https://...)",
            consumerKey = "Consumer Key",
            consumerSecret = "Consumer Secret",
            wpUsernameOptional = "WordPress Username (optional for media upload)",
            wpAppPasswordOptional = "WordPress Application Password (optional)",
            connectAndTest = "Verify & Connect Securely",
            apiGuideTitle = "How to create WooCommerce REST API keys",
            retry = "Retry",
            cancel = "Cancel",
            confirm = "Confirm",
            save = "Save",
            delete = "Delete",
            edit = "Edit",
            search = "Search...",
            all = "All",
            offlineBanner = "Offline mode • Showing cached local data",
            lastSyncPrefix = "Last sync:",
            grossSales = "Gross Sales",
            netSales = "Net Sales",
            tax = "Tax",
            shipping = "Shipping",
            discount = "Discount",
            refunds = "Refunds",
            ordersCount = "Orders",
            avgOrderValue = "Avg Order Value",
            productsCount = "Products",
            outOfStock = "Out of Stock",
            lowStock = "Low Stock",
            customersCount = "Customers",
            latestOrders = "Latest Orders",
            topProducts = "Top Products",
            salesTrend = "Sales Trend",
            moreReports = "Reports & Analytics",
            moreInventory = "Inventory & Barcode",
            moreCoupons = "Coupons",
            moreCategories = "Categories",
            moreReviews = "Product Reviews",
            moreStores = "Manage Stores",
            moreSettings = "Settings",
            moreAbout = "About WooManager",
            offlineBlockedAction = "Sensitive actions are blocked while offline. Please check your internet connection.",
        )

        fun forLanguage(language: AppLanguage): AppStrings =
            if (language == AppLanguage.FA) Persian else English
    }
}

val LocalAppStrings = compositionLocalOf { AppStrings.Persian }
val LocalCalendarType = compositionLocalOf { CalendarType.JALALI }
