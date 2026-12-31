package com.example.feature.reviews

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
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
import com.example.domain.model.ProductReview
import com.example.domain.model.StoreConnection
import com.example.ui.ListUiState
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewsContent(
    store: StoreConnection?,
    state: ListUiState<ProductReview>,
    language: AppLanguage,
    calendarType: CalendarType,
    isOnline: Boolean,
    isMutating: Boolean,
    mutatingReviewId: Long?,
    onBack: () -> Unit,
    onSelectFilter: (String) -> Unit,
    onRefresh: () -> Unit,
    onModerateClick: (ProductReview, String) -> Unit,
    onDeleteClick: (ProductReview) -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    val palette = rememberWooAnalyticsPalette()
    val colorScheme = MaterialTheme.colorScheme
    val isFa = language == AppLanguage.FA
    val canMutate = isOnline && store?.canWrite != false && store != null
    val activeFilter = ReviewsStateMath.normalizeFilter(state.statusFilter)
    val storeZone = store?.timezone?.takeIf { it.isNotBlank() }?.let {
        runCatching { ZoneId.of(it) }.getOrNull()
    } ?: ZoneId.systemDefault()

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
                            text = strings.moreReviews,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.semantics { heading() },
                        )
                        if (state.items.isNotEmpty() || state.lastUpdatedAt > 0L) {
                            Surface(
                                color = colorScheme.primaryContainer,
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.testTag("reviews_count_badge"),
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
                        modifier = Modifier.testTag("reviews_back_button"),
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
                        modifier = Modifier.testTag("reviews_refresh_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = if (isFa) "بروزرسانی" else "Refresh",
                        )
                    }
                },
            )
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
                            .testTag("reviews_list"),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 10.dp,
                            bottom = 28.dp,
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
                                        .testTag("reviews_readonly_banner"),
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
                                                "دسترسی فروشگاه فقط‌خواندنی است؛ تأیید، تعلیق یا حذف دیدگاه‌ها غیرفعال است."
                                            } else {
                                                "Read-only store access; moderating and deleting reviews is disabled."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }

                        // Filter Chips + Metadata
                        item(span = { GridItemSpan(maxLineSpan) }, key = "reviews_filters") {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                AdaptiveChipFlowRow {
                                    listOf(
                                        "any" to strings.all,
                                        "approved" to (if (isFa) "تأییدشده" else "Approved"),
                                        "hold" to (if (isFa) "در انتظار" else "Hold"),
                                    ).forEach { (key, label) ->
                                        FilterChip(
                                            selected = activeFilter == key,
                                            onClick = { onSelectFilter(key) },
                                            label = { SingleLineLabel(label) },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("reviews_filter_$key"),
                                        )
                                    }
                                }
                                if (state.lastUpdatedAt > 0L || state.items.isNotEmpty()) {
                                    val updatedPart = if (state.lastUpdatedAt > 0L) {
                                        val ts = JalaliCalendar.formatTimestamp(
                                            epochMillis = state.lastUpdatedAt,
                                            calendarType = calendarType,
                                            language = language,
                                        )
                                        if (isFa) "آخرین بروزرسانی: $ts" else "Updated: $ts"
                                    } else ""
                                    val scopePart = if (isFa) {
                                        "حداکثر ${PersianNumbers.formatDigits(ReviewsStateMath.LOADED_PAGE_LIMIT.toString(), true)} دیدگاه اخیر در هر درخواست"
                                    } else {
                                        "Up to ${ReviewsStateMath.LOADED_PAGE_LIMIT} recent reviews loaded per filter"
                                    }
                                    Text(
                                        text = listOf(scopePart, updatedPart).filter { it.isNotBlank() }.joinToString(" • "),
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
                                items(4, key = { "rev_skeleton_$it" }) {
                                    SkeletonBox(heightDp = 128)
                                }
                            }
                            state.error != null && state.items.isEmpty() -> {
                                item(span = { GridItemSpan(maxLineSpan) }, key = "reviews_error") {
                                    val err = state.error
                                    ErrorStateView(
                                        title = if (isFa) "خطا در بارگذاری دیدگاه‌ها" else "Failed to load reviews",
                                        message = err.message(language),
                                        hint = err.hint(language),
                                        onRetry = onRefresh,
                                        modifier = Modifier.testTag("reviews_error_state"),
                                    )
                                }
                            }
                            state.items.isEmpty() -> {
                                item(span = { GridItemSpan(maxLineSpan) }, key = "reviews_empty") {
                                    val isFiltered = activeFilter != "any"
                                    EmptyStateView(
                                        title = if (isFiltered) {
                                            if (isFa) "دیدگاهی با این فیلتر یافت نشد" else "No matching reviews"
                                        } else {
                                            if (isFa) "دیدگاهی یافت نشد" else "No reviews found"
                                        },
                                        subtitle = if (isFiltered) {
                                            if (isFa) "برای مشاهده همه دیدگاه‌ها، فیلتر را پاک کنید." else "Clear the status filter to see all loaded reviews."
                                        } else {
                                            if (isFa) "نظرات ثبت‌شده برای محصولات اینجا نمایش داده می‌شوند." else "Product reviews submitted by customers will appear here."
                                        },
                                        actionLabel = if (isFiltered) {
                                            if (isFa) "نمایش همه" else "Show all"
                                        } else null,
                                        onAction = if (isFiltered) {
                                            { onSelectFilter("any") }
                                        } else null,
                                        showIllustration = false,
                                        modifier = Modifier.testTag("reviews_empty_state"),
                                    )
                                }
                            }
                            else -> {
                                if (state.error != null) {
                                    item(span = { GridItemSpan(maxLineSpan) }, key = "reviews_partial_error") {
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

                                items(state.items, key = { it.id }) { review ->
                                    ReviewItemCard(
                                        review = review,
                                        language = language,
                                        calendarType = calendarType,
                                        storeZone = storeZone,
                                        palette = palette,
                                        canMutate = canMutate,
                                        isBusyGlobal = isMutating,
                                        isBusyThis = isMutating && mutatingReviewId == review.id,
                                        onModerateClick = { targetStatus -> onModerateClick(review, targetStatus) },
                                        onDeleteClick = { onDeleteClick(review) },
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
private fun ReviewItemCard(
    review: ProductReview,
    language: AppLanguage,
    calendarType: CalendarType,
    storeZone: ZoneId,
    palette: WooAnalyticsPalette,
    canMutate: Boolean,
    isBusyGlobal: Boolean,
    isBusyThis: Boolean,
    onModerateClick: (String) -> Unit,
    onDeleteClick: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val colorScheme = MaterialTheme.colorScheme
    val isFa = language == AppLanguage.FA
    val statusColor = reviewStatusColor(ReviewsStateMath.statusTone(review.status), palette, colorScheme)
    val initial = review.reviewer.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    val dateLabel = if (review.dateCreated.isNotBlank()) {
        JalaliCalendar.formatDateTime(
            isoString = review.dateCreated,
            zoneId = storeZone,
            calendarType = calendarType,
            language = language,
        )
    } else ""

    WooCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("review_card_${review.id}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Reviewer + Status
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = initial,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onPrimaryContainer,
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = review.reviewer.ifBlank { if (isFa) "کاربر" else "Customer" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (dateLabel.isNotBlank()) {
                        Text(
                            text = dateLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum",
                            ),
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Surface(
                    color = statusColor.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.testTag("review_status_badge_${review.id}"),
                ) {
                    SingleLineLabel(
                        text = ReviewsStateMath.statusLabel(review.status, isFa),
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            // Product badge + Accessible Star Rating
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = review.productName.ifBlank { if (isFa) "محصول" else "Product" },
                    style = MaterialTheme.typography.labelMedium,
                    color = colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                AccessibleRatingStars(
                    rating = review.rating,
                    isFa = isFa,
                    starColor = palette.warning,
                )
            }

            // Review Body (untruncated up to comfortable reading height)
            if (review.review.isNotBlank()) {
                Text(
                    text = review.review,
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurface,
                )
            }

            if (canMutate) {
                HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.5f))
                val nextStatus = ReviewsStateMath.nextModerationStatus(review.status)
                AdaptiveChipFlowRow {
                    if (nextStatus == "approved") {
                        FilledTonalButton(
                            onClick = { onModerateClick("approved") },
                            enabled = !isBusyGlobal,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("review_approve_button_${review.id}"),
                        ) {
                            if (isBusyThis) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                )
                                Spacer(Modifier.width(6.dp))
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircleOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                            }
                            SingleLineLabel(if (isFa) "تأیید" else "Approve")
                        }
                    } else {
                        OutlinedButton(
                            onClick = { onModerateClick("hold") },
                            enabled = !isBusyGlobal,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("review_hold_button_${review.id}"),
                        ) {
                            if (isBusyThis) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                )
                                Spacer(Modifier.width(6.dp))
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.PauseCircleOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                            }
                            SingleLineLabel(if (isFa) "لغو تأیید" else "Hold")
                        }
                    }

                    TextButton(
                        onClick = onDeleteClick,
                        enabled = !isBusyGlobal,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("review_delete_button_${review.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = null,
                            tint = if (!isBusyGlobal) colorScheme.error else colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        SingleLineLabel(
                            text = strings.delete,
                            color = if (!isBusyGlobal) colorScheme.error else colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AccessibleRatingStars(
    rating: Int,
    isFa: Boolean,
    starColor: Color,
) {
    val safeRating = ReviewsStateMath.clampRating(rating)
    val description = ReviewsStateMath.ratingContentDescription(safeRating, isFa)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.semantics(mergeDescendants = true) {
            contentDescription = description
        },
    ) {
        repeat(5) { idx ->
            Icon(
                imageVector = if (idx < safeRating) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                contentDescription = null,
                tint = if (idx < safeRating) starColor else MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.size(15.dp),
            )
        }
        Spacer(Modifier.width(3.dp))
        Text(
            text = PersianNumbers.formatDigits(safeRating.toString(), isFa),
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
fun ReviewDeleteDialog(
    review: ProductReview,
    isFa: Boolean,
    isDeleting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val reviewerName = review.reviewer.ifBlank { if (isFa) "کاربر" else "Customer" }

    ResponsiveFormDialog(
        onDismissRequest = {
            if (!isDeleting) onDismiss()
        },
        title = {
            Text(
                text = if (isFa) "حذف دیدگاه" else "Delete Review",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.error,
            )
        },
        text = {
            Text(
                text = if (isFa) {
                    "آیا از حذف دائمی دیدگاه ثبت‌شده توسط «$reviewerName» اطمینان دارید؟"
                } else {
                    "Are you sure you want to permanently delete the review by \"$reviewerName\"?"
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
                    if (review.productName.isNotBlank()) {
                        Text(
                            text = if (isFa) "محصول: ${review.productName}" else "Product: ${review.productName}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    if (review.review.isNotBlank()) {
                        Text(
                            text = review.review,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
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
                modifier = btnMod.testTag("review_confirm_delete_button"),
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
                modifier = btnMod.testTag("review_cancel_delete_button"),
            ) {
                SingleLineLabel(strings.cancel)
            }
        },
    )
}

private fun reviewStatusColor(
    tone: ReviewStatusTone,
    palette: WooAnalyticsPalette,
    colorScheme: ColorScheme,
): Color = when (tone) {
    ReviewStatusTone.APPROVED -> palette.positive
    ReviewStatusTone.HOLD -> palette.warning
    ReviewStatusTone.NEGATIVE -> colorScheme.error
    ReviewStatusTone.UNKNOWN -> colorScheme.onSurfaceVariant
}
