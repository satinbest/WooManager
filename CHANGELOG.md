# Changelog

## 1.0.32 (2026-12-31)
- جایگزینی تنظیم دستی مخزن گیت‌هاب با تجربه بروزرسانی خودکار و یکپارچه متصل به مخزن رسمی `satinbest/WooManager` بدون نیاز به پیکربندی کاربر و بدون پذیرش مخزن یا لینک دانلود دلخواه.
- ارتقای `GitHubUpdateChecker`: رد کردن نسخه‌های پیش‌انتشار (`prerelease`) و پیش‌نویس (`draft`)، اعتبارسنجی دقیق HTTPS و نام امن و محدود فایل `.apk`، مدیریت خطاهای `Rate Limit` (`403`/`429`)، آفلاین، نبود نسخه، نبود APK و پاسخ نامعتبر، حفظ اطلاعات آخرین نسخه تأییدشده هنگام خطا و محدودسازی نرخ بررسی خودکار هنگام اجرای برنامه.
- افزودن کار دوره‌ای اختصاصی WorkManager (`AppUpdateWorker` / `AppUpdateScheduler`) با بازه ۲۴ ساعته و کانال اعلان مستقل (`woomanager_app_updates`) کاملاً جدا از همگام‌سازی فروشگاه‌های ووکامرس و بدون ارسال هیچ‌گونه توکن گیت‌هاب.
- حذف دیالوگ مزاحم خودکار هنگام کشف نسخه جدید و ادغام در مرکز اعلان‌ها به‌عنوان رویداد سطح برنامه (`APP_SCOPE_STORE_ID` تحت دسته `SYSTEM`) با یکتاسازی پایدار به ازای هر تگ انتشار (`app_update_available:<tag>`)، عدم نمایش به‌عنوان فروشگاه جعلی و نمایش مستقل در فیلتر «سیستم».
- افزودن مسیریابی عمیق `NotificationTarget.AppUpdate` با پشتیبانی از عبور از قفل بیومتریک، انیمیشن آرام دو-نوسانی زنگوله اعلان در داشبورد (سازگار با کاهش حرکت سیستم و اعلام صوتی TalkBack) و تفکیک شفاف «بعداً» از «رد کردن این نسخه».
- طراحی صفحه اختصاصی `AppUpdateScreen` بر اساس زبان طراحی «WooManager — Refined Commerce» شامل وضعیت‌ها (در حال بررسی، بروزرسانی موجود، به‌روز، آفلاین، محدودیت API، نبود نسخه، نبود APK، در حال دانلود، شکست و تکمیل دانلود)، یادداشت‌های انتشار متنی ایمن، دانلود امن از طریق `DownloadManager` با منع دانلود تکراری، توضیح شفاف درباره امضای debug در GitHub Actions و بازطراحی فشرده بخش بروزرسانی در تنظیمات و درباره برنامه.
- افزودن تست‌های جامع واحد، `MockWebServer` و Robolectric در `AppUpdateExperienceTest.kt` و افزایش نسخه به `versionCode = 33` / `versionName = "1.0.32"`.

## 1.0.31 (2026-12-31)
- انجام ممیزی یکپارچگی و پایدارسازی سراسری (بدون تغییر طراحی بصری) با تمرکز بر ایمنی چندفروشگاهی، مجوز نوشتن، صحت ورودی‌های عددی و پایداری در برابر مقادیر تهی.
- مقاوم‌سازی چندفروشگاهی در `WooAppViewModel`: افزودن بررسی تطابق فروشگاه فعال (`isActiveStore`) در `loadOrderStatuses()`، هر دو شاخه موفق و خطای `loadDashboard()`، هر دو بخش دریافت `shippingClasses` و `systemInfo` در `loadShippingClassesAndSystemInfo()` (همراه با مدیریت در `inFlightJobs`) و همه عملیات تغییر یا حذف سفارش و محصول (`updateOrderStatus`، `bulkUpdateOrderStatus`، `updateOrderTrackingCode`، `deleteOrder`، `quickAdjustStock` و `deleteProduct`).
- افزودن محافظ مجوز نوشتن پیش از ارسال (`requireWritePermission`) در عملیات حساس سفارش و محصول و بازگرداندن خطای `403` در کال‌بک عملیات دسته‌ای برای فروشگاه‌های فقط‌خواندنی.
- تکمیل پاک‌سازی وضعیت در `deleteStore(storeId)` (لغو کار بررسی سلامت، حذف نشانگرهای `lastFetchedAt` و بازنشانی داده‌های موقت هنگام حذف فروشگاه فعال) و ابطال نشانگرهای `lastFetchedAt` فروشگاه فعال در `clearActiveStoreCache()`.
- بهبود `CurrencyFormatter.parseAmount` برای نرمال‌سازی ارقام عربی (`٠` تا `٩`)، جداکننده هزارگان فارسی (`٬`) و ممیز فارسی (`٫`) علاوه بر ارقام فارسی و انگلیسی.
- حذف عملگر پرخطر `!!` روی `updateState.availableRelease` در `MainActivity.kt` و جایگزینی با بررسی امن تهی.
- افزودن تست‌های رگرسیون واحد در `StabilizationAuditTest.kt` و افزایش نسخه به `versionCode = 32` / `versionName = "1.0.31"`.

## 1.0.30 (2026-12-31)
- بازطراحی کامل صفحه‌های «دسته‌بندی‌های محصول» (`CategoriesScreen`) و «دیدگاه‌های محصول» (`ReviewsScreen`) بر اساس زبان طراحی «WooManager — Refined Commerce» و انتقال به پکیج‌های اختصاصی `feature/categories/` (`CategoriesState.kt`، `CategoriesComponents.kt`، `CategoriesScreen.kt`) و `feature/reviews/` (`ReviewsState.kt`، `ReviewsComponents.kt`، `ReviewsScreen.kt`) با حفظ سازگاری کامل امضای توابع و مسیریابی قبلی از طریق فراخوان‌های سازگار در `MoreAndSettingsScreens.kt`.
- افزودن ایمنی کامل برای عملیات مخرب: جایگزینی حذف فوری دسته‌بندی و دیدگاه با دیالوگ‌های صریح تأیید حذف (`CategoryDeleteDialog` و `ReviewDeleteDialog`) شامل نمایش نام دقیق دسته‌بندی و تعداد محصولات منتسب (بدون ادعای نادرست حذف محصولات مرتبط) و نمایش نام نویسنده، محصول مرتبط و پیش‌نمایش متن دیدگاه.
- مقاوم‌سازی چندفروشگاهی و حذف دسترسی‌های پرخطر `store!!`: افزودن `categoriesState` در `WooAppViewModel` همراه با بررسی تطابق فروشگاه فعال در `loadCategories()` (برای جلوگیری از بازنویسی داده هنگام تغییر فروشگاه)، بازخوانی اجباری (`force = true`) پس از ایجاد/حذف دسته‌بندی، حفظ فیلتر فعال دیدگاه‌ها (`any`/`approved`/`hold`) پس از تأیید/لغو تأیید/حذف، کلیدگذاری دیالوگ‌ها بر اساس `activeStoreId`، قفل تک‌اجرایی (`CategorySubmissionGate` و `ReviewSubmissionGate`) با آزادسازی در `finally` و بررسی مجدد آنلاین بودن و مجوز نوشتن پیش از ارسال.
- ارتقای تجربه بصری و دسترس‌پذیری: نمایش شمارنده و دامنه واقعی بارگذاری‌شده (حداکثر ۱۰۰ دسته‌بندی و ۳۰ دیدگاه اخیر)، چیدمان واکنش‌گرای ۱ ستونه موبایل و ۲ ستونه تبلت (`640dp+`)، حالت‌های اسکلتون، خالی، فیلترخالی با دکمه «نمایش همه»، خطا با تلاش مجدد، بنر آفلاین و فقط‌خواندنی، امتیاز ستاره‌ای با توضیح صوتی دسترس‌پذیر، تاریخ جلالی/میلادی، توضیحات و والد دسته‌بندی و سازگاری کامل با RTL/LTR، حالت تاریک/روشن، فونت `1.5x` و عرض `320dp` تا `840dp`.
- افزودن تست‌های جامع واحد، کوروتین و Robolectric در `CategoriesAndReviewsRedesignTest.kt` و افزایش نسخه به `versionCode = 31` / `versionName = "1.0.30"`.

