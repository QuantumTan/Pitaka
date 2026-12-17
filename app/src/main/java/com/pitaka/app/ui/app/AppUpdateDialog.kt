package com.pitaka.app.ui.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.pitaka.app.domain.model.AppUpdateState
import com.pitaka.app.domain.model.formatUpdateByteSize
import kotlin.math.roundToInt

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
) {
    when (state) {
        is AppUpdateState.Available -> {
            if (!state.showDialog) return
            val sizeLabel = formatUpdateByteSize(state.update.apkSizeBytes)
            val versionSubtitle = buildString {
                append("v${state.currentVersionName} → v${state.update.versionName}")
                if (sizeLabel.isNotEmpty()) {
                    append(" · $sizeLabel")
                }
            }
            AlertDialog(
                onDismissRequest = onLater,
                shape = MaterialTheme.shapes.large,
                title = {
                    Text(
                        text = "Update available",
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = versionSubtitle,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        val notes = state.update.releaseNotes.ifBlank {
                            "A newer version of Pitaka is ready to download and install. Your wallets and history stay safe on your phone."
                        }
                        Text(
                            text = notes,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = onLater,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Later")
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = onUpdateNow,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Update now", fontWeight = FontWeight.SemiBold)
                    }
                },
            )
        }

        is AppUpdateState.Downloading -> {
            val fraction = state.progressFraction
            val progressLine = buildString {
                if (fraction != null) {
                    append("${(fraction * 100f).roundToInt()}%")
                    val downloadedLabel = formatUpdateByteSize(state.downloadedBytes)
                    val totalLabel = formatUpdateByteSize(state.totalBytes)
                    if (downloadedLabel.isNotEmpty() && totalLabel.isNotEmpty()) {
                        append(" · $downloadedLabel / $totalLabel")
                    }
                } else {
                    val downloadedLabel = formatUpdateByteSize(state.downloadedBytes)
                    append(if (downloadedLabel.isNotEmpty()) "$downloadedLabel downloaded" else "Starting download…")
                }
            }
            AlertDialog(
                onDismissRequest = {},
                shape = MaterialTheme.shapes.large,
                properties = DialogProperties(
                    dismissOnBackPress = false,
                    dismissOnClickOutside = false,
                ),
                title = {
                    Text(
                        text = "Downloading update…",
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                text = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Pitaka v${state.update.versionName}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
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
                        Text(
                            text = progressLine,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = onCancelDownload,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Cancel")
                    }
                },
            )
        }

        is AppUpdateState.NeedsInstallPermission -> {
            AlertDialog(
                onDismissRequest = onLater,
                shape = MaterialTheme.shapes.large,
                title = {
                    Text(
                        text = "Allow app installs",
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Pitaka v${state.update.versionName} is downloaded and ready.",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "Turn on \"Allow from this source\" for Pitaka in Android settings once, then come back to finish updating.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = onLater,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Later")
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = onOpenInstallPermissionSettings,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Open settings", fontWeight = FontWeight.SemiBold)
                    }
                },
            )
        }

        is AppUpdateState.ReadyToInstall -> {
            AlertDialog(
                onDismissRequest = onLater,
                shape = MaterialTheme.shapes.large,
                title = {
                    Text(
                        text = "Ready to install",
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Pitaka v${state.update.versionName} is downloaded. Tap Install update to apply it without losing your data.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = onLater,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Later")
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = onInstallNow,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Install update", fontWeight = FontWeight.SemiBold)
                    }
                },
            )
        }

        is AppUpdateState.Error -> {
            AlertDialog(
                onDismissRequest = onDismissError,
                shape = MaterialTheme.shapes.large,
                title = {
                    Text(
                        text = "Update issue",
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = onDismissError,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Close")
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = onRetry,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Try again", fontWeight = FontWeight.SemiBold)
                    }
                },
            )
        }

        AppUpdateState.Idle,
        is AppUpdateState.Checking,
        is AppUpdateState.UpToDate -> Unit
    }
}
