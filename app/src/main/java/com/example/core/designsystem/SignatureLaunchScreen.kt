package com.example.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.ui.theme.MintDarkSecondary
import com.example.ui.theme.PlumDarkContainer
import com.example.ui.theme.PlumPrimary
import com.example.ui.theme.SurfaceBgDark
import com.example.ui.theme.VazirmatnFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Pure helper rules for WooManager Signature Launch and startup gate routing.
 */
object SignatureLaunchConfig {
    const val SUBTITLE_FA = "مدیریت هوشمند فروشگاه‌های ووکامرسی"
    const val SUBTITLE_EN = "Smart WooCommerce Store Management"
    const val BRAND_SIGNATURE = "Refined Commerce"

    const val GATE_LOADING = "loading"
    const val GATE_LOCKED = "locked"
    const val GATE_CONNECT = "connect"
    const val GATE_MAIN = "main"

    fun formatVersionFooter(
        appName: String = "WooManager",
        versionName: String = BuildConfig.VERSION_NAME,
    ): String {
        val cleanName = appName.trim().ifBlank { "WooManager" }
        val cleanVersion = versionName.trim().removePrefix("v").removePrefix("V")
        return "$cleanName · v$cleanVersion"
    }

    fun resolveLaunchSubtitle(isPersian: Boolean): String =
        if (isPersian) SUBTITLE_FA else SUBTITLE_EN

    fun shouldPlayEntranceAnimation(reducedMotion: Boolean): Boolean = !reducedMotion

    /**
     * Single source of truth for startup destination selection.
     * Guarantees protected store data is never shown before settings finish loading
     * or while biometric lock is active.
     */
    fun resolveGateState(
        isSettingsLoaded: Boolean,
        biometricLockEnabled: Boolean,
        isUnlocked: Boolean,
        hasStores: Boolean,
    ): String = when {
        !isSettingsLoaded -> GATE_LOADING
        biometricLockEnabled && !isUnlocked && hasStores -> GATE_LOCKED
        !hasStores -> GATE_CONNECT
        else -> GATE_MAIN
    }
}

/**
 * Branded Compose startup presentation shown strictly while initial DataStore settings load.
 *
 * Design & performance guarantees:
 * - Royal Plum (light) / deep obsidian-plum (dark) surfaces match the native SplashScreen theme
 *   so there is zero flash on cold start.
 * - Calm, one-shot entrance choreography (≤ 380ms, no looping, no bounce, no artificial delay).
 * - Immediately respects reduced-motion accessibility settings.
 * - Displays the installed version dynamically from [BuildConfig.VERSION_NAME].
 */