## 1.0.29 (2026-12-31)
- بازطراحی صفحه‌های «اتصال فروشگاه» (`StoreConnectScreen`) و «سلامت اتصال» (`StoreHealthScreen`) بر اساس زبان طراحی «WooManager — Refined Commerce» و ماژولارسازی در فایل‌های `StoreConnectComponents.kt` و `StoreHealthComponents.kt` با حفظ دست‌نخورده `BiometricLockScreen`، مدیریت فروشگاه‌ها، تنظیمات، رمزنگاری کلیدها و قراردادهای `DiagnosticSanitizer` / `DiagnosticReportBuilder`.
- رفع باگ نشت وضعیت در فرم اتصال فروشگاه: کلیدگذاری وضعیت نمایش رمز (`showSecret`)، رمز وردپرس (`showWpPassword`)، بخش بازشونده آپلود تصویر (`showOptionalWp`) و دیالوگ راهنمای کلید API (`showGuideDialog`) بر اساس شناسه فروشگاه (`editingStore?.id`) تا هنگام جابه‌جایی میان ویرایش فروشگاه‌های مختلف یا ایجاد فروشگاه جدید، اعتبارنامه‌ها هرگز به صورت بازمانده نمایش داده نشوند.
- ارتقای ایمنی و تجربه فرم اتصال: افزودن محافظ تک‌اجرایی در `WooAppViewModel.connectStore` برای جلوگیری از ارسال تکراری هنگام لمس سریع، حفظ کامل مقادیر تایپ‌شده هنگام خطا، هشدار غیرمسدودکننده برای فاصله‌های اضافی در کلیدهای پیست‌شده، تفکیک شفاف کلیدهای WooCommerce REST API از WordPress App Password و افزودن `imePadding()` همراه با پشتیبانی از تنظیم کاهش حرکت سیستم.
- بهبود داشبورد سلامت اتصال با رنگ‌بندی معنایی سازگار با پوسته (`rememberWooAnalyticsPalette` و `MaterialTheme.colorScheme` به‌جای رنگ‌های ثابت قدیمی)، جداسازی دقیق داده‌ها بر اساس `storeId` در `StoreHealthViewMath`، اطمینان از عدم نمایش وضعیت‌های «نامشخص / بررسی نشده / در دسترس نیست» به عنوان سالم، کارت‌های واضح راهنمای خطا با نشان `HTTP` هم‌عرض (`tnum`) و حفظ تضمین درخواست فقط‌خواندنی و یادداشت محدودیت‌های باتری/Doze.
- افزودن تست‌های جامع واحد و Robolectric در `StoreConnectAndHealthRedesignTest.kt`، مقاوم‌سازی الگوی پنهان‌سازی کلیدهای دارای `_` در `DiagnosticSanitizer` و افزایش نسخه به `versionCode = 30` / `versionName = "1.0.29"`.

## 1.0.28 (2026-12-31)
- بازطراحی منوی بیشتر (`MoreMenuScreen`)، تنظیمات (`SettingsScreen`) و مدیریت فروشگاه‌ها (`ManageStoresScreen`) بر اساس زبان طراحی «WooManager — Refined Commerce» و جداسازی در فایل‌های ماژولار `SettingsState.kt`، `MoreMenuScreen.kt`، `ManageStoresScreen.kt` و `SettingsScreen.kt` با حفظ دست‌نخورده صفحات دسته‌بندی، دیدگاه‌ها، اتصال فروشگاه، سلامت اتصال، تنظیمات فاکتور و درباره برنامه.
- رفع ریسک سرریز عددی در بازه دلخواه اعلان‌های دوره‌ای: افزودن اعتبارسنجی امن مبتنی بر `BigInteger` و تبدیل دقیق در `SettingsMath.validateCustomInterval` با پشتیبانی از ارقام فارسی/عربی و اعمال قطعی محدودیت ۱۵ دقیقه تا ۷ روز (`10,080` دقیقه) پیش از زمان‌بندی WorkManager.
- ارتقای ایمنی مدیریت چندفروشگاهی: نگهداری شیء کامل فروشگاه در دیالوگ تأیید حذف (`storeToDelete: StoreConnection?`)، همگام‌سازی خودکار و بستن دیالوگ منقضی پس از تغییر فهرست فروشگاه‌ها، نمایش نام و آدرس دقیق فروشگاه در دیالوگ حذف، و تفکیک بصری منطقه خطر «خروج از همه فروشگاه‌ها» بدون نمایش کلیدهای API یا رمزها.
- بهبود تنظیمات برنامه با کارت‌های دسته‌بندی‌شده (زبان/تقویم/پوسته، تبدیل نمایشی ریال به تومان و کنترل آستانه هشدار موجودی کم، قفل بیومتریک با مدیریت عدم پشتیبانی دستگاه، اعلان‌های دوره‌ای با انیمیشن سازگار با کاهش حرکت سیستم، فاکتور ساز، سلامت اتصال، به‌روزرسانی برنامه و پاک‌سازی کش فروشگاه) و رعایت کامل RTL/LTR، حالت تاریک/روشن، فونت `1.5x` و چیدمان `320dp` تا `840dp+`.
- افزودن تست‌های جامع واحد و Robolectric در `SettingsAndStoresRedesignTest.kt` و افزایش نسخه به `versionCode = 29` / `versionName = "1.0.28"`.

## 1.0.27 (2026-12-30)
- بازطراحی کامل مرکز اعلان‌ها (`NotificationCenterScreen`) بر اساس زبان طراحی «WooManager — Refined Commerce» و ماژولارسازی در فایل‌های مستقل `NotificationCenterState.kt`، `NotificationCenterComponents.kt` و `NotificationCenterCard.kt` با حفظ کامل زیرساخت Room، `NotificationRouter`، `StoreSyncWorker` و فیلترهای پایدار.
- رفع باگ صحت انتخاب چندگانه (`Select All`): جایگزینی مقایسه نادرست اندازه (`selectedIds.size == allVisibleIds.size`) با مقایسه دقیق مجموعه‌ای در `NotificationCenterMath`، همگام‌سازی خودکار انتخاب‌ها هنگام تغییر فیلترها/حذف/به‌روزرسانی رکوردها برای جلوگیری از حذف تصادفی اعلان‌های پنهان یا فروشگاه‌های دیگر، و حذف دسترسی پرخطر `filter.storeId!!`.
- ارتقای شفافیت عملیات مخرب: نمایش تعداد دقیق و نام فروشگاه‌های تحت تأثیر در دیالوگ‌های تأیید حذف دسته‌ای، حذف تک‌فروشگاه و حذف سراسری همه فروشگاه‌ها همراه با حفظ کامل قابلیت بازگردانی (Undo) پس از حذف تکی، کشیدن برای حذف و حذف دسته‌ای.
- بهبود طراحی بصری و دسترس‌پذیری: هدر دارای نشان شمارنده خوانده‌نشده (`tnum`)، تفکیک خوانا میان نوار فیلتر وضعیت، انتخابگر چندفروشگاهی و چیپ‌های دسته‌بندی با آیکون، سربرگ تاریخ جلالی/میلادی همراه با تعداد، خط تأکید کناری RTL/LTR-امن برای اعلان‌های خوانده‌نشده (بدون `IntrinsicSize`)، تمایز فروشگاه‌های حذف‌شده، حالت اسکلتون/خالی/فیلترخالی، رعایت کاهش حرکت سیستم و چیدمان واکنش‌گرا از `320dp` تا `840dp` با فونت `1.5x`.
- افزودن تست‌های جامع واحد و Robolectric در `NotificationCenterRedesignTest.kt` و افزایش نسخه به `versionCode = 28` / `versionName = "1.0.27"`.

