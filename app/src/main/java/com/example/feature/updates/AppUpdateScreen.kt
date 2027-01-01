package com.example.feature.updates

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.core.common.ExternalActions
import com.example.core.common.ExternalActions.DownloadProgressSnapshot
import com.example.core.common.ExternalActions.DownloadStatus
import com.example.core.designsystem.AdaptiveTwoButtonRow
import com.example.core.designsystem.SingleLineLabel
import com.example.core.designsystem.WooCard
import com.example.core.designsystem.WooRadius
import com.example.core.designsystem.WooSpacing
import com.example.core.designsystem.rememberReducedMotion
import com.example.core.designsystem.rememberWooAnalyticsPalette
import com.example.core.localization.AppLanguage
import com.example.core.localization.CalendarType
import com.example.core.localization.JalaliCalendar
import com.example.core.localization.PersianNumbers
import com.example.core.network.GitHubReleaseInfo
import com.example.core.network.GitHubUpdateChecker
import com.example.core.network.UpdateErrorKind
import com.example.ui.AppUpdateUiState
import com.example.ui.WooAppViewModel
import kotlinx.coroutines.delay
import java.time.ZoneId
import java.util.Locale

@Composable
fun AppUpdateScreen(
    viewModel: WooAppViewModel,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.refreshUpdateDownloadProgress()
    }

    // Poll DownloadManager safely only while a download is actively in progress.
    LaunchedEffect(updateState.downloadProgress.isActive, updateState.downloadProgress.downloadId) {
        if (updateState.downloadProgress.isActive && updateState.downloadProgress.downloadId > 0L) {
            while (true) {
                delay(1200L)
                viewModel.refreshUpdateDownloadProgress()
            }
        }
    }

    AppUpdateContent(
        currentVersion = BuildConfig.VERSION_NAME,
        language = settings.language,
        calendarType = settings.calendarType,
        isOnline = isOnline,
        updateState = updateState,
        lastCheckAtMs = settings.lastUpdateCheckAt,
        dismissedTag = settings.dismissedUpdateTag,
        autoCheckEnabled = settings.autoCheckUpdates,
        onBack = onBack,
        onCheckNow = { viewModel.checkForAppUpdates(manual = true) },
        onDownload = { release -> viewModel.startUpdateDownload(release) },
        onOpenDownloads = { ExternalActions.openDownloadsApp(context) },
        onOpenGitHub = { url ->
            val target = if (GitHubUpdateChecker.isOfficialReleaseUrl(url)) {
                url
            } else {
                GitHubUpdateChecker.OFFICIAL_RELEASES_URL
            }
            ExternalActions.openHttpsUrl(context, target)
        },
        onLater = onBack,
        onSkipVersion = { tag ->
            viewModel.skipUpdateVersion(tag)
            onBack()
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun AppUpdateContent(
    currentVersion: String,
    language: AppLanguage,
    calendarType: CalendarType,
    isOnline: Boolean,
    updateState: AppUpdateUiState,
    lastCheckAtMs: Long,
    dismissedTag: String,
    autoCheckEnabled: Boolean,
    onBack: () -> Unit,
    onCheckNow: () -> Unit,
    onDownload: (GitHubReleaseInfo) -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenGitHub: (String) -> Unit,
    onLater: () -> Unit,
    onSkipVersion: (String) -> Unit,
) {
    val isFa = language == AppLanguage.FA
    val palette = rememberWooAnalyticsPalette()
    val reducedMotion = rememberReducedMotion()
    val lastCheckLabel = remember(lastCheckAtMs, calendarType, language) {
        if (lastCheckAtMs > 0L) {
            JalaliCalendar.formatTimestamp(lastCheckAtMs, calendarType = calendarType, language = language)
        } else {
            if (isFa) "هنوز بررسی نشده" else "Never checked"
        }
    }

    val spin = if (updateState.isChecking && !reducedMotion) {
        val inf = rememberInfiniteTransition(label = "app_update_screen_spin")
        inf.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "app_update_screen_rotate",
        ).value
    } else 0f

    val availableRelease = updateState.availableRelease
    val releaseWithoutApk = updateState.releaseWithoutApk
    val checkingColor = MaterialTheme.colorScheme.primary
    val neutralColor = MaterialTheme.colorScheme.onSurfaceVariant
    val statusBadge = remember(updateState, isOnline, isFa, palette, checkingColor, neutralColor) {
        when {
            updateState.isChecking -> Triple(
                if (isFa) "در حال بررسی..." else "Checking...",
                Icons.Outlined.Refresh,
                checkingColor,
            )
            !isOnline && availableRelease == null -> Triple(
                if (isFa) "آفلاین" else "Offline",
                Icons.Outlined.CloudOff,
                palette.warning,
            )
            availableRelease != null && availableRelease.hasOfficialApkAsset -> Triple(
                if (isFa) "بروزرسانی موجود" else "Update available",
                Icons.Outlined.SystemUpdate,
                palette.positive,
            )
            updateState.errorKind == UpdateErrorKind.NO_APK_ASSET -> Triple(
                if (isFa) "در انتظار فایل APK" else "APK pending",
                Icons.Outlined.HourglassTop,
                palette.warning,
            )
            updateState.errorKind == UpdateErrorKind.RATE_LIMITED -> Triple(
                if (isFa) "محدودیت API" else "Rate limited",
                Icons.Outlined.HourglassTop,
                palette.warning,
            )
            updateState.errorKind != null && availableRelease == null -> Triple(
                if (isFa) "خطای بررسی" else "Check failed",
                Icons.Outlined.ErrorOutline,
                palette.negative,
            )
            updateState.upToDateTag != null -> Triple(
                if (isFa) "به‌روز" else "Up to date",
                Icons.Outlined.CheckCircleOutline,
                palette.positive,
            )
            else -> Triple(
                if (isFa) "آماده بررسی" else "Ready",
                Icons.Outlined.Info,
                neutralColor,
            )
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface,
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("app_update_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = if (isFa) "بازگشت" else "Back",
                        )
                    }
                },
                title = {
                    Text(
                        text = if (isFa) "بروزرسانی برنامه" else "App Updates",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                actions = {
                    IconButton(
                        onClick = onCheckNow,
                        enabled = !updateState.isChecking,
                        modifier = Modifier.testTag("app_update_refresh_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = if (isFa) "بررسی مجدد بروزرسانی" else "Check for updates",
                            modifier = Modifier.rotate(spin),
                        )
                    }
                },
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
                    .widthIn(max = 760.dp)
                    .testTag("app_update_screen_list"),
                contentPadding = PaddingValues(
                    start = WooSpacing.screenHorizontal,
                    end = WooSpacing.screenHorizontal,
                    top = 12.dp,
                    bottom = 32.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // 1. Header summary card
                item(key = "header") {
                    UpdateHeaderCard(
                        currentVersion = currentVersion,
                        statusLabel = statusBadge.first,
                        statusIcon = statusBadge.second,
                        statusColor = statusBadge.third,
                        lastCheckLabel = lastCheckLabel,
                        autoCheckEnabled = autoCheckEnabled,
                        isFa = isFa,
                    )
                }

                // 2. Checking banner
                if (updateState.isChecking) {
                    item(key = "checking") {
                        WooCard(modifier = Modifier.testTag("app_update_checking_card")) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp)
                                    .semantics { liveRegion = LiveRegionMode.Polite },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.5.dp,
                                )
                                Text(
                                    text = if (isFa) "در حال بررسی آخرین نسخه پایدار از گیت‌هاب رسمی..." else "Checking official GitHub releases...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                // 3. Error / warning notice (never hides last verified release!)
                if (!updateState.errorMessage.isNullOrBlank()) {
                    item(key = "error") {
                        UpdateErrorCard(
                            errorKind = updateState.errorKind,
                            message = updateState.errorMessage,
                            isFa = isFa,
                            hasFallbackRelease = availableRelease != null,
                            releaseWithoutApk = releaseWithoutApk,
                            onRetry = onCheckNow,
                            onOpenGitHub = onOpenGitHub,
                        )
                    }
                }

                // 4. Main release available / up-to-date / initial state
                when {
                    availableRelease != null -> {
                        item(key = "available_release") {
                            AvailableReleaseCard(
                                currentVersion = currentVersion,
                                release = availableRelease,
                                isSkipped = availableRelease.tagName == dismissedTag,
                                downloadProgress = updateState.downloadProgress,
                                isStartingDownload = updateState.isStartingDownload,
                                calendarType = calendarType,
                                language = language,
                                onDownload = { onDownload(availableRelease) },
                                onOpenDownloads = onOpenDownloads,
                                onOpenGitHub = { onOpenGitHub(availableRelease.htmlUrl) },
                                onLater = onLater,
                                onSkipVersion = { onSkipVersion(availableRelease.tagName) },
                            )
                        }
                    }
                    updateState.upToDateTag != null -> {
                        item(key = "up_to_date") {
                            UpToDateCard(
                                currentVersion = currentVersion,
                                latestTag = updateState.upToDateTag,
                                lastCheckLabel = lastCheckLabel,
                                isFa = isFa,
                                onCheckNow = onCheckNow,
                                isChecking = updateState.isChecking,
                            )
                        }
                    }
                    !updateState.isChecking && updateState.errorMessage.isNullOrBlank() -> {
                        item(key = "idle_check") {
                            WooCard {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Text(
                                        text = if (isFa) {
                                            "برای بررسی جدیدترین نسخه پایدار WooManager روی دکمه زیر بزنید."
                                        } else {
                                            "Tap below to check the latest stable WooManager release."
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Button(
                                        onClick = onCheckNow,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("app_update_check_now_button"),
                                    ) {
                                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        SingleLineLabel(if (isFa) "بررسی بروزرسانی" else "Check for updates")
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. Verified official source & signing transparency card
                item(key = "official_source") {
                    OfficialSourceCard(
                        isFa = isFa,
                        onOpenGitHub = { onOpenGitHub(GitHubUpdateChecker.OFFICIAL_UPDATE_REPO_URL) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UpdateHeaderCard(
    currentVersion: String,
    statusLabel: String,
    statusIcon: ImageVector,
    statusColor: Color,
    lastCheckLabel: String,
    autoCheckEnabled: Boolean,
    isFa: Boolean,
) {
    WooCard(modifier = Modifier.animateContentSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.SystemUpdate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (isFa) "WooManager" else "WooManager",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (isFa) {
                            "نسخه نصب‌شده: ${PersianNumbers.formatDigits(currentVersion, true)}"
                        } else {
                            "Installed version: v$currentVersion"
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Surface(
                    color = statusColor.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(WooRadius.pill),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = statusIcon,
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(14.dp),
                        )
                        SingleLineLabel(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = statusColor,
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = if (isFa) "آخرین بررسی موفق: $lastCheckLabel" else "Last successful check: $lastCheckLabel",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = if (autoCheckEnabled) {
                        if (isFa) "بررسی خودکار فعال" else "Auto-check on"
                    } else {
                        if (isFa) "بررسی خودکار غیرفعال" else "Auto-check off"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = if (autoCheckEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AvailableReleaseCard(
    currentVersion: String,
    release: GitHubReleaseInfo,
    isSkipped: Boolean,
    downloadProgress: DownloadProgressSnapshot,
    isStartingDownload: Boolean,
    calendarType: CalendarType,
    language: AppLanguage,
    onDownload: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenGitHub: () -> Unit,
    onLater: () -> Unit,
    onSkipVersion: () -> Unit,
) {
    val isFa = language == AppLanguage.FA
    val palette = rememberWooAnalyticsPalette()
    val publishedLabel = remember(release.publishedAt, calendarType, language) {
        if (release.publishedAt.isBlank()) ""
        else JalaliCalendar.formatDateTime(release.publishedAt, ZoneId.systemDefault(), calendarType, language)
    }
    val hasOfficialApk = release.hasOfficialApkAsset
    val isDownloading = isStartingDownload || downloadProgress.isActive
    val isDownloadDone = downloadProgress.status == DownloadStatus.SUCCESSFUL
    val isDownloadFailed = downloadProgress.status == DownloadStatus.FAILED

    WooCard(
        modifier = Modifier
            .animateContentSize()
            .testTag("app_update_available_card"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Version transition badge
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = palette.positive.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(WooRadius.pill),
                ) {
                    SingleLineLabel(
                        text = if (isFa) {
                            "${PersianNumbers.formatDigits(currentVersion, true)} ← ${PersianNumbers.formatDigits(release.versionName, true)}"
                        } else {
                            "v$currentVersion → v${release.versionName}"
                        },
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = palette.positive,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                }
                if (isSkipped) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(WooRadius.pill),
                    ) {
                        SingleLineLabel(
                            text = if (isFa) "ردشده" else "Skipped",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            // Release title & date
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = release.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                if (publishedLabel.isNotBlank()) {
                    Text(
                        text = if (isFa) "تاریخ انتشار: $publishedLabel" else "Published: $publishedLabel",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Release notes (plain untrusted text — never executed as HTML/scripts)
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("app_update_release_notes"),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = if (isFa) "یادداشت‌های انتشار" else "Release notes",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = release.changelog.ifBlank {
                            if (isFa) "یادداشتی برای این نسخه ثبت نشده است." else "No release notes provided."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            // APK file details
            if (hasOfficialApk) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Android,
                            contentDescription = null,
                            tint = palette.positive,
                            modifier = Modifier.size(22.dp),
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = release.safeApkFileName,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val metaParts = buildList {
                                release.formattedApkSizeMb?.let { add(it) }
                                add(GitHubUpdateChecker.OFFICIAL_UPDATE_REPOSITORY)
                            }
                            Text(
                                text = metaParts.joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // Download progress / completion / failure state
            AnimatedVisibility(visible = isDownloading || isDownloadDone || isDownloadFailed) {
                DownloadStatusPanel(
                    progress = downloadProgress,
                    isStarting = isStartingDownload,
                    isFa = isFa,
                    onOpenDownloads = onOpenDownloads,
                    onRetry = onDownload,
                )
            }

            // Primary / Secondary actions
            if (hasOfficialApk) {
                AdaptiveTwoButtonRow(
                    minEffectivePerButtonDp = 152f,
                    primaryFirstWhenStacked = true,
                    primary = { btnMod ->
                        Button(
                            onClick = onDownload,
                            enabled = !isDownloading,
                            modifier = btnMod.testTag("app_update_download_button"),
                        ) {
                            Icon(
                                imageVector = if (isDownloadDone) Icons.Outlined.Download else Icons.Outlined.Download,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            SingleLineLabel(
                                when {
                                    isDownloading -> if (isFa) "در حال دانلود..." else "Downloading..."
                                    isDownloadDone -> if (isFa) "دانلود مجدد" else "Download again"
                                    else -> if (isFa) "دانلود بروزرسانی" else "Download Update"
                                },
                            )
                        }
                    },
                    secondary = { btnMod ->
                        OutlinedButton(
                            onClick = onOpenGitHub,
                            modifier = btnMod.testTag("app_update_view_github_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            SingleLineLabel(if (isFa) "مشاهده در گیت‌هاب" else "View on GitHub")
                        }
                    },
                )
            } else {
                OutlinedButton(
                    onClick = onOpenGitHub,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("app_update_view_github_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    SingleLineLabel(if (isFa) "مشاهده در گیت‌هاب" else "View on GitHub")
                }
            }

            if (isDownloadDone) {
                FilledTonalButton(
                    onClick = onOpenDownloads,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("app_update_open_downloads_button"),
                ) {
                    Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    SingleLineLabel(if (isFa) "باز کردن دانلودها برای نصب" else "Open Downloads to install")
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            // Later vs Skip this version
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            ) {
                TextButton(
                    onClick = onSkipVersion,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("app_update_skip_version_button"),
                ) {
                    Icon(Icons.Outlined.SkipNext, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    SingleLineLabel(if (isFa) "رد کردن این نسخه" else "Skip this version")
                }
                TextButton(
                    onClick = onLater,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("app_update_later_button"),
                ) {
                    SingleLineLabel(if (isFa) "بعداً" else "Later")
                }
            }
        }
    }
}

@Composable
private fun DownloadStatusPanel(
    progress: DownloadProgressSnapshot,
    isStarting: Boolean,
    isFa: Boolean,
    onOpenDownloads: () -> Unit,
    onRetry: () -> Unit,
) {
    val palette = rememberWooAnalyticsPalette()
    val (bgColor, fgColor, titleText) = when {
        isStarting || progress.status == DownloadStatus.PENDING -> Triple(
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            MaterialTheme.colorScheme.primary,
            if (isFa) "در حال آماده‌سازی دانلود..." else "Preparing download...",
        )
        progress.status == DownloadStatus.RUNNING -> Triple(
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            MaterialTheme.colorScheme.primary,
            if (isFa) "در حال دانلود فایل APK..." else "Downloading APK...",
        )
        progress.status == DownloadStatus.PAUSED -> Triple(
            palette.warning.copy(alpha = 0.14f),
            palette.warning,
            if (isFa) "دانلود موقتاً متوقف شده است" else "Download paused",
        )
        progress.status == DownloadStatus.SUCCESSFUL -> Triple(
            palette.positive.copy(alpha = 0.14f),
            palette.positive,
            if (isFa) "دانلود کامل شد — برای نصب تأیید شما لازم است" else "Download complete — user confirmation required to install",
        )
        progress.status == DownloadStatus.FAILED -> Triple(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            if (progress.integrityError) {
                if (isFa) "فایل دانلودشده ناقص یا نامعتبر است. لطفاً دوباره تلاش کنید."
                else "Downloaded APK is incomplete or invalid. Please retry."
            } else {
                if (isFa) "دانلود فایل APK ناموفق بود" else "APK download failed"
            },
        )
        else -> return
    }

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite }
            .testTag("app_update_download_status"),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = titleText,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = fgColor,
            )
            if (isStarting || progress.isActive) {
                val fraction = progress.progressFraction
                if (fraction != null) {
                    LinearProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    val pct = (fraction * 100f).toInt()
                    val dlMb = String.format(Locale.US, "%.1f", progress.bytesDownloaded / (1024.0 * 1024.0))
                    val totMb = String.format(Locale.US, "%.1f", progress.totalBytes / (1024.0 * 1024.0))
                    Text(
                        text = "$pct%  ($dlMb / $totMb MB)",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
            if (progress.status == DownloadStatus.SUCCESSFUL) {
                Text(
                    text = if (isFa) {
                        "روی اعلان تکمیل دانلود یا دکمه «باز کردن دانلودها» بزنید. نصب توسط سیستم اندروید و با تأیید صریح شما انجام می‌شود."
                    } else {
                        "Tap the completed download notification or Open Downloads. Android requires your explicit confirmation before installing."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (progress.status == DownloadStatus.FAILED) {
                TextButton(
                    onClick = onRetry,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    SingleLineLabel(if (isFa) "تلاش مجدد" else "Retry download")
                }
            } else if (progress.status == DownloadStatus.SUCCESSFUL) {
                TextButton(
                    onClick = onOpenDownloads,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    SingleLineLabel(if (isFa) "باز کردن دانلودها" else "Open Downloads")
                }
            }
        }
    }
}

@Composable
private fun UpToDateCard(
    currentVersion: String,
    latestTag: String,
    lastCheckLabel: String,
    isFa: Boolean,
    isChecking: Boolean,
    onCheckNow: () -> Unit,
) {
    val palette = rememberWooAnalyticsPalette()
    WooCard(modifier = Modifier.testTag("app_update_up_to_date_card")) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(palette.positive.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircleOutline,
                    contentDescription = null,
                    tint = palette.positive,
                    modifier = Modifier.size(30.dp),
                )
            }
            Text(
                text = if (isFa) "برنامه شما به‌روز است." else "Your app is up to date.",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = if (isFa) {
                    "نسخه نصب‌شده: ${PersianNumbers.formatDigits(currentVersion, true)} • آخرین انتشار رسمی: $latestTag"
                } else {
                    "Installed: v$currentVersion • Latest official release: $latestTag"
                },
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = if (isFa) "آخرین بررسی: $lastCheckLabel" else "Last checked: $lastCheckLabel",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            OutlinedButton(
                onClick = onCheckNow,
                enabled = !isChecking,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("app_update_check_now_button"),
            ) {
                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                SingleLineLabel(if (isFa) "بررسی مجدد" else "Check again")
            }
        }
    }
}

@Composable
private fun UpdateErrorCard(
    errorKind: UpdateErrorKind?,
    message: String,
    isFa: Boolean,
    hasFallbackRelease: Boolean,
    releaseWithoutApk: GitHubReleaseInfo?,
    onRetry: () -> Unit,
    onOpenGitHub: (String) -> Unit,
) {
    val icon = when (errorKind) {
        UpdateErrorKind.OFFLINE -> Icons.Outlined.CloudOff
        UpdateErrorKind.RATE_LIMITED, UpdateErrorKind.NO_APK_ASSET -> Icons.Outlined.HourglassTop
        else -> Icons.Outlined.ErrorOutline
    }
    val containerColor = when (errorKind) {
        UpdateErrorKind.OFFLINE, UpdateErrorKind.RATE_LIMITED, UpdateErrorKind.NO_APK_ASSET ->
            MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.errorContainer
    }
    val contentColor = when (errorKind) {
        UpdateErrorKind.OFFLINE, UpdateErrorKind.RATE_LIMITED, UpdateErrorKind.NO_APK_ASSET ->
            MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onErrorContainer
    }

    Surface(
        color = containerColor,
        shape = RoundedCornerShape(WooRadius.card),
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite }
            .testTag("app_update_error_card"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(20.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = contentColor,
                    )
                    if (hasFallbackRelease) {
                        Text(
                            text = if (isFa) {
                                "اطلاعات آخرین نسخه تأییدشده قبلی حفظ شده است."
                            } else {
                                "Showing the last verified release information."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = contentColor.copy(alpha = 0.85f),
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    onClick = onRetry,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    SingleLineLabel(if (isFa) "تلاش مجدد" else "Retry")
                }
                if (releaseWithoutApk != null) {
                    TextButton(
                        onClick = { onOpenGitHub(releaseWithoutApk.htmlUrl) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        SingleLineLabel(if (isFa) "مشاهده در گیت‌هاب" else "View on GitHub")
                    }
                }
            }
        }
    }
}

@Composable
private fun OfficialSourceCard(
    isFa: Boolean,
    onOpenGitHub: () -> Unit,
) {
    val palette = rememberWooAnalyticsPalette()
    WooCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Verified,
                    contentDescription = null,
                    tint = palette.positive,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = if (isFa) "منبع رسمی بروزرسانی" else "Official update source",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = GitHubUpdateChecker.OFFICIAL_UPDATE_REPO_URL,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Security,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = if (isFa) {
                        "دانلود تنها از طریق HTTPS و مدیر دانلود سیستم اندروید انجام می‌شود. پسوند .apk به تنهایی اصالت امضای فایل را تضمین نمی‌کند؛ لطفاً همیشه از مخزن رسمی دانلود کنید و توجه داشته باشید که در حال حاضر خروجی خودکار GitHub Actions با کلید debug امضا می‌شود و برای ارتقای بدون خطا، ثبات کلید امضا ضروری است."
                    } else {
                        "Downloads use HTTPS via Android DownloadManager with no silent install permissions. A .apk filename alone does not prove cryptographic authenticity—always rely on the official repository. Note: GitHub Actions currently publishes a debug-signed APK; a consistent signing identity is required for in-place upgrades."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(
                onClick = onOpenGitHub,
                modifier = Modifier
                    .align(Alignment.End)
                    .heightIn(min = 48.dp)
                    .testTag("app_update_official_repo_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                SingleLineLabel(if (isFa) "مشاهده در گیت‌هاب" else "View on GitHub")
            }
        }
    }
}
