package com.example.feature.authentication

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.common.UrlValidator
import com.example.core.designsystem.ResponsiveFormDialog
import com.example.core.designsystem.SingleLineLabel
import com.example.core.designsystem.WooCard
import com.example.core.designsystem.rememberReducedMotion
import com.example.core.designsystem.rememberWooAnalyticsPalette
import com.example.core.designsystem.shouldStackRow
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalAppStrings
import com.example.domain.model.StoreConnection

/**
 * Pure presentation-level validation & state helpers for Store Connection.
 *
 * Delegates URL normalization directly to [UrlValidator.normalizeStoreUrl] so existing
 * WooCommerce URL semantics (HTTPS requirement, wp-json stripping, private-host rejection)
 * remain identical across ViewModel, Repository, and UI.
 */
object StoreConnectMath {
    data class FormHints(
        val storeNameMissing: Boolean = false,
        val urlValidation: UrlValidator.ValidationResult? = null,
        val hasCredentialWhitespace: Boolean = false,
        val isConsumerKeyBlank: Boolean = false,
        val isConsumerSecretBlank: Boolean = false,
        val canSubmit: Boolean = true,
    )

    fun hasOuterWhitespace(value: String): Boolean =
        value.isNotEmpty() && value != value.trim()

    fun isLongDomain(url: String): Boolean = url.trim().length > 42

    /**
     * Evaluates non-blocking inline hints once the user attempts to submit or finishes typing
     * so we never show noisy red errors on an untouched empty form.
     */
    fun inspect(
        storeName: String,
        rawUrl: String,
        consumerKey: String,
        consumerSecret: String,
        showRequiredErrors: Boolean,
    ): FormHints {
        val urlValidation = if (showRequiredErrors || rawUrl.isNotBlank()) {
            UrlValidator.normalizeStoreUrl(rawUrl)
        } else {
            null
        }
        val keyTrimmed = consumerKey.trim()
        val secretTrimmed = consumerSecret.trim()
        return FormHints(
            storeNameMissing = showRequiredErrors && storeName.isBlank(),
            urlValidation = urlValidation,
            hasCredentialWhitespace = hasOuterWhitespace(consumerKey) || hasOuterWhitespace(consumerSecret),
            isConsumerKeyBlank = showRequiredErrors && keyTrimmed.isEmpty(),
            isConsumerSecretBlank = showRequiredErrors && secretTrimmed.isEmpty(),
            canSubmit = true,
        )
    }
}