## 1.0.26 (2026-12-30)
- بازطراحی کامل بخش کدهای تخفیف (`CouponsScreen`) بر اساس زبان طراحی «WooManager — Refined Commerce» و ماژولارسازی در فایل‌های مستقل `CouponsState.kt`، `CouponsComponents.kt` و `CouponEditorDialog.kt` با حفظ کامل همه فیلدها و قراردادهای API ووکامرس.
- ارتقای ایمنی عملیات ایجاد، ویرایش و حذف: حذف دسترسی پرخطر `store!!`، کلیدگذاری وضعیت دیالوگ ویرایش و حذف بر اساس `store.id`، بررسی آنلاین بودن و دسترسی نوشتن پیش از ارسال، قفل تک‌اجرایی `CouponSubmissionGate` برای جلوگیری از ثبت تکراری، نمایش وضعیت در حال ذخیره و ایزوله‌سازی پاسخ‌های دیررس شبکه هنگام تغییر فروشگاه.
- رفع مشکل پاک‌سازی فیلدهای اختیاری در ویرایش کد تخفیف: ارسال صریح `""` برای تاریخ انقضا و حداقل/حداکثر خرید و مقدار `0` برای محدودیت استفاده کل و هر مشتری (مطابق رفتار ووکامرس و بدون تغییر در تنظیمات سراسری Moshi).
- افزودن اعتبارسنجی غیرمخرب فرم با پشتیبانی از ارقام فارسی و عربی (کد، مقدار، درصد حداکثر ۱۰۰، تاریخ معتبر `YYYY-MM-DD`، محدودیت‌ها و رابطه حداقل/حداکثر خرید) و حفظ مقدار خام ارز فروشگاه بدون تبدیل پنهانی ریال/تومان.
- بهبود فهرست کدهای تخفیف با هدر دارای نشان تعداد، بنر آفلاین و فقط‌خواندنی، نمایش دامنه آیتم‌های بارگذاری‌شده، نوار مصرف، وضعیت انقضا، چیدمان واکنش‌گرای ۱ ستونه موبایل و ۲ ستونه تبلت (`640dp+`) و به‌روزرسانی اجباری `loadCoupons(force = true)` پس از تغییرات همراه با محافظ تغییر فروشگاه.
- افزودن تست‌های جامع واحد، کوروتین و Robolectric در `CouponsRedesignTest.kt` و افزایش نسخه به `versionCode = 27` / `versionName = "1.0.26"`.

## 1.0.25 (2026-12-30)
- بازطراحی کامل بخش مشتریان (`CustomersScreen`) بر اساس زبان طراحی «WooManager — Refined Commerce» و ماژولارسازی در فایل‌های مستقل `CustomersState.kt`، `CustomersDirectoryComponents.kt`، `CustomersDetailComponents.kt` و `CustomersComponents.kt` با حفظ کامل منطق `CustomerSpendEnricher` و عملیات ایجاد/ویرایش/حذف.
- رفع باگ نشت وضعیت در تغییر فروشگاه فعال: کلیدگذاری کامل مشتری انتخاب‌شده، پنجره جزئیات، فرم ویرایش و دیالوگ حذف بر اساس `store.id` همراه با بررسی همگام فروشگاه هدف پیش و پس از درخواست شبکه و قفل تک‌اجرایی `CustomerSubmissionGate` برای جلوگیری از ارسال تکراری.
- شفاف‌سازی منبع آمار مالی و تعداد سفارش‌ها (`CustomerStatsSource`): تفکیک شفاف آمار ووکامرس از مقادیر تکمیل‌شده با سفارش‌های بارگذاری‌شده/کش‌شده، نمایش صریح دامنه سفارش‌های بارگذاری‌شده در تاریخچه سفارش‌های مشتری و متمایزسازی بصری خریداران مهمان از حساب‌های ثبت‌نام‌شده.
- ارتقای کارت‌های فهرست مشتریان و خریداران مهمان با `FormattedMoneyText` و ارقام هم‌عرض (`tnum`)، آواتار ایمن در برابر نام خالی، جستجو با دکمه پاک‌سازی دارای توضیح دسترسی‌پذیری، بنر خطای جزئی با تلاش مجدد، نشانگر بارگذاری در صفحه‌بندی و حالت خالی هوشمند همراه با دکمه پاک‌سازی جستجو.
- طراحی پروفایل ساخت‌یافته جزئیات مشتری (نشان ثبت‌نام‌شده، نام کاربری، تماس/پیامک/ایمیل، آدرس صورتحساب، بخش بازشونده آدرس ارسال و تاریخ عضویت/شناسه مشتری، تاریخچه سفارش‌ها و دکمه‌های مدیریت مجزا با رعایت محدودیت‌های آفلاین و فقط‌خواندنی) و بهینه‌سازی چیدمان ۱ ستونه موبایل، ۲ ستونه تبلت متوسط (`640dp`) و دو بخشی مستقل تبلت بزرگ (`840dp+`).
- بهبود دیالوگ افزودن/ویرایش مشتری با کلیدگذاری بر اساس فروشگاه و مشتری، اعتبارسنجی صریح ایمیل و نمایش وضعیت ذخیره‌سازی بدون تغییر ساختار پیلود API.
- افزودن تست‌های جامع واحد، کوروتین و Robolectric در `CustomersRedesignTest.kt` و افزایش نسخه به `versionCode = 26` / `versionName = "1.0.25"`.

## 1.0.24 (2026-12-30)
- بازطراحی کامل صفحه گزارش‌ها و تحلیل‌ها (`ReportsScreen`) بر اساس زبان طراحی «WooManager — Refined Commerce» و ماژولارسازی در فایل‌های مستقل `ReportsState.kt`، `ReportsCharts.kt` و `ReportsComponents.kt` با حفظ کامل منطق محاسباتی `AnalyticsCalculator` و قراردادهای ViewModel/Repository.
- افزودن هدر جدید با نشان وضعیت به‌روز بودن داده (آنلاین/آفلاین/کش‌شده) و زمان آخرین همگام‌سازی جلالی/میلادی، دکمه بازگشت دارای توضیح دسترسی‌پذیری، نوار چیپ‌های بازه زمانی و بنرهای شفافیت برای داده‌های کش‌شده و نتایج ناقص (`PartialDataBanner`).
- بازطراحی بخش نمای کلی مالی با برجسته‌سازی فروش خالص (`FormattedMoneyText` با ارقام هم‌عرض `tnum`)، نوار نسبی خالص در برابر کسورات مشترک با داشبورد، کاشی‌های فروش ناخالص/تخفیف/مرجوعی و بخش بازشونده جزئیات مالیات، ارسال، میانگین سبد خرید و تعداد سفارش‌ها.
- ارتقای نمودارهای ستونی فروش ناخالص و روند فروش خالص به نمودارهای تعاملی و مقاوم در برابر مقادیر `NaN`، `Infinity`، اعداد منفی و سرریز عددی `BigDecimal` با حفظ دقت کامل ارقام در راهنمای لمسی (Tooltip)، سازگاری با تنظیم کاهش حرکت سیستم و نمایش پیام خوانا در حالت‌های تمام‌صفر و بازه‌های طولانی مثل «سال جاری».
- پالایش کارت توزیع وضعیت سفارش‌ها با پشتیبانی کامل از وضعیت‌های پویا و استاندارد ووکامرس، حالت خالی شفاف و بخش نمای کلی کسب‌وکار با نمایش وضعیت بارگذاری/خطا/تلاش مجدد کوپن‌ها و استفاده از `totalItems` واقعی.
- شفاف‌سازی دامنه واقعی خروجی CSV (نمایش تعداد سفارش‌های بارگذاری‌شده در برابر کل، یادداشت صریح درباره عدم تضمین پوشش کل تاریخچه فروشگاه یا بازه انتخاب‌شده گزارش، غیرفعال‌سازی دکمه در حالت خالی و بازخورد خطا/موفقیت یکپارچه برای هر دو دکمه خروجی).
- افزودن تست‌های جامع واحد و Robolectric در `ReportsRedesignTest.kt` و افزایش نسخه به `versionCode = 25` / `versionName = "1.0.24"`.

