package com.example.feature.orders

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.designsystem.AdaptiveKeyValueRow
import com.example.core.designsystem.FormattedMoneyText
import com.example.core.designsystem.SingleLineLabel
import com.example.core.designsystem.WooMotion
import com.example.core.designsystem.WooRadius
import com.example.core.designsystem.WooSpacing
import com.example.core.designsystem.rememberReducedMotion
import com.example.core.designsystem.rememberWooAnalyticsPalette
import com.example.core.designsystem.shouldStackRow
import com.example.core.localization.AppStrings
import com.example.core.localization.PersianNumbers
import com.example.domain.model.Order
import com.example.domain.model.OrderLineItem
import java.math.BigDecimal

/**
 * Unified commerce ledger combining Purchased Products and Financial Summary into a single
 * receipt-inspired surface to avoid stacked identical Material cards.
 */
@Composable
internal fun OrderDetailLedgerCard(
    order: Order,
    isFa: Boolean,
    strings: AppStrings,
    money: (BigDecimal) -> String,
) {
    val palette = rememberWooAnalyticsPalette()
    val reducedMotion = rememberReducedMotion()
    val fontScale = LocalDensity.current.fontScale
    val totalUnits = remember(order.lineItems) { order.lineItems.sumOf { it.quantity } }
    var showRefundList by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(WooRadius.card),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = if (reducedMotion) tween(0) else WooMotion.crispSpring(),
            )
            .testTag("order_detail_ledger_card"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Top half: Purchased products
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(WooSpacing.cardPadding),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SectionTitleRow(
                    title = if (isFa) "اقلام سفارش" else "Line Items",
                    icon = Icons.Outlined.Inventory2,
                    trailing = {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(WooRadius.pill),
                        ) {
                            SingleLineLabel(
                                text = if (isFa) {
                                    "${PersianNumbers.formatDigits(totalUnits.toString(), true)} عدد"
                                } else {
                                    "$totalUnits pcs"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                            )
                        }
                    },
                )

                if (order.lineItems.isEmpty()) {
                    Text(
                        text = if (isFa) "قلم کالایی برای این سفارش ثبت نشده است." else "No line items found for this order.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    order.lineItems.forEachIndexed { idx, line ->
                        OrderLedgerLineItemRow(
                            line = line,
                            isFa = isFa,
                            fontScale = fontScale,
                            money = money,
                        )
                        if (idx < order.lineItems.lastIndex) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                            )
                        }
                    }
                }
            }

            // Hairline separator between line items and financial audit band
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Bottom band: Tinted financial summary & grand total
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f))
                    .padding(WooSpacing.cardPadding),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = if (isFa) "خلاصه مالی" else "Financial Summary",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                OrderAuditMoneyRow(
                    label = if (isFa) "جمع جزء" else "Subtotal",
                    value = money(order.subtotal),
                )
                OrderAuditMoneyRow(
                    label = strings.discount,
                    value = if (order.discountTotal > BigDecimal.ZERO) {
                        "-${money(order.discountTotal)}"
                    } else {
                        money(order.discountTotal)
                    },
                    valueColor = if (order.discountTotal > BigDecimal.ZERO) {
                        palette.warning
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                OrderAuditMoneyRow(
                    label = strings.shipping,
                    value = money(order.shippingTotal),
                    valueColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OrderAuditMoneyRow(
                    label = strings.tax,
                    value = money(order.totalTax),
                    valueColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (order.totalRefunded > BigDecimal.ZERO) {
                    OrderAuditMoneyRow(
                        label = strings.refunds,
                        value = "-${money(order.totalRefunded)}",
                        valueColor = palette.negative,
                    )
                }

                if (order.refunds.isNotEmpty()) {
                    val refundStateDesc = if (showRefundList) {
                        if (isFa) "باز" else "Expanded"
                    } else {
                        if (isFa) "بسته" else "Collapsed"
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(WooRadius.chip))
                            .clickable { showRefundList = !showRefundList }
                            .semantics { stateDescription = refundStateDesc }
                            .padding(horizontal = 4.dp)
                            .testTag("order_refunds_toggle"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = if (isFa) {
                                "جزئیات ${PersianNumbers.formatDigits(order.refunds.size.toString(), true)} بازپرداخت"
                            } else {
                                "${order.refunds.size} refund record(s)"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.negative,
                        )
                        Icon(
                            imageVector = if (showRefundList) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            contentDescription = null,
                            tint = palette.negative,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    AnimatedVisibility(
                        visible = showRefundList,
                        enter = fadeIn(tween(if (reducedMotion) 0 else WooMotion.FAST_MS)) + expandVertically(),
                        exit = fadeOut(tween(if (reducedMotion) 0 else 120)) + shrinkVertically(),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            order.refunds.forEach { refund ->
                                Surface(
                                    color = palette.negative.copy(alpha = 0.08f),
                                    shape = RoundedCornerShape(WooRadius.chip),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = refund.reason.ifBlank { if (isFa) "بازپرداخت" else "Refund" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = money(refund.total.abs()),
                                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                            fontWeight = FontWeight.SemiBold,
                                            color = palette.negative,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val stack = shouldStackRow(maxWidth, fontScale, 280f)
                    if (stack) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = if (isFa) "مبلغ نهایی" else "Grand Total",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            FormattedMoneyText(
                                formatted = money(order.total),
                                amountStyle = MaterialTheme.typography.titleLarge,
                                amountColor = MaterialTheme.colorScheme.primary,
                                unitColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (isFa) "مبلغ نهایی" else "Grand Total",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(8.dp))
                            FormattedMoneyText(
                                formatted = money(order.total),
                                amountStyle = MaterialTheme.typography.titleLarge,
                                amountColor = MaterialTheme.colorScheme.primary,
                                unitColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OrderLedgerLineItemRow(
    line: OrderLineItem,
    isFa: Boolean,
    fontScale: Float,
    money: (BigDecimal) -> String,
) {
    val priceText = money(line.total)
    val qtyText = "${if (isFa) "تعداد" else "Qty"} ${PersianNumbers.formatDigits(line.quantity.toString(), isFa)}"
    val unitPriceText = if (line.price > BigDecimal.ZERO) money(line.price) else null

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val stackPrice = shouldStackRow(maxWidth, fontScale, 320f)
        val thumbnail: @Composable () -> Unit = {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(WooRadius.chip))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Inventory2,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.size(20.dp),
                )
                if (line.imageUrl.isNotBlank()) {
                    AsyncImage(
                        model = line.imageUrl,
                        contentDescription = line.name,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                }
            }
        }
        val details: @Composable (Modifier) -> Unit = { m ->
            Column(modifier = m, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = line.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (unitPriceText != null) "$qtyText × $unitPriceText" else qtyText,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (line.variationId > 0L) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(6.dp),
                        ) {
                            SingleLineLabel(
                                text = if (isFa) {
                                    "متغیر #${PersianNumbers.formatDigits(line.variationId.toString(), true)}"
                                } else {
                                    "Var #${line.variationId}"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                    }
                    if (line.sku.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(6.dp),
                        ) {
                            SingleLineLabel(
                                text = "SKU: ${line.sku}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
            }
        }

        if (stackPrice) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    thumbnail()
                    details(Modifier.weight(1f))
                }
                FormattedMoneyText(
                    formatted = priceText,
                    amountStyle = MaterialTheme.typography.titleSmall,
                    amountColor = MaterialTheme.colorScheme.onSurface,
                    unitColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 60.dp),
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                thumbnail()
                details(Modifier.weight(1f))
                FormattedMoneyText(
                    formatted = priceText,
                    amountStyle = MaterialTheme.typography.titleSmall,
                    amountColor = MaterialTheme.colorScheme.onSurface,
                    unitColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun OrderAuditMoneyRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    AdaptiveKeyValueRow(
        label = label,
        value = value,
        labelStyle = MaterialTheme.typography.bodyMedium,
        valueStyle = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        valueColor = valueColor,
        valueFontWeight = FontWeight.SemiBold,
        minEffectiveWidthDp = 280f,
    )
}
