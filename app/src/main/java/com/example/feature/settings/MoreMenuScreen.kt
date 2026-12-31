package com.example.feature.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.RateReview
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.SingleLineLabel
import com.example.core.designsystem.StoreFaviconAvatar
import com.example.core.designsystem.WooCard
import com.example.core.designsystem.WooRadius
import com.example.core.designsystem.WooSpacing
import com.example.core.designsystem.rememberWooAnalyticsPalette
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalAppStrings
import com.example.domain.model.ApiPermission
import com.example.domain.model.StoreConnection
import com.example.ui.WooAppViewModel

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
    val store by viewModel.activeStore.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    MoreMenuContent(
        language = settings.language,
        activeStore = store,
        onOpenReports = onOpenReports,
        onOpenInventory = onOpenInventory,
        onOpenCoupons = onOpenCoupons,
        onOpenCategories = onOpenCategories,
        onOpenReviews = onOpenReviews,
        onOpenStores = onOpenStores,
        onOpenSettings = onOpenSettings,
        onOpenAbout = onOpenAbout,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MoreMenuContent(
    language: AppLanguage,
    activeStore: StoreConnection?,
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
    val palette = rememberWooAnalyticsPalette()
    val isFa = language == AppLanguage.FA

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 820.dp),
            contentPadding = PaddingValues(
                horizontal = WooSpacing.screenHorizontal,
                vertical = WooSpacing.lg,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "more_header") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = strings.navMore,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    activeStore?.let { active ->
                        WooCard(
                            onClick = onOpenStores,
                            modifier = Modifier.testTag("more_active_store_card"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                StoreFaviconAvatar(
                                    faviconUrl = active.faviconUrl,
                                    contentDescription = active.name,
                                    size = 46.dp,
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = active.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = active.baseUrl,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        val isRw = active.permission == ApiPermission.READ_WRITE
                                        Surface(
                                            color = if (isRw) {
                                                palette.positive.copy(alpha = 0.12f)
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant
                                            },
                                            shape = RoundedCornerShape(6.dp),
                                        ) {
                                            SingleLineLabel(
                                                text = if (isRw) {
                                                    if (isFa) "خواندن و نوشتن" else "Read / Write"
                                                } else {
                                                    if (isFa) "فقط خواندنی" else "Read Only"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Medium,
                                                color = if (isRw) palette.positive else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                            )
                                        }
                                        if (active.currencyCode.isNotBlank()) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                                                shape = RoundedCornerShape(6.dp),
                                            ) {
                                                SingleLineLabel(
                                                    text = active.currencyCode,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                    contentDescription = if (isFa) "مدیریت فروشگاه‌ها" else "Manage stores",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            item(key = "section_commerce") {
                MoreSectionLabel(if (isFa) "ابزارهای فروشگاه" else "Commerce Tools")
                Spacer(Modifier.height(6.dp))
                WooCard {
                    Column {
                        MoreMenuRow(
                            icon = Icons.Outlined.BarChart,
                            iconTint = MaterialTheme.colorScheme.primary,
                            title = strings.moreReports,
                            subtitle = if (isFa) "تحلیل فروش و خروجی CSV" else "Analytics & CSV export",
                            onClick = onOpenReports,
                            testTag = "more_reports_item",
                        )
                        MenuRowDivider()
                        MoreMenuRow(
                            icon = Icons.Outlined.QrCodeScanner,
                            iconTint = palette.positive,
                            title = strings.moreInventory,
                            subtitle = if (isFa) "موجودی، SKU و اسکن بارکد" else "Stock levels & barcode scan",
                            onClick = onOpenInventory,
                            testTag = "more_inventory_item",
                        )
                        MenuRowDivider()
                        MoreMenuRow(
                            icon = Icons.Outlined.LocalOffer,
                            iconTint = palette.warning,
                            title = strings.moreCoupons,
                            subtitle = if (isFa) "مدیریت کدهای تخفیف" else "Manage discount codes",
                            onClick = onOpenCoupons,
                            testTag = "more_coupons_item",
                        )
                        MenuRowDivider()
                        MoreMenuRow(
                            icon = Icons.Outlined.Category,
                            iconTint = MaterialTheme.colorScheme.tertiary,
                            title = strings.moreCategories,
                            subtitle = if (isFa) "افزودن و حذف دسته‌بندی‌ها" else "Add and remove categories",
                            onClick = onOpenCategories,
                            testTag = "more_categories_item",
                        )
                        MenuRowDivider()
                        MoreMenuRow(
                            icon = Icons.Outlined.RateReview,
                            iconTint = MaterialTheme.colorScheme.primary,
                            title = strings.moreReviews,
                            subtitle = if (isFa) "تأیید و مدیریت دیدگاه‌ها" else "Approve & moderate reviews",
                            onClick = onOpenReviews,
                            testTag = "more_reviews_item",
                        )
                    }
                }
            }

            item(key = "section_admin") {
                MoreSectionLabel(if (isFa) "مدیریت و تنظیمات" else "Administration")
                Spacer(Modifier.height(6.dp))
                WooCard {
                    Column {
                        MoreMenuRow(
                            icon = Icons.Outlined.Storefront,
                            iconTint = MaterialTheme.colorScheme.primary,
                            title = strings.moreStores,
                            subtitle = if (isFa) "افزودن، ویرایش یا تغییر فروشگاه" else "Switch or manage stores",
                            onClick = onOpenStores,
                            testTag = "more_stores_item",
                        )
                        MenuRowDivider()
                        MoreMenuRow(
                            icon = Icons.Outlined.Settings,
                            iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                            title = strings.moreSettings,
                            subtitle = if (isFa) "زبان، تقویم، ارز، امنیت و اعلان‌ها" else "Language, calendar, lock & alerts",
                            onClick = onOpenSettings,
                            testTag = "more_settings_item",
                        )
                        MenuRowDivider()
                        MoreMenuRow(
                            icon = Icons.Outlined.Info,
                            iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                            title = strings.moreAbout,
                            subtitle = if (isFa) "وضعیت سیستم و نسخه برنامه" else "System status & app info",
                            onClick = onOpenAbout,
                            testTag = "more_about_item",
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MoreSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

@Composable
private fun MenuRowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 64.dp, end = 16.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
    )
}

@Composable
private fun MoreMenuRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        onClick = onClick,
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(WooRadius.chip))
                    .background(iconTint.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