## 1.0.23 (2026-12-30)
- بازطراحی کامل صفحه مدیریت موجودی و انبار (`InventoryScreen`) بر اساس زبان طراحی «WooManager — Refined Commerce» و ماژولارسازی در فایل‌های مستقل `InventoryState.kt`، `InventoryDialogs.kt` و `InventoryComponents.kt`.
- افزودن هدر مدرن با نشان وضعیت اتصال آنلاین/آفلاین و زمان آخرین همگام‌سازی، نوار خلاصه تعاملی موجودی (کل/موجود/رو به اتمام/ناموجود) با اعداد هم‌عرض (`tnum`)، جستجوی SKU/نام/تنوع و چیپ‌های فیلتر کپسولی با دکمه پاک‌سازی فیلترها در حالت خالی.
- بازطراحی کارت‌های محصول و تنوع‌ها با نمایش شفاف تفاوت موجودی ذخیره‌شده و تغییر ثبت‌نشده (`saved→pending`)، برچسب مجزا برای «موجودی سطح محصول (والد)» در محصولات متغیر، باز و بسته شدن روان تنوع‌ها با حالت‌های بارگذاری/خطا/تلاش مجدد و انیمیشن‌های آرام سازگار با کاهش حرکت سیستم.
- مقاوم‌سازی امنیتی عملیات انبار: افزودن قفل هم‌زمان تک‌اجرایی (`InventorySubmissionGate`) با دریافت همگام پیش از `scope.launch` و آزادسازی قطعی در `finally`، بررسی کامل فروشگاه فعال/آنلاین بودن/دسترسی نوشتن پیش از ارسال گروهی، محاسبه ایمن بدون سرریز عدد صحیح یا مقدار منفی، حذف خودکار تغییرات خنثی هنگام بازگشت به مقدار ذخیره‌شده و پاک‌سازی فقط موارد تأییدشده سرور جهت تلاش مجدد ایمن موارد ناموفق.
- افزودن نوار چسبان بررسی/لغو/ثبت گروهی (همیشه قابل مشاهده حتی در حالت آفلاین/فقط‌خواندنی)، دیالوگ بررسی تغییرات (`ReviewPendingChangesDialog`)، دیالوگ تأیید لغو (`DiscardPendingChangesDialog`)، محافظ `BackHandler` و ارتقای اسکنر بارکد CameraX/ZXing با `AtomicBoolean`، بستن ایمن `imageProxy`، آزادسازی چرخه حیات دوربین و نمایش خطای قابل تلاش مجدد.
- افزودن تست‌های جامع واحد، کوروتین و Robolectric در `InventoryRedesignTest.kt` و افزایش نسخه به `versionCode = 24` / `versionName = "1.0.23"`.

## 1.0.22 (2026-12-30)
- مقاوم‌سازی و رفع تداخل هم‌زمانی در ویرایشگر محصول (`ProductEditorScreen`): افزودن مدیریت وضعیت هدف‌محور و نسل‌دار (`ProductEditorTarget`، `ProductEditorSessionState`) در `ProductEditorState.kt` تا هنگام دریافت پاسخ شبکه پس از نمایش داده کش‌شده، تغییرات ذخیره‌نشده کاربر و مبنای اصلی ذخیره (`baselineForm`) هرگز بازنویسی نشوند و در صورت نبود ویرایش، داده جدید سرور به‌درستی جایگزین شود.
- ایزوله‌سازی کامل پاسخ‌های دیررس شبکه، تلاش مجدد، خطاهای اتصال و آپلود/متغیرها بر اساس فروشگاه و محصول فعال و نسل درخواست تا داده‌های فروشگاه یا محصول قبلی به فرم جدید نشت نکند و خطای شبکه موجب از بین رفتن ویرایش‌های کاربر نشود.
- افزودن قفل هم‌زمان تک‌اجرایی (`SubmissionGate`) با دریافت همگام پیش از `scope.launch` و آزادسازی قطعی در بلوک `finally` برای ذخیره محصول، ایجاد/حذف متغیر و آپلود تصویر تا لمس سریع تکراری یا لغو/خطای درخواست هیچ‌گاه باعث ارسال تکراری یا قفل‌شدن وضعیت ذخیره نشود.
- بررسی زنده شناسه فروشگاه/محصول، اتصال اینترنت و دسترسی نوشتن در لحظه تأیید دیالوگ‌های ایجاد/حذف متغیر و حذف محصول (و افزودن پارامتر اختیاری `confirmEnabled` به `AddVariationDialog` و `DeleteVariationConfirmDialog`).
- افزودن تست‌های رگرسیون قطعی واحد، کوروتین و Robolectric در `ProductEditorHardeningTest.kt` و افزایش نسخه به `versionCode = 23` / `versionName = "1.0.22"`.

## 1.0.21 (2026-12-30)
- بازطراحی کامل ویرایشگر محصول (`ProductEditorScreen`) بر اساس زبان طراحی «WooManager — Refined Commerce» و استخراج مدل فرم، اعتبارسنجی، دیالوگ‌ها و رابط کاربری در فایل‌های مستقل `ProductEditorState.kt`، `ProductEditorDialogs.kt` و `ProductEditorComponents.kt`.
- افزودن نوار ذخیره چسبان پایین صفحه (`EditorStickySaveBar`) با پشتیبانی از `imePadding` و نشانگر تغییرات ذخیره‌نشده، محافظ خروج با دیالوگ تأیید (`DiscardProductChangesDialog` و `BackHandler`) و جلوگیری از ثبت تکراری هنگام لمس سریع ذخیره یا حذف/ایجاد متغیر.
- رفع باگ ایمنی حذف تصادفی متغیرها: افزودن دیالوگ تأیید صریح حذف متغیر (`DeleteVariationConfirmDialog`)، وضعیت بارگذاری و خطا با تلاش مجدد، و اعمال کامل محدودیت‌های آفلاین/فقط‌خواندنی و حذف عبارات پرخطر `!!`.
- افزودن اعتبارسنجی نمایشی شفاف (`validateProductForm`) برای نام خالی، قیمت‌های نامعتبر یا منفی، هشدار قیمت ویژه بالاتر از قیمت اصلی، بازه تاریخ حراج، موجودی نامعتبر و لینک خارجی، همراه با حفظ کامل مقادیر خام ارز، توضیحات HTML، شناسه‌ها و ترتیب تصاویر در `buildProductSavePayload`.
- ارتقای بخش تصاویر و گالری (پیش‌نمایش تصویر اصلی، وضعیت خالی، جابجایی چپ/راست و حذف با توضیح دسترسی‌پذیری، نوار پیشرفت و خطای آپلود)، تبدیل دسته‌بندی‌ها به `FlowRow` قابل اسکن، بومی‌سازی کامل برچسب‌های نوع/وضعیت/موجودی/پیش‌فروش و انیمیشن‌های آرام برای فیلدهای شرطی با احترام به تنظیم کاهش حرکت سیستم.
- افزودن تست‌های جامع واحد و Robolectric در `ProductEditorRedesignTest.kt` و افزایش نسخه به `versionCode = 22` / `versionName = "1.0.21"`.

