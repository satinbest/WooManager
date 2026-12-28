package com.example.feature.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.common.AppResult
import com.example.core.designsystem.*
import com.example.core.localization.*
import com.example.core.security.BiometricLockHelper
import com.example.domain.model.ApiPermission
import com.example.feature.notifications.StoreNotificationHelper
import com.example.ui.WooAppViewModel
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.StatusCompleted
import kotlinx.coroutines.launch

@Composable
fun MoreMenuScreen(
    viewModel: WooAppViewModel,
    onOpenReports: () -> Unit,
    onOpenInventory: () -> Unit,
    onOpenCoupons: () -> Unit,
    onOpenCategories: () -> Unit,
    onOpenReviews: () -> Unit,
    onOpenStores: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val store by viewModel.activeStore.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val isFa = settings.language == AppLanguage.FA

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 780.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
        item {
            Text(
                text = strings.navMore,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            store?.let { active ->
                WooCard(onClick = onOpenStores) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            StoreFaviconAvatar(
                                faviconUrl = active.faviconUrl,
                                contentDescription = active.name,
                                size = 42.dp,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(active.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(active.baseUrl, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(6.dp)) {
                                    Text(
                                        text = if (active.permission == ApiPermission.READ_WRITE) "Read/Write" else "Read Only",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                                Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(6.dp)) {
                                    Text(
                                        text = active.currencyCode,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }
                        }
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null)
                    }
                }
            }
        }

        item {
            WooCard {
                Column {
                    MoreMenuRow(Icons.Outlined.BarChart, strings.moreReports, if (isFa) "تحلیل فروش و خروجی CSV" else "Analytics & CSV export", onOpenReports, "more_reports_item")
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    MoreMenuRow(Icons.Outlined.QrCodeScanner, strings.moreInventory, if (isFa) "موجودی، SKU و اسکن بارکد" else "Stock levels & barcode scan", onOpenInventory, "more_inventory_item")
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    MoreMenuRow(Icons.Outlined.LocalOffer, strings.moreCoupons, if (isFa) "مدیریت تخفیف‌ها" else "Manage discount codes", onOpenCoupons, "more_coupons_item")
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    MoreMenuRow(Icons.Outlined.Category, strings.moreCategories, if (isFa) "افزودن و حذف دسته‌بندی‌ها" else "Add and remove categories", onOpenCategories, "more_categories_item")
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    MoreMenuRow(Icons.Outlined.RateReview, strings.moreReviews, if (isFa) "تأیید و مدیریت نظرات" else "Approve & moderate reviews", onOpenReviews, "more_reviews_item")
                }
            }
        }

        item {
            WooCard {
                Column {
                    MoreMenuRow(Icons.Outlined.Storefront, strings.moreStores, if (isFa) "افزودن یا تغییر فروشگاه" else "Switch or manage stores", onOpenStores, "more_stores_item")
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    MoreMenuRow(Icons.Outlined.Settings, strings.moreSettings, if (isFa) "زبان، تقویم، ارز، امنیت، اعلان" else "Language, calendar, lock & alerts", onOpenSettings, "more_settings_item")
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    MoreMenuRow(Icons.Outlined.Info, strings.moreAbout, if (isFa) "وضعیت سیستم و نسخه برنامه" else "System status & app info", onOpenAbout, "more_about_item")
                }
            }
        }
    }
    }
}

