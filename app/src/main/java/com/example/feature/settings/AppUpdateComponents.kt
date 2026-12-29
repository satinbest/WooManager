package com.example.feature.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.core.common.ExternalActions
import com.example.core.designsystem.AdaptiveTwoButtonRow
import com.example.core.designsystem.ResponsiveFormDialog
import com.example.core.designsystem.SectionHeader
import com.example.core.designsystem.SingleLineLabel
import com.example.core.designsystem.WooCard
import com.example.core.localization.AppLanguage
import com.example.core.localization.JalaliCalendar
import com.example.core.localization.PersianNumbers
import com.example.core.network.GitHubReleaseInfo
import com.example.ui.WooAppViewModel
import com.example.ui.theme.StatusCompleted
import java.time.ZoneId

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppUpdateDialog(
    release: GitHubReleaseInfo,
    isFa: Boolean,
    calendarType: com.example.core.localization.CalendarType,
    language: AppLanguage,
    onDismiss: (skipThisVersion: Boolean) -> Unit,
) {
    val context = LocalContext.current
    val currentVer = BuildConfig.VERSION_NAME
    val publishedLabel = remember(release.publishedAt, calendarType, language) {
        if (release.publishedAt.isBlank()) ""
        else JalaliCalendar.formatDateTime(release.publishedAt, ZoneId.systemDefault(), calendarType, language)
    }

    ResponsiveFormDialog(
        onDismissRequest = { onDismiss(false) },
        icon = {
            Icon(
                imageVector = Icons.Outlined.SystemUpdate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(30.dp),
            )
        },
        title = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = if (isFa) "نسخه جدید WooManager آماده است" else "New Update Available",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(10.dp),
                ) {
                    SingleLineLabel(
                        text = if (isFa) {
                            "${PersianNumbers.formatDigits(currentVer, true)}  ←  ${PersianNumbers.formatDigits(release.versionName, true)}"
                        } else {
                            "v$currentVer → v${release.versionName}"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (release.title.isNotBlank() || publishedLabel.isNotBlank()) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (release.title.isNotBlank()) {
                            Text(
                                text = release.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        if (publishedLabel.isNotBlank()) {
                            Text(
                                text = publishedLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // Release notes / changelog
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = if (isFa) "تغییرات این نسخه:" else "What's new:",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = release.changelog.ifBlank {
                                if (isFa) "توضیحاتی برای این نسخه ثبت نشده است." else "No release notes provided."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                if (!release.apkFileName.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            Icons.Outlined.Android,
                            contentDescription = null,
                            tint = StatusCompleted,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = buildString {
                                append(release.apkFileName)
                                release.formattedApkSizeMb?.let { append(" ($it)") }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                Text(
                    text = if (isFa) {
                        "فایل با فرمت واقعی APK و توسط مدیر دانلود اندروید ذخیره می‌شود تا با پسوند .bin دانلود نشود. پس از پایان دانلود، روی اعلان آن بزنید تا نصب شود."
                    } else {
                        "Downloaded via Android DownloadManager with the real .apk MIME type (never .bin). Tap the completed notification to install."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (release.apkDownloadUrl != null && release.apkDownloadUrl != release.htmlUrl) {
                    TextButton(
                        onClick = { ExternalActions.openHttpsUrl(context, release.htmlUrl) },
                        modifier = Modifier
                            .align(Alignment.Start)
                            .heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        SingleLineLabel(if (isFa) "مشاهده در گیت‌هاب" else "View on GitHub")
                    }
                }
            }
        },
        confirmButton = { btnMod ->
            Button(
                onClick = {
                    val downloadUrl = release.apkDownloadUrl
                    if (!downloadUrl.isNullOrBlank()) {
                        ExternalActions.downloadApkViaSystemManager(
                            context = context,
                            url = downloadUrl,
                            fileName = release.safeApkFileName,
                            title = release.safeApkFileName,
                            description = if (isFa) "در حال دانلود فایل APK نسخه ${release.versionName}"
                            else "Downloading WooManager ${release.versionName} APK",
                        )
                    } else {
                        ExternalActions.openHttpsUrl(context, release.htmlUrl)
                    }
                    onDismiss(false)
                },
                modifier = btnMod.testTag("download_update_button"),
            ) {
                Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                SingleLineLabel(if (isFa) "دانلود فایل APK" else "Download APK")
            }
        },
        extraDismissButton = { btnMod ->
            TextButton(
                onClick = { onDismiss(true) },
                modifier = btnMod.testTag("skip_update_button"),
            ) {
                SingleLineLabel(if (isFa) "رد کردن" else "Skip")
            }
        },
        dismissButton = { btnMod ->
            TextButton(
                onClick = { onDismiss(false) },
                modifier = btnMod,
            ) {
                SingleLineLabel(if (isFa) "بعداً" else "Later")
            }
        },
    )
}

@Composable
fun AppUpdateSectionCard(
    viewModel: WooAppViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val isFa = settings.language == AppLanguage.FA
    var repoInput by remember(settings.githubRepoSlug) { mutableStateOf(settings.githubRepoSlug) }

    val spin = if (updateState.isChecking) {
        val inf = rememberInfiniteTransition(label = "update_spin")
        inf.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(850, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "update_rotate",
        ).value
    } else 0f

    WooCard(modifier = modifier.animateContentSize()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                SectionHeader(
                    title = if (isFa) "بروزرسانی برنامه (GitHub Releases)" else "App Updates (GitHub Releases)",
                )
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(8.dp),
                ) {
                    SingleLineLabel(
                        text = if (isFa) {
                            "نسخه ${PersianNumbers.formatDigits(BuildConfig.VERSION_NAME, true)}"
                        } else {
                            "v${BuildConfig.VERSION_NAME}"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            Text(
                text = if (isFa) {
                    "آدرس مخزن گیت‌هاب پروژه را وارد کنید تا هنگام انتشار نسخه جدید، لیست تغییرات نمایش داده شده و لینک دانلود مستقیم باز شود."
                } else {
                    "Set the project's GitHub repository to check for new releases, view release notes, and open the APK download link."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedTextField(
                value = repoInput,
                onValueChange = { repoInput = it },
                label = { Text(if (isFa) "مخزن گیت‌هاب (owner/repo یا URL)" else "GitHub repo (owner/repo or URL)") },
                placeholder = { Text("username/WooManager") },
                leadingIcon = { Icon(Icons.Outlined.Code, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("github_repo_input"),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (isFa) "بررسی خودکار هنگام باز کردن برنامه" else "Auto-check on launch",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = settings.autoCheckUpdates,
                    onCheckedChange = { viewModel.setAutoCheckUpdates(it) },
                    modifier = Modifier.testTag("auto_check_updates_switch"),
                )
            }

            AnimatedVisibility(visible = updateState.availableRelease != null) {
                val rel = updateState.availableRelease
                if (rel != null) {
                    Surface(
                        color = StatusCompleted.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isFa) "نسخه جدید ${rel.tagName} منتشر شده است!" else "New version ${rel.tagName} available!",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = StatusCompleted,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = if (isFa) "برای مشاهده تغییرات و دانلود کلیک کنید" else "Tap to view changelog & download",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(
                                onClick = { viewModel.openUpdateDialog() },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("view_available_update_button"),
                            ) {
                                SingleLineLabel(if (isFa) "مشاهده" else "View")
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(visible = updateState.upToDateTag != null) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Outlined.CheckCircleOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = if (isFa) "شما روی آخرین نسخه (${updateState.upToDateTag}) هستید."
                            else "You are on the latest release (${updateState.upToDateTag}).",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            AnimatedVisibility(visible = !updateState.errorMessage.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = updateState.errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }

            val rel = updateState.availableRelease
            if (rel != null && rel.hasApkAsset) {
                AdaptiveTwoButtonRow(
                    minEffectivePerButtonDp = 148f,
                    primaryFirstWhenStacked = true,
                    primary = { btnMod ->
                        Button(
                            onClick = { viewModel.saveGithubRepoSlug(repoInput, checkNow = true) },
                            enabled = !updateState.isChecking,
                            modifier = btnMod.testTag("save_and_check_update_button"),
                        ) {
                            Icon(
                                imageVector = if (updateState.isChecking) Icons.Outlined.Sync else Icons.Outlined.SystemUpdateAlt,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(18.dp)
                                    .rotate(spin),
                            )
                            Spacer(Modifier.width(6.dp))
                            SingleLineLabel(
                                if (updateState.isChecking) {
                                    if (isFa) "در حال بررسی..." else "Checking..."
                                } else {
                                    if (isFa) "ذخیره و بررسی" else "Check Update"
                                },
                            )
                        }
                    },
                    secondary = { btnMod ->
                        FilledTonalButton(
                            onClick = {
                                ExternalActions.downloadApkViaSystemManager(
                                    context = context,
                                    url = rel.apkDownloadUrl!!,
                                    fileName = rel.safeApkFileName,
                                    title = rel.safeApkFileName,
                                    description = if (isFa) "در حال دانلود فایل APK نسخه ${rel.versionName}"
                                    else "Downloading WooManager ${rel.versionName} APK",
                                )
                                viewModel.emitMessage(
                                    if (isFa) "دانلود ${rel.safeApkFileName} آغاز شد؛ پس از اتمام روی اعلان آن بزنید."
                                    else "Downloading ${rel.safeApkFileName}; tap the notification when done."
                                )
                            },
                            modifier = btnMod.testTag("quick_download_update_button"),
                        ) {
                            Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            SingleLineLabel(if (isFa) "دانلود APK" else "Get APK")
                        }
                    },
                )
            } else {
                Button(
                    onClick = { viewModel.saveGithubRepoSlug(repoInput, checkNow = true) },
                    enabled = !updateState.isChecking,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("save_and_check_update_button"),
                ) {
                    Icon(
                        imageVector = if (updateState.isChecking) Icons.Outlined.Sync else Icons.Outlined.SystemUpdateAlt,
                        contentDescription = null,
                        modifier = Modifier
                            .size(18.dp)
                            .rotate(spin),
                    )
                    Spacer(Modifier.width(6.dp))
                    SingleLineLabel(
                        if (updateState.isChecking) {
                            if (isFa) "در حال بررسی..." else "Checking..."
                        } else {
                            if (isFa) "ذخیره و بررسی" else "Check Update"
                        },
                    )
                }
            }
        }
    }
}