## 1.0.20 (2026-12-30)
- بازطراحی کامل فهرست محصولات (`ProductsScreen`) بر اساس زبان طراحی «WooManager — Refined Commerce» و استخراج رابط کاربری و کامپوننت‌های کاتالوگ در فایل مستقل `ProductsListComponents.kt` بدون تغییر در `ProductEditorScreen` یا منطق API.
- ارتقای هدر فهرست محصولات با نشان عددی تعداد کل محصولات (`tnum`) و دکمه مرتب‌سازی جهتی با نمایش وضعیت فعلی (جدیدترین/قدیمی‌ترین) و توضیح دسترسی‌پذیری، همچنین بهبود نوار جستجو با دکمه پاک‌سازی متحرک.
- پالایش چیپ‌های فیلتر کپسولی (`CatalogFilterChip`) با نقاط رنگی معنایی وضعیت موجودی، افزودن فیلتر «پیش‌فروش» (`onbackorder`)، نمایش تعداد محصولات هر دسته‌بندی، امکان خاموش کردن فیلتر فعال با لمس مجدد و دکمه «پاک کردن فیلترها» در حالت خالی.
- بازطراحی کارت محصول (`RefinedProductCard`) با تصویر بندانگشتی یکدست `72dp` و جایگزین ظریف در صورت نبود تصویر، نمایش آرام وضعیت موجودی با نقطه رنگی و تشخیص موجودی کم (`<= 5`)، بومی‌سازی فارسی/انگلیسی نوع و وضعیت محصول، نمایش برجسته قیمت با `FormattedMoneyText` همراه با قیمت خط‌خورده و نشان «حراج» برای محصولات تخفیف‌دار و نوار ظریف دسته‌بندی/تعداد فروش.
- افزودن نوار هشدار کش/بروزرسانی ناقص همراه با دکمه تلاش مجدد، اسکلت بارگذاری هماهنگ با شبکه واکنش‌گرای ۱/۲/۳ ستونه (`620dp` و `1040dp`)، حفظ کامل محدودیت‌های آفلاین/فقط‌خواندنی و افزودن تست‌های جامع Robolectric در `ProductsListRedesignTest.kt`.
- افزایش شماره نسخه به `versionCode = 21` / `versionName = "1.0.20"`.

## 1.0.19 (2026-12-30)
- ماژولارسازی کامل رابط کاربری جزئیات سفارش و تقسیم فایل طولانی `OrderDetailComponents.kt` به فایل‌های منسجم و خوانا (`OrderDetailComponents.kt`، `OrderDetailLedger.kt`، `OrderDetailFulfillment.kt` و `OrderDetailDialogs.kt`).
- ادغام «اقلام سفارش» و «خلاصه مالی» در یک سطح یکپارچه فاکتور/دفترکل (`OrderDetailLedgerCard`) با جداکننده ظریف و پس‌زمینه آرام بخش مالی برای جلوگیری از تکرار کارت‌های هم‌شکل و بهبود خوانایی ممیزی سفارش.
- پالایش سلسله‌مراتب اقدامات در هدر سفارش: انتقال دکمه بازپرداخت به یک نوار پایینی آرام و مجزا تا با اقدامات روزمره (صدور فاکتور PDF و اشتراک‌گذاری) رقابت بصری نداشته باشد، همراه با انیمیشن نرم رنگ نوار رنگی وضعیت با احترام به تنظیم کاهش حرکت سیستم.
- بهبود کارت اطلاعات مشتری با قرار دادن آدرس‌های صورتحساب و ارسال در کادرهای داخلی ظریف (و نمایش کنار هم در نمایشگرهای عریض `>= 440dp` با مقیاس فونت معمولی)، افزودن `animateContentSize` به کارت‌های کد رهگیری و یادداشت‌ها و تکمیل ویژگی‌های دسترسی‌پذیری (`stateDescription` برای بازپرداخت‌های بازشونده و `selected` برای انتخابگر مخاطب یادداشت).
- به‌روزرسانی تست‌های Robolectric در `OrderDetailRedesignTest.kt` برای پوشش دفترکل یکپارچه و چیدمان آدرس‌های مشتری و افزایش نسخه به `versionCode = 20` / `versionName = "1.0.19"`.

## 1.0.18 (2026-12-30)
- بازطراحی کامل صفحه جزئیات سفارش (`OrderDetailScreen`) بر اساس زبان طراحی «WooManager — Refined Commerce» هم‌راستا با داشبورد و فهرست سفارش‌ها، و استخراج رابط کاربری و دیالوگ‌ها در دو فایل مستقل `OrderDetailComponents.kt` و `OrderDetailDialogs.kt`.
- طراحی هدر جدید سفارش (`OrderDetailHeroCard`) با نوار رنگی تمام‌ارتفاع وضعیت از طریق `drawBehind` (سازگار با RTL/LTR و بدون استفاده از `IntrinsicSize`)، نمایش برجسته مبلغ کل با `FormattedMoneyText` بدون کوتاه‌سازی ارقام، برچسب وضعیت و مهمان، خلاصه روش پرداخت/ارسال و جداکردن بصری دکمه بازپرداخت از اقدامات روزمره (صدور فاکتور PDF و اشتراک‌گذاری).
- افزودن دیالوگ تأیید تغییر وضعیت (`OrderStatusConfirmDialog`) با نمایش وضعیت قبلی و جدید برای جلوگیری از تغییر تصادفی وضعیت سفارش، همراه با رعایت کامل محدودیت‌های آفلاین و فقط‌خواندنی و استفاده مجدد از چیپ‌های کپسولی وضعیت (`OrdersStatusFilterChip`).
- پالایش بخش اطلاعات مشتری (آواتار حرف اول، دکمه‌های سریع تماس/پیامک/ایمیل با حداقل ارتفاع لمسی `48dp`، نمایش تمیز آدرس صورتحساب و ارسال، و مدیریت حالت نبود اطلاعات تماس)، اقلام سفارش (جایگزین تصویر در صورت نبود عکس، نشان متغیر و SKU، نمایش قیمت واحد × تعداد، پشتیبانی از نام‌های طولانی تا ۳ خط و پشته شدن قیمت در نمایشگرهای کوچک) و خلاصه مالی (جمع جزء، تخفیف، ارسال، مالیات، بازپرداخت‌ها با جزئیات بازشونده و مبلغ نهایی برجسته).
- ارتقای کارت کد رهگیری پستی (`OrderDetailTrackingCard`) با نشان متحرک «ذخیره‌شده»، کپی کد، ذخیره/به‌روزرسانی، افزودن به یادداشت مشتری و ارسال پیامک با قالب قابل ویرایش فارسی؛ همچنین تمایز بصری یادداشت خریدار، یادداشت‌های قابل مشاهده برای مشتری و یادداشت‌های داخلی با نوار رنگی کنار هر یادداشت و انتخابگر دوگانه مخاطب یادداشت.
- هماهنگ‌سازی اسکلت بارگذاری با چیدمان یک‌ستونه موبایل و دوستونه تبلت (`>= 820dp`)، بهبود نوار کش/آفلاین و افزودن تست‌های جامع Robolectric در `OrderDetailRedesignTest.kt` برای تمام تعاملات، دیالوگ تأیید تغییر وضعیت، حالت‌های آفلاین/فقط‌خواندنی/کش/خطا/خالی/بارگذاری و ابعاد `320dp` تا `840dp` در حالت روشن/تاریک و فارسی/انگلیسی.
- افزایش شماره نسخه به `versionCode = 19` / `versionName = "1.0.18"`.

