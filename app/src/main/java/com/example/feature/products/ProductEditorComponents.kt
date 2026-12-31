package com.example.feature.products

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Sell
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Warehouse
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.common.AppError
import com.example.core.common.CurrencyFormatter
import com.example.core.designsystem.ErrorStateView
import com.example.core.designsystem.FormattedMoneyText
import com.example.core.designsystem.SingleLineLabel
import com.example.core.designsystem.SkeletonBox
import com.example.core.designsystem.WooMotion
import com.example.core.designsystem.WooRadius
import com.example.core.designsystem.WooSpacing
import com.example.core.designsystem.dimensionFieldColumns
import com.example.core.designsystem.rememberReducedMotion
import com.example.core.designsystem.rememberWooAnalyticsPalette
import com.example.core.designsystem.shouldStackButtons
import com.example.core.designsystem.shouldStackPair
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.PersianNumbers
import com.example.domain.model.ProductCategory
import com.example.domain.model.ProductImage
import com.example.domain.model.ProductVariation

private enum class EditorViewState {
    Loading, Error, Ready
}

/**
 * Pure UI shell for Product Editor, decoupled from ViewModel/repository for clean Robolectric testing.
 * Matches the WooManager — Refined Commerce design system established across Dashboard, Orders, and Products List.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProductEditorContent(
    isNew: Boolean,
    productId: Long?,
    form: ProductEditorForm,
    validation: ProductFormValidation,
    isDirty: Boolean,
    isLoading: Boolean,
    loadedSuccessfully: Boolean,
    loadError: AppError?,
    isSaving: Boolean,
    isUploadingMedia: Boolean,
    mediaUploadError: String?,
    canUploadWpMedia: Boolean,
    categories: List<ProductCategory>,
    variations: List<ProductVariation>,
    isLoadingVariations: Boolean,
    variationsError: String?,
    deletingVariationId: Long?,
    currency: String,
    convertIrrToToman: Boolean,
    language: AppLanguage,
    isOnline: Boolean,
    canWrite: Boolean,
    onFormChange: (ProductEditorForm) -> Unit,
    onBack: () -> Unit,
    onRetryLoad: () -> Unit,
    onSave: () -> Unit,
    onRequestDeleteProduct: () -> Unit,
    onOpenAddImageUrl: () -> Unit,
    onPickGallery: () -> Unit,
    onLaunchCamera: () -> Unit,
    onDismissMediaError: () -> Unit,
    onOpenAddVariation: () -> Unit,
    onRequestDeleteVariation: (ProductVariation) -> Unit,
    onRetryVariations: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val isFa = language == AppLanguage.FA
    val reducedMotion = rememberReducedMotion()
    val editable = isOnline && canWrite && !isSaving

    val viewState = when {
        isLoading -> EditorViewState.Loading
        !isNew && !loadedSuccessfully && loadError != null -> EditorViewState.Error
        else -> EditorViewState.Ready
    }

    val canSave = editable && !validation.hasBlockingError

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = if (isNew) {
                                if (isFa) "محصول جدید" else "New Product"
                            } else {
                                if (isFa) "ویرایش محصول" else "Edit Product"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Surface(
                            color = if (isNew) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                            },
                            shape = RoundedCornerShape(WooRadius.pill),
                            modifier = Modifier.testTag("editor_mode_badge"),
                        ) {
                            SingleLineLabel(
                                text = if (isNew) {
                                    if (isFa) "ایجاد" else "Create"
                                } else {
                                    "#${PersianNumbers.formatDigits((productId ?: 0L).toString(), isFa)}"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold,
                                color = if (isNew) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                },
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("editor_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = if (isFa) "بازگشت" else "Back",
                        )
                    }
                },
                actions = {
                    if (!isNew && isOnline && canWrite) {
                        IconButton(
                            onClick = onRequestDeleteProduct,
                            modifier = Modifier.testTag("editor_delete_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = strings.delete,
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
        bottomBar = {
            if (viewState == EditorViewState.Ready) {
                EditorStickySaveBar(
                    isNew = isNew,
                    isDirty = isDirty,
                    isOnline = isOnline,
                    canWrite = canWrite,
                    isSaving = isSaving,
                    canSave = canSave,
                    blockingErrorHint = validation.nameError
                        ?: validation.regularPriceError
                        ?: validation.salePriceError
                        ?: validation.saleDateError
                        ?: validation.stockQtyError
                        ?: validation.externalUrlError,
                    isFa = isFa,
                    saveLabel = strings.save,
                    onSave = onSave,
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        AnimatedContent(
            targetState = viewState,
            transitionSpec = {
                if (reducedMotion) {
                    fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                } else {
                    fadeIn(tween(WooMotion.STANDARD_MS, easing = WooMotion.EmphasizedDecel)) togetherWith
                        fadeOut(tween(140))
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            label = "product_editor_view_state",
        ) { state ->
            when (state) {
                EditorViewState.Loading -> EditorLoadingSkeleton()
                EditorViewState.Error -> {
                    val err = loadError
                    val isNotFound = err?.httpCode == 404
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(WooSpacing.screenHorizontal),
                        contentAlignment = Alignment.Center,
                    ) {
                        ErrorStateView(
                            title = if (isNotFound) {
                                if (isFa) "محصول حذف شده یا یافت نشد" else "Product deleted or not found"
                            } else {
                                if (isFa) "خطا در بارگذاری محصول" else "Failed to load product"
                            },
                            message = err?.message(language)
                                ?: if (isFa) "امکان دریافت اطلاعات این محصول وجود ندارد." else "Unable to load product.",
                            hint = err?.hint(language).orEmpty(),
                            onRetry = onRetryLoad,
                        )
                    }
                }
                EditorViewState.Ready -> {
                    val identitySection: @Composable () -> Unit = {
                        IdentitySection(
                            form = form,
                            validation = validation,
                            editable = editable,
                            isFa = isFa,
                            onFormChange = onFormChange,
                        )
                    }
                    val mediaSection: @Composable () -> Unit = {
                        MediaGallerySection(
                            images = form.images,
                            isUploadingMedia = isUploadingMedia,
                            mediaUploadError = mediaUploadError,
                            canUploadWpMedia = canUploadWpMedia,
                            isOnline = isOnline,
                            editable = editable,
                            isFa = isFa,
                            onImagesChange = { onFormChange(form.copy(images = it)) },
                            onOpenAddImageUrl = onOpenAddImageUrl,
                            onPickGallery = onPickGallery,
                            onLaunchCamera = onLaunchCamera,
                            onDismissMediaError = onDismissMediaError,
                        )
                    }
                    val pricingSection: @Composable () -> Unit = {
                        PricingSection(
                            form = form,
                            validation = validation,
                            currency = currency,
                            convertIrrToToman = convertIrrToToman,
                            editable = editable,
                            isFa = isFa,
                            onFormChange = onFormChange,
                        )
                    }
                    val inventorySection: @Composable () -> Unit = {
                        InventorySection(
                            form = form,
                            validation = validation,
                            editable = editable,
                            isFa = isFa,
                            onFormChange = onFormChange,
                        )
                    }
                    val categoriesSection: (@Composable () -> Unit)? = if (categories.isNotEmpty()) {
                        {
                            CategoriesSection(
                                title = strings.moreCategories,
                                categories = categories,
                                selectedIds = form.selectedCategoryIds,
                                editable = editable,
                                isFa = isFa,
                                onToggle = { catId ->
                                    val next = if (catId in form.selectedCategoryIds) {
                                        form.selectedCategoryIds - catId
                                    } else {
                                        form.selectedCategoryIds + catId
                                    }
                                    onFormChange(form.copy(selectedCategoryIds = next))
                                },
                            )
                        }
                    } else null
                    val variationsSection: (@Composable () -> Unit)? = if (form.type == "variable" && !isNew && productId != null) {
                        {
                            VariationsSection(
                                variations = variations,
                                isLoading = isLoadingVariations,
                                error = variationsError,
                                deletingVariationId = deletingVariationId,
                                currency = currency,
                                convertIrrToToman = convertIrrToToman,
                                language = language,
                                isOnline = isOnline,
                                canWrite = canWrite,
                                isFa = isFa,
                                onAddVariation = onOpenAddVariation,
                                onRequestDeleteVariation = onRequestDeleteVariation,
                                onRetry = onRetryVariations,
                            )
                        }
                    } else null
                    val descriptionSection: @Composable () -> Unit = {
                        DescriptionsAndSpecsSection(
                            form = form,
                            validation = validation,
                            editable = editable,
                            isFa = isFa,
                            onFormChange = onFormChange,
                        )
                    }

                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val isWide = maxWidth >= 820.dp
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 1160.dp)
                                .align(Alignment.TopCenter)
                                .testTag("product_editor_list"),
                            contentPadding = PaddingValues(
                                start = WooSpacing.screenHorizontal,
                                end = WooSpacing.screenHorizontal,
                                top = WooSpacing.xs,
                                bottom = WooSpacing.xxl,
                            ),
                            verticalArrangement = Arrangement.spacedBy(WooSpacing.sectionGap),
                        ) {
                            if (!isOnline || !canWrite) {
                                item(key = "access_banner") {
                                    EditorAccessBanner(
                                        isOnline = isOnline,
                                        isFa = isFa,
                                    )
                                }
                            } else if (!isNew && loadError != null && loadedSuccessfully) {
                                item(key = "cache_banner") {
                                    EditorCachedWarningBanner(
                                        isFa = isFa,
                                        retryLabel = strings.retry,
                                        onRetry = onRetryLoad,
                                    )
                                }
                            }

                            if (isWide) {
                                item(key = "wide_editor_grid") {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(WooSpacing.sectionGap),
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(WooSpacing.sectionGap),
                                        ) {
                                            identitySection()
                                            mediaSection()
                                            categoriesSection?.invoke()
                                        }
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(WooSpacing.sectionGap),
                                        ) {
                                            pricingSection()
                                            inventorySection()
                                            variationsSection?.invoke()
                                            descriptionSection()
                                        }
                                    }
                                }
                            } else {
                                item(key = "identity") { identitySection() }
                                item(key = "media") { mediaSection() }
                                item(key = "pricing") { pricingSection() }
                                item(key = "inventory") { inventorySection() }
                                if (categoriesSection != null) {
                                    item(key = "categories") { categoriesSection() }
                                }
                                if (variationsSection != null) {
                                    item(key = "variations") { variationsSection() }
                                }
                                item(key = "descriptions") { descriptionSection() }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorStickySaveBar(
    isNew: Boolean,
    isDirty: Boolean,
    isOnline: Boolean,
    canWrite: Boolean,
    isSaving: Boolean,
    canSave: Boolean,
    blockingErrorHint: String?,
    isFa: Boolean,
    saveLabel: String,
    onSave: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
        ) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 1160.dp)
                    .align(Alignment.CenterHorizontally)
                    .padding(horizontal = WooSpacing.screenHorizontal, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val hint = when {
                    !isOnline -> if (isFa) "حالت آفلاین • ذخیره غیرفعال است" else "Offline • Saving disabled"
                    !canWrite -> if (isFa) "دسترسی فقط‌خواندنی • ذخیره غیرفعال است" else "Read-only key • Saving disabled"
                    blockingErrorHint != null && isDirty -> blockingErrorHint
                    isDirty && !isNew -> if (isFa) "تغییرات ذخیره‌نشده وجود دارد" else "Unsaved changes"
                    else -> null
                }
                if (hint != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (isDirty && canSave) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.tertiary),
                            )
                        }
                        Text(
                            text = hint,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (!isOnline || !canWrite || (blockingErrorHint != null && isDirty)) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Button(
                    enabled = canSave,
                    onClick = onSave,
                    shape = RoundedCornerShape(WooRadius.control),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("save_product_button"),
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.width(8.dp))
                        SingleLineLabel(if (isFa) "در حال ذخیره..." else "Saving...")
                    } else {
                        Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        SingleLineLabel(
                            if (isNew) {
                                if (isFa) "ایجاد محصول" else "Create Product"
                            } else {
                                saveLabel
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorAccessBanner(isOnline: Boolean, isFa: Boolean) {
    val palette = rememberWooAnalyticsPalette()
    Surface(
        color = palette.warning.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, palette.warning.copy(alpha = 0.28f)),
        shape = RoundedCornerShape(WooRadius.control),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("editor_offline_banner"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = WooSpacing.md, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = if (!isOnline) Icons.Outlined.CloudOff else Icons.Outlined.Info,
                contentDescription = null,
                tint = palette.warning,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = if (!isOnline) {
                    if (isFa) "حالت آفلاین • ویرایش و ذخیره محصولات تا اتصال مجدد غیرفعال است." else "Offline • Editing and saving are disabled until reconnected."
                } else {
                    if (isFa) "کلید API فقط‌خواندنی است • امکان تغییر یا ذخیره محصول وجود ندارد." else "Read-only API key • Product edits and saves are disabled."
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun EditorCachedWarningBanner(
    isFa: Boolean,
    retryLabel: String,
    onRetry: () -> Unit,
) {
    val palette = rememberWooAnalyticsPalette()
    Surface(
        color = palette.warning.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, palette.warning.copy(alpha = 0.28f)),
        shape = RoundedCornerShape(WooRadius.control),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("editor_cache_banner"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = WooSpacing.md, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = if (isFa) "نمایش نسخه کش‌شده • خطا در دریافت از سرور" else "Showing cached copy • Refresh failed",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = onRetry,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { SingleLineLabel(retryLabel, style = MaterialTheme.typography.labelMedium) }
        }
    }
}

@Composable
private fun EditorSectionSurface(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val reducedMotion = rememberReducedMotion()
    Surface(
        shape = RoundedCornerShape(WooRadius.card),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = if (reducedMotion) tween(0) else WooMotion.crispSpring()),
    ) {
        Column(
            modifier = Modifier.padding(WooSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (trailing != null) {
                    Spacer(Modifier.width(8.dp))
                    trailing()
                }
            }
            content()
        }
    }
}

@Composable
private fun EditorChoiceChip(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = rememberReducedMotion()
    val duration = if (reducedMotion) 0 else WooMotion.FAST_MS
    val bg by animateColorAsState(
        targetValue = when {
            selected && enabled -> MaterialTheme.colorScheme.primary
            selected && !enabled -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            else -> MaterialTheme.colorScheme.surface
        },
        animationSpec = tween(duration),
        label = "editor_chip_bg",
    )
    val fg by animateColorAsState(
        targetValue = when {
            selected -> MaterialTheme.colorScheme.onPrimary
            !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(duration),
        label = "editor_chip_fg",
    )
    val border by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = tween(duration),
        label = "editor_chip_border",
    )
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(WooRadius.pill),
        color = bg,
        border = BorderStroke(1.dp, border),
        modifier = modifier
            .heightIn(min = 48.dp)
            .semantics { this.selected = selected },
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            SingleLineLabel(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = fg,
            )
        }
    }
}

@Composable
private fun editorFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
)

@Composable
private fun IdentitySection(
    form: ProductEditorForm,
    validation: ProductFormValidation,
    editable: Boolean,
    isFa: Boolean,
    onFormChange: (ProductEditorForm) -> Unit,
) {
    EditorSectionSurface(
        title = if (isFa) "هویت محصول" else "Product Identity",
        icon = Icons.Outlined.Inventory2,
    ) {
        OutlinedTextField(
            value = form.name,
            onValueChange = { onFormChange(form.copy(name = it)) },
            enabled = editable,
            isError = validation.nameError != null,
            label = { Text(if (isFa) "نام محصول *" else "Product name *") },
            supportingText = if (validation.nameError != null) {
                { Text(validation.nameError) }
            } else null,
            shape = RoundedCornerShape(WooRadius.control),
            colors = editorFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("product_name_input"),
        )
        Text(
            text = if (isFa) "نوع محصول" else "Product Type",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(listOf("simple", "variable", "grouped", "external")) { _, t ->
                EditorChoiceChip(
                    label = localizeProductType(t, isFa),
                    selected = form.type == t,
                    enabled = editable,
                    onClick = { onFormChange(form.copy(type = t)) },
                    modifier = Modifier.testTag("product_type_chip_$t"),
                )
            }
        }
        Text(
            text = if (isFa) "وضعیت انتشار" else "Publication Status",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(listOf("publish", "draft", "pending", "private")) { _, st ->
                EditorChoiceChip(
                    label = localizeProductStatus(st, isFa),
                    selected = form.status == st,
                    enabled = editable,
                    onClick = { onFormChange(form.copy(status = st)) },
                    modifier = Modifier.testTag("product_status_chip_$st"),
                )
            }
        }
        OutlinedTextField(
            value = form.sku,
            onValueChange = { onFormChange(form.copy(sku = it)) },
            enabled = editable,
            label = { Text("SKU") },
            singleLine = true,
            shape = RoundedCornerShape(WooRadius.control),
            colors = editorFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("product_sku_input"),
        )
    }
}

@Composable
private fun MediaGallerySection(
    images: List<ProductImage>,
    isUploadingMedia: Boolean,
    mediaUploadError: String?,
    canUploadWpMedia: Boolean,
    isOnline: Boolean,
    editable: Boolean,
    isFa: Boolean,
    onImagesChange: (List<ProductImage>) -> Unit,
    onOpenAddImageUrl: () -> Unit,
    onPickGallery: () -> Unit,
    onLaunchCamera: () -> Unit,
    onDismissMediaError: () -> Unit,
) {
    val fontScale = LocalDensity.current.fontScale
    val reducedMotion = rememberReducedMotion()
    EditorSectionSurface(
        title = if (isFa) "تصاویر و رسانه" else "Images & Media",
        icon = Icons.Outlined.AddPhotoAlternate,
        trailing = if (images.isNotEmpty()) {
            {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(WooRadius.pill),
                ) {
                    SingleLineLabel(
                        text = PersianNumbers.formatDigits(images.size.toString(), isFa),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
        } else null,
    ) {
        if (!canUploadWpMedia) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(WooRadius.control),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wp_media_notice"),
            ) {
                Text(
                    text = if (isFa) {
                        "آپلود مستقیم فایل از گالری/دوربین نیازمند WordPress Application Password است. همچنان می‌توانید تصویر را با URL یا شناسه رسانه اضافه کنید."
                    } else {
                        "Direct device upload requires a WordPress Application Password. You can still attach images by URL or Media ID."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(10.dp),
                )
            }
        }

        if (images.isEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(WooRadius.control),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("media_empty_state"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp, horizontal = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PhotoLibrary,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.size(28.dp),
                    )
                    Text(
                        text = if (isFa) "هنوز تصویری برای این محصول اضافه نشده است." else "No images attached yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            val cover = images.first()
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .clip(RoundedCornerShape(WooRadius.control))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Inventory2,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.size(34.dp),
                )
                if (cover.src.isNotBlank()) {
                    AsyncImage(
                        model = cover.src,
                        contentDescription = cover.name.ifBlank { if (isFa) "تصویر اصلی محصول" else "Cover image" },
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                    shape = RoundedCornerShape(WooRadius.pill),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                ) {
                    SingleLineLabel(
                        text = if (isFa) "تصویر اصلی" else "Cover",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                itemsIndexed(
                    items = images,
                    key = { idx, img -> "img_${img.id}_${img.src}_$idx" },
                ) { idx, img ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .clip(RoundedCornerShape(WooRadius.chip))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Inventory2,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.size(20.dp),
                            )
                            if (img.src.isNotBlank()) {
                                AsyncImage(
                                    model = img.src,
                                    contentDescription = img.name.ifBlank {
                                        if (isFa) "تصویر ${idx + 1}" else "Image ${idx + 1}"
                                    },
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop,
                                )
                            }
                        }
                        if (editable) {
                            Row {
                                IconButton(
                                    onClick = {
                                        if (idx > 0) {
                                            val list = images.toMutableList()
                                            val tmp = list[idx - 1]
                                            list[idx - 1] = list[idx]
                                            list[idx] = tmp
                                            onImagesChange(list)
                                        }
                                    },
                                    enabled = idx > 0,
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                                        contentDescription = if (isFa) "جابجایی به عقب" else "Move left",
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (idx < images.lastIndex) {
                                            val list = images.toMutableList()
                                            val tmp = list[idx + 1]
                                            list[idx + 1] = list[idx]
                                            list[idx] = tmp
                                            onImagesChange(list)
                                        }
                                    },
                                    enabled = idx < images.lastIndex,
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                        contentDescription = if (isFa) "جابجایی به جلو" else "Move right",
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        onImagesChange(images.filterIndexed { i, _ -> i != idx })
                                    },
                                    modifier = Modifier.testTag("remove_image_button_$idx"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = if (isFa) "حذف تصویر" else "Remove image",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = isUploadingMedia,
            enter = fadeIn(tween(if (reducedMotion) 0 else WooMotion.FAST_MS)),
            exit = fadeOut(tween(if (reducedMotion) 0 else 120)),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.testTag("media_upload_progress"),
            ) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text(
                    text = if (isFa) "در حال آپلود تصویر در وردپرس..." else "Uploading image to WordPress...",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        if (!mediaUploadError.isNullOrBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                shape = RoundedCornerShape(WooRadius.chip),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = mediaUploadError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = onDismissMediaError,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { SingleLineLabel(if (isFa) "بستن" else "Dismiss") }
                }
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val stackMediaButtons = shouldStackButtons(maxWidth, fontScale, buttonCount = 3, minEffectivePerButtonDp = 112f)
            val urlBtn: @Composable (Modifier) -> Unit = { m ->
                OutlinedButton(
                    enabled = editable,
                    onClick = onOpenAddImageUrl,
                    shape = RoundedCornerShape(WooRadius.control),
                    modifier = m
                        .heightIn(min = 48.dp)
                        .testTag("add_image_url_button"),
                ) {
                    Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    SingleLineLabel(if (isFa) "URL/شناسه" else "URL/ID")
                }
            }
            val galleryBtn: @Composable (Modifier) -> Unit = { m ->
                OutlinedButton(
                    enabled = canUploadWpMedia && isOnline && editable && !isUploadingMedia,
                    onClick = onPickGallery,
                    shape = RoundedCornerShape(WooRadius.control),
                    modifier = m
                        .heightIn(min = 48.dp)
                        .testTag("pick_gallery_button"),
                ) {
                    Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    SingleLineLabel(if (isFa) "گالری" else "Gallery")
                }
            }
            val cameraBtn: @Composable (Modifier) -> Unit = { m ->
                OutlinedButton(
                    enabled = canUploadWpMedia && isOnline && editable && !isUploadingMedia,
                    onClick = onLaunchCamera,
                    shape = RoundedCornerShape(WooRadius.control),
                    modifier = m
                        .heightIn(min = 48.dp)
                        .testTag("capture_camera_button"),
                ) {
                    Icon(Icons.Outlined.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    SingleLineLabel(if (isFa) "دوربین" else "Camera")
                }
            }
            if (stackMediaButtons) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    urlBtn(Modifier.fillMaxWidth())
                    galleryBtn(Modifier.fillMaxWidth())
                    cameraBtn(Modifier.fillMaxWidth())
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    urlBtn(Modifier.weight(1f))
                    galleryBtn(Modifier.weight(1f))
                    cameraBtn(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun PricingSection(
    form: ProductEditorForm,
    validation: ProductFormValidation,
    currency: String,
    convertIrrToToman: Boolean,
    editable: Boolean,
    isFa: Boolean,
    onFormChange: (ProductEditorForm) -> Unit,
) {
    val fontScale = LocalDensity.current.fontScale
    val regularPreview = remember(form.regularPrice, currency, convertIrrToToman) {
        formatEditorPricePreview(form.regularPrice, currency, convertIrrToToman)
    }

    EditorSectionSurface(
        title = if (isFa) "قیمت‌گذاری و فروش ویژه" else "Pricing & Sale",
        icon = Icons.Outlined.Sell,
        trailing = {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(WooRadius.pill),
            ) {
                SingleLineLabel(
                    text = currency,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        },
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val regularField: @Composable (Modifier) -> Unit = { m ->
                OutlinedTextField(
                    value = form.regularPrice,
                    onValueChange = { onFormChange(form.copy(regularPrice = it)) },
                    enabled = editable,
                    isError = validation.regularPriceError != null,
                    label = { Text(if (isFa) "قیمت اصلی ($currency)" else "Regular Price ($currency)") },
                    supportingText = when {
                        validation.regularPriceError != null -> { { Text(validation.regularPriceError) } }
                        regularPreview != null -> { { Text(regularPreview) } }
                        else -> null
                    },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(WooRadius.control),
                    colors = editorFieldColors(),
                    modifier = m.testTag("product_regular_price_input"),
                )
            }
            val saleField: @Composable (Modifier) -> Unit = { m ->
                OutlinedTextField(
                    value = form.salePrice,
                    onValueChange = { onFormChange(form.copy(salePrice = it)) },
                    enabled = editable,
                    isError = validation.salePriceError != null,
                    label = { Text(if (isFa) "قیمت ویژه ($currency)" else "Sale Price ($currency)") },
                    supportingText = if (validation.salePriceError != null) {
                        { Text(validation.salePriceError) }
                    } else null,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(WooRadius.control),
                    colors = editorFieldColors(),
                    modifier = m.testTag("product_sale_price_input"),
                )
            }
            if (shouldStackPair(maxWidth, fontScale, 340f)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    regularField(Modifier.fillMaxWidth())
                    saleField(Modifier.fillMaxWidth())
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    regularField(Modifier.weight(1f))
                    saleField(Modifier.weight(1f))
                }
            }
        }

        if (validation.salePriceWarning != null) {
            Text(
                text = validation.salePriceWarning,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.tertiary,
            )
        }

        Text(
            text = if (isFa) "مبالغ دقیقاً به همان واحد اصلی فروشگاه ($currency) در ووکامرس ذخیره می‌شوند."
            else "Amounts are saved raw in the store currency ($currency) without conversion.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val fromField: @Composable (Modifier) -> Unit = { m ->
                OutlinedTextField(
                    value = form.saleFrom,
                    onValueChange = { onFormChange(form.copy(saleFrom = it)) },
                    enabled = editable,
                    isError = validation.saleDateError != null,
                    label = { Text(if (isFa) "شروع حراج (YYYY-MM-DD)" else "Sale From (YYYY-MM-DD)") },
                    singleLine = true,
                    shape = RoundedCornerShape(WooRadius.control),
                    colors = editorFieldColors(),
                    modifier = m.testTag("product_sale_from_input"),
                )
            }
            val toField: @Composable (Modifier) -> Unit = { m ->
                OutlinedTextField(
                    value = form.saleTo,
                    onValueChange = { onFormChange(form.copy(saleTo = it)) },
                    enabled = editable,
                    isError = validation.saleDateError != null,
                    label = { Text(if (isFa) "پایان حراج (YYYY-MM-DD)" else "Sale To (YYYY-MM-DD)") },
                    singleLine = true,
                    shape = RoundedCornerShape(WooRadius.control),
                    colors = editorFieldColors(),
                    modifier = m.testTag("product_sale_to_input"),
                )
            }
            if (shouldStackPair(maxWidth, fontScale, 340f)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    fromField(Modifier.fillMaxWidth())
                    toField(Modifier.fillMaxWidth())
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    fromField(Modifier.weight(1f))
                    toField(Modifier.weight(1f))
                }
            }
        }
        if (validation.saleDateError != null) {
            Text(
                text = validation.saleDateError,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun InventorySection(
    form: ProductEditorForm,
    validation: ProductFormValidation,
    editable: Boolean,
    isFa: Boolean,
    onFormChange: (ProductEditorForm) -> Unit,
) {
    val reducedMotion = rememberReducedMotion()
    EditorSectionSurface(
        title = if (isFa) "مدیریت موجودی" else "Inventory",
        icon = Icons.Outlined.Warehouse,
    ) {
        if (form.type == "variable") {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                shape = RoundedCornerShape(WooRadius.chip),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = if (isFa) {
                        "برای محصولات متغیر، می‌توانید موجودی را در سطح محصول یا برای هر متغیر به‌صورت جداگانه مدیریت کنید."
                    } else {
                        "For variable products, stock can be managed at the product level or per variation below."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(10.dp),
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (isFa) "مدیریت دقیق تعداد موجودی" else "Manage Stock Quantity",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = form.manageStock,
                enabled = editable,
                onCheckedChange = { onFormChange(form.copy(manageStock = it)) },
                modifier = Modifier.testTag("manage_stock_switch"),
            )
        }

        AnimatedVisibility(
            visible = form.manageStock,
            enter = fadeIn(tween(if (reducedMotion) 0 else WooMotion.FAST_MS)) + expandVertically(),
            exit = fadeOut(tween(if (reducedMotion) 0 else 120)) + shrinkVertically(),
        ) {
            OutlinedTextField(
                value = form.stockQty,
                onValueChange = { onFormChange(form.copy(stockQty = it)) },
                enabled = editable,
                isError = validation.stockQtyError != null,
                label = { Text(if (isFa) "تعداد موجودی" else "Stock Quantity") },
                supportingText = if (validation.stockQtyError != null) {
                    { Text(validation.stockQtyError) }
                } else null,
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = RoundedCornerShape(WooRadius.control),
                colors = editorFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("product_stock_qty_input"),
            )
        }

        Text(
            text = if (isFa) "وضعیت موجودی" else "Stock Status",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(listOf("instock", "outofstock", "onbackorder")) { _, s ->
                EditorChoiceChip(
                    label = localizeStockStatus(s, isFa),
                    selected = form.stockStatus == s,
                    enabled = editable,
                    onClick = { onFormChange(form.copy(stockStatus = s)) },
                    modifier = Modifier.testTag("product_stock_status_$s"),
                )
            }
        }

        Text(
            text = if (isFa) "سیاست پیش‌فروش (Backorders)" else "Backorders",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(listOf("no", "notify", "yes")) { _, b ->
                EditorChoiceChip(
                    label = localizeBackorders(b, isFa),
                    selected = form.backorders == b,
                    enabled = editable,
                    onClick = { onFormChange(form.copy(backorders = b)) },
                    modifier = Modifier.testTag("product_backorder_$b"),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoriesSection(
    title: String,
    categories: List<ProductCategory>,
    selectedIds: Set<Long>,
    editable: Boolean,
    isFa: Boolean,
    onToggle: (Long) -> Unit,
) {
    EditorSectionSurface(
        title = title,
        icon = Icons.Outlined.Category,
        trailing = if (selectedIds.isNotEmpty()) {
            {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(WooRadius.pill),
                ) {
                    SingleLineLabel(
                        text = if (isFa) {
                            "${PersianNumbers.formatDigits(selectedIds.size.toString(), true)} انتخاب‌شده"
                        } else {
                            "${selectedIds.size} selected"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
        } else null,
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            categories.forEach { cat ->
                EditorChoiceChip(
                    label = cat.name,
                    selected = cat.id in selectedIds,
                    enabled = editable,
                    onClick = { onToggle(cat.id) },
                    modifier = Modifier.testTag("editor_category_chip_${cat.id}"),
                )
            }
        }
    }
}

@Composable
private fun VariationsSection(
    variations: List<ProductVariation>,
    isLoading: Boolean,
    error: String?,
    deletingVariationId: Long?,
    currency: String,
    convertIrrToToman: Boolean,
    language: AppLanguage,
    isOnline: Boolean,
    canWrite: Boolean,
    isFa: Boolean,
    onAddVariation: () -> Unit,
    onRequestDeleteVariation: (ProductVariation) -> Unit,
    onRetry: () -> Unit,
) {
    val palette = rememberWooAnalyticsPalette()
    EditorSectionSurface(
        title = if (isFa) "متغیرها" else "Variations",
        icon = Icons.Outlined.Tune,
        trailing = if (isOnline && canWrite) {
            {
                TextButton(
                    onClick = onAddVariation,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("add_variation_button"),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    SingleLineLabel(if (isFa) "افزودن" else "Add")
                }
            }
        } else null,
    ) {
        when {
            isLoading -> {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("variations_loading"),
                )
            }
            !error.isNullOrBlank() -> {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(WooRadius.chip),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = error,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = onRetry,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { SingleLineLabel(if (isFa) "تلاش مجدد" else "Retry") }
                    }
                }
            }
        }

        if (!isLoading && variations.isEmpty() && error.isNullOrBlank()) {
            Text(
                text = if (isFa) "هنوز متغیری برای این محصول ثبت نشده است." else "No variations yet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("variations_empty_state"),
            )
        } else {
            variations.forEachIndexed { idx, v ->
                val priceRaw = v.price.ifBlank { v.regularPrice }
                val priceFormatted = if (priceRaw.isNotBlank()) {
                    CurrencyFormatter.formatRaw(priceRaw, currency, convertIrrToToman, language)
                } else null
                val stockColor = when (v.stockStatus.lowercase()) {
                    "instock" -> palette.positive
                    "onbackorder" -> palette.warning
                    else -> palette.negative
                }
                val isDeleting = deletingVariationId == v.id

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(WooRadius.control),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("variation_row_${v.id}"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = v.attributesSummary.ifBlank { "#${v.id}" },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = buildString {
                                    append("SKU: ${v.sku.ifBlank { "-" }}")
                                    append(" · ")
                                    append(localizeStockStatus(v.stockStatus, isFa))
                                    if (v.manageStock && v.stockQuantity != null) {
                                        append(" (${PersianNumbers.formatDigits(v.stockQuantity.toString(), isFa)})")
                                    }
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = stockColor,
                            )
                            if (priceFormatted != null) {
                                FormattedMoneyText(
                                    formatted = priceFormatted,
                                    amountStyle = MaterialTheme.typography.labelLarge,
                                    amountColor = MaterialTheme.colorScheme.onSurface,
                                    unitColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (isOnline && canWrite) {
                            IconButton(
                                onClick = { if (!isDeleting) onRequestDeleteVariation(v) },
                                enabled = !isDeleting,
                                modifier = Modifier.testTag("delete_variation_button_${v.id}"),
                            ) {
                                if (isDeleting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = if (isFa) "حذف متغیر" else "Delete variation",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                }
                if (idx < variations.lastIndex) {
                    Spacer(Modifier.height(4.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DescriptionsAndSpecsSection(
    form: ProductEditorForm,
    validation: ProductFormValidation,
    editable: Boolean,
    isFa: Boolean,
    onFormChange: (ProductEditorForm) -> Unit,
) {
    val fontScale = LocalDensity.current.fontScale
    val reducedMotion = rememberReducedMotion()
    EditorSectionSurface(
        title = if (isFa) "توضیحات و مشخصات فنی" else "Descriptions & Shipping",
        icon = Icons.Outlined.Description,
    ) {
        OutlinedTextField(
            value = form.shortDesc,
            onValueChange = { onFormChange(form.copy(shortDesc = it)) },
            enabled = editable,
            label = { Text(if (isFa) "توضیح کوتاه" else "Short Description") },
            minLines = 2,
            shape = RoundedCornerShape(WooRadius.control),
            colors = editorFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("product_short_desc_input"),
        )
        OutlinedTextField(
            value = form.desc,
            onValueChange = { onFormChange(form.copy(desc = it)) },
            enabled = editable,
            label = { Text(if (isFa) "توضیح کامل (پشتیبانی از HTML)" else "Full Description (HTML preserved)") },
            minLines = 3,
            shape = RoundedCornerShape(WooRadius.control),
            colors = editorFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("product_desc_input"),
        )

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val cols = dimensionFieldColumns(maxWidth, fontScale)
            when (cols) {
                4 -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(form.weight, { onFormChange(form.copy(weight = it)) }, enabled = editable, label = { Text(if (isFa) "وزن" else "Weight") }, singleLine = true, shape = RoundedCornerShape(WooRadius.control), colors = editorFieldColors(), modifier = Modifier.weight(1f))
                    OutlinedTextField(form.length, { onFormChange(form.copy(length = it)) }, enabled = editable, label = { Text(if (isFa) "طول" else "Length") }, singleLine = true, shape = RoundedCornerShape(WooRadius.control), colors = editorFieldColors(), modifier = Modifier.weight(1f))
                    OutlinedTextField(form.width, { onFormChange(form.copy(width = it)) }, enabled = editable, label = { Text(if (isFa) "عرض" else "Width") }, singleLine = true, shape = RoundedCornerShape(WooRadius.control), colors = editorFieldColors(), modifier = Modifier.weight(1f))
                    OutlinedTextField(form.height, { onFormChange(form.copy(height = it)) }, enabled = editable, label = { Text(if (isFa) "ارتفاع" else "Height") }, singleLine = true, shape = RoundedCornerShape(WooRadius.control), colors = editorFieldColors(), modifier = Modifier.weight(1f))
                }
                2 -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(form.weight, { onFormChange(form.copy(weight = it)) }, enabled = editable, label = { Text(if (isFa) "وزن" else "Weight") }, singleLine = true, shape = RoundedCornerShape(WooRadius.control), colors = editorFieldColors(), modifier = Modifier.weight(1f))
                        OutlinedTextField(form.length, { onFormChange(form.copy(length = it)) }, enabled = editable, label = { Text(if (isFa) "طول" else "Length") }, singleLine = true, shape = RoundedCornerShape(WooRadius.control), colors = editorFieldColors(), modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(form.width, { onFormChange(form.copy(width = it)) }, enabled = editable, label = { Text(if (isFa) "عرض" else "Width") }, singleLine = true, shape = RoundedCornerShape(WooRadius.control), colors = editorFieldColors(), modifier = Modifier.weight(1f))
                        OutlinedTextField(form.height, { onFormChange(form.copy(height = it)) }, enabled = editable, label = { Text(if (isFa) "ارتفاع" else "Height") }, singleLine = true, shape = RoundedCornerShape(WooRadius.control), colors = editorFieldColors(), modifier = Modifier.weight(1f))
                    }
                }
                else -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(form.weight, { onFormChange(form.copy(weight = it)) }, enabled = editable, label = { Text(if (isFa) "وزن" else "Weight") }, singleLine = true, shape = RoundedCornerShape(WooRadius.control), colors = editorFieldColors(), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(form.length, { onFormChange(form.copy(length = it)) }, enabled = editable, label = { Text(if (isFa) "طول" else "Length") }, singleLine = true, shape = RoundedCornerShape(WooRadius.control), colors = editorFieldColors(), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(form.width, { onFormChange(form.copy(width = it)) }, enabled = editable, label = { Text(if (isFa) "عرض" else "Width") }, singleLine = true, shape = RoundedCornerShape(WooRadius.control), colors = editorFieldColors(), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(form.height, { onFormChange(form.copy(height = it)) }, enabled = editable, label = { Text(if (isFa) "ارتفاع" else "Height") }, singleLine = true, shape = RoundedCornerShape(WooRadius.control), colors = editorFieldColors(), modifier = Modifier.fillMaxWidth())
                }
            }
        }

        AnimatedVisibility(
            visible = form.type == "external",
            enter = fadeIn(tween(if (reducedMotion) 0 else WooMotion.FAST_MS)) + expandVertically(),
            exit = fadeOut(tween(if (reducedMotion) 0 else 120)) + shrinkVertically(),
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                shape = RoundedCornerShape(WooRadius.control),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = form.externalUrl,
                        onValueChange = { onFormChange(form.copy(externalUrl = it)) },
                        enabled = editable,
                        isError = validation.externalUrlError != null,
                        label = { Text(if (isFa) "لینک خارجی" else "External URL") },
                        supportingText = if (validation.externalUrlError != null) {
                            { Text(validation.externalUrlError) }
                        } else null,
                        singleLine = true,
                        shape = RoundedCornerShape(WooRadius.control),
                        colors = editorFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("product_external_url_input"),
                    )
                    OutlinedTextField(
                        value = form.buttonText,
                        onValueChange = { onFormChange(form.copy(buttonText = it)) },
                        enabled = editable,
                        label = { Text(if (isFa) "متن دکمه خرید" else "Button Text") },
                        singleLine = true,
                        shape = RoundedCornerShape(WooRadius.control),
                        colors = editorFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("product_button_text_input"),
                    )
                }
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Checkbox(
                    checked = form.virtual,
                    enabled = editable,
                    onCheckedChange = { onFormChange(form.copy(virtual = it)) },
                )
                Text(if (isFa) "مجازی" else "Virtual", style = MaterialTheme.typography.bodySmall)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Checkbox(
                    checked = form.downloadable,
                    enabled = editable,
                    onCheckedChange = { onFormChange(form.copy(downloadable = it)) },
                )
                Text(if (isFa) "دانلودی" else "Downloadable", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun EditorLoadingSkeleton() {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = WooSpacing.screenHorizontal, vertical = WooSpacing.xs),
    ) {
        val isWide = maxWidth >= 820.dp
        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 1160.dp)
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.spacedBy(WooSpacing.sectionGap),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(WooSpacing.sectionGap),
                ) {
                    SkeletonBox(heightDp = 240)
                    SkeletonBox(heightDp = 220)
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(WooSpacing.sectionGap),
                ) {
                    SkeletonBox(heightDp = 210)
                    SkeletonBox(heightDp = 190)
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 1160.dp)
                    .align(Alignment.TopCenter),
                verticalArrangement = Arrangement.spacedBy(WooSpacing.sectionGap),
            ) {
                SkeletonBox(heightDp = 220)
                SkeletonBox(heightDp = 190)
                SkeletonBox(heightDp = 180)
            }
        }
    }
}
