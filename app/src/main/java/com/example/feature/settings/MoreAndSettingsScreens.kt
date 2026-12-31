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
import androidx.compose.ui.platform.LocalDensity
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
        ResponsiveFormDialog(
            onDismissRequest = { showAdd = false },
            title = {
                Text(
                    if (isFa) "دسته‌بندی جدید" else "New Category",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(if (isFa) "نام دسته‌بندی" else "Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text(if (isFa) "توضیحات" else "Description") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = { btnMod ->
                Button(
                    onClick = {
                        if (name.isBlank()) return@Button
                        scope.launch {
                            when (val res = viewModel.container.repository.createCategory(store!!, name.trim(), desc.trim())) {
                                is AppResult.Success -> { showAdd = false; viewModel.loadCategories() }
                                is AppResult.Error -> viewModel.emitMessage(res.error.message(settings.language))
                            }
                        }
                    },
                    modifier = btnMod,
                ) { SingleLineLabel(strings.save) }
            },
            dismissButton = { btnMod ->
                TextButton(
                    onClick = { showAdd = false },
                    modifier = btnMod,
                ) { SingleLineLabel(strings.cancel) }
            },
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
                    AdaptiveChipFlowRow {
                        listOf(
                            "any" to strings.all,
                            "approved" to (if (isFa) "تأییدشده" else "Approved"),
                            "hold" to (if (isFa) "در انتظار" else "Hold"),
                        ).forEach { (key, label) ->
                            FilterChip(
                                selected = state.statusFilter == key,
                                onClick = { viewModel.loadReviews(key) },
                                label = { SingleLineLabel(label) },
                            )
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
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                rev.reviewer,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            SingleLineLabel("★ ${PersianNumbers.formatDigits(rev.rating.toString(), isFa)}", color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.Bold)
                                        }
                                        Text(rev.productName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        Text(rev.review, style = MaterialTheme.typography.bodySmall)
                                        if (isOnline && store?.canWrite != false) {
                                            AdaptiveChipFlowRow {
                                                if (rev.status != "approved") {
                                                    FilledTonalButton(
                                                        onClick = {
                                                            scope.launch {
                                                                when (val res = viewModel.container.repository.updateReviewStatus(store!!, rev.id, "approved")) {
                                                                    is AppResult.Success -> {
                                                                        viewModel.emitMessage(if (isFa) "دیدگاه تأیید شد." else "Review approved.")
                                                                        viewModel.loadReviews(state.statusFilter, force = true)
                                                                    }
                                                                    is AppResult.Error -> viewModel.emitMessage(res.error.message(settings.language))
                                                                }
                                                            }
                                                        },
                                                        modifier = Modifier.heightIn(min = 48.dp),
                                                    ) { SingleLineLabel(if (isFa) "تأیید" else "Approve") }
                                                } else {
                                                    OutlinedButton(
                                                        onClick = {
                                                            scope.launch {
                                                                when (val res = viewModel.container.repository.updateReviewStatus(store!!, rev.id, "hold")) {
                                                                    is AppResult.Success -> {
                                                                        viewModel.emitMessage(if (isFa) "دیدگاه در صف بررسی قرار گرفت." else "Review moved to hold.")
                                                                        viewModel.loadReviews(state.statusFilter, force = true)
                                                                    }
                                                                    is AppResult.Error -> viewModel.emitMessage(res.error.message(settings.language))
                                                                }
                                                            }
                                                        },
                                                        modifier = Modifier.heightIn(min = 48.dp),
                                                    ) { SingleLineLabel(if (isFa) "لغو تأیید" else "Hold") }
                                                }
                                                TextButton(
                                                    onClick = {
                                                        scope.launch {
                                                            when (val res = viewModel.container.repository.deleteReview(store!!, rev.id)) {
                                                                is AppResult.Success -> {
                                                                    viewModel.emitMessage(if (isFa) "دیدگاه حذف شد." else "Review deleted.")
                                                                    viewModel.loadReviews(state.statusFilter, force = true)
                                                                }
                                                                is AppResult.Error -> viewModel.emitMessage(res.error.message(settings.language))
                                                            }
                                                        }
                                                    },
                                                    modifier = Modifier.heightIn(min = 48.dp),
                                                ) { SingleLineLabel(strings.delete, color = CrimsonError) }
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
    AdaptiveKeyValueRow(
        label = label,
        value = value.ifBlank { "-" },
        labelStyle = MaterialTheme.typography.bodySmall,
        valueStyle = MaterialTheme.typography.bodySmall,
        valueFontWeight = FontWeight.SemiBold,
    )
}