## 1.0.17 (2026-12-30)
- ارتقای طراحی بصری فهرست سفارش‌ها (`OrdersScreen` و `OrdersListComponents`) به زبان طراحی «WooManager — Refined Commerce» هم‌راستا با داشبورد نسخه `1.0.16`، با حفظ کامل تمام دیالوگ‌ها، صفحه جزئیات سفارش، منطق فروشگاه و شناسه‌های تست.
- بازطراحی هدر صفحه با نشان عددی آرام برای تعداد کل سفارش‌ها (`tnum`)، دکمه انتخاب چندتایی و دکمه مرتب‌سازی جهتی با نمایش وضعیت فعلی (جدیدترین/قدیمی‌ترین) با حداقل ارتفاع لمسی `48dp`.
- ارتقای نوار انتخاب چندتایی و نوار اقدامات گروهی پایین صفحه با انیمیشن ورود/خروج نرم (با احترام به تنظیم کاهش حرکت سیستم)، نمایش متحرک تعداد سفارش‌های انتخاب‌شده، دکمه انتخاب همه/پاک‌سازی و چیدمان منعطف عمودی/افقی در نمایشگرهای کوچک.
- پالایش نوار جستجو با دکمه پاک‌سازی متحرک و چیپ‌های فیلتر وضعیت کپسولی همراه با نقطه رنگی معنایی وضعیت و نشان تعداد سفارش‌ها؛ همچنین افزودن دکمه «پاک کردن فیلترها» در حالت خالی هنگام فعال بودن جستجو یا فیلتر.
- بازطراحی کارت سفارش (`RefinedOrderListCard`) با نوار رنگی تمام‌ارتفاع وضعیت از طریق `drawBehind` (سازگار با RTL/LTR و بدون استفاده از `IntrinsicSize`)، انیمیشن نرم انتخاب کارت، نمایش متمایز مبلغ با `FormattedMoneyText` بدون کوتاه‌سازی ارقام، خط جداکننده ظریف بین اطلاعات مشتری و تاریخ/تعداد اقلام و اسکلت بارگذاری هماهنگ با چیدمان یک‌ستونه و دوستونه تبلت.
- استخراج `OrdersListContent` و کامپوننت‌های فهرست سفارش‌ها در فایل مستقل `OrdersListComponents.kt` و افزودن تست‌های جامع Robolectric در `OrdersListRedesignTest` برای تعاملات جستجو/فیلتر/مرتب‌سازی، انتخاب چندتایی، محدودیت‌های آفلاین/فقط‌خواندنی، نمایشگرهای `320dp` و `360dp` و `393dp` و تبلت `840dp`، مقیاس فونت بزرگ، نام‌های طولانی فارسی، مبالغ بسیار بزرگ و کلیدهای تکراری.
- افزایش شماره نسخه به `versionCode = 18` / `versionName = "1.0.17"`.

## 1.0.16 (2026-12-29)
- ارتقای طراحی بصری داشبورد به زبان طراحی «WooManager — Refined Commerce» با تمرکز بر سادگی حرفه‌ای، کاهش شلوغی کارت‌ها و خوانایی بالای ارقام مالی.
- پالایش پالت رنگی خنثی در حالت روشن و تاریک (`Color.kt` و `WooDesignTokens.kt`) با حفظ هویت برند بنفش سلطنتی (Royal Plum) و استفاده هدفمند از سبز برای رشد، کهربایی برای هشدار و قرمز برای خطا.
- افزودن `FormattedMoneyText` و تابع خالص `splitMoneyDisplay` برای نمایش متمایز عدد (با ارقام جدول‌بندی‌شده `tnum`) و واحد پول (ریال/تومان/USD) بدون هیچ‌گونه تغییر در مقدار یا کوتاه کردن مبالغ.
- جایگزینی ۸ کارت تکراری شاخص‌ها با ۲ سطح یکپارچه و آرام (`RefinedMetricGroupCard`) با خطوط جداکننده ظریف (hairline) و بازطراحی نوار میان‌برهای سریع (`QuickActionsStrip`) به یک سطح چهارستونه مرتب (یا ۲×۲ در نمایشگر کوچک/فونت بزرگ) بدون استفاده از `IntrinsicSize`.
- پالایش کارت هیروی فروش، کارت تفکیک مالی، رتبه‌بندی محصولات پرفروش و ردیف سفارش‌های اخیر (با حفظ نوار رنگی تمام‌ارتفاع از طریق `drawBehind`)؛ همچنین نازک‌تر و آرام‌تر کردن خطوط و گرادیان نمودارهای خطی و دونات با رعایت کامل تنظیم کاهش حرکت (Reduced Motion).
- به‌روزرسانی توکن‌های انیمیشن (`WooMotion`) با ورود کوتاه‌تر و نرم‌تر (`STAGGER_STEP_MS = 32ms`، سقف `140ms`) و همگام‌سازی اسکلت بارگذاری با چیدمان جدید.
- افزودن تست‌های واحد و رابط کاربری برای `splitMoneyDisplay`، `RefinedMetricGroupCard`، نمایشگرهای `393dp` و تبلت `840dp` با مقیاس فونت `1.3` و نام‌های بسیار طولانی فروشگاه/مشتری/محصول.
- افزایش شماره نسخه به `versionCode = 17` / `versionName = "1.0.16"`.

## 1.0.15 (2026-12-29)
- رفع کرش اجرایی (`IllegalStateException: Asking for intrinsic measurements of SubcomposeLayout layouts is not supported`) در صفحه داشبورد نسخه `1.0.14` هنگام نمایش سفارش‌های اخیر و همچنین در حالت نمایشگر عریض (`>= 540dp`).
- اصلاح `OrderSummaryMiniRow` در `DashboardComponents.kt` با حذف `Row(Modifier.height(IntrinsicSize.Min))` و رسم نوار رنگی تمام‌ارتفاع وضعیت سفارش از طریق `drawBehind` با پشتیبانی کامل از راست‌به‌چپ فارسی (RTL) و چپ‌به‌راست انگلیسی (LTR) بدون استفاده از ارتفاع ثابت یا اندازه‌گیری intrinsic.
- اصلاح چیدمان عریض هیروی فروش و تفکیک مالی در `DashboardScreen.kt` با حذف `Modifier.height(IntrinsicSize.Max)` و `fillMaxHeight()` تا کارت‌ها بدون کرش و با تراز بالا در کنار هم نمایش داده شوند و هنگام باز شدن بخش جزئیات مالی، کارت هیرو بی‌مورد کشیده نشود.
- افزودن حفاظ ایمنی در نمودارها (`MiniSparkline`، `WooAreaLineChart`، `WooDonutChart`) در برابر مقادیر غیرمحدود (`NaN`/`Infinity`) یا منفی و یکتاسازی کلید ردیف سفارش‌های اخیر در `LazyColumn` با `itemsIndexed`.
- استخراج `DashboardContent` (داخلی، بدون تغییر در منطق یا ظاهر) برای تست رگرسیون واقعی داشبورد و افزودن تست‌های Robolectric در `DashboardRuntimeStabilityTest` برای سفارش‌های اخیر (فارسی/انگلیسی)، داشبورد پرشده، نمایشگر عریض (`640dp`)، نمایشگر کوچک (`320dp`)، مقیاس فونت بزرگ، مبالغ بسیار طولانی و حالت‌های خالی/ناقص/کش/بارگذاری/خطا.
- افزایش شماره نسخه به `versionCode = 16` / `versionName = "1.0.15"`.

