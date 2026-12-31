package com.example.feature.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.*
import com.example.core.localization.*
import com.example.ui.WooAppViewModel

/**
 * Compatibility forwarder preserving the existing navigation contract and public signature.
 */
@Composable
fun CategoriesScreen(viewModel: WooAppViewModel, onBack: () -> Unit) {
    com.example.feature.categories.CategoriesScreen(viewModel = viewModel, onBack = onBack)
}

/**
 * Compatibility forwarder preserving the existing navigation contract and public signature.
 */
@Composable
fun ReviewsScreen(viewModel: WooAppViewModel, onBack: () -> Unit) {
    com.example.feature.reviews.ReviewsScreen(viewModel = viewModel, onBack = onBack)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutAndSystemScreen(
    viewModel: WooAppViewModel,
    onBack: () -> Unit,
    onOpenAppUpdates: () -> Unit = {},
) {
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
                AppUpdateSectionCard(
                    viewModel = viewModel,
                    onOpenUpdates = onOpenAppUpdates,
                )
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
