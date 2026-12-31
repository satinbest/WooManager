package com.example.feature.categories

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.*
import com.example.core.localization.AppLanguage
import com.example.core.localization.CalendarType
import com.example.core.localization.JalaliCalendar
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.PersianNumbers
import com.example.domain.model.ProductCategory
import com.example.domain.model.StoreConnection
import com.example.ui.ListUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesContent(
    store: StoreConnection?,
    state: ListUiState<ProductCategory>,
    language: AppLanguage,
    calendarType: CalendarType,
    isOnline: Boolean,
    isMutating: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onCreateClick: () -> Unit,
    onDeleteClick: (ProductCategory) -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    val palette = rememberWooAnalyticsPalette()
    val colorScheme = MaterialTheme.colorScheme
    val isFa = language == AppLanguage.FA
    val canMutate = isOnline && store?.canWrite != false && store != null
    val parentLookup = remember(state.items) { CategoriesStateMath.buildParentNameLookup(state.items) }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = strings.moreCategories,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.semantics { heading() },
                        )
                        if (state.items.isNotEmpty() || state.lastUpdatedAt > 0L) {
                            Surface(
                                color = colorScheme.primaryContainer,
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.testTag("categories_count_badge"),
                            ) {
                                Text(
                                    text = PersianNumbers.formatDigits(state.items.size.toString(), isFa),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFeatureSettings = "tnum",
                                    ),
                                    fontWeight = FontWeight.Bold,
                                    color = colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("categories_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = if (isFa) "بازگشت" else "Back",
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onRefresh,
                        enabled = !state.isRefreshing && !state.isLoading,
                        modifier = Modifier.testTag("categories_refresh_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = if (isFa) "بروزرسانی" else "Refresh",
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            if (canMutate) {
                ExtendedFloatingActionButton(
                    onClick = onCreateClick,
                    icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                    text = { SingleLineLabel(if (isFa) "دسته‌بندی جدید" else "New Category") },
                    modifier = Modifier.testTag("categories_add_fab"),
                )
            }
        },
        containerColor = colorScheme.background,
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter,
        ) {
            PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = onRefresh,
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 960.dp),
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val columns = if (maxWidth >= 640.dp) 2 else 1

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("categories_list"),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 12.dp,
                            bottom = if (canMutate) 96.dp else 28.dp,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (!isOnline) {
                            item(span = { GridItemSpan(maxLineSpan) }, key = "offline_banner") {
                                OfflineBanner(
                                    lastSyncLabel = if (state.lastUpdatedAt > 0L) {
                                        JalaliCalendar.formatTimestamp(
                                            epochMillis = state.lastUpdatedAt,
                                            calendarType = calendarType,
                                            language = language,
                                        )
                                    } else null,
                                    onRetry = onRefresh,
                                )
                            }
                        } else if (store != null && !store.canWrite) {
                            item(span = { GridItemSpan(maxLineSpan) }, key = "readonly_banner") {
                                Surface(
                                    color = palette.warning.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("categories_readonly_banner"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Lock,
                                            contentDescription = null,
                                            tint = palette.warning,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Text(
                                            text = if (isFa) {
                                                "دسترسی فروشگاه فقط‌خواندنی است؛ ایجاد یا حذف دسته‌بندی غیرفعال است."
                                            } else {
                                                "Read-only store access; creating and deleting categories is disabled."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }

                        if (state.lastUpdatedAt > 0L || state.items.isNotEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }, key = "categories_meta") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = if (isFa) {
                                            "نمایش ${PersianNumbers.formatDigits(state.items.size.toString(), true)} مورد بارگذاری‌شده (حداکثر ۱۰۰ دسته‌بندی از API)"
                                        } else {
                                            "Showing ${state.items.size} loaded (up to ${CategoriesStateMath.LOADED_PAGE_LIMIT} from API)"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFeatureSettings = "tnum",
                                        ),
                                        color = colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        when {
                            state.isLoading && state.items.isEmpty() -> {
                                items(4, key = { "cat_skeleton_$it" }) {
                                    SkeletonBox(heightDp = 96)
                                }
                            }
                            state.error != null && state.items.isEmpty() -> {
                                item(span = { GridItemSpan(maxLineSpan) }, key = "categories_error") {
                                    val err = state.error
                                    ErrorStateView(
                                        title = if (isFa) "خطا در بارگذاری دسته‌بندی‌ها" else "Failed to load categories",
                                        message = err.message(language),
                                        hint = err.hint(language),
                                        onRetry = onRefresh,
                                        modifier = Modifier.testTag("categories_error_state"),
                                    )
                                }
                            }
                            state.items.isEmpty() -> {
                                item(span = { GridItemSpan(maxLineSpan) }, key = "categories_empty") {
                                    EmptyStateView(
                                        title = if (isFa) "دسته‌بندی‌ای وجود ندارد" else "No categories found",
                                        subtitle = if (isFa) {
                                            "برای سازمان‌دهی بهتر محصولات، اولین دسته‌بندی را ایجاد کنید."
                                        } else {
                                            "Create a category to keep your WooCommerce catalog organized."
                                        },
                                        actionLabel = if (canMutate) {
                                            if (isFa) "ایجاد دسته‌بندی" else "Create Category"
                                        } else null,
                                        onAction = if (canMutate) onCreateClick else null,
                                        showIllustration = false,
                                        modifier = Modifier.testTag("categories_empty_state"),
                                    )
                                }
                            }
                            else -> {
                                if (state.error != null) {
                                    item(span = { GridItemSpan(maxLineSpan) }, key = "categories_partial_error") {
                                        Surface(
                                            color = colorScheme.errorContainer,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.ErrorOutline,
                                                    contentDescription = null,
                                                    tint = colorScheme.error,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                                Text(
                                                    text = state.error.message(language),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = colorScheme.onErrorContainer,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                TextButton(onClick = onRefresh) {
                                                    SingleLineLabel(strings.retry)
                                                }
                                            }
                                        }
                                    }
                                }

                                items(state.items, key = { it.id }) { category ->
                                    CategoryItemCard(
                                        category = category,
                                        parentName = if (category.parent > 0L) parentLookup[category.parent] else null,
                                        isFa = isFa,
                                        canDelete = canMutate && !isMutating,
                                        deleteContentDescription = if (isFa) {
                                            "حذف دسته‌بندی ${category.name}"
                                        } else {
                                            "Delete category ${category.name}"
                                        },
                                        onDeleteClick = { onDeleteClick(category) },
                                    )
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
private fun CategoryItemCard(
    category: ProductCategory,
    parentName: String?,
    isFa: Boolean,
    canDelete: Boolean,
    deleteContentDescription: String,
    onDeleteClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val countDigits = PersianNumbers.formatDigits(category.count.toString(), isFa)

    WooCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("category_card_${category.id}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colorScheme.primaryContainer.copy(alpha = 0.7f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Category,
                        contentDescription = null,
                        tint = colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = category.name.ifBlank { if (isFa) "(بدون نام)" else "(Unnamed)" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = if (isFa) "$countDigits محصول" else "$countDigits products",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum",
                            ),
                            color = colorScheme.onSurfaceVariant,
                        )
                        if (parentName != null) {
                            Surface(
                                color = colorScheme.surfaceContainerHigh,
                                shape = RoundedCornerShape(6.dp),
                            ) {
                                Text(
                                    text = if (isFa) "زیرمجموعه: $parentName" else "Parent: $parentName",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                )
                            }
                        }
                    }
                }

                if (canDelete) {
                    IconButton(
                        onClick = onDeleteClick,
                        modifier = Modifier
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("category_delete_button_${category.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = deleteContentDescription,
                            tint = colorScheme.error,
                        )
                    }
                }
            }

            if (category.description.isNotBlank()) {
                Text(
                    text = category.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun CategoryEditorDialog(
    storeId: String,
    isFa: Boolean,
    isSaving: Boolean,
    errorText: String?,
    onDismiss: () -> Unit,
    onSave: (name: String, description: String) -> Unit,
) {
    val strings = LocalAppStrings.current
    var name by remember(storeId) { mutableStateOf("") }
    var description by remember(storeId) { mutableStateOf("") }
    var localValidationError by remember(storeId) { mutableStateOf<String?>(null) }

    val effectiveError = localValidationError ?: errorText

    ResponsiveFormDialog(
        onDismissRequest = {
            if (!isSaving) onDismiss()
        },
        title = {
            Text(
                text = if (isFa) "دسته‌بندی جدید" else "New Category",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    localValidationError = null
                },
                label = { Text(if (isFa) "نام دسته‌بندی" else "Category name") },
                isError = !localValidationError.isNullOrBlank(),
                supportingText = if (!localValidationError.isNullOrBlank()) {
                    { Text(localValidationError.orEmpty()) }
                } else null,
                enabled = !isSaving,
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("category_name_input"),
            )
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text(if (isFa) "توضیحات (اختیاری)" else "Description (optional)") },
                enabled = !isSaving,
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("category_description_input"),
            )
            if (!errorText.isNullOrBlank() && localValidationError.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("category_dialog_error"),
                ) {
                    Text(
                        text = effectiveError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }
        },
        confirmButton = { btnMod ->
            Button(
                onClick = {
                    val validation = CategoriesStateMath.validateName(name)
                    if (!validation.isValid) {
                        localValidationError = validation.error(isFa)
                        return@Button
                    }
                    if (!isSaving) {
                        onSave(name.trim(), description.trim())
                    }
                },
                enabled = !isSaving,
                modifier = btnMod.testTag("category_save_button"),
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(Modifier.width(8.dp))
                    SingleLineLabel(if (isFa) "در حال ذخیره..." else "Saving...")
                } else {
                    SingleLineLabel(strings.save)
                }
            }
        },
        dismissButton = { btnMod ->
            TextButton(
                onClick = onDismiss,
                enabled = !isSaving,
                modifier = btnMod.testTag("category_cancel_button"),
            ) {
                SingleLineLabel(strings.cancel)
            }
        },
    )
}

@Composable
fun CategoryDeleteDialog(
    category: ProductCategory,
    isFa: Boolean,
    isDeleting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val countDigits = PersianNumbers.formatDigits(category.count.toString(), isFa)

    ResponsiveFormDialog(
        onDismissRequest = {
            if (!isDeleting) onDismiss()
        },
        title = {
            Text(
                text = if (isFa) "حذف دسته‌بندی" else "Delete Category",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.error,
            )
        },
        text = {
            Text(
                text = if (isFa) {
                    "آیا از حذف دائمی دسته‌بندی «${category.name}» اطمینان دارید؟"
                } else {
                    "Are you sure you want to permanently delete the category \"${category.name}\"?"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = if (isFa) "محصولات منتسب به این دسته: $countDigits" else "Products currently assigned: $countDigits",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFeatureSettings = "tnum",
                        ),
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = if (isFa) {
                            "توجه: حذف این دسته‌بندی تنها خود دسته را از ووکامرس حذف می‌کند و محصولات مرتبط را به‌صورت خودکار حذف نمی‌کند."
                        } else {
                            "Note: Deleting this category removes the category entry from WooCommerce and does not delete associated products."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = { btnMod ->
            Button(
                onClick = { if (!isDeleting) onConfirm() },
                enabled = !isDeleting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
                modifier = btnMod.testTag("category_confirm_delete_button"),
            ) {
                if (isDeleting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onError,
                    )
                    Spacer(Modifier.width(8.dp))
                    SingleLineLabel(if (isFa) "در حال حذف..." else "Deleting...")
                } else {
                    SingleLineLabel(strings.delete)
                }
            }
        },
        dismissButton = { btnMod ->
            TextButton(
                onClick = onDismiss,
                enabled = !isDeleting,
                modifier = btnMod.testTag("category_cancel_delete_button"),
            ) {
                SingleLineLabel(strings.cancel)
            }
        },
    )
}