## 1.0.14 (2026-12-29)
- بازطراحی کامل صفحه داشبورد با رویکرد «تحلیل فروش حرفه‌ای» (Premium Commerce Analytics) و پشتیبانی هماهنگ از حالت روشن (Light Mode) و تاریک (Dark Mode)، راست‌به‌چپ فارسی و چپ‌به‌راست انگلیسی.
- ایجاد توکن‌ها و کامپوننت‌های طراحی قابل استفاده مجدد در `WooDesignTokens.kt` شامل پالت رنگی پویا (`WooAnalyticsPalette`)، فاصله‌گذاری و انحناهای استاندارد (`WooSpacing`، `WooRadius`)، سیستم انیمیشن (`WooMotion`) با احترام به تنظیم کاهش حرکت سیستم (Reduced Motion)، ارقام جدول‌بندی‌شده متحرک (`AnimatedKpiText`)، برچسب روند با آیکون جهتی (`TrendPill`)، اسپارک‌لاین (`MiniSparkline`) و نوار پیشرفت متحرک (`AnimatedProportionBar`).
- ارتقای کارت هیروی فروش با گرادیان اجرایی، اسپارک‌لاین واقعی بر اساس سری فروش و نمایش آمار کلیدی با فونت Vazirmatn؛ همچنین بازطراحی کارت «تفکیک دقیق مالی» با نوار نسبی خالص در برابر کسورات و بخش بازشونده (Expandable) برای مالیات، ارسال، تخفیف و مرجوعی.
- افزودن نوار میان‌برهای سریع (سفارش‌ها، مدیریت انبار، گزارش‌ها، فروشگاه‌ها) و کارت هشدار موجودی قابل لمس برای کالاهای ناموجود و کم‌موجود.
- تعاملی کردن نمودارها بدون تغییر در منطق محاسبات: افزودن دکمه جابه‌جایی «فروش خالص / سفارش‌ها» و tooltip قابل لمس/کشیدن روی نمودار خطی (`WooAreaLineChart`)، و انتخاب بخش‌های نمودار دونات با نمایش مقدار در مرکز (`WooDonutChart`) با حفظ حداقل ارتفاع لمسی `48dp`.
- ارتقای اسکلت بارگذاری (`SkeletonBox`) به افکت شیمر جهتی و افزودن تست‌های خودکار در `DashboardRedesignTest` (شامل بررسی توابع محاسبات نمایشی و رندر کامپوننت‌ها در حالت روشن/تاریک و RTL/LTR).
- افزایش شماره نسخه به `versionCode = 15` / `versionName = "1.0.14"`.

## 1.0.13 (2026-12-29)
- رفع خطای اجرای تست‌های واحد در GitHub Actions (`IllegalStateException: document is closed!` ناشی از نبود پیاده‌سازی بومی `PdfDocument` در Robolectric SDK 36).
- انتقال منطق چیدمان و محاسبه صفحات برچسب پستی و پاک‌سازی نام فایل PDF به توابع خالص (`planLabelPages`، `computeLabelPlacement`، `computeFourUpCutGuides` و `InvoicePdfGenerator.sanitizePdfFileName`) و استفاده مستقیم از آن‌ها در رندرر و تست‌های واحد `OrdersBulkAndPdfTest`.
- افزودن تنظیم `testLogging` در `app/build.gradle.kts` برای چاپ کامل خطاها و stack trace تست‌های ناموفق در خروجی Gradle.
- افزودن آپلود خودکار گزارش تست‌های واحد (`app/build/reports/tests`) به عنوان artifact در GitHub Actions در صورت شکست (`if: failure()`).
- افزایش شماره نسخه به `versionCode = 14` / `versionName = "1.0.13"`.

## 1.0.12 (2026-12-29)
- افزودن حالت انتخاب چندتایی (Multi-select) به لیست سفارش‌ها با لمس طولانی روی کارت سفارش یا دکمه انتخاب در نوار بالایی، همراه با نوار انتخاب زمینه، دکمه انتخاب همه/پاک‌سازی، پشتیبانی از دکمه بازگشت و بازنشانی خودکار هنگام تغییر فروشگاه.
- افزودن تغییر وضعیت گروهی سفارش‌ها با دیالوگ تأیید، نمایش شماره سفارش‌های انتخاب‌شده، هشدار ارسال ایمیل به مشتری، ارسال به صورت بسته‌های ۱۰۰تایی (`orders/batch`) و دیالوگ گزارش خطا با امکان تلاش مجدد فقط برای موارد ناموفق.
- افزودن خروجی PDF تجمیعی برای سفارش‌های انتخاب‌شده با سه حالت: فاکتورهای A4، برچسب پستی تک‌برگ A6 و برچسب پستی ۴تایی در صفحه A4 با خطوط راهنمای برش، چیدمان راست‌به‌چپ فارسی، فونت Vazirmatn، کد QR و پشتیبانی کامل از ذخیره، اشتراک‌گذاری، چاپ و باز کردن فایل حتی در حالت آفلاین.
- افزودن تست‌های خودکار در `OrdersBulkAndPdfTest` برای به‌روزرسانی گروهی وضعیت، تقسیم بسته‌های ۱۰۰تایی، ادامه پردازش پس از خطای بسته، مسدودسازی آفلاین، چیدمان ۴تایی RTL/LTR، ساخت داده برچسب پستی، پاک‌سازی نام فایل و اعتبارسنجی داده‌های فاکتور و برچسب (رندر بومی `PdfDocument` در محیط JVM/Robolectric اجرا نمی‌شود).
- افزایش شماره نسخه به `versionCode = 13` / `versionName = "1.0.12"`.

## 1.0.11 (2026-12-29)
- افزودن کارت «کد رهگیری پستی» در صفحه جزئیات سفارش بدون نیاز به افزونه جانبی، با ذخیره مستقیم در `meta_data` با کلید `_woomanager_tracking_code` (و پشتیبانی از به‌روزرسانی بدون ایجاد ردیف تکراری، کش آفلاین و تبدیل خودکار ارقام فارسی/عربی به انگلیسی).
- افزودن دیالوگ تأیید برای ثبت کد رهگیری به عنوان یادداشت قابل مشاهده برای مشتری در سفارش و دکمه کپی سریع کد رهگیری.
- افزودن دیالوگ ارسال پیامک رهگیری با قالب فارسی قابل ویرایش، متغیرهای آماده (`{customer_name}`، `{order_number}`، `{store_name}`، `{tracking_code}`)، پیش‌نمایش زنده، ذخیره قالب در تنظیمات و باز کردن اپلیکیشن پیامک با اینتنت بدون نیاز به مجوز (`ACTION_SENDTO` / `smsto:`).
- افزودن تست‌های خودکار در `OrderTrackingTest` برای تبدیل ارقام، خواندن و نوشتن متادیتای سفارش، کش آفلاین، پارس متادیتای متفرقه و قالب پیامک.
- افزایش شماره نسخه به `versionCode = 12` / `versionName = "1.0.11"`.

## 1.0.10 (2026-12-29)
- صفحه‌بندی کامل سفارش‌های داشبورد بر اساس بازه زمانی انتخابی (`after`/`before` با `per_page=100` و حذف تکراری بر اساس شناسه سفارش) تا آمار فروش شامل تمام سفارش‌های بازه باشد.
- دریافت صفحه‌بندی‌شده کل محصولات فروشگاه (`per_page=100`) برای محاسبه دقیق تعداد کالاهای ناموجود و کم‌موجود (شامل کالاهای با `manage_stock=true` و موجودی صفر).
- نمایش وضعیت «نتایج ناقص» روی بنر هشدار داشبورد، کارت فروش اصلی و کارت‌های موجودی در صورت خطای صفحات بعدی، نبود هدر `X-WP-TotalPages` یا رسیدن به سقف صفحه‌بندی و حالت آفلاین/کش، همراه با دکمه تلاش مجدد و بررسی پوشش بازه زمانی در کش داخلی.
- تقسیم خودکار به‌روزرسانی گروهی موجودی به بسته‌های ۱۰۰تایی، ادامه ارسال سایر بسته‌ها در صورت خطای یک بسته، استخراج خطاهای آیتمی درون پاسخ HTTP 200 و نمایش دیالوگ گزارش خطا با قابلیت تلاش مجدد برای موارد ناموفق.
- پشتیبانی کامل از تنوع محصولات (Variations) در صفحه مدیریت انبار شامل صفحه‌بندی تنوع‌ها، نمایش بازشونده و به‌روزرسانی گروهی تفکیک‌شده بر اساس محصول والد.
- افزودن تست‌های خودکار با Robolectric و MockWebServer در `DashboardPaginationAndBatchStockTest`.
- افزایش شماره نسخه به `versionCode = 11` / `versionName = "1.0.10"`.

