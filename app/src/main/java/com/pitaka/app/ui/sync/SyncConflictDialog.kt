package com.pitaka.app.ui.sync

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pitaka.app.domain.model.SyncConflictResolution
import com.pitaka.app.domain.model.SyncConflictSummary
import com.pitaka.app.ui.components.PitakaModalSheet
import com.pitaka.app.ui.components.PrimaryButton
import com.pitaka.app.ui.components.SecondaryButton
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ConflictDateFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MMM d, yyyy · h:mm a", Locale.US)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SyncConflictDialog(
    conflict: SyncConflictSummary,
    isResolving: Boolean,
    onResolve: (SyncConflictResolution) -> Unit,
    onDismiss: () -> Unit,
) {
    val isRemoteEmpty = conflict.remoteWalletCount == 0 && conflict.remoteTransactionCount == 0
    val cloudUpdatedLabel = remember(conflict.remoteUpdatedAtMillis) {
        if (conflict.remoteUpdatedAtMillis > 0L) {
            Instant.ofEpochMilli(conflict.remoteUpdatedAtMillis)
                .atZone(ZoneId.systemDefault())
                .format(ConflictDateFormatter)
        } else {
            null
        }
    }

    PitakaModalSheet(
        onDismissRequest = { if (!isResolving) onDismiss() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (isRemoteEmpty) "Existing data on this phone" else "Cloud data found",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = if (isRemoteEmpty) {
                    "This phone has Pitaka records from a previous session, while ${conflict.accountEmail} has no cloud data yet. Choose whether to start fresh for this account or upload this phone's data."
                } else {
                    "Both this phone and ${conflict.accountEmail} already have Pitaka records. Choose how to combine them before auto-sync resumes."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SnapshotSummaryCard(
                    icon = Icons.Outlined.PhoneAndroid,
                    title = "This phone",
                    wallets = conflict.localWalletCount,
                    transactions = conflict.localTransactionCount,
                    footer = "Local device",
                    modifier = Modifier.weight(1f),
                )
                SnapshotSummaryCard(
                    icon = Icons.Outlined.Cloud,
                    title = "Cloud",
                    wallets = conflict.remoteWalletCount,
                    transactions = conflict.remoteTransactionCount,
                    footer = if (isRemoteEmpty) "No cloud data yet" else (cloudUpdatedLabel ?: "Synced copy"),
                    modifier = Modifier.weight(1f),
                )
            }

            if (isResolving) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                    )
                    Spacer(modifier = Modifier.size(10.dp))
                    Text(
                        text = "Syncing your choice…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (isRemoteEmpty) {
                PrimaryButton(
                    text = "Start fresh for this account",
                    enabled = !isResolving,
                    onClick = { onResolve(SyncConflictResolution.USE_CLOUD) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sync_conflict_cloud"),
                )

                SecondaryButton(
                    text = "Upload this phone's data",
                    enabled = !isResolving,
                    onClick = { onResolve(SyncConflictResolution.KEEP_LOCAL) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sync_conflict_local"),
                )
            } else {
                PrimaryButton(
                    text = "Merge both (Recommended)",
                    enabled = !isResolving,
                    onClick = { onResolve(SyncConflictResolution.MERGE_BOTH) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sync_conflict_merge"),
                )

                SecondaryButton(
                    text = "Use cloud data",
                    enabled = !isResolving,
                    onClick = { onResolve(SyncConflictResolution.USE_CLOUD) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sync_conflict_cloud"),
                )

                SecondaryButton(
                    text = "Keep this phone's data",
                    enabled = !isResolving,
                    onClick = { onResolve(SyncConflictResolution.KEEP_LOCAL) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sync_conflict_local"),
                )
            }

            TextButton(
                onClick = onDismiss,
                enabled = !isResolving,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .testTag("sync_conflict_later"),
            ) {
                Text("Decide later")
            }
        }
    }
}

@Composable
private fun SnapshotSummaryCard(
    icon: ImageVector,
    title: String,
    wallets: Int,
    transactions: Int,
    footer: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (wallets == 1) "1 wallet" else "$wallets wallets",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = if (transactions == 1) "1 transaction" else "$transactions transactions",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = footer,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