@Composable
fun SignatureLaunchScreen(
    isDarkTheme: Boolean,
    isPersian: Boolean,
    versionName: String = BuildConfig.VERSION_NAME,
    appName: String = "WooManager",
    reducedMotionOverride: Boolean? = null,
    modifier: Modifier = Modifier,
) {
    val systemReducedMotion = rememberReducedMotion()
    val reducedMotion = reducedMotionOverride ?: systemReducedMotion

    val logoAlpha = remember(reducedMotion) { Animatable(if (reducedMotion) 1f else 0f) }
    val logoScale = remember(reducedMotion) { Animatable(if (reducedMotion) 1f else 0.92f) }
    val textAlpha = remember(reducedMotion) { Animatable(if (reducedMotion) 1f else 0f) }
    val textShiftPx = remember(reducedMotion) { Animatable(if (reducedMotion) 0f else 18f) }
    val accentProgress = remember(reducedMotion) { Animatable(if (reducedMotion) 1f else 0f) }
    val footerAlpha = remember(reducedMotion) { Animatable(if (reducedMotion) 1f else 0f) }

    LaunchedEffect(reducedMotion) {
        if (!SignatureLaunchConfig.shouldPlayEntranceAnimation(reducedMotion)) {
            logoAlpha.snapTo(1f)
            logoScale.snapTo(1f)
            textAlpha.snapTo(1f)
            textShiftPx.snapTo(0f)
            accentProgress.snapTo(1f)
            footerAlpha.snapTo(1f)
            return@LaunchedEffect
        }
        launch {
            logoAlpha.animateTo(1f, tween(durationMillis = 260, easing = FastOutSlowInEasing))
        }
        launch {
            logoScale.animateTo(1f, tween(durationMillis = 280, easing = FastOutSlowInEasing))
        }
        launch {
            delay(50)
            launch {
                textAlpha.animateTo(1f, tween(durationMillis = 250, easing = FastOutSlowInEasing))
            }
            launch {
                textShiftPx.animateTo(0f, tween(durationMillis = 260, easing = FastOutSlowInEasing))
            }
        }
        launch {
            delay(100)
            accentProgress.animateTo(1f, tween(durationMillis = 240, easing = FastOutSlowInEasing))
        }
        launch {
            delay(110)
            footerAlpha.animateTo(1f, tween(durationMillis = 220, easing = FastOutSlowInEasing))
        }
    }

    // Visual continuity with res/values/themes.xml (#3A1F63) and res/values-night/themes.xml (#130C20)
    val topBg = if (isDarkTheme) Color(0xFF130C20) else Color(0xFF3A1F63)
    val bottomBg = if (isDarkTheme) SurfaceBgDark else Color(0xFF23113D)
    val glowColor = if (isDarkTheme) {
        PlumDarkContainer.copy(alpha = 0.52f)
    } else {
        PlumPrimary.copy(alpha = 0.55f)
    }
    val mintHaloColor = MintDarkSecondary.copy(alpha = if (isDarkTheme) 0.10f else 0.14f)
    val titleColor = Color(0xFFF6F3FC)
    val subtitleColor = Color(0xFFD5CBE8)
    val footerColor = Color(0xFFC5BBD9).copy(alpha = 0.84f)
    val signatureColor = Color(0xFFB3A8C9).copy(alpha = 0.56f)

    val subtitle = SignatureLaunchConfig.resolveLaunchSubtitle(isPersian)
    val versionFooter = remember(appName, versionName) {
        SignatureLaunchConfig.formatVersionFooter(appName = appName, versionName = versionName)
    }
    val loadingCd = if (isPersian) "در حال بارگذاری $appName" else "Loading $appName"

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(colors = listOf(topBg, bottomBg)),
            )
            .drawBehind {
                // Soft, restrained radial glow behind the brand mark
                val center = Offset(size.width * 0.5f, size.height * 0.43f)
                val radius = maxOf(size.width, size.height) * 0.48f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glowColor, Color.Transparent),
                        center = center,
                        radius = radius,
                    ),
                    radius = radius,
                    center = center,
                )
                val mintRadius = minOf(size.width, size.height) * 0.28f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(mintHaloColor, Color.Transparent),
                        center = center,
                        radius = mintRadius,
                    ),
                    radius = mintRadius,
                    center = center,
                )
            }
            .safeDrawingPadding()
            .semantics {
                liveRegion = LiveRegionMode.Polite
                contentDescription = loadingCd
            }
            .testTag("signature_launch_screen"),
    ) {
        val isCompactHeight = maxHeight < 480.dp
        val logoSize = if (isCompactHeight) 76.dp else 96.dp
        val logoCorner = if (isCompactHeight) 22.dp else 28.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(horizontal = 24.dp, vertical = if (isCompactHeight) 16.dp else 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top balance spacer so the brand cluster sits optically centered
            Spacer(modifier = Modifier.height(if (isCompactHeight) 8.dp else 36.dp))

            // Center brand cluster
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(
                    shape = RoundedCornerShape(logoCorner),
                    color = Color(0xFF412466),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                    shadowElevation = 10.dp,
                    modifier = Modifier
                        .size(logoSize)
                        .graphicsLayer {
                            alpha = logoAlpha.value
                            scaleX = logoScale.value
                            scaleY = logoScale.value
                        }
                        .testTag("signature_launch_logo"),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.woo_app_icon_fg_1797671740210),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(logoCorner)),
                    )
                }

                Spacer(modifier = Modifier.height(if (isCompactHeight) 14.dp else 22.dp))

                Text(
                    text = appName,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = VazirmatnFontFamily,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.2).sp,
                    ),
                    color = titleColor,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .graphicsLayer {
                            alpha = textAlpha.value
                            translationY = textShiftPx.value
                        }
                        .testTag("signature_launch_title"),
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = VazirmatnFontFamily,
                        fontWeight = FontWeight.Normal,
                    ),
                    color = subtitleColor,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .graphicsLayer {
                            alpha = textAlpha.value
                            translationY = textShiftPx.value
                        }
                        .testTag("signature_launch_subtitle"),
                )

                Spacer(modifier = Modifier.height(if (isCompactHeight) 14.dp else 18.dp))

                // Restrained Emerald Mint accent settling beneath the brand copy
                Box(
                    modifier = Modifier
                        .width(34.dp)
                        .height(3.dp)
                        .graphicsLayer {
                            alpha = accentProgress.value
                            scaleX = 0.25f + (0.75f * accentProgress.value)
                        }
                        .clip(RoundedCornerShape(WooRadius.pill))
                        .background(MintDarkSecondary)
                        .testTag("signature_launch_accent"),
                )
            }

            // Bottom version & subtle brand signature footer
            Column(
                modifier = Modifier
                    .padding(top = if (isCompactHeight) 16.dp else 24.dp, bottom = 4.dp)
                    .graphicsLayer { alpha = footerAlpha.value },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = versionFooter,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = VazirmatnFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontFeatureSettings = "tnum",
                        ),
                        color = footerColor,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("signature_launch_version_footer"),
                    )
                }
                Text(
                    text = SignatureLaunchConfig.BRAND_SIGNATURE,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = VazirmatnFontFamily,
                        fontWeight = FontWeight.Normal,
                        letterSpacing = 0.6.sp,
                    ),
                    color = signatureColor,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