## 1.0.9 (2026-12-29)
- بهینه‌سازی چیدمان واکنش‌گرا در تمام صفحات و دیالوگ‌ها برای عرض‌های `320dp` و `360dp`، مقیاس فونت `1.0` تا `1.5` و زبان‌های فارسی (RTL) و انگلیسی (LTR).
- جلوگیری از شکستن خط برچسب دکمه‌ها، چیپ‌ها و تب‌ها با استفاده از `SingleLineLabel`، `FlowRow` و چیدمان عمودی تمام‌عرض دکمه‌ها در فضاهای محدود (`AdaptiveTwoButtonRow` و `ResponsiveFormDialog`).
- افزودن `Modifier.weight(1f)` به متن‌های منعطف و نمایش کامل قیمت‌ها و شماره‌های سفارش بدون برش (truncate) با چیدمان دوخطی هوشمند در عرض‌های کم یا فونت بزرگ.
- افزودن تست‌های واحد و UI مبتنی بر Robolectric در `ResponsiveLayoutTest` برای بررسی نقاط شکست و نمایش صحیح در `320dp`، `360dp`، فونت `1.0` و `1.5` و جهت‌های RTL/LTR.
- افزایش شماره نسخه به `versionCode = 10` / `versionName = "1.0.9"`.

## 1.0.8 (2026-12-29)
- افزودن فایل `AGENTS.md` با قوانین دائمی توسعه و انتشار پروژه.
- حذف پوشه `releases/` و به‌روزرسانی `.gitignore` جهت جلوگیری از ثبت فایل‌های APK، کلیدهای امضا و اطلاعات حساس در مخزن.
- به‌روزرسانی بخش دانلود `README.md` برای ارجاع مستقیم به **GitHub Releases**.
- بهبود گردش‌کار `.github/workflows/android-build.yml`: اجرای تست‌های واحد (`testDebugUnitTest`) پیش از ساخت APK و استخراج خودکار متن یادداشت انتشار از بخش نسخه فعلی در `CHANGELOG.md`.
- افزایش شماره نسخه به `versionCode = 9` / `versionName = "1.0.8"`.

## 1.0.7 (2026-12-28)
- **Notification Center & Persistent History (`مرکز اعلان‌ها`):** Added a reactive **Dashboard Notification Bell** with unread badge (hidden at `0`, capped at `99+`/`۹۹+`), a dedicated **Notification Center** screen grouped chronologically into `Today`/`امروز`, `Yesterday`/`دیروز`, and localized Jalali/Gregorian dates, read/unread & store & category filters, long-press multi-selection toolbar (Select All, Mark Read/Unread, Bulk Delete), RTL/LTR-safe **Swipe-to-Delete** with immediate **Undo Snackbar**, item overflow menu, **Clear All** (with explicit confirmation) vs **Clear Current Store**, offline history availability, and removed-store indicators.
- **Persistent Room History (`MIGRATION_1_2`):** Upgraded `WooDatabase` from `v1` → `v2` via non-destructive `MIGRATION_1_2` adding `notifications` table with indexes (`storeId`, `createdAt`, `isRead`, `type`, unique `storeId+eventKey`) plus `notified_events(notifiedAt)` index while preserving 100% of existing cached data. Notification history is strictly separated from the `notified_events` deduplication ledger so deleting, clearing, or pruning history never re-triggers old alerts.
- **Unified Notification Pipeline & Privacy:** Unified Android system notifications and Room history through `StoreNotificationHelper` + `NotificationRepository` (history records save even when OS notification permission is denied), added `STORE_CONNECTION_ERROR` → `StoreHealth` routing (throttled hourly per error category), added per-category monitoring toggles (`Orders`, `Inventory`, `Reviews`, `Connection`), added **Notification History Retention** settings (`Keep all` / `7` / `30` / `90` days), minimized stored payloads with dynamic FA/EN localization, set `VISIBILITY_PRIVATE` on the notification channel/builder, and automatically mark in-app history records as read when opened from the Android notification shade.
- **Tests:** Expanded automated suite to **43 passing tests** across `NotificationCenterTest` (7), `NotificationRoutingTest` (9), `ConnectionHealthTest` (6), `WooManagerDatabaseTest` (2), `WooManagerUnitTests` (17), `ExampleRobolectricTest` (1), and `ExampleUnitTest` (1).
- Bumped `versionCode = 8` / `versionName = "1.0.7"`.

## 1.0.6 (2026-12-28)
- **Notification Deep Linking (Critical Fix):** Added centralized, extensible `NotificationRouter` (`NEW_ORDER`, `ORDER_STATUS_CHANGE`, `LOW_STOCK`, `OUT_OF_STOCK`, `PRODUCT_REVIEW`, `STORE_CONNECTION_ERROR`), `android:launchMode="singleTop"` + `onNewIntent`, deterministic SHA-256 store-scoped notification IDs and unique immutable `PendingIntent`s (preventing cross-store ID collisions), localized notification actions (`View Order` / `مشاهده سفارش`, `View Product` / `مشاهده محصول`, `View Review` / `مشاهده دیدگاه`, `View Health` / `بررسی اتصال`), strict payload validation, config-change extra clearing, logical Back stack restoration, and strict biometric-lock preservation (queued in `SavedStateHandle` until unlocked — never bypasses auth).
- **Navigation & State Retention:** Added single-top / duplicate-tap guards (`navigateSingleTopSafe`, `navigateDetailSafe`, `navigateTabSafe`), transient UI state & in-flight job reset on store switch (zero cross-store stale data), hoisted `LazyListState` on Orders and Products lists to preserve scroll position returning from details, and `SavedStateHandle` persistence for search/filter/sort, notification filters, and pending notification targets.
- **Store Connection Health Center (`سلامت اتصال فروشگاه`):** Added a dedicated screen accessible from Store Settings and Manage Stores showing 13 connection/sync metrics with explicit unknown/unavailable states, 6 icon+color+text health states, a strictly read-only `Test Connection` / `بررسی اتصال` probe (never modifies store data and never treats read success as proof of write permission), conservative evidence-based error classification (15+ failure modes including 401/403/404/429/5xx, DNS, timeout, SSL, HTML, invalid JSON, CDN/firewall), and a sanitized `Copy Diagnostic Report` action (zero API keys, secrets, auth headers, or customer PII).
- **Synchronization Reliability:** Updated `StoreSyncWorker` with `SyncCoordinator.mutex` (prevents conflicting manual/background runs), exponential backoff (30s, max 4 retry attempts), `ExistingWorkPolicy.KEEP` for manual checks, independent multi-store syncing across all connected stores (one failing store no longer blocks others), store-scoped Room deduplication, `NEW_ORDER` vs `ORDER_STATUS_CHANGE` detection, pending review alerts, throttled connection error alerts, and persistent success/failure telemetry for the Health Center.
- **Security & Data Integrity:** Removed `.fallbackToDestructiveMigration(dropAllTables = true)` from Room builder, rethrew `CancellationException` in `WooNetworkFactory`, and sanitized errors & notification payloads.
- **UX Polish:** Added last-refreshed timestamps on Orders, Products, Customers, and Reviews; added `PullToRefreshBox` and feedback toasts on Reviews; added cached-order fallback, offline/refresh-failed retry banners, and 404 deleted/not-found `ErrorStateView` states on Order Detail and Product Editor.
- Bumped `versionCode = 7` / `versionName = "1.0.6"`.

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
