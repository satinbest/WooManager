package com.example.feature.authentication

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.clickable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.designsystem.ResponsiveFormDialog
import com.example.core.designsystem.SingleLineLabel
import com.example.core.designsystem.WooCard
import com.example.core.designsystem.shouldStackRow
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalAppStrings
import com.example.ui.WooAppViewModel

@Composable
fun StoreConnectScreen(
    viewModel: WooAppViewModel,
    onConnected: () -> Unit,
    onCancel: (() -> Unit)? = null,
) {
    val strings = LocalAppStrings.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    val isFa = settings.language == AppLanguage.FA
    val editing = authState.editingStore

    var storeName by remember(editing?.id) { mutableStateOf(editing?.name.orEmpty()) }
    var storeUrl by remember(editing?.id) { mutableStateOf(editing?.baseUrl.orEmpty()) }
    var consumerKey by remember(editing?.id) { mutableStateOf(editing?.consumerKey.orEmpty()) }
    var consumerSecret by remember(editing?.id) { mutableStateOf(editing?.consumerSecret.orEmpty()) }
    var wpUsername by remember(editing?.id) { mutableStateOf(editing?.wpUsername.orEmpty()) }
    var wpAppPassword by remember(editing?.id) { mutableStateOf(editing?.wpAppPassword.orEmpty()) }
    var showSecret by remember { mutableStateOf(false) }
    var showOptionalWp by remember { mutableStateOf(editing?.canUploadWpMedia == true) }
    var showGuideDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onCancel != null) {
                TextButton(onClick = onCancel) {
                    SingleLineLabel(strings.cancel)
                }
            } else {
                Spacer(Modifier.width(8.dp))
            }
            TextButton(
                onClick = {
                    viewModel.setLanguage(if (isFa) AppLanguage.EN else AppLanguage.FA)
                },
                modifier = Modifier.testTag("auth_language_toggle"),
            ) {
                Icon(Icons.Outlined.Language, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                SingleLineLabel(if (isFa) "English" else "فارسی")
            }
        }

        Image(
            painter = painterResource(id = R.drawable.img_store_connect_hero_1797671739935),
            contentDescription = strings.connectStoreTitle,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .height(172.dp)
                .clip(MaterialTheme.shapes.large),
            contentScale = ContentScale.Crop,
        )

        Spacer(Modifier.height(16.dp))

        Text(
            text = if (editing != null) {
                if (isFa) "ویرایش اتصال فروشگاه" else "Edit Store Connection"
            } else {
                strings.connectStoreTitle
            },
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = strings.connectStoreSubtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 460.dp),
        )

        Spacer(Modifier.height(18.dp))

        WooCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = storeName,
                    onValueChange = { storeName = it; viewModel.clearAuthError() },
                    label = { Text(strings.storeName) },
                    leadingIcon = { Icon(Icons.Outlined.Storefront, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("store_name_input"),
                )
                OutlinedTextField(
                    value = storeUrl,
                    onValueChange = { storeUrl = it; viewModel.clearAuthError() },
                    label = { Text(strings.storeUrl) },
                    placeholder = { Text("https://myshop.com") },
                    leadingIcon = { Icon(Icons.Outlined.Link, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("store_url_input"),
                )
                OutlinedTextField(
                    value = consumerKey,
                    onValueChange = { consumerKey = it; viewModel.clearAuthError() },
                    label = { Text(strings.consumerKey) },
                    placeholder = { Text("ck_...") },
                    leadingIcon = { Icon(Icons.Outlined.Key, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("consumer_key_input"),
                )
                OutlinedTextField(
                    value = consumerSecret,
                    onValueChange = { consumerSecret = it; viewModel.clearAuthError() },
                    label = { Text(strings.consumerSecret) },
                    placeholder = { Text("cs_...") },
                    leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = { showSecret = !showSecret }) {
                            Icon(
                                if (showSecret) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = if (isFa) "نمایش یا مخفی کردن رمز" else "Toggle secret visibility",
                            )
                        }
                    },
                    visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("consumer_secret_input"),
                )

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { showOptionalWp = !showOptionalWp },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            if (showOptionalWp) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = if (isFa) "آپلود مستقیم تصویر (اختیاری - WordPress App Password)"
                            else "Optional: Direct Media Upload (WP App Password)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                AnimatedVisibility(visible = showOptionalWp) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = wpUsername,
                            onValueChange = { wpUsername = it },
                            label = { Text(strings.wpUsernameOptional) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = wpAppPassword,
                            onValueChange = { wpAppPassword = it },
                            label = { Text(strings.wpAppPasswordOptional) },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = if (isFa) {
                                "توجه: Consumer Key ووکامرس برای آپلود فایل در /wp-json/wp/v2/media کافی نیست."
                            } else {
                                "Note: WooCommerce keys cannot upload directly to /wp-json/wp/v2/media."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Inline Validation or API Error
                val errText = authState.urlError ?: authState.error?.message(settings.language)
                val errHint = authState.error?.hint(settings.language).orEmpty()
                if (!errText.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    Icons.Outlined.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = errText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (errHint.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = errHint,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f),
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = {
                        viewModel.connectStore(
                            storeName = storeName,
                            rawUrl = storeUrl,
                            consumerKey = consumerKey,
                            consumerSecret = consumerSecret,
                            wpUsername = wpUsername,
                            wpAppPassword = wpAppPassword,
                            existingId = editing?.id,
                            onConnected = onConnected,
                        )
                    },
                    enabled = !authState.isConnecting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("connect_store_button"),
                ) {
                    if (authState.isConnecting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(Modifier.width(10.dp))
                        SingleLineLabel(if (isFa) "در حال بررسی..." else "Verifying...")
                    } else {
                        Icon(Icons.Outlined.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        SingleLineLabel(strings.connectAndTest)
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Security badge + Guide button
        val fontScale = LocalDensity.current.fontScale
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp),
        ) {
            val stackFooter = shouldStackRow(maxWidth, fontScale, 340f)
            val securityRow: @Composable (Modifier) -> Unit = { mod ->
                Row(
                    modifier = mod,
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        Icons.Outlined.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = if (isFa) "رمزنگاری سخت‌افزاری Android Keystore" else "Android Keystore Encrypted",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            val guideButton: @Composable (Modifier) -> Unit = { mod ->
                TextButton(
                    onClick = { showGuideDialog = true },
                    modifier = mod.testTag("api_guide_button"),
                ) {
                    Icon(Icons.AutoMirrored.Outlined.HelpOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    SingleLineLabel(if (isFa) "راهنمای کلید API" else "API Key Guide")
                }
            }
            if (stackFooter) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    securityRow(Modifier)
                    guideButton(Modifier.fillMaxWidth())
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    securityRow(Modifier.weight(1f))
                    guideButton(Modifier)
                }
            }
        }
    }

    if (showGuideDialog) {
        ResponsiveFormDialog(
            onDismissRequest = { showGuideDialog = false },
            title = { Text(strings.apiGuideTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) },
            text = {
                val steps = if (isFa) {
                    listOf(
                        "۱. وارد پیشخوان وردپرس شوید و به مسیر ووکامرس ← پیکربندی ← پیشرفته ← REST API بروید.",
                        "۲. روی دکمه «افزودن کلید» کلیک کنید.",
                        "۳. یک توضیح دلخواه بنویسید و دسترسی را روی «خواندن/نوشتن (Read/Write)» قرار دهید.",
                        "۴. روی «تولید کلید API» کلیک کنید و Consumer Key و Consumer Secret را کپی نمایید.",
                        "۵. مطمئن شوید سایت دارای HTTPS معتبر است و پیوندهای یکتا روی حالت «ساده (Plain)» نیستند.",
                    )
                } else {
                    listOf(
                        "1. Open WordPress Admin → WooCommerce → Settings → Advanced → REST API.",
                        "2. Click 'Add key'.",
                        "3. Enter a description and choose 'Read/Write' permissions.",
                        "4. Click 'Generate API key' and copy Consumer Key and Consumer Secret.",
                        "5. Ensure your store uses valid HTTPS and Permalinks are not set to Plain.",
                    )
                }
                steps.forEach { step ->
                    Text(step, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { mod ->
                Button(onClick = { showGuideDialog = false }, modifier = mod) {
                    SingleLineLabel(if (isFa) "متوجه شدم" else "Got it")
                }
            },
        )
    }
}

@Composable
fun BiometricLockScreen(
    isFa: Boolean,
    errorMessage: String? = null,
    onUnlockClick: () -> Unit,
) {
    val infinite = rememberInfiniteTransition(label = "bio_pulse")
    val glowScale by infinite.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "bio_glow",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(86.dp * glowScale)
                .clip(RoundedCornerShape(26.dp))
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Fingerprint,
                    contentDescription = if (isFa) "اثر انگشت" else "Fingerprint",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(40.dp),
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = if (isFa) "قفل امنیتی WooManager" else "WooManager Locked",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = if (isFa) {
                "برای مشاهده داده‌های فروشگاه با اثر انگشت یا رمز دستگاه احراز هویت کنید."
            } else {
                "Authenticate with biometrics or device credentials to access your store."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        AnimatedVisibility(visible = !errorMessage.isNullOrBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.padding(top = 14.dp),
            ) {
                Text(
                    text = errorMessage.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
        Spacer(Modifier.height(22.dp))
        Button(
            onClick = onUnlockClick,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 280.dp)
                .heightIn(min = 48.dp)
                .testTag("unlock_biometric_button"),
        ) {
            Icon(Icons.Outlined.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            SingleLineLabel(if (isFa) "باز کردن قفل" else "Unlock")
        }
    }
}

