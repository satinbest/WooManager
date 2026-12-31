package com.example.feature.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.ConfirmActionDialog
import com.example.core.designsystem.EmptyStateView
import com.example.core.designsystem.SingleLineLabel
import com.example.core.designsystem.StoreFaviconAvatar
import com.example.core.designsystem.WooMotion
import com.example.core.designsystem.WooRadius
import com.example.core.designsystem.WooSpacing
import com.example.core.designsystem.rememberReducedMotion
import com.example.core.designsystem.rememberWooAnalyticsPalette
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.PersianNumbers
import com.example.domain.model.ApiPermission
import com.example.domain.model.StoreConnection
import com.example.ui.WooAppViewModel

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
    var storeToDelete by remember { mutableStateOf<StoreConnection?>(null) }

    // Dismiss stale delete dialog automatically if the target store disappears from live state.
    LaunchedEffect(stores) {
        val reconciled = SettingsMath.reconcilePendingStore(storeToDelete, stores)
        if (storeToDelete != null && reconciled == null) {
            storeToDelete = null
        } else if (reconciled != null && reconciled != storeToDelete) {
            storeToDelete = reconciled
        }
    }

    ManageStoresContent(
        language = settings.language,
        stores = stores,
        activeStoreId = activeStore?.id,
        onBack = onBack,
        onSelectStore = { st -> viewModel.selectActiveStore(st.id) },
        onAddStore = {
            viewModel.beginEditStore(null)
            onAddStore()
        },
        onEditStore = { st ->
            viewModel.beginEditStore(st)
            onEditStore()
        },
        onOpenHealth = onOpenHealth,
        onRequestDeleteStore = { st -> storeToDelete = st },
        onRequestLogoutAll = { showLogoutConfirm = true },
    )

    if (showLogoutConfirm) {
        val countStr = PersianNumbers.formatDigits(stores.size.toString(), isFa)
        ConfirmActionDialog(
            title = if (isFa) "خروج از همه فروشگاه‌ها" else "Sign Out of All Stores",
            message = if (isFa) {
                "تمامی کلیدهای رمزنگاری‌شده، وضعیت سلامت و حافظه موقت $countStr فروشگاه حذف خواهند شد."
            } else {
                "All encrypted keys, health records, and local caches for all $countStr stores will be permanently removed from this device."
            },
            confirmText = if (isFa) "خروج از همه" else "Sign Out All",
            isDestructive = true,
            onConfirm = {
                showLogoutConfirm = false
                storeToDelete = null
                viewModel.logoutAllStores()
            },
            onDismiss = { showLogoutConfirm = false },
        )
    }

    val pendingDelete = SettingsMath.reconcilePendingStore(storeToDelete, stores)
    if (pendingDelete != null) {
        ConfirmActionDialog(
            title = if (isFa) "حذف فروشگاه" else "Remove Store",
            message = if (isFa) {
                "آیا از حذف «${pendingDelete.name}» (${pendingDelete.baseUrl}) و پاک‌سازی کش آن مطمئن هستید؟ سایر فروشگاه‌ها حفظ می‌شوند."
            } else {
                "Remove \"${pendingDelete.name}\" (${pendingDelete.baseUrl}) and clear its cache? Other connected stores will remain untouched."
            },
            confirmText = strings.delete,
            isDestructive = true,
            onConfirm = {
                val targetId = pendingDelete.id
                storeToDelete = null
                viewModel.deleteStore(targetId)
            },
            onDismiss = { storeToDelete = null },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun ManageStoresContent(
    language: AppLanguage,
    stores: List<StoreConnection>,
    activeStoreId: String?,
    onBack: () -> Unit,
    onSelectStore: (StoreConnection) -> Unit,
    onAddStore: () -> Unit,
    onEditStore: (StoreConnection) -> Unit,
    onOpenHealth: (String) -> Unit,
    onRequestDeleteStore: (StoreConnection) -> Unit,
    onRequestLogoutAll: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val palette = rememberWooAnalyticsPalette()
    val reducedMotion = rememberReducedMotion()
    val isFa = language == AppLanguage.FA

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface,
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = if (isFa) "بازگشت" else "Back",
                        )
                    }
                },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = strings.moreStores,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (stores.isNotEmpty()) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f),
                                shape = RoundedCornerShape(WooRadius.pill),
                            ) {
                                SingleLineLabel(
                                    text = PersianNumbers.formatDigits(stores.size.toString(), isFa),
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddStore,
                icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                text = { SingleLineLabel(if (isFa) "فروشگاه جدید" else "Add Store") },
                modifier = Modifier.testTag("add_store_fab"),
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 820.dp),
                contentPadding = PaddingValues(
                    start = WooSpacing.screenHorizontal,
                    end = WooSpacing.screenHorizontal,
                    top = 8.dp,
                    bottom = 96.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (stores.isEmpty()) {
                    item(key = "stores_empty") {
                        EmptyStateView(
                            title = if (isFa) "هیچ فروشگاهی متصل نیست" else "No stores connected",
                            subtitle = if (isFa) "برای شروع، اولین فروشگاه ووکامرس خود را اضافه کنید." else "Add your first WooCommerce store to get started.",
                            actionLabel = if (isFa) "افزودن فروشگاه" else "Add Store",
                            onAction = onAddStore,
                        )
                    }
                } else {
                    items(stores, key = { it.id }) { st ->
                        val isActive = st.id == activeStoreId
                        val cardColor by animateColorAsState(
                            targetValue = if (isActive) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.20f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            animationSpec = tween(if (reducedMotion) 0 else WooMotion.FAST_MS),
                            label = "store_card_color",
                        )
                        val borderColor by animateColorAsState(
                            targetValue = if (isActive) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                            },
                            animationSpec = tween(if (reducedMotion) 0 else WooMotion.FAST_MS),
                            label = "store_card_border",
                        )

                        Surface(
                            onClick = { onSelectStore(st) },
                            shape = RoundedCornerShape(WooRadius.card),
                            color = cardColor,
                            border = BorderStroke(if (isActive) 1.5.dp else 1.dp, borderColor),
                            tonalElevation = if (isActive) 1.dp else 0.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateContentSize(animationSpec = if (reducedMotion) tween(0) else WooMotion.crispSpring())
                                .testTag("store_card_${st.id}"),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        StoreFaviconAvatar(
                                            faviconUrl = st.faviconUrl,
                                            contentDescription = st.name,
                                            size = 42.dp,
                                        )
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            Text(
                                                text = st.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = st.baseUrl,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    if (isActive) {
                                        Spacer(Modifier.width(8.dp))
                                        Surface(
                                            color = palette.positive.copy(alpha = 0.14f),
                                            shape = RoundedCornerShape(WooRadius.pill),
                                            modifier = Modifier.testTag("store_active_badge_${st.id}"),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.CheckCircle,
                                                    contentDescription = null,
                                                    tint = palette.positive,
                                                    modifier = Modifier.size(13.dp),
                                                )
                                                SingleLineLabel(
                                                    text = if (isFa) "فعال" else "Active",
                                                    color = palette.positive,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                )
                                            }
                                        }
                                    }
                                }

                                // Non-sensitive store metadata badges (NEVER display API keys or passwords).
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    val isRw = st.permission == ApiPermission.READ_WRITE
                                    StoreMetaPill(
                                        text = if (isRw) {
                                            if (isFa) "خواندن و نوشتن" else "Read / Write"
                                        } else {
                                            if (isFa) "فقط خواندنی" else "Read Only"
                                        },
                                    )
                                    if (st.currencyCode.isNotBlank()) {
                                        StoreMetaPill(text = st.currencyCode)
                                    }
                                    if (st.wcVersion.isNotBlank()) {
                                        StoreMetaPill(text = "WC ${st.wcVersion}")
                                    }
                                    if (st.timezone.isNotBlank()) {
                                        StoreMetaPill(text = st.timezone)
                                    }
                                }

                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    FlowRow(
                                        modifier = Modifier.weight(1f),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        TextButton(
                                            onClick = { onOpenHealth(st.id) },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("store_health_button_${st.id}"),
                                        ) {
                                            Icon(Icons.Outlined.NetworkCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            SingleLineLabel(if (isFa) "سلامت اتصال" else "Health")
                                        }
                                        TextButton(
                                            onClick = { onEditStore(st) },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("store_edit_button_${st.id}"),
                                        ) {
                                            Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            SingleLineLabel(strings.edit)
                                        }
                                    }
                                    TextButton(
                                        onClick = { onRequestDeleteStore(st) },
                                        colors = ButtonDefaults.textButtonColors(
                                            contentColor = MaterialTheme.colorScheme.error,
                                        ),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("store_delete_button_${st.id}"),
                                    ) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        SingleLineLabel(strings.delete)
                                    }
                                }
                            }
                        }
                    }

                    // Visually separated Danger Zone for global sign-out across ALL stores.
                    item(key = "stores_danger_zone") {
                        Spacer(Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(WooRadius.card),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.30f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = if (isFa) "خروج از همه فروشگاه‌ها" else "Sign out of all stores",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error,
                                )
                                Text(
                                    text = if (isFa) {
                                        "برخلاف حذف یک فروشگاه، این عمل تمامی کلیدهای رمزنگاری‌شده و حافظه موقت همه فروشگاه‌ها را پاک می‌کند."
                                    } else {
                                        "Unlike removing a single store, this removes all encrypted credentials and cached data across every store."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                OutlinedButton(
                                    onClick = onRequestLogoutAll,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("stores_logout_all_button"),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = MaterialTheme.colorScheme.error,
                                    ),
                                ) {
                                    Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    SingleLineLabel(if (isFa) "خروج و پاک‌سازی اطلاعات همه" else "Sign Out & Clear All Data")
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
private fun StoreMetaPill(text: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
        shape = RoundedCornerShape(6.dp),
    ) {
        SingleLineLabel(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
        )
    }
}
