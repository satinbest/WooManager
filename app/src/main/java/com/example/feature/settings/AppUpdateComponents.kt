package com.example.feature.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.core.common.ExternalActions
import com.example.core.designsystem.AdaptiveTwoButtonRow
import com.example.core.designsystem.SectionHeader
import com.example.core.designsystem.SingleLineLabel
import com.example.core.designsystem.WooCard
import com.example.core.designsystem.WooRadius
import com.example.core.designsystem.rememberReducedMotion
import com.example.core.designsystem.rememberWooAnalyticsPalette
import com.example.core.localization.AppLanguage
import com.example.core.localization.JalaliCalendar
import com.example.core.localization.PersianNumbers
import com.example.core.network.GitHubUpdateChecker
import com.example.ui.WooAppViewModel

/**
 * Compact Settings / About card for WooManager App Updates.
 *
 * Uses the fixed official repository [GitHubUpdateChecker.OFFICIAL_UPDATE_REPOSITORY] with no
 * editable repository field and delegates full release notes + APK downloading to `AppUpdateScreen`.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppUpdateSectionCard(
    viewModel: WooAppViewModel,
    onOpenUpdates: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val isFa = settings.language == AppLanguage.FA
    val palette = rememberWooAnalyticsPalette()
    val reducedMotion = rememberReducedMotion()

    val spin = if (updateState.isChecking && !reducedMotion) {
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

    val lastCheckLabel = remember(settings.lastUpdateCheckAt, settings.calendarType, settings.language) {
        if (settings.lastUpdateCheckAt > 0L) {
            JalaliCalendar.formatTimestamp(
                settings.lastUpdateCheckAt,
                calendarType = settings.calendarType,
                language = settings.language,
            )
        } else {
            if (isFa) "هنوز بررسی نشده" else "Never checked"
        }
    }

    WooCard(modifier = modifier.animateContentSize()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                SectionHeader(
                    title = if (isFa) "بروزرسانی برنامه" else "App Updates",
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
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            // Compact installed & last-checked info
            Text(
                text = if (isFa) {
                    "آخرین بررسی: $lastCheckLabel"
                } else {
                    "Last checked: $lastCheckLabel"
                },
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // Non-editable official GitHub repository row
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("official_update_repo_row"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Verified,
                        contentDescription = null,
                        tint = palette.positive,
                        modifier = Modifier.size(18.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isFa) "مخزن رسمی گیت‌هاب" else "Official GitHub repository",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = GitHubUpdateChecker.OFFICIAL_UPDATE_REPOSITORY,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    TextButton(
                        onClick = {
                            ExternalActions.openHttpsUrl(context, GitHubUpdateChecker.OFFICIAL_UPDATE_REPO_URL)
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("view_official_repo_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                            contentDescription = if (isFa) "مشاهده در گیت‌هاب" else "View on GitHub",
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        SingleLineLabel(if (isFa) "گیت‌هاب" else "GitHub")
                    }
                }
            }

            // Automatic update checks toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isFa) "بررسی خودکار بروزرسانی" else "Automatic update checks",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = if (isFa) "هنگام اجرا و هر ۲۴ ساعت در پس‌زمینه" else "On launch and roughly every 24 hours",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = settings.autoCheckUpdates,
                    onCheckedChange = { viewModel.setAutoCheckUpdates(it) },
                    modifier = Modifier.testTag("auto_check_updates_switch"),
                )
            }

            // Latest available summary (no full release notes duplicated in Settings)
            AnimatedVisibility(visible = updateState.availableRelease != null) {
                val rel = updateState.availableRelease
                if (rel != null) {
                    Surface(
                        color = palette.positive.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(WooRadius.card),
                        onClick = onOpenUpdates,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("available_update_summary_banner"),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.SystemUpdate,
                                contentDescription = null,
                                tint = palette.positive,
                                modifier = Modifier.size(20.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isFa) {
                                        "نسخه جدید ${rel.tagName} موجود است"
                                    } else {
                                        "New version ${rel.tagName} available"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.positive,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (isFa) "مشاهده یادداشت‌ها و دانلود" else "Open App Updates to review & download",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = null,
                                tint = palette.positive,
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = updateState.availableRelease == null && updateState.upToDateTag != null) {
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
                            text = if (isFa) "برنامه شما به‌روز است (${updateState.upToDateTag})."
                            else "Your app is up to date (${updateState.upToDateTag}).",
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

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            AdaptiveTwoButtonRow(
                minEffectivePerButtonDp = 148f,
                primaryFirstWhenStacked = true,
                primary = { btnMod ->
                    Button(
                        onClick = { viewModel.checkForAppUpdates(manual = true) },
                        enabled = !updateState.isChecking,
                        modifier = btnMod.testTag("check_updates_now_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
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
                                if (isFa) "بررسی بروزرسانی" else "Check now"
                            },
                        )
                    }
                },
                secondary = { btnMod ->
                    FilledTonalButton(
                        onClick = onOpenUpdates,
                        modifier = btnMod.testTag("open_app_updates_screen_button"),
                    ) {
                        Icon(Icons.Outlined.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        SingleLineLabel(if (isFa) "صفحه بروزرسانی" else "App Updates")
                    }
                },
            )
        }
    }
}