@Composable
private fun MoreMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(onClick = onClick, modifier = Modifier.fillMaxWidth().testTag(testTag)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesScreen(viewModel: WooAppViewModel, onBack: () -> Unit) {
    val strings = LocalAppStrings.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val store by viewModel.activeStore.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val isFa = settings.language == AppLanguage.FA
    val scope = rememberCoroutineScope()
    var showAdd by remember { mutableStateOf(false) }

    LaunchedEffect(store?.id) { viewModel.loadCategories() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.moreCategories) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null) } },
            )
        },
        floatingActionButton = {
            if (isOnline && store?.canWrite != false) {
                FloatingActionButton(onClick = { showAdd = true }) { Icon(Icons.Outlined.Add, contentDescription = null) }
            }
        },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().widthIn(max = 780.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
            if (categories.isEmpty()) {
                item {
                    EmptyStateView(
                        title = if (isFa) "دسته‌بندی‌ای وجود ندارد" else "No categories found",
                        subtitle = if (isFa) "دسته‌بندی جدیدی برای محصولات اضافه کنید." else "Create a category to organize products.",
                    )
                }
            } else {
                items(categories, key = { it.id }) { cat ->
                    WooCard {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(cat.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    if (isFa) "${PersianNumbers.formatDigits(cat.count.toString(), true)} محصول" else "${cat.count} products",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (isOnline && store?.canWrite != false) {
                                IconButton(onClick = {
                                    val active = store ?: return@IconButton
                                    scope.launch {
                                        when (val res = viewModel.container.repository.deleteCategory(active, cat.id)) {
                                            is AppResult.Success -> viewModel.loadCategories()
                                            is AppResult.Error -> viewModel.emitMessage(res.error.message(settings.language))
                                        }
                                    }
                                }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = strings.delete, tint = CrimsonError)
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }

    if (showAdd && store != null) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text(if (isFa) "دسته‌بندی جدید" else "New Category") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text(if (isFa) "نام دسته‌بندی" else "Name") }, singleLine = true)
                    OutlinedTextField(desc, { desc = it }, label = { Text(if (isFa) "توضیحات" else "Description") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isBlank()) return@Button
                    scope.launch {
                        when (val res = viewModel.container.repository.createCategory(store!!, name.trim(), desc.trim())) {
                            is AppResult.Success -> { showAdd = false; viewModel.loadCategories() }
                            is AppResult.Error -> viewModel.emitMessage(res.error.message(settings.language))
                        }
                    }
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text(strings.cancel) } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewsScreen(viewModel: WooAppViewModel, onBack: () -> Unit) {
    val strings = LocalAppStrings.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val store by viewModel.activeStore.collectAsStateWithLifecycle()
    val state by viewModel.reviewsState.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val isFa = settings.language == AppLanguage.FA
    val scope = rememberCoroutineScope()

    LaunchedEffect(store?.id) { viewModel.loadReviews() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.moreReviews) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null) } },
            )
        },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            androidx.compose.material3.pulltorefresh.PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = { viewModel.loadReviews(state.statusFilter, force = true) },
                modifier = Modifier.fillMaxSize().widthIn(max = 780.dp),
            ) {
                Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf("any" to strings.all, "approved" to (if (isFa) "تأییدشده" else "Approved"), "hold" to (if (isFa) "در انتظار" else "Hold"))) { (key, label) ->
                            FilterChip(selected = state.statusFilter == key, onClick = { viewModel.loadReviews(key) }, label = { Text(label) })
                        }
                    }
                    if (state.lastUpdatedAt > 0L) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (isFa) {
                                "آخرین بروزرسانی: ${JalaliCalendar.formatTimestamp(state.lastUpdatedAt, calendarType = settings.calendarType, language = settings.language)}"
                            } else {
                                "Updated: ${JalaliCalendar.formatTimestamp(state.lastUpdatedAt, calendarType = settings.calendarType, language = settings.language)}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    if (state.isLoading && state.items.isEmpty()) {
                        repeat(4) { SkeletonBox(heightDp = 96); Spacer(Modifier.height(10.dp)) }
                    } else if (state.error != null && state.items.isEmpty()) {
                        val err = state.error!!
                        ErrorStateView(
                            title = if (isFa) "خطا در بارگذاری دیدگاه‌ها" else "Failed to load reviews",
                            message = err.message(settings.language),
                            hint = err.hint(settings.language),
                            onRetry = { viewModel.loadReviews(state.statusFilter, force = true) },
                        )
                    } else if (state.items.isEmpty()) {
                        EmptyStateView(
                            title = if (isFa) "دیدگاهی یافت نشد" else "No reviews found",
                            subtitle = if (isFa) "نظرات ثبت‌شده برای محصولات اینجا نمایش داده می‌شوند." else "Product reviews will appear here.",
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 24.dp),
                        ) {
                            items(state.items, key = { it.id }) { rev ->
                                WooCard {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(rev.reviewer, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text("★ ${PersianNumbers.formatDigits(rev.rating.toString(), isFa)}", color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.Bold)
                                        }
                                        Text(rev.productName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        Text(rev.review, style = MaterialTheme.typography.bodySmall)
                                        if (isOnline && store?.canWrite != false) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                if (rev.status != "approved") {
                                                    FilledTonalButton(onClick = {
                                                        scope.launch {
                                                            when (val res = viewModel.container.repository.updateReviewStatus(store!!, rev.id, "approved")) {
                                                                is AppResult.Success -> {
                                                                    viewModel.emitMessage(if (isFa) "دیدگاه تأیید شد." else "Review approved.")
                                                                    viewModel.loadReviews(state.statusFilter, force = true)
                                                                }
                                                                is AppResult.Error -> viewModel.emitMessage(res.error.message(settings.language))
                                                            }
                                                        }
                                                    }) { Text(if (isFa) "تأیید" else "Approve") }
                                                } else {
                                                    OutlinedButton(onClick = {
                                                        scope.launch {
                                                            when (val res = viewModel.container.repository.updateReviewStatus(store!!, rev.id, "hold")) {
                                                                is AppResult.Success -> {
                                                                    viewModel.emitMessage(if (isFa) "دیدگاه در صف بررسی قرار گرفت." else "Review moved to hold.")
                                                                    viewModel.loadReviews(state.statusFilter, force = true)
                                                                }
                                                                is AppResult.Error -> viewModel.emitMessage(res.error.message(settings.language))
                                                            }
                                                        }
                                                    }) { Text(if (isFa) "لغو تأیید" else "Hold") }
                                                }
                                                TextButton(onClick = {
                                                    scope.launch {
                                                        when (val res = viewModel.container.repository.deleteReview(store!!, rev.id)) {
                                                            is AppResult.Success -> {
                                                                viewModel.emitMessage(if (isFa) "دیدگاه حذف شد." else "Review deleted.")
                                                                viewModel.loadReviews(state.statusFilter, force = true)
                                                            }
                                                            is AppResult.Error -> viewModel.emitMessage(res.error.message(settings.language))
                                                        }
                                                    }
                                                }) { Text(strings.delete, color = CrimsonError) }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageStoresScreen(
    viewModel: WooAppViewModel,
    onAddStore: () -> Unit,
    onEditStore: () -> Unit,
    onOpenHealth: (String) -> Unit = {},
    onBack: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val stores by viewModel.stores.collectAsStateWithLifecycle()
    val activeStore by viewModel.activeStore.collectAsStateWithLifecycle()
    val isFa = settings.language == AppLanguage.FA
    var showLogoutConfirm by remember { mutableStateOf(false) }
    var storeToDelete by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.moreStores) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null) } },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { viewModel.beginEditStore(null); onAddStore() },
                icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                text = { Text(if (isFa) "اتصال فروشگاه جدید" else "Add Store") },
            )
        },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().widthIn(max = 780.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
            items(stores, key = { it.id }) { st ->
                val isActive = st.id == activeStore?.id
                WooCard(onClick = { viewModel.selectActiveStore(st.id) }) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                StoreFaviconAvatar(
                                    faviconUrl = st.faviconUrl,
                                    contentDescription = st.name,
                                    size = 38.dp,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(st.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(st.baseUrl, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            if (isActive) {
                                Surface(color = StatusCompleted.copy(alpha = 0.16f), shape = RoundedCornerShape(8.dp)) {
                                    Text(if (isFa) "فعال" else "Active", color = StatusCompleted, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(
                                onClick = { onOpenHealth(st.id) },
                                modifier = Modifier.testTag("store_health_button_${st.id}"),
                            ) {
                                Icon(Icons.Outlined.NetworkCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isFa) "سلامت اتصال" else "Health")
                            }
                            TextButton(onClick = { viewModel.beginEditStore(st); onEditStore() }) { Text(strings.edit) }
                            TextButton(onClick = { storeToDelete = st.id }) { Text(strings.delete, color = CrimsonError) }
                        }
                    }
                }
            }
            item {
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { showLogoutConfirm = true },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonError),
                ) {
                    Icon(Icons.Outlined.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (isFa) "خروج کامل و پاک‌سازی اطلاعات اتصال" else "Sign Out & Clear All Credentials")
                }
            }
        }
        }
    }

    if (showLogoutConfirm) {
        ConfirmActionDialog(
            title = if (isFa) "خروج از حساب" else "Sign Out",
            message = if (isFa) "تمامی کلیدهای رمزنگاری‌شده و حافظه موقت فروشگاه‌ها حذف خواهند شد." else "All encrypted keys and local caches will be removed.",
            confirmText = if (isFa) "خروج" else "Sign Out",
            isDestructive = true,
            onConfirm = { showLogoutConfirm = false; viewModel.logoutAllStores() },
            onDismiss = { showLogoutConfirm = false },
        )
    }
    storeToDelete?.let { id ->
        ConfirmActionDialog(
            title = if (isFa) "حذف فروشگاه" else "Remove Store",
            message = if (isFa) "اطلاعات اتصال و کش این فروشگاه حذف می‌شود." else "Remove this store and clear its cache?",
            confirmText = strings.delete,
            isDestructive = true,
            onConfirm = { storeToDelete = null; viewModel.deleteStore(id) },
            onDismiss = { storeToDelete = null },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: WooAppViewModel,
    onBack: () -> Unit,
    onOpenInvoiceSettings: () -> Unit = {},
    onOpenStoreHealth: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val activeStore by viewModel.activeStore.collectAsStateWithLifecycle()
    val isFa = settings.language == AppLanguage.FA
    val canUseBiometrics = remember { BiometricLockHelper.canAuthenticate(context) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            viewModel.setNotificationSettings(true, settings.notificationIntervalMinutes)
            StoreNotificationHelper.schedulePeriodicCheck(context, true, settings.notificationIntervalMinutes)
        } else {
            viewModel.emitMessage(if (isFa) "مجوز اعلان داده نشد." else "Notification permission denied.")
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.moreSettings) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null) } },
            )
        },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().widthIn(max = 780.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
            item {
                WooCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader(if (isFa) "زبان، تقویم و ظاهر" else "Language, Calendar & Theme")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = settings.language == AppLanguage.FA, onClick = { viewModel.setLanguage(AppLanguage.FA) }, label = { Text("فارسی (RTL)") })
                            FilterChip(selected = settings.language == AppLanguage.EN, onClick = { viewModel.setLanguage(AppLanguage.EN) }, label = { Text("English (LTR)") })
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = settings.calendarType == CalendarType.JALALI, onClick = { viewModel.setCalendarType(CalendarType.JALALI) }, label = { Text(if (isFa) "تقویم شمسی" else "Jalali") })
                            FilterChip(selected = settings.calendarType == CalendarType.GREGORIAN, onClick = { viewModel.setCalendarType(CalendarType.GREGORIAN) }, label = { Text(if (isFa) "تقویم میلادی" else "Gregorian") })
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = settings.themeMode == ThemeMode.SYSTEM, onClick = { viewModel.setThemeMode(ThemeMode.SYSTEM) }, label = { Text(if (isFa) "سیستم" else "System") })
                            FilterChip(selected = settings.themeMode == ThemeMode.LIGHT, onClick = { viewModel.setThemeMode(ThemeMode.LIGHT) }, label = { Text(if (isFa) "روشن" else "Light") })
                            FilterChip(selected = settings.themeMode == ThemeMode.DARK, onClick = { viewModel.setThemeMode(ThemeMode.DARK) }, label = { Text(if (isFa) "تاریک" else "Dark") })
                        }
                    }
                }
            }

            item {
                WooCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader(if (isFa) "واحد پول و انبار" else "Currency & Inventory")
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(if (isFa) "تبدیل ریال به تومان" else "Display IRR as Toman")
                                Text(if (isFa) "فقط وقتی ارز واقعی فروشگاه IRR باشد اعمال می‌شود" else "Applies only when store currency is IRR", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = settings.convertIrrToToman, onCheckedChange = { viewModel.setConvertIrrToToman(it) })
                        }
                    }
                }
            }

            item {
                WooCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader(if (isFa) "امنیت برنامه" else "Security")
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(if (isFa) "قفل با اثر انگشت یا رمز دستگاه" else "Biometric / Device Credential Lock")
                                if (!canUseBiometrics) {
                                    Text(if (isFa) "روی این دستگاه قفل بیومتریک تنظیم نشده است" else "No biometric/device lock configured", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                                } else if (settings.biometricLockEnabled) {
                                    Text(
                                        if (isFa) "فعال — هنگام باز کردن برنامه تأیید هویت می‌شود" else "Active — required when launching the app",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = StatusCompleted,
                                    )
                                }
                            }
                            Switch(
                                checked = settings.biometricLockEnabled,
                                enabled = canUseBiometrics,
                                onCheckedChange = { enable ->
                                    if (!enable) {
                                        viewModel.setBiometricLock(false)
                                        viewModel.emitMessage(
                                            if (isFa) "قفل بیومتریک غیرفعال شد." else "Biometric lock disabled."
                                        )
                                    } else {
                                        val activity = BiometricLockHelper.findFragmentActivity(context)
                                        if (activity == null) {
                                            viewModel.emitMessage(
                                                if (isFa) "امکان اجرای پنجره اثر انگشت وجود ندارد." else "Unable to launch biometric prompt."
                                            )
                                        } else {
                                            BiometricLockHelper.authenticate(
                                                activity = activity,
                                                isFa = isFa,
                                                onSuccess = {
                                                    viewModel.setBiometricLock(true)
                                                    viewModel.unlockApp()
                                                    viewModel.emitMessage(
                                                        if (isFa) "قفل اثر انگشت با موفقیت فعال شد." else "Biometric lock enabled."
                                                    )
                                                },
                                                onError = { err -> viewModel.emitMessage(err) },
                                            )
                                        }
                                    }
                                },
                                modifier = Modifier.testTag("settings_biometric_switch"),
                            )
                        }
                    }
                }
            }

            item {
                var customIntervalText by remember(settings.notificationIntervalMinutes) {
                    val useHours = settings.notificationIntervalMinutes >= 120 && settings.notificationIntervalMinutes % 60 == 0
                    mutableStateOf(
                        if (useHours) (settings.notificationIntervalMinutes / 60).toString()
                        else settings.notificationIntervalMinutes.toString()
                    )
                }
                var unitIsHours by remember(settings.notificationIntervalMinutes) {
                    mutableStateOf(settings.notificationIntervalMinutes >= 120 && settings.notificationIntervalMinutes % 60 == 0)
                }
                var intervalError by remember { mutableStateOf<String?>(null) }

                val currentIntervalFormatted = remember(settings.notificationIntervalMinutes, isFa) {
                    val mins = settings.notificationIntervalMinutes
                    if (mins >= 60 && mins % 60 == 0) {
                        val h = mins / 60
                        if (isFa) "هر ${PersianNumbers.formatDigits(h.toString(), true)} ساعت" else "every ${h}h"
                    } else {
                        if (isFa) "هر ${PersianNumbers.formatDigits(mins.toString(), true)} دقیقه" else "every ${mins}m"
                    }
                }

                WooCard(modifier = Modifier.animateContentSize()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader(if (isFa) "اعلان‌های دوره‌ای (WorkManager)" else "Periodic Alerts (WorkManager)")
                        Text(
                            text = if (isFa) "به‌دلیل نبود سرور واسط، بررسی سفارش‌های جدید و موجودی کم به‌صورت دوره‌ای و بهینه انجام می‌شود (Push لحظه‌ای نیست)."
                            else "Checks run periodically in the background respecting battery limits (not real-time push).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(if (isFa) "فعال‌سازی اعلان دوره‌ای" else "Enable periodic checks")
                                if (settings.notificationsEnabled) {
                                    Text(
                                        text = if (isFa) "زمان‌بندی فعلی: $currentIntervalFormatted" else "Current: $currentIntervalFormatted",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                            Switch(
                                checked = settings.notificationsEnabled,
                                onCheckedChange = { enabled ->
                                    if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        viewModel.setNotificationSettings(enabled, settings.notificationIntervalMinutes)
                                        StoreNotificationHelper.schedulePeriodicCheck(context, enabled, settings.notificationIntervalMinutes)
                                    }
                                },
                                modifier = Modifier.testTag("settings_notifications_switch"),
                            )
                        }
                        AnimatedVisibility(visible = settings.notificationsEnabled) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(listOf(15, 30, 60, 120)) { mins ->
                                        val label = if (mins >= 60 && mins % 60 == 0) {
                                            if (isFa) "${PersianNumbers.formatDigits((mins / 60).toString(), true)} ساعت" else "${mins / 60}h"
                                        } else {
                                            if (isFa) "${PersianNumbers.formatDigits(mins.toString(), true)} دقیقه" else "${mins}m"
                                        }
                                        FilterChip(
                                            selected = settings.notificationIntervalMinutes == mins,
                                            onClick = {
                                                intervalError = null
                                                viewModel.setNotificationSettings(true, mins)
                                                StoreNotificationHelper.schedulePeriodicCheck(context, true, mins)
                                                viewModel.emitMessage(
                                                    if (isFa) "بررسی دوره‌ای روی هر ${PersianNumbers.formatDigits(mins.toString(), true)} دقیقه تنظیم شد."
                                                    else "Check interval set to ${mins} min."
                                                )
                                            },
                                            label = { Text(label) },
                                        )
                                    }
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Text(
                                    text = if (isFa) "تنظیم دستی بازه بررسی (حداقل ۱۵ دقیقه)" else "Custom interval (minimum 15 minutes)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    OutlinedTextField(
                                        value = customIntervalText,
                                        onValueChange = { raw ->
                                            customIntervalText = raw.filter { it.isDigit() }.take(5)
                                            intervalError = null
                                        },
                                        label = { Text(if (isFa) "مدت" else "Value") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        isError = intervalError != null,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("custom_interval_input"),
                                    )
                                    FilterChip(
                                        selected = !unitIsHours,
                                        onClick = { unitIsHours = false; intervalError = null },
                                        label = { Text(if (isFa) "دقیقه" else "Min") },
                                        modifier = Modifier.testTag("interval_unit_minutes"),
                                    )
                                    FilterChip(
                                        selected = unitIsHours,
                                        onClick = { unitIsHours = true; intervalError = null },
                                        label = { Text(if (isFa) "ساعت" else "Hour") },
                                        modifier = Modifier.testTag("interval_unit_hours"),
                                    )
                                }
                                if (intervalError != null) {
                                    Text(
                                        text = intervalError.orEmpty(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Button(
                                        onClick = {
                                            val num = customIntervalText.toIntOrNull()
                                            val totalMinutes = if (num == null) 0 else if (unitIsHours) num * 60 else num
                                            when {
                                                num == null || num <= 0 -> {
                                                    intervalError = if (isFa) "لطفاً یک عدد معتبر وارد کنید." else "Enter a valid number."
                                                }
                                                totalMinutes < StoreNotificationHelper.MIN_INTERVAL_MINUTES -> {
                                                    intervalError = if (isFa) "محدودیت سیستم اندروید: حداقل بازه بررسی ۱۵ دقیقه است."
                                                    else "Android WorkManager minimum interval is 15 minutes."
                                                }
                                                totalMinutes > StoreNotificationHelper.MAX_INTERVAL_MINUTES -> {
                                                    intervalError = if (isFa) "حداکثر بازه مجاز ۷ روز (۱۰٬۰۸۰ دقیقه) است."
                                                    else "Maximum interval is 7 days (10,080 minutes)."
                                                }
                                                else -> {
                                                    intervalError = null
                                                    viewModel.setNotificationSettings(true, totalMinutes)
                                                    StoreNotificationHelper.schedulePeriodicCheck(context, true, totalMinutes)
                                                    viewModel.emitMessage(
                                                        if (isFa) "زمان‌بندی دستی روی هر ${PersianNumbers.formatDigits(totalMinutes.toString(), true)} دقیقه ذخیره شد."
                                                        else "Custom interval saved: every $totalMinutes min."
                                                    )
                                                }
                                            }
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("apply_custom_interval_button"),
                                    ) {
                                        Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (isFa) "ذخیره زمان" else "Apply")
                                    }
                                    FilledTonalButton(
                                        onClick = {
                                            StoreNotificationHelper.runImmediateCheck(context)
                                            viewModel.emitMessage(
                                                if (isFa) "بررسی فوری سفارش‌ها و موجودی آغاز شد."
                                                else "Immediate check queued."
                                            )
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("check_notifications_now_button"),
                                    ) {
                                        Icon(Icons.Outlined.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (isFa) "بررسی الان" else "Check Now")
                                    }
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(
                            text = if (isFa) "انواع اعلان‌های فعال" else "Monitored event categories",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = settings.notifyOrders,
                                    onClick = { viewModel.setNotificationCategoryEnabled("orders", !settings.notifyOrders) },
                                    label = { Text(if (isFa) "سفارش‌ها" else "Orders") },
                                    modifier = Modifier.testTag("settings_notify_orders_chip"),
                                )
                            }
                            item {
                                FilterChip(
                                    selected = settings.notifyInventory,
                                    onClick = { viewModel.setNotificationCategoryEnabled("inventory", !settings.notifyInventory) },
                                    label = { Text(if (isFa) "موجودی" else "Inventory") },
                                    modifier = Modifier.testTag("settings_notify_inventory_chip"),
                                )
                            }
                            item {
                                FilterChip(
                                    selected = settings.notifyReviews,
                                    onClick = { viewModel.setNotificationCategoryEnabled("reviews", !settings.notifyReviews) },
                                    label = { Text(if (isFa) "دیدگاه‌ها" else "Reviews") },
                                    modifier = Modifier.testTag("settings_notify_reviews_chip"),
                                )
                            }
                            item {
                                FilterChip(
                                    selected = settings.notifyConnectionErrors,
                                    onClick = { viewModel.setNotificationCategoryEnabled("connection", !settings.notifyConnectionErrors) },
                                    label = { Text(if (isFa) "خطای اتصال" else "Connection") },
                                    modifier = Modifier.testTag("settings_notify_connection_chip"),
                                )
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(
                            text = if (isFa) "مدت نگهداری تاریخچه اعلان‌ها" else "Notification History Retention",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = if (isFa) "فعال کردن محدودیت زمانی، اعلان‌های قدیمی‌تر را به‌صورت خودکار حذف می‌کند (بدون ارسال مجدد اعلان‌های قدیمی)."
                            else "Enabling a retention limit automatically deletes older history records without re-triggering old alerts.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        val retentionOptions = listOf(
                            0 to (if (isFa) "نگهداری تمام اعلان‌ها" else "Keep all notifications"),
                            7 to (if (isFa) "نگهداری به مدت ۷ روز" else "Keep for 7 days"),
                            30 to (if (isFa) "نگهداری به مدت ۳۰ روز" else "Keep for 30 days"),
                            90 to (if (isFa) "نگهداری به مدت ۹۰ روز" else "Keep for 90 days"),
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(retentionOptions) { (days, label) ->
                                FilterChip(
                                    selected = settings.notificationRetentionDays == days,
                                    onClick = {
                                        viewModel.setNotificationRetentionDays(days)
                                        viewModel.emitMessage(
                                            if (isFa) "سیاست نگهداری تاریخچه ذخیره شد: $label"
                                            else "Retention updated: $label"
                                        )
                                    },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("settings_retention_${days}_chip"),
                                )
                            }
                        }
                    }
                }
            }

            item {
                WooCard(
                    onClick = onOpenInvoiceSettings,
                    modifier = Modifier.testTag("settings_open_invoice_builder"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                Icons.Outlined.ReceiptLong,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isFa) "مدیریت و تنظیمات فاکتور ساز" else "Invoice Builder Settings",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = if (isFa) "مشخصات فروشنده، عنوان، QR کد، زبان و پیش‌نمایش نمونه فاکتور PDF"
                                    else "Seller profile, titles, QR code, defaults & live PDF preview",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Icon(
                            Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            activeStore?.let { currentStore ->
                item {
                    WooCard(
                        onClick = { onOpenStoreHealth(currentStore.id) },
                        modifier = Modifier.testTag("settings_open_store_health"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    Icons.Outlined.NetworkCheck,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isFa) "سلامت اتصال فروشگاه" else "Store Connection Health",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = if (isFa) "بررسی اتصال API، خطایابی، وضعیت همگام‌سازی و گزارش عیب‌یابی"
                                        else "Test API connectivity, sync status & sanitized diagnostic report",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Icon(
                                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            item {
                AppUpdateSectionCard(viewModel = viewModel)
            }

            item {
                OutlinedButton(
                    onClick = { viewModel.clearActiveStoreCache() },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Outlined.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (isFa) "پاک‌سازی حافظه موقت (Cache) فروشگاه فعال" else "Clear Active Store Cache")
                }
            }
        }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutAndSystemScreen(viewModel: WooAppViewModel, onBack: () -> Unit) {
    val strings = LocalAppStrings.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val store by viewModel.activeStore.collectAsStateWithLifecycle()
    val info by viewModel.systemInfo.collectAsStateWithLifecycle()
    val shippingClasses by viewModel.shippingClasses.collectAsStateWithLifecycle()
    val isFa = settings.language == AppLanguage.FA

    LaunchedEffect(store?.id) { viewModel.loadShippingClassesAndSystemInfo() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.moreAbout) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null) } },
            )
        },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().widthIn(max = 780.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    WooCard {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("WooManager v${com.example.BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            if (isFa) "اپلیکیشن بومی اندروید برای مدیریت مستقیم فروشگاه‌های ووکامرسی بدون سرور واسط، بدون تبلیغات و بدون ردیابی."
                            else "Native Android WooCommerce store manager — direct REST API v3, zero proxy servers, zero ads or telemetry.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            item {
                AppUpdateSectionCard(viewModel = viewModel)
            }
            info?.let { sys ->
                item {
                    WooCard {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            SectionHeader(if (isFa) "وضعیت سیستم ووکامرس" else "WooCommerce System Status")
                            InfoPair("WooCommerce", sys.wcVersion)
                            InfoPair("WordPress", sys.wpVersion)
                            InfoPair("PHP", sys.phpVersion)
                            InfoPair("Memory Limit", sys.memoryLimit)
                            InfoPair("Timezone", sys.timezone)
                            InfoPair("Currency", sys.currencyCode)
                            InfoPair("HTTPS", if (sys.httpsEnabled) "Active" else "Inactive")
                        }
                    }
                }
            }
            if (shippingClasses.isNotEmpty()) {
                item {
                    WooCard {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            SectionHeader(if (isFa) "کلاس‌های حمل‌ونقل" else "Shipping Classes")
                            shippingClasses.forEach { sc ->
                                InfoPair(sc.name, "${sc.count}")
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun InfoPair(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value.ifBlank { "-" }, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
    }
}
