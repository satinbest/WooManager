package com.example.feature.authentication

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.SingleLineLabel
import com.example.core.localization.AppLanguage
import com.example.ui.WooAppViewModel

@Composable
fun StoreConnectScreen(
    viewModel: WooAppViewModel,
    onConnected: () -> Unit,
    onCancel: (() -> Unit)? = null,
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    val isFa = settings.language == AppLanguage.FA
    val editing = authState.editingStore

    StoreConnectContent(
        editingStore = editing,
        language = settings.language,
        isConnecting = authState.isConnecting,
        errorText = authState.urlError ?: authState.error?.message(settings.language),
        errorHint = authState.error?.hint(settings.language).orEmpty(),
        onToggleLanguage = {
            viewModel.setLanguage(if (isFa) AppLanguage.EN else AppLanguage.FA)
        },
        onClearError = { viewModel.clearAuthError() },
        onConnect = { storeName, rawUrl, consumerKey, consumerSecret, wpUsername, wpAppPassword ->
            viewModel.connectStore(
                storeName = storeName,
                rawUrl = rawUrl,
                consumerKey = consumerKey,
                consumerSecret = consumerSecret,
                wpUsername = wpUsername,
                wpAppPassword = wpAppPassword,
                existingId = editing?.id,
                onConnected = onConnected,
            )
        },
        onCancel = onCancel,
    )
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
            .safeDrawingPadding()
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

