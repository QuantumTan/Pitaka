package com.pitaka.app.ui.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.pitaka.app.domain.model.AppUpdateState
import com.pitaka.app.domain.model.formatUpdateByteSize
import com.pitaka.app.ui.components.PitakaLogoMark
import com.pitaka.app.ui.components.PitakaMotion
import com.pitaka.app.ui.components.rememberReducedMotionEnabled
import com.pitaka.app.ui.theme.PitakaThemeDefaults
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppUpdateDialog(
    state: AppUpdateState,
    onUpdateNow: () -> Unit,
    onLater: () -> Unit,
    onCancelDownload: () -> Unit,
    onOpenInstallPermissionSettings: () -> Unit,
    onInstallNow: () -> Unit,
    onRetry: () -> Unit,
    onDismissError: () -> Unit,
    onCancelInstall: () -> Unit = onLater,
    onRetryInstall: () -> Unit = onInstallNow,
    onOpenBackup: () -> Unit = onDismissError,
) {
    val visibleState = when (state) {
        is AppUpdateState.Available -> if (state.showDialog) state else null
        is AppUpdateState.Downloading,
        is AppUpdateState.NeedsInstallPermission,
        is AppUpdateState.ReadyToInstall,
        is AppUpdateState.Installing,
        is AppUpdateState.Error -> state
        AppUpdateState.Idle,
        is AppUpdateState.Checking,
        is AppUpdateState.UpToDate -> null
    } ?: return

    val reducedMotion = rememberReducedMotionEnabled()
    val extended = PitakaThemeDefaults.colors
    val isLocked = visibleState is AppUpdateState.Downloading || visibleState is AppUpdateState.Installing
    val onDismissRequest: () -> Unit = when (visibleState) {
        is AppUpdateState.Available,
        is AppUpdateState.NeedsInstallPermission,
        is AppUpdateState.ReadyToInstall -> onLater
        is AppUpdateState.Error -> onDismissError
        is AppUpdateState.Downloading,
        is AppUpdateState.Installing -> ({})
        else -> ({})
    }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        shape = MaterialTheme.shapes.large,
        properties = DialogProperties(
            dismissOnBackPress = !isLocked,
            dismissOnClickOutside = !isLocked,
        ),
        title = {
            AnimatedContent(
                targetState = visibleState,
                contentKey = { stateKey(it) },
                transitionSpec = {
                    if (reducedMotion) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        fadeIn(tween(PitakaMotion.StateMs, easing = PitakaMotion.EaseOutExpo)) togetherWith
                            fadeOut(tween(PitakaMotion.ExitMs, easing = PitakaMotion.EaseOutExpo))
                    }
                },
                label = "updateDialogTitle",
            ) { current ->
                val titleText = when (current) {
                    is AppUpdateState.Available -> "Update available"
                    is AppUpdateState.Downloading -> "Downloading update…"
                    is AppUpdateState.NeedsInstallPermission -> "Allow app installs"
                    is AppUpdateState.ReadyToInstall -> "Ready to install"
                    is AppUpdateState.Installing -> "Preparing update…"
                    is AppUpdateState.Error -> current.title
                    else -> ""
                }
                Text(
                    text = titleText,
                    style = MaterialTheme.typography.titleLarge,
                )
            }
        },
        text = {
            AnimatedContent(
                targetState = visibleState,
                contentKey = { stateKey(it) },
                transitionSpec = {
                    if (reducedMotion) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        fadeIn(tween(PitakaMotion.StateMs, easing = PitakaMotion.EaseOutExpo)) togetherWith
                            fadeOut(tween(PitakaMotion.ExitMs, easing = PitakaMotion.EaseOutExpo))
                    }
                },
                label = "updateDialogBody",
            ) { current ->
                when (current) {
                    is AppUpdateState.Available -> {
                        val sizeLabel = formatUpdateByteSize(current.update.apkSizeBytes)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 280.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            UpdateReleaseHeader(
                                versionName = current.update.versionName,
                                currentVersionName = current.currentVersionName,
                                sizeLabel = sizeLabel,
                            )
                            val notes = current.update.releaseNotes.ifBlank {
                                "A newer version of Pitaka is ready to download and install. Your wallets and history stay safe on your phone."
                            }
                            Text(
                                text = notes,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    is AppUpdateState.Downloading -> {
                        val fraction = current.progressFraction
                        val percent = fraction?.let { (it * 100f).roundToInt().coerceIn(0, 100) }
                        val milestonePercent = percent?.let { (it / 25) * 25 }
                        val downloadedLabel = formatUpdateByteSize(current.downloadedBytes)
                        val totalLabel = formatUpdateByteSize(current.totalBytes)
                        val milestoneAnnouncement = if (milestonePercent != null) {
                            "Downloading update, $milestonePercent percent complete"
                        } else {
                            "Starting update download"
                        }

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            UpdateReleaseHeader(versionName = current.update.versionName)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .semantics {
                                        liveRegion = LiveRegionMode.Polite
                                        contentDescription = milestoneAnnouncement
                                    },
                            ) {
                                if (fraction != null) {
                                    LinearProgressIndicator(
                                        progress = { fraction },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                } else {
                                    LinearProgressIndicator(
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                            if (percent != null) {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = "$percent%",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontFeatureSettings = "tnum",
                                        ),
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    if (downloadedLabel.isNotEmpty() && totalLabel.isNotEmpty()) {
                                        Text(
                                            text = "$downloadedLabel of $totalLabel",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFeatureSettings = "tnum",
                                            ),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = if (downloadedLabel.isNotEmpty()) {
                                        "$downloadedLabel downloaded"
                                    } else {
                                        "Starting download…"
                                    },
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    is AppUpdateState.NeedsInstallPermission -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 280.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            UpdateReleaseHeader(versionName = current.update.versionName)
                            Text(
                                text = "Pitaka v${current.update.versionName} is downloaded and ready.",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Turn on \"Allow from this source\" for Pitaka in Android settings once, then come back to finish updating.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    is AppUpdateState.ReadyToInstall -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 280.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            UpdateReleaseHeader(versionName = current.update.versionName)
                            Text(
                                text = "Pitaka v${current.update.versionName} is downloaded. Tap Install update to apply it without losing your data.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    is AppUpdateState.Installing -> {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            UpdateReleaseHeader(versionName = current.update.versionName)
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            Text(
                                text = "Opening Android installer…",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            )
                        }
                    }

                    is AppUpdateState.Error -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 320.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = current.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            current.guidance?.takeIf { it.isNotBlank() }?.let { guidance ->
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = extended.control,
                                    border = BorderStroke(1.dp, extended.divider),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Info,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier
                                                .padding(top = 1.dp)
                                                .size(18.dp),
                                        )
                                        Text(
                                            text = guidance,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                            current.technicalDetail?.takeIf { it.isNotBlank() }?.let { detail ->
                                Text(
                                    text = "Details: $detail",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                        }
                    }

                    else -> Unit
                }
            }
        },
        dismissButton = when (visibleState) {
            is AppUpdateState.Available,
            is AppUpdateState.NeedsInstallPermission,
            is AppUpdateState.ReadyToInstall -> ({
                TextButton(
                    onClick = onLater,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Later")
                }
            })
            is AppUpdateState.Error -> ({
                TextButton(
                    onClick = onDismissError,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Close")
                }
            })
            else -> null
        },
        confirmButton = {
            when (visibleState) {
                is AppUpdateState.Available -> {
                    Button(
                        onClick = onUpdateNow,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Download update", fontWeight = FontWeight.SemiBold)
                    }
                }
                is AppUpdateState.Downloading -> {
                    TextButton(
                        onClick = onCancelDownload,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Cancel")
                    }
                }
                is AppUpdateState.NeedsInstallPermission -> {
                    FilledTonalButton(
                        onClick = onOpenInstallPermissionSettings,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Open settings", fontWeight = FontWeight.SemiBold)
                    }
                }
                is AppUpdateState.ReadyToInstall -> {
                    Button(
                        onClick = onInstallNow,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Install update", fontWeight = FontWeight.SemiBold)
                    }
                }
                is AppUpdateState.Installing -> {
                    TextButton(
                        onClick = onCancelInstall,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Cancel")
                    }
                }
                is AppUpdateState.Error -> {
                    val primaryLabel: String
                    val primaryAction: () -> Unit
                    when {
                        visibleState.suggestsBackupAndReinstall -> {
                            primaryLabel = "Open backup"
                            primaryAction = onOpenBackup
                        }
                        visibleState.canRetryDownload -> {
                            primaryLabel = "Download again"
                            primaryAction = onRetry
                        }
                        visibleState.canRetryInstall -> {
                            primaryLabel = "Try install again"
                            primaryAction = onRetryInstall
                        }
                        else -> {
                            primaryLabel = "Try again"
                            primaryAction = onRetry
                        }
                    }
                    FilledTonalButton(
                        onClick = primaryAction,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(primaryLabel, fontWeight = FontWeight.SemiBold)
                    }
                }
                else -> Unit
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UpdateReleaseHeader(
    versionName: String,
    currentVersionName: String? = null,
    sizeLabel: String = "",
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PitakaLogoMark(size = 28.dp)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = "Pitaka v$versionName",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
            if (currentVersionName != null || sizeLabel.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (currentVersionName != null) {
                        Text(
                            text = "Current v$currentVersionName",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (sizeLabel.isNotEmpty()) {
                        Text(
                            text = sizeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

private fun stateKey(state: AppUpdateState): String = when (state) {
    is AppUpdateState.Available -> "available"
    is AppUpdateState.Downloading -> "downloading"
    is AppUpdateState.NeedsInstallPermission -> "permission"
    is AppUpdateState.ReadyToInstall -> "ready"
    is AppUpdateState.Installing -> "installing"
    is AppUpdateState.Error -> "error_${state.kind.name}"
    else -> "other"
}
