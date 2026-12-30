package com.example.feature.coupons

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.AnimatedProportionBar
import com.example.core.designsystem.EmptyStateView
import com.example.core.designsystem.ErrorStateView
import com.example.core.designsystem.OfflineBanner
import com.example.core.designsystem.SingleLineLabel
import com.example.core.designsystem.SkeletonBox
import com.example.core.designsystem.WooCard
import com.example.core.designsystem.WooMotion
import com.example.core.designsystem.WooRadius
import com.example.core.designsystem.WooSpacing
import com.example.core.designsystem.rememberReducedMotion
import com.example.core.designsystem.rememberWooAnalyticsPalette
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.PersianNumbers
import com.example.core.security.UserSettings
import com.example.domain.model.Coupon
import com.example.domain.model.StoreConnection
import com.example.ui.ListUiState
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CouponsDirectoryContent(
    settings: UserSettings,
    store: StoreConnection?,
    state: ListUiState<Coupon>,
    isOnline: Boolean,
    isMutating: Boolean,
    today: LocalDate = LocalDate.now(),
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onCreateCoupon: () -> Unit,
    onEditCoupon: (Coupon) -> Unit,
    onDeleteCoupon: (Coupon) -> Unit,
) {
    val strings = LocalAppStrings.current
    val isFa = settings.language == AppLanguage.FA
    val canWrite = isOnline && store?.canWrite != false
    val currencyCode = store?.currencyCode?.takeIf { it.isNotBlank() } ?: "IRR"
    val totalCount = if (state.totalItems > 0) state.totalItems else state.items.size

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface,
                ),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = strings.moreCoupons,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (totalCount > 0) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                                shape = RoundedCornerShape(WooRadius.pill),
                                modifier = Modifier.testTag("coupons_total_badge"),
                            ) {
                                SingleLineLabel(
                                    text = PersianNumbers.formatDigits(totalCount.toString(), isFa),
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = if (isFa) "بازگشت" else "Back",
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onRefresh,
                        enabled = !state.isLoading && !isMutating,
                        modifier = Modifier.testTag("coupons_refresh_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = strings.retry,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            if (canWrite) {
                ExtendedFloatingActionButton(
                    onClick = onCreateCoupon,
                    icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                    text = { SingleLineLabel(if (isFa) "کد تخفیف جدید" else "New Coupon") },
                    modifier = Modifier.testTag("create_coupon_fab"),
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            val isWide = maxWidth >= 640.dp
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 1080.dp)
                    .align(Alignment.TopCenter)
                    .padding(horizontal = WooSpacing.screenHorizontal),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (!isOnline) {
                    OfflineBanner(lastSyncLabel = null, onRetry = onRefresh)
                } else if (store != null && !store.canWrite) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(WooRadius.control),
                        modifier = Modifier.fillMaxWidth().testTag("coupons_readonly_banner"),
                    ) {
                        Text(
                            text = if (isFa) "کلید API این فروشگاه فقط‌خواندنی است؛ امکان ایجاد، ویرایش یا حذف کد تخفیف وجود ندارد."
                            else "This store's API key is read-only. Creating, editing, or deleting coupons is disabled.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        )
                    }
                }

                when {
                    state.isLoading -> {
                        CouponsLoadingSkeleton(isWide = isWide)
                    }
                    state.error != null -> {
                        val err = state.error
                        ErrorStateView(
                            title = if (isFa) "خطا در دریافت کدهای تخفیف" else "Failed to load coupons",
                            message = err.message(settings.language),
                            hint = err.hint(settings.language),
                            onRetry = onRefresh,
                        )
                    }
                    state.items.isEmpty() -> {
                        EmptyStateView(
                            title = if (isFa) "کد تخفیفی ثبت نشده است" else "No coupons yet",
                            subtitle = if (isFa) "اولین کد تخفیف فروشگاه خود را ایجاد کنید." else "Create your first discount coupon.",
                            actionLabel = if (canWrite) (if (isFa) "ایجاد کد تخفیف" else "Create Coupon") else null,
                            onAction = if (canWrite) onCreateCoupon else null,
                        )
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("coupons_list"),
                            contentPadding = PaddingValues(top = 4.dp, bottom = 92.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (state.totalItems > state.items.size) {
                                item(key = "loaded_scope_notice") {
                                    Text(
                                        text = if (isFa) {
                                            "نمایش ${PersianNumbers.formatDigits(state.items.size.toString(), true)} کد از کل ${PersianNumbers.formatDigits(state.totalItems.toString(), true)} کد تخفیف."
                                        } else {
                                            "Showing ${state.items.size} of ${state.totalItems} coupons loaded."
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.testTag("coupons_scope_notice"),
                                    )
                                }
                            }
                            if (isWide) {
                                items(
                                    items = state.items.chunked(2),
                                    key = { row -> "row_" + row.joinToString("_") { it.id.toString() } },
                                ) { row ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        row.forEach { coupon ->
                                            RefinedCouponCard(
                                                coupon = coupon,
                                                currencyCode = currencyCode,
                                                canWrite = canWrite,
                                                isMutating = isMutating,
                                                isFa = isFa,
                                                today = today,
                                                onEdit = { onEditCoupon(coupon) },
                                                onDelete = { onDeleteCoupon(coupon) },
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                        if (row.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            } else {
                                items(state.items, key = { "coupon_${it.id}" }) { coupon ->
                                    RefinedCouponCard(
                                        coupon = coupon,
                                        currencyCode = currencyCode,
                                        canWrite = canWrite,
                                        isMutating = isMutating,
                                        isFa = isFa,
                                        today = today,
                                        onEdit = { onEditCoupon(coupon) },
                                        onDelete = { onDeleteCoupon(coupon) },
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RefinedCouponCard(
    coupon: Coupon,
    currencyCode: String,
    canWrite: Boolean,
    isMutating: Boolean,
    isFa: Boolean,
    today: LocalDate,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = rememberWooAnalyticsPalette()
    val strings = LocalAppStrings.current
    val reducedMotion = rememberReducedMotion()
    val (expiryState, expiryDate) = remember(coupon.dateExpires, today) {
        CouponsStateMath.classifyExpiry(coupon.dateExpires, today)
    }
    val progress = remember(coupon.usageCount, coupon.usageLimit) {
        CouponsStateMath.usageProgress(coupon.usageCount, coupon.usageLimit)
    }

    val typeLabel = when (coupon.discountType) {
        "percent" -> if (isFa) "${coupon.amount}٪ تخفیف" else "${coupon.amount}% off"
        "fixed_product" -> if (isFa) "${coupon.amount} $currencyCode · هر محصول" else "${coupon.amount} $currencyCode · product"
        else -> if (isFa) "${coupon.amount} $currencyCode · سبد خرید" else "${coupon.amount} $currencyCode · cart"
    }

    WooCard(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = if (reducedMotion) tween(0) else WooMotion.crispSpring())
            .testTag("coupon_card_${coupon.id}"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Top row: Code pill + discount value + actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ConfirmationNumber,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = coupon.code.uppercase(),
                                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Surface(
                            color = palette.positive.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(WooRadius.pill),
                        ) {
                            SingleLineLabel(
                                text = typeLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold,
                                color = palette.positive,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }

                    if (coupon.description.isNotBlank()) {
                        Text(
                            text = coupon.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (canWrite) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onEdit,
                            enabled = !isMutating,
                            modifier = Modifier.testTag("coupon_edit_button_${coupon.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = strings.edit,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        IconButton(
                            onClick = onDelete,
                            enabled = !isMutating,
                            modifier = Modifier.testTag("coupon_delete_button_${coupon.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = strings.delete,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            // Usage bar (when limit is set)
            if (progress != null) {
                AnimatedProportionBar(
                    fraction = progress,
                    color = if (progress >= 1f) palette.warning else MaterialTheme.colorScheme.primary,
                    height = 4.dp,
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))

            // Footer metadata: Usage, per-user limit, min/max spend, expiry
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                val limitText = coupon.usageLimit?.let { " / $it" } ?: ""
                Text(
                    text = if (isFa) "استفاده: ${PersianNumbers.formatDigits("${coupon.usageCount}$limitText", true)}"
                    else "Used: ${coupon.usageCount}$limitText",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium,
                )
                coupon.usageLimitPerUser?.let { perUser ->
                    Text(
                        text = if (isFa) "هر مشتری: ${PersianNumbers.formatDigits(perUser.toString(), true)}"
                        else "Per customer: $perUser",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (coupon.minimumAmount.isNotBlank()) {
                    Text(
                        text = if (isFa) "حداقل: ${coupon.minimumAmount} $currencyCode"
                        else "Min: ${coupon.minimumAmount} $currencyCode",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (coupon.maximumAmount.isNotBlank()) {
                    Text(
                        text = if (isFa) "حداکثر: ${coupon.maximumAmount} $currencyCode"
                        else "Max: ${coupon.maximumAmount} $currencyCode",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (expiryDate != null) {
                    val (expColor, expIcon, expLabel) = when (expiryState) {
                        CouponExpiryState.EXPIRED -> Triple(
                            MaterialTheme.colorScheme.error,
                            Icons.Outlined.EventBusy,
                            if (isFa) "منقضی ($expiryDate)" else "Expired ($expiryDate)",
                        )
                        CouponExpiryState.EXPIRING_SOON -> Triple(
                            palette.warning,
                            Icons.Outlined.Schedule,
                            if (isFa) "انقضا نزدیک ($expiryDate)" else "Expiring ($expiryDate)",
                        )
                        else -> Triple(
                            MaterialTheme.colorScheme.onSurfaceVariant,
                            Icons.Outlined.Schedule,
                            if (isFa) "انقضا: $expiryDate" else "Expires: $expiryDate",
                        )
                    }
                    Surface(
                        color = expColor.copy(alpha = 0.11f),
                        shape = RoundedCornerShape(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = expIcon,
                                contentDescription = null,
                                tint = expColor,
                                modifier = Modifier.size(12.dp),
                            )
                            SingleLineLabel(
                                text = expLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = expColor,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CouponsLoadingSkeleton(isWide: Boolean) {
    Column(
        modifier = Modifier.padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val count = if (isWide) 6 else 4
        repeat(count) {
            if (isWide && it % 2 == 1) return@repeat
            if (isWide) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SkeletonBox(heightDp = 112, modifier = Modifier.weight(1f))
                    SkeletonBox(heightDp = 112, modifier = Modifier.weight(1f))
                }
            } else {
                SkeletonBox(heightDp = 112)
            }
        }
    }
}