@Composable
fun StoreConnectContent(
    editingStore: StoreConnection?,
    language: AppLanguage,
    isConnecting: Boolean,
    errorText: String?,
    errorHint: String,
    onToggleLanguage: () -> Unit,
    onClearError: () -> Unit,
    onConnect: (
        storeName: String,
        rawUrl: String,
        consumerKey: String,
        consumerSecret: String,
        wpUsername: String,
        wpAppPassword: String,
    ) -> Unit,
    onCancel: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    val palette = rememberWooAnalyticsPalette()
    val reducedMotion = rememberReducedMotion()
    val isFa = language == AppLanguage.FA
    val editorKey = editingStore?.id

    // All sensitive/presentation toggles are keyed by editorKey so switching
    // Edit(Store A) -> Edit(Store B) or Edit -> New NEVER leaks unmasked state or dialogs.
    var storeName by remember(editorKey) { mutableStateOf(editingStore?.name.orEmpty()) }
    var storeUrl by remember(editorKey) { mutableStateOf(editingStore?.baseUrl.orEmpty()) }
    var consumerKey by remember(editorKey) { mutableStateOf(editingStore?.consumerKey.orEmpty()) }
    var consumerSecret by remember(editorKey) { mutableStateOf(editingStore?.consumerSecret.orEmpty()) }
    var wpUsername by remember(editorKey) { mutableStateOf(editingStore?.wpUsername.orEmpty()) }
    var wpAppPassword by remember(editorKey) { mutableStateOf(editingStore?.wpAppPassword.orEmpty()) }
    var showSecret by remember(editorKey) { mutableStateOf(false) }
    var showWpPassword by remember(editorKey) { mutableStateOf(false) }
    var showOptionalWp by remember(editorKey) { mutableStateOf(editingStore?.canUploadWpMedia == true) }
    var showGuideDialog by remember(editorKey) { mutableStateOf(false) }
    var attemptedSubmit by remember(editorKey) { mutableStateOf(false) }

    val hasWhitespace = remember(consumerKey, consumerSecret, wpAppPassword) {
        StoreConnectMath.hasOuterWhitespace(consumerKey) ||
            StoreConnectMath.hasOuterWhitespace(consumerSecret) ||
            StoreConnectMath.hasOuterWhitespace(wpAppPassword)
    }

    val submit: () -> Unit = {
        if (!isConnecting) {
            attemptedSubmit = true
            onConnect(
                storeName,
                storeUrl,
                consumerKey,
                consumerSecret,
                wpUsername,
                wpAppPassword,
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Top Utility Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 580.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onCancel != null) {
                TextButton(
                    onClick = onCancel,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("auth_cancel_button"),
                ) {
                    SingleLineLabel(strings.cancel)
                }
            } else {
                Spacer(Modifier.width(8.dp))
            }

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 1.dp,
            ) {
                TextButton(
                    onClick = onToggleLanguage,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("auth_language_toggle"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Language,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    SingleLineLabel(if (isFa) "English" else "فارسی")
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Refined Hero Card with Scrim & Mode Badge
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 580.dp)
                .height(176.dp)
                .clip(RoundedCornerShape(20.dp)),
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_store_connect_hero_1797671739935),
                contentDescription = if (editingStore != null) {
                    if (isFa) "ویرایش اتصال فروشگاه" else "Edit Store Connection"
                } else {
                    strings.connectStoreTitle
                },
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                palette.heroStart.copy(alpha = 0.25f),
                                palette.heroStart.copy(alpha = 0.86f),
                            ),
                        ),
                    ),
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = palette.heroContent.copy(alpha = 0.16f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = if (editingStore != null) Icons.Outlined.Edit else Icons.Outlined.AddBusiness,
                            contentDescription = null,
                            tint = palette.heroContent,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = if (editingStore != null) {
                                if (isFa) "ویرایش فروشگاه متصل" else "Editing Connected Store"
                            } else {
                                if (isFa) "اتصال امن WooCommerce REST API" else "Secure WooCommerce REST API"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.heroContent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Text(
                    text = if (editingStore != null) {
                        if (isFa) "ویرایش اتصال فروشگاه" else "Edit Store Connection"
                    } else {
                        strings.connectStoreTitle
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.heroContent,
                    modifier = Modifier.semantics { heading() },
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Text(
            text = strings.connectStoreSubtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 500.dp)
                .padding(horizontal = 4.dp),
        )

        Spacer(Modifier.height(16.dp))

        // Section 1: Store Information
        WooCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 580.dp),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FormSectionLabel(
                    icon = Icons.Outlined.Storefront,
                    title = if (isFa) "مشخصات فروشگاه" else "Store Details",
                    subtitle = if (isFa) "نام نمایشی و آدرس HTTPS فروشگاه شما" else "Display name and HTTPS store address",
                )

                OutlinedTextField(
                    value = storeName,
                    onValueChange = {
                        storeName = it
                        onClearError()
                    },
                    label = { Text(strings.storeName) },
                    leadingIcon = { Icon(Icons.Outlined.Storefront, contentDescription = null) },
                    isError = attemptedSubmit && storeName.isBlank(),
                    supportingText = if (attemptedSubmit && storeName.isBlank()) {
                        { Text(if (isFa) "نام فروشگاه الزامی است." else "Store name is required.") }
                    } else null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("store_name_input"),
                )

                val urlErrorInline = if (attemptedSubmit && storeUrl.isBlank()) {
                    if (isFa) "آدرس فروشگاه الزامی است." else "Store URL is required."
                } else null

                OutlinedTextField(
                    value = storeUrl,
                    onValueChange = {
                        storeUrl = it
                        onClearError()
                    },
                    label = { Text(strings.storeUrl) },
                    placeholder = { Text("https://myshop.com") },
                    leadingIcon = { Icon(Icons.Outlined.Link, contentDescription = null) },
                    isError = urlErrorInline != null,
                    supportingText = {
                        Text(
                            text = urlErrorInline ?: if (isFa) {
                                "پروتکل HTTPS برای محافظت از کلیدهای API الزامی است."
                            } else {
                                "HTTPS is required to protect your API credentials."
                            },
                            maxLines = 2,
                        )
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Next,
                    ),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("store_url_input"),
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // Section 2: WooCommerce REST API Credentials
        WooCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 580.dp),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FormSectionLabel(
                    icon = Icons.Outlined.VpnKey,
                    title = if (isFa) "کلیدهای WooCommerce REST API" else "WooCommerce REST API Keys",
                    subtitle = if (isFa) "برای مدیریت سفارش‌ها، محصولات، موجودی و مشتریان" else "Used for orders, products, inventory, and customers",
                )

                OutlinedTextField(
                    value = consumerKey,
                    onValueChange = {
                        consumerKey = it
                        onClearError()
                    },
                    label = { Text(strings.consumerKey) },
                    placeholder = { Text("ck_...") },
                    leadingIcon = { Icon(Icons.Outlined.Key, contentDescription = null) },
                    isError = attemptedSubmit && consumerKey.trim().isEmpty(),
                    supportingText = if (attemptedSubmit && consumerKey.trim().isEmpty()) {
                        { Text(if (isFa) "Consumer Key الزامی است." else "Consumer Key is required.") }
                    } else null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Ascii,
                        imeAction = ImeAction.Next,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("consumer_key_input"),
                )

                OutlinedTextField(
                    value = consumerSecret,
                    onValueChange = {
                        consumerSecret = it
                        onClearError()
                    },
                    label = { Text(strings.consumerSecret) },
                    placeholder = { Text("cs_...") },
                    leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                    trailingIcon = {
                        IconButton(
                            onClick = { showSecret = !showSecret },
                            modifier = Modifier.testTag("toggle_secret_visibility_button"),
                        ) {
                            Icon(
                                imageVector = if (showSecret) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = if (showSecret) {
                                    if (isFa) "مخفی کردن رمز API" else "Hide API secret"
                                } else {
                                    if (isFa) "نمایش رمز API" else "Show API secret"
                                },
                            )
                        }
                    },
                    isError = attemptedSubmit && consumerSecret.trim().isEmpty(),
                    supportingText = if (attemptedSubmit && consumerSecret.trim().isEmpty()) {
                        { Text(if (isFa) "Consumer Secret الزامی است." else "Consumer Secret is required.") }
                    } else null,
                    visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Password,
                        imeAction = if (showOptionalWp) ImeAction.Next else ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { if (!showOptionalWp) submit() },
                    ),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("consumer_secret_input"),
                )

                // Soft whitespace hint (non-blocking; repo/ViewModel trim safely)
                val showWhitespaceHint = hasWhitespace
                if (reducedMotion) {
                    if (showWhitespaceHint) WhitespaceWarningBanner(isFa = isFa)
                } else {
                    AnimatedVisibility(visible = showWhitespaceHint) {
                        WhitespaceWarningBanner(isFa = isFa)
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Section 3: Optional WordPress Application Password
        WooCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 580.dp),
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showOptionalWp = !showOptionalWp }
                        .testTag("toggle_optional_wp_section"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CloudUpload,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isFa) "آپلود مستقیم تصویر (اختیاری)" else "Direct Media Upload (Optional)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (isFa) "اعتبارنامه جداگانه WordPress App Password" else "Separate WordPress Application Password",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            imageVector = if (showOptionalWp) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            contentDescription = if (showOptionalWp) {
                                if (isFa) "بستن بخش اختیاری" else "Collapse optional section"
                            } else {
                                if (isFa) "باز کردن بخش اختیاری" else "Expand optional section"
                            },
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                val wpFieldsContent: @Composable () -> Unit = {
                    Column(
                        modifier = Modifier.padding(top = 14.dp, start = 4.dp, end = 4.dp, bottom = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = wpUsername,
                            onValueChange = { wpUsername = it },
                            label = { Text(strings.wpUsernameOptional) },
                            leadingIcon = { Icon(Icons.Outlined.PersonOutline, contentDescription = null) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                autoCorrectEnabled = false,
                                imeAction = ImeAction.Next,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("wp_username_input"),
                        )
                        OutlinedTextField(
                            value = wpAppPassword,
                            onValueChange = { wpAppPassword = it },
                            label = { Text(strings.wpAppPasswordOptional) },
                            leadingIcon = { Icon(Icons.Outlined.Password, contentDescription = null) },
                            trailingIcon = {
                                IconButton(
                                    onClick = { showWpPassword = !showWpPassword },
                                    modifier = Modifier.testTag("toggle_wp_password_visibility_button"),
                                ) {
                                    Icon(
                                        imageVector = if (showWpPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                        contentDescription = if (showWpPassword) {
                                            if (isFa) "مخفی کردن رمز وردپرس" else "Hide WordPress password"
                                        } else {
                                            if (isFa) "نمایش رمز وردپرس" else "Show WordPress password"
                                        },
                                    )
                                }
                            },
                            visualTransformation = if (showWpPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                autoCorrectEnabled = false,
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(onDone = { submit() }),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("wp_app_password_input"),
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(16.dp).padding(top = 1.dp),
                                )
                                Text(
                                    text = if (isFa) {
                                        "جدا از کلیدهای ووکامرس: Consumer Key برای آپلود فایل در /wp-json/wp/v2/media کافی نیست. در صورت خالی گذاشتن، اتصال اصلی بدون مشکل کار می‌کند."
                                    } else {
                                        "Separate from WooCommerce keys: Consumer Keys cannot upload directly to /wp-json/wp/v2/media. Leave blank if you do not need direct media upload."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                        }
                    }
                }

                if (reducedMotion) {
                    if (showOptionalWp) wpFieldsContent()
                } else {
                    AnimatedVisibility(
                        visible = showOptionalWp,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        wpFieldsContent()
                    }
                }
            }
        }

        // Inline Validation / Server Error Banner
        if (!errorText.isNullOrBlank()) {
            Spacer(Modifier.height(12.dp))
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 580.dp)
                    .testTag("auth_error_banner"),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = errorText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (errorHint.isNotBlank()) {
                        Text(
                            text = errorHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.88f),
                            modifier = Modifier.padding(start = 28.dp),
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // Primary CTA Button (single-flight safe)
        Button(
            onClick = submit,
            enabled = !isConnecting,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 580.dp)
                .heightIn(min = 54.dp)
                .testTag("connect_store_button"),
        ) {
            if (isConnecting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
                Spacer(Modifier.width(10.dp))
                SingleLineLabel(if (isFa) "در حال بررسی اتصال..." else "Verifying connection...")
            } else {
                Icon(
                    imageVector = Icons.Outlined.VerifiedUser,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                SingleLineLabel(
                    text = if (editingStore != null) {
                        if (isFa) "بررسی و ذخیره تغییرات" else "Verify & Save Changes"
                    } else {
                        strings.connectAndTest
                    },
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // Security badge + Guide button
        val fontScale = LocalDensity.current.fontScale
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 580.dp),
        ) {
            val stackFooter = shouldStackRow(maxWidth, fontScale, 340f)
            val securityRow: @Composable (Modifier) -> Unit = { mod ->
                Row(
                    modifier = mod,
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Shield,
                        contentDescription = null,
                        tint = palette.positive,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = if (isFa) "رمزنگاری سخت‌افزاری Android Keystore" else "Encrypted with Android Keystore",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            val guideButton: @Composable (Modifier) -> Unit = { mod ->
                TextButton(
                    onClick = { showGuideDialog = true },
                    modifier = mod
                        .heightIn(min = 48.dp)
                        .testTag("api_guide_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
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

        Spacer(Modifier.height(12.dp))
    }

    if (showGuideDialog) {
        ApiKeyGuideDialog(
            title = strings.apiGuideTitle,
            isFa = isFa,
            onDismiss = { showGuideDialog = false },
        )
    }
}

@Composable
private fun FormSectionLabel(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun WhitespaceWarningBanner(isFa: Boolean) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("auth_whitespace_warning"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.ContentPaste,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = if (isFa) {
                    "فاصله اضافی در ابتدا یا انتهای اعتبارنامه تشخیص داده شد؛ هنگام بررسی به‌صورت خودکار حذف می‌شود."
                } else {
                    "Extra leading or trailing spaces detected in pasted credentials; they will be trimmed automatically."
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
        }
    }
}

@Composable
private fun ApiKeyGuideDialog(
    title: String,
    isFa: Boolean,
    onDismiss: () -> Unit,
) {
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

    ResponsiveFormDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            steps.forEach { step ->
                Text(
                    text = step,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { mod ->
            Button(
                onClick = onDismiss,
                modifier = mod.testTag("api_guide_dismiss_button"),
            ) {
                SingleLineLabel(if (isFa) "متوجه شدم" else "Got it")
            }
        },
    )
}
