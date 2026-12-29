package com.example.feature.coupons

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.common.AppResult
import com.example.core.designsystem.*
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.PersianNumbers
import com.example.domain.model.Coupon
import com.example.ui.WooAppViewModel
import com.example.ui.theme.CrimsonError
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CouponsScreen(
    viewModel: WooAppViewModel,
    onBack: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val store by viewModel.activeStore.collectAsStateWithLifecycle()
    val state by viewModel.couponsState.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val isFa = settings.language == AppLanguage.FA
    val scope = rememberCoroutineScope()

    var editingCoupon by remember { mutableStateOf<Coupon?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<Coupon?>(null) }

    LaunchedEffect(store?.id) { viewModel.loadCoupons() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.moreCoupons) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null)
                    }
                },
            )
        },
        floatingActionButton = {
            if (isOnline && store?.canWrite != false) {
                ExtendedFloatingActionButton(
                    onClick = { editingCoupon = null; showEditor = true },
                    icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                    text = { SingleLineLabel(if (isFa) "کد تخفیف جدید" else "New Coupon") },
                    modifier = Modifier.testTag("create_coupon_fab"),
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            Column(modifier = Modifier.fillMaxSize().widthIn(max = 900.dp).padding(horizontal = 16.dp)) {
            when {
                state.isLoading -> {
                    Spacer(Modifier.height(12.dp))
                    repeat(4) { SkeletonBox(heightDp = 88); Spacer(Modifier.height(10.dp)) }
                }
                state.error != null -> {
                    val err = state.error!!
                    ErrorStateView(
                        title = if (isFa) "خطا در دریافت کدهای تخفیف" else "Failed to load coupons",
                        message = err.message(settings.language),
                        hint = err.hint(settings.language),
                        onRetry = { viewModel.loadCoupons() },
                    )
                }
                state.items.isEmpty() -> {
                    EmptyStateView(
                        title = if (isFa) "کد تخفیفی ثبت نشده است" else "No coupons yet",
                        subtitle = if (isFa) "اولین کد تخفیف فروشگاه خود را ایجاد کنید." else "Create your first discount coupon.",
                    )
                }
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(top = 10.dp, bottom = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(state.items, key = { it.id }) { coupon ->
                            WooCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        AdaptiveChipFlowRow(horizontalSpacing = 8.dp, verticalSpacing = 4.dp) {
                                            Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(8.dp)) {
                                                SingleLineLabel(
                                                    text = coupon.code.uppercase(),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                                )
                                            }
                                            val typeText = when (coupon.discountType) {
                                                "percent" -> "${coupon.amount}%"
                                                "fixed_product" -> if (isFa) "${coupon.amount} (محصول)" else "${coupon.amount} (product)"
                                                else -> if (isFa) "${coupon.amount} (سبد)" else "${coupon.amount} (cart)"
                                            }
                                            Text(typeText, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                                        }
                                        if (coupon.description.isNotBlank()) {
                                            Text(coupon.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        val limitText = coupon.usageLimit?.let { " / $it" } ?: ""
                                        Text(
                                            text = if (isFa) "استفاده: ${PersianNumbers.formatDigits("${coupon.usageCount}$limitText", true)}"
                                            else "Used: ${coupon.usageCount}$limitText",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (isOnline && store?.canWrite != false) {
                                        Row {
                                            IconButton(onClick = { editingCoupon = coupon; showEditor = true }) {
                                                Icon(Icons.Outlined.Edit, contentDescription = strings.edit)
                                            }
                                            IconButton(onClick = { toDelete = coupon }) {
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
        }
        }
    }

    if (showEditor && store != null) {
        CouponEditorDialog(
            coupon = editingCoupon,
            isFa = isFa,
            onDismiss = { showEditor = false },
            onSave = { payload ->
                scope.launch {
                    when (val res = viewModel.container.repository.saveCoupon(store!!, editingCoupon?.id, payload)) {
                        is AppResult.Success -> {
                            showEditor = false
                            viewModel.emitMessage(if (isFa) "کد تخفیف ذخیره شد." else "Coupon saved.")
                            viewModel.loadCoupons()
                        }
                        is AppResult.Error -> viewModel.emitMessage(res.error.message(settings.language))
                    }
                }
            },
        )
    }

    toDelete?.let { coupon ->
        ConfirmActionDialog(
            title = if (isFa) "حذف کد تخفیف" else "Delete Coupon",
            message = if (isFa) "آیا کد ${coupon.code} حذف شود؟" else "Delete coupon ${coupon.code}?",
            confirmText = strings.delete,
            isDestructive = true,
            onConfirm = {
                val active = store ?: return@ConfirmActionDialog
                toDelete = null
                scope.launch {
                    when (val res = viewModel.container.repository.deleteCoupon(active, coupon.id)) {
                        is AppResult.Success -> viewModel.loadCoupons()
                        is AppResult.Error -> viewModel.emitMessage(res.error.message(settings.language))
                    }
                }
            },
            onDismiss = { toDelete = null },
        )
    }
}

@Composable
private fun CouponEditorDialog(
    coupon: Coupon?,
    isFa: Boolean,
    onDismiss: () -> Unit,
    onSave: (Map<String, Any?>) -> Unit,
) {
    var code by remember { mutableStateOf(coupon?.code.orEmpty()) }
    var amount by remember { mutableStateOf(coupon?.amount.orEmpty()) }
    var type by remember { mutableStateOf(coupon?.discountType ?: "percent") }
    var desc by remember { mutableStateOf(coupon?.description.orEmpty()) }
    var expiry by remember { mutableStateOf(coupon?.dateExpires?.take(10).orEmpty()) }
    var usageLimit by remember { mutableStateOf(coupon?.usageLimit?.toString().orEmpty()) }
    var perUserLimit by remember { mutableStateOf(coupon?.usageLimitPerUser?.toString().orEmpty()) }
    var minAmount by remember { mutableStateOf(coupon?.minimumAmount.orEmpty()) }
    var maxAmount by remember { mutableStateOf(coupon?.maximumAmount.orEmpty()) }

    val fontScale = LocalDensity.current.fontScale
    ResponsiveFormDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (coupon == null) (if (isFa) "کد تخفیف جدید" else "New Coupon") else (if (isFa) "ویرایش کد تخفیف" else "Edit Coupon"),
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            OutlinedTextField(code, { code = it }, label = { Text(if (isFa) "کد تخفیف" else "Coupon Code") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            AdaptiveChipFlowRow(horizontalSpacing = 6.dp, verticalSpacing = 4.dp) {
                listOf(
                    "percent" to (if (isFa) "درصدی" else "Percent"),
                    "fixed_cart" to (if (isFa) "سبد" else "Cart"),
                    "fixed_product" to (if (isFa) "محصول" else "Product"),
                ).forEach { (k, label) ->
                    FilterChip(selected = type == k, onClick = { type = k }, label = { SingleLineLabel(label) })
                }
            }
            OutlinedTextField(amount, { amount = it }, label = { Text(if (isFa) "مقدار تخفیف" else "Amount") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(desc, { desc = it }, label = { Text(if (isFa) "توضیحات" else "Description") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(expiry, { expiry = it }, label = { Text(if (isFa) "انقضا (YYYY-MM-DD)" else "Expiry (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                if (shouldStackPair(maxWidth, fontScale, 320f)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(usageLimit, { usageLimit = it }, label = { Text(if (isFa) "محدودیت کل" else "Usage Limit") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(perUserLimit, { perUserLimit = it }, label = { Text(if (isFa) "هر مشتری" else "Per User") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(usageLimit, { usageLimit = it }, label = { Text(if (isFa) "محدودیت کل" else "Usage Limit") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(perUserLimit, { perUserLimit = it }, label = { Text(if (isFa) "هر مشتری" else "Per User") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    }
                }
            }
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                if (shouldStackPair(maxWidth, fontScale, 320f)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(minAmount, { minAmount = it }, label = { Text(if (isFa) "حداقل خرید" else "Min Spend") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(maxAmount, { maxAmount = it }, label = { Text(if (isFa) "حداکثر خرید" else "Max Spend") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(minAmount, { minAmount = it }, label = { Text(if (isFa) "حداقل خرید" else "Min Spend") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(maxAmount, { maxAmount = it }, label = { Text(if (isFa) "حداکثر خرید" else "Max Spend") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    }
                }
            }
        },
        confirmButton = { btnModifier ->
            Button(
                onClick = {
                    if (code.isBlank() || amount.isBlank()) return@Button
                    val payload = mutableMapOf<String, Any?>(
                        "code" to code.trim(),
                        "discount_type" to type,
                        "amount" to amount.trim(),
                        "description" to desc.trim(),
                    )
                    if (expiry.isNotBlank()) payload["date_expires"] = expiry.trim()
                    usageLimit.toIntOrNull()?.let { payload["usage_limit"] = it }
                    perUserLimit.toIntOrNull()?.let { payload["usage_limit_per_user"] = it }
                    if (minAmount.isNotBlank()) payload["minimum_amount"] = minAmount.trim()
                    if (maxAmount.isNotBlank()) payload["maximum_amount"] = maxAmount.trim()
                    onSave(payload)
                },
                modifier = btnModifier,
            ) { SingleLineLabel(if (isFa) "ذخیره" else "Save") }
        },
        dismissButton = { btnModifier ->
            TextButton(onClick = onDismiss, modifier = btnModifier) {
                SingleLineLabel(if (isFa) "انصراف" else "Cancel")
            }
        },
    )
}
