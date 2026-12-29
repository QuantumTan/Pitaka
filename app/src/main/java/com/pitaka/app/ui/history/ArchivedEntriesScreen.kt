package com.pitaka.app.ui.history

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pitaka.app.data.media.ReceiptStorageManager
import com.pitaka.app.domain.calculator.Money
import com.pitaka.app.domain.model.HistoryEntry
import com.pitaka.app.domain.model.TransactionType
import com.pitaka.app.ui.components.CategoryIcon
import com.pitaka.app.ui.components.EmptyState
import com.pitaka.app.ui.components.LabelValueRow
import com.pitaka.app.ui.components.PitakaDivider
import com.pitaka.app.ui.components.PitakaListRow
import com.pitaka.app.ui.components.PitakaLoadingState
import com.pitaka.app.ui.components.PitakaModalSheet
import com.pitaka.app.ui.components.PrimaryButton
import com.pitaka.app.ui.components.ScreenPadding
import com.pitaka.app.ui.components.ScreenTitle
import com.pitaka.app.ui.components.pitakaScreenContentPadding
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaThemeDefaults
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ArchivedDetailDateFormatter = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.US)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ArchivedEntriesScreen(
    state: ArchivedEntriesUiState,
    onBack: () -> Unit,
    onRestoreTransaction: suspend (id: String) -> Result<Unit>,
    onRestoreTransferGroup: suspend (groupId: String) -> Result<Unit>,
    onPermanentlyDeleteTransaction: suspend (id: String) -> Result<Unit>,
    onPermanentlyDeleteTransferGroup: suspend (groupId: String) -> Result<Unit>,
    onPermanentlyDeleteAll: suspend () -> Result<Unit>,
    todayEpochDay: Long = LocalDate.now().toEpochDay(),
    modifier: Modifier = Modifier,
) {
    val extended = PitakaThemeDefaults.colors
    val scope = rememberCoroutineScope()
    val largeFont = LocalDensity.current.fontScale >= 1.35f
    val today = remember(todayEpochDay) { LocalDate.ofEpochDay(todayEpochDay) }

    var busyKey by remember { mutableStateOf<String?>(null) }
    var actionError by remember { mutableStateOf<String?>(null) }
    var inspectingEntryKey by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmDeleteEntryKey by rememberSaveable { mutableStateOf<String?>(null) }
    var showDeleteAllConfirm by rememberSaveable { mutableStateOf(false) }

    val categoryIconsById = remember(state.expenseCategories, state.incomeCategories) {
        (state.expenseCategories + state.incomeCategories).associate { it.id to it.iconKey }
    }

    val dateGroups = remember(state.dateGroups, state.entries) {
        if (state.dateGroups.isNotEmpty() || state.entries.isEmpty()) {
            state.dateGroups
        } else {
            buildHistoryDateGroups(state.entries, ZoneId.systemDefault())
        }
    }

    val listPadding = pitakaScreenContentPadding(
        includeSystemBars = true,
        topExtra = 8.dp,
        bottomExtra = 28.dp,
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = listPadding,
    ) {
        item(key = "archived_header", contentType = "header") {
            ScreenTitle(
                title = "Archived entries",
                onBack = onBack,
            )
        }

        if (state.isLoading) {
            item(key = "archived_loading", contentType = "loading") {
                PitakaLoadingState("Loading archived entries…")
            }
            return@LazyColumn
        }

        actionError?.let { err ->
            item(key = "archived_error", contentType = "error") {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = extended.negativeContainer,
                    border = BorderStroke(1.dp, extended.negative.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { liveRegion = LiveRegionMode.Polite },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.negative,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = { actionError = null },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Dismiss", color = extended.negative)
                        }
                    }
                }
            }
        }

        if (state.entries.isEmpty()) {
            item(key = "archived_empty", contentType = "empty") {
                Spacer(modifier = Modifier.height(12.dp))
                EmptyState(
                    title = "No archived entries",
                    body = "Entries you archive from Ledger or Home appear here. Restore them anytime or delete them permanently.",
                    icon = Icons.Outlined.Inventory2,
                )
            }
            return@LazyColumn
        }

        item(key = "archived_summary_strip", contentType = "summary") {
            val count = state.entries.size
            val countWord = if (count == 1) "entry" else "entries"
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = extended.fill,
                border = BorderStroke(1.dp, extended.divider),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "$count archived $countWord. Excluded from wallet balances and totals until restored.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(
                        enabled = busyKey == null,
                        onClick = { showDeleteAllConfirm = true },
                        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(
                            text = "Delete all",
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }

        dateGroups.forEach { group ->
            val dayLabel = formatDayHeader(group.date, today)
            val countLabel = if (group.entries.size == 1) "1 entry" else "${group.entries.size} entries"

            item(key = "archived_date_${group.date}", contentType = "date_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 18.dp, bottom = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = dayLabel,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .semantics { heading() },
                        )
                        Text(
                            text = countLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                    PitakaDivider()
                }
            }

            itemsIndexed(
                items = group.entries,
                key = { _, entry -> entry.stableKey },
                contentType = { _, entry ->
                    when (entry) {
                        is HistoryEntry.Single -> "archived_single"
                        is HistoryEntry.Transfer -> "archived_transfer"
                    }
                },
            ) { index, entry ->
                val isBusy = busyKey != null
                Column(modifier = Modifier.fillMaxWidth()) {
                    ArchivedEntryRow(
                        entry = entry,
                        iconHint = (entry as? HistoryEntry.Single)?.categoryId?.let { categoryIconsById[it] },
                        largeFont = largeFont,
                        actionsEnabled = !isBusy,
                        isRestoring = busyKey == "restore_${entry.stableKey}",
                        onInspect = { inspectingEntryKey = entry.stableKey },
                        onRestore = {
                            if (busyKey != null) return@ArchivedEntryRow
                            actionError = null
                            busyKey = "restore_${entry.stableKey}"
                            scope.launch {
                                val res = when (entry) {
                                    is HistoryEntry.Single -> onRestoreTransaction(entry.id)
                                    is HistoryEntry.Transfer -> onRestoreTransferGroup(entry.transferGroupId)
                                }
                                busyKey = null
                                res.onFailure { err ->
                                    actionError = err.message ?: "Could not restore entry."
                                }
                            }
                        },
                        onRequestPermanentDelete = {
                            if (busyKey == null) {
                                confirmDeleteEntryKey = entry.stableKey
                            }
                        },
                    )
                    if (index < group.entries.lastIndex) {
                        PitakaDivider(startIndent = 54.dp)
                    }
                }
            }
        }
    }

    val entryToInspect = inspectingEntryKey?.let { key ->
        state.entries.firstOrNull { it.stableKey == key }
    }
    if (entryToInspect != null) {
        ArchivedEntryDetailSheet(
            entry = entryToInspect,
            iconHint = (entryToInspect as? HistoryEntry.Single)?.categoryId?.let { categoryIconsById[it] },
            isBusy = busyKey != null,
            onDismiss = { inspectingEntryKey = null },
            onRestore = {
                if (busyKey != null) return@ArchivedEntryDetailSheet
                val target = entryToInspect
                inspectingEntryKey = null
                actionError = null
                busyKey = "restore_${target.stableKey}"
                scope.launch {
                    val res = when (target) {
                        is HistoryEntry.Single -> onRestoreTransaction(target.id)
                        is HistoryEntry.Transfer -> onRestoreTransferGroup(target.transferGroupId)
                    }
                    busyKey = null
                    res.onFailure { err ->
                        actionError = err.message ?: "Could not restore entry."
                    }
                }
            },
            onRequestPermanentDelete = {
                inspectingEntryKey = null
                confirmDeleteEntryKey = entryToInspect.stableKey
            },
        )
    }

    val entryToDelete = confirmDeleteEntryKey?.let { key ->
        state.entries.firstOrNull { it.stableKey == key }
    }
    if (entryToDelete != null) {
        val isTransfer = entryToDelete is HistoryEntry.Transfer
        val hasReceipt = (entryToDelete as? HistoryEntry.Single)?.receiptFileName != null
        val dialogTitle = if (isTransfer) "Delete transfer permanently?" else "Delete entry permanently?"
        val dialogBody = when {
            isTransfer -> "This permanently removes both transfer legs and any transfer fee. This cannot be undone."
            hasReceipt -> "This permanently removes the entry and its attached receipt photo. This cannot be undone."
            else -> "This permanently removes the entry from Pitaka. This cannot be undone."
        }
        AlertDialog(
            onDismissRequest = { if (busyKey == null) confirmDeleteEntryKey = null },
            shape = MaterialTheme.shapes.large,
            title = { Text(dialogTitle, style = MaterialTheme.typography.titleLarge) },
            text = { Text(dialogBody, style = MaterialTheme.typography.bodyMedium) },
            dismissButton = {
                TextButton(
                    enabled = busyKey == null,
                    onClick = { confirmDeleteEntryKey = null },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Cancel")
                }
            },
            confirmButton = {
                TextButton(
                    enabled = busyKey == null,
                    onClick = {
                        val target = entryToDelete
                        confirmDeleteEntryKey = null
                        actionError = null
                        busyKey = "delete_${target.stableKey}"
                        scope.launch {
                            val res = when (target) {
                                is HistoryEntry.Single -> onPermanentlyDeleteTransaction(target.id)
                                is HistoryEntry.Transfer -> onPermanentlyDeleteTransferGroup(target.transferGroupId)
                            }
                            busyKey = null
                            res.onFailure { err ->
                                actionError = err.message ?: "Could not permanently delete entry."
                            }
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Delete permanently", color = MaterialTheme.colorScheme.error)
                }
            },
        )
    }

    if (showDeleteAllConfirm && state.entries.isNotEmpty()) {
        val count = state.entries.size
        val countWord = if (count == 1) "entry" else "entries"
        AlertDialog(
            onDismissRequest = { if (busyKey == null) showDeleteAllConfirm = false },
            shape = MaterialTheme.shapes.large,
            title = { Text("Delete all archived entries?", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    "This permanently removes all $count archived $countWord and any attached receipt photos. This cannot be undone.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            dismissButton = {
                TextButton(
                    enabled = busyKey == null,
                    onClick = { showDeleteAllConfirm = false },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Cancel")
                }
            },
            confirmButton = {
                TextButton(
                    enabled = busyKey == null,
                    onClick = {
                        showDeleteAllConfirm = false
                        actionError = null
                        busyKey = "delete_all"
                        scope.launch {
                            val res = onPermanentlyDeleteAll()
                            busyKey = null
                            res.onFailure { err ->
                                actionError = err.message ?: "Could not clear archived entries."
                            }
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Delete all permanently", color = MaterialTheme.colorScheme.error)
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ArchivedEntryRow(
    entry: HistoryEntry,
    iconHint: String?,
    largeFont: Boolean,
    actionsEnabled: Boolean,
    isRestoring: Boolean,
    onInspect: () -> Unit,
    onRestore: () -> Unit,
    onRequestPermanentDelete: () -> Unit,
) {
    val extended = PitakaThemeDefaults.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp),
    ) {
        when (entry) {
            is HistoryEntry.Single -> {
                val title = singleEntryDisplayTitle(entry)
                val signedAmount = when (entry.type) {
                    TransactionType.INCOME,
                    TransactionType.TRANSFER_IN,
                    TransactionType.DEBT_BORROWED,
                    TransactionType.DEBT_REPAYMENT_IN,
                    TransactionType.ADJUSTMENT_IN -> entry.amountCentavos
                    else -> -entry.amountCentavos
                }
                val amountColor = when (entry.type) {
                    TransactionType.INCOME -> extended.positive
                    TransactionType.EXPENSE -> MaterialTheme.colorScheme.onSurface
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                val tagsSuffix = if (entry.labels.isNotEmpty()) {
                    entry.labels.joinToString(" ") { "#${it.name}" }
                } else ""
                val subtitle = listOfNotNull(
                    entry.walletName,
                    entry.note.takeIf { it.isNotBlank() },
                    tagsSuffix.takeIf { it.isNotBlank() },
                ).joinToString(", ")

                PitakaListRow(
                    title = title,
                    subtitle = subtitle,
                    onClick = onInspect,
                    modifier = Modifier.semantics {
                        customActions = listOf(
                            CustomAccessibilityAction("Restore $title entry") {
                                onRestore()
                                true
                            },
                            CustomAccessibilityAction("Delete $title permanently") {
                                onRequestPermanentDelete()
                                true
                            },
                        )
                    },
                    leading = {
                        CategoryIcon(
                            categoryName = entry.categoryName ?: title,
                            transactionType = entry.type,
                            iconHint = iconHint,
                            size = 40.dp,
                        )
                    },
                    trailing = {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (!entry.receiptFileName.isNullOrBlank()) {
                                Icon(
                                    imageVector = Icons.Outlined.PhotoCamera,
                                    contentDescription = "Has receipt photo",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            Text(
                                text = Money.formatPhp(signedAmount, showSign = entry.type == TransactionType.INCOME),
                                style = PitakaAmountStyles.row,
                                color = amountColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                )
            }

            is HistoryEntry.Transfer -> {
                val transferSpoken = buildString {
                    append("Transfer from ${entry.fromWalletName} to ${entry.toWalletName}, ${Money.formatPhp(entry.amountCentavos)}")
                    if (entry.feeCentavos > 0L) {
                        append(", transfer fee ${Money.formatPhp(entry.feeCentavos)}")
                    }
                    if (entry.note.isNotBlank()) {
                        append(", ${entry.note}")
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button, onClickLabel = "Inspect archived transfer", onClick = onInspect)
                        .semantics(mergeDescendants = true) {
                            contentDescription = transferSpoken
                            customActions = listOf(
                                CustomAccessibilityAction("Restore transfer") {
                                    onRestore()
                                    true
                                },
                                CustomAccessibilityAction("Delete transfer permanently") {
                                    onRequestPermanentDelete()
                                    true
                                },
                            )
                        }
                        .heightIn(min = 64.dp)
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CategoryIcon(
                        categoryName = null,
                        transactionType = TransactionType.TRANSFER_OUT,
                        size = 40.dp,
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "From ${entry.fromWalletName} to ${entry.toWalletName}",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val sub = buildList {
                            add("Transfer")
                            if (entry.feeCentavos > 0L) add("Fee ${Money.formatPhp(entry.feeCentavos)}")
                            if (entry.note.isNotBlank()) add(entry.note)
                        }.joinToString(", ")
                        Text(
                            text = sub,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (largeFont) {
                            Text(
                                text = Money.formatPhp(entry.amountCentavos),
                                style = PitakaAmountStyles.row,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (!largeFont) {
                        Text(
                            text = Money.formatPhp(entry.amountCentavos),
                            style = PitakaAmountStyles.row,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = if (largeFont) 0.dp else 46.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            TextButton(
                enabled = actionsEnabled,
                onClick = onRestore,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Restore,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (isRestoring) "Restoring…" else "Restore")
            }
            TextButton(
                enabled = actionsEnabled,
                onClick = onRequestPermanentDelete,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteForever,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Delete permanently", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ArchivedEntryDetailSheet(
    entry: HistoryEntry,
    iconHint: String?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onRestore: () -> Unit,
    onRequestPermanentDelete: () -> Unit,
) {
    val context = LocalContext.current
    val extended = PitakaThemeDefaults.colors
    val largeFont = LocalDensity.current.fontScale >= 1.35f
    val dateText = remember(entry.occurredAtMillis) {
        Instant.ofEpochMilli(entry.occurredAtMillis)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
            .format(ArchivedDetailDateFormatter)
    }
    val receiptFileName = (entry as? HistoryEntry.Single)?.receiptFileName
    val receiptBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = receiptFileName) {
        val fileName = receiptFileName ?: return@produceState
        value = withContext(Dispatchers.IO) {
            val file = ReceiptStorageManager.resolveFile(context, fileName) ?: return@withContext null
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, bounds)
                val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
                var sample = 1
                while (maxDim / sample > 1200) sample *= 2
                BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
                    ?.asImageBitmap()
            }.getOrNull()
        }
    }

    PitakaModalSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (entry is HistoryEntry.Transfer) "Archived transfer" else "Archived entry",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = extended.resiboPaper,
                border = BorderStroke(1.dp, extended.resiboBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                val amountLabel = when (entry) {
                    is HistoryEntry.Single -> Money.formatPhp(entry.amountCentavos)
                    is HistoryEntry.Transfer -> Money.formatPhp(entry.amountCentavos)
                }
                val entryTitle = when (entry) {
                    is HistoryEntry.Single -> singleEntryDisplayTitle(entry)
                    is HistoryEntry.Transfer -> "From ${entry.fromWalletName} to ${entry.toWalletName}"
                }
                val entrySubtitle = when (entry) {
                    is HistoryEntry.Single -> "${entry.walletName}, $dateText"
                    is HistoryEntry.Transfer -> dateText
                }
                val iconBlock: @Composable () -> Unit = {
                    when (entry) {
                        is HistoryEntry.Single -> CategoryIcon(
                            categoryName = entry.categoryName ?: entryTitle,
                            transactionType = entry.type,
                            iconHint = iconHint,
                            size = 36.dp,
                        )
                        is HistoryEntry.Transfer -> CategoryIcon(
                            categoryName = null,
                            transactionType = TransactionType.TRANSFER_OUT,
                            size = 36.dp,
                        )
                    }
                }
                if (largeFont) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            iconBlock()
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entryTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = extended.resiboInk,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = entrySubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Text(
                            text = amountLabel,
                            style = PitakaAmountStyles.section,
                            color = extended.resiboInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        iconBlock()
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entryTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = extended.resiboInk,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = entrySubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = amountLabel,
                            style = PitakaAmountStyles.row,
                            color = extended.resiboInk,
                            maxLines = 1,
                        )
                    }
                }
            }

            if (receiptBitmap != null) {
                Image(
                    bitmap = receiptBitmap!!,
                    contentDescription = "Receipt photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .clip(MaterialTheme.shapes.medium),
                )
            }

            when (entry) {
                is HistoryEntry.Single -> {
                    if (entry.note.isNotBlank()) {
                        LabelValueRow(label = "Note", value = entry.note)
                    }
                }
                is HistoryEntry.Transfer -> {
                    if (entry.feeCentavos > 0L) {
                        LabelValueRow(label = "Transfer fee", value = Money.formatPhp(entry.feeCentavos))
                    }
                    if (entry.note.isNotBlank()) {
                        LabelValueRow(label = "Note", value = entry.note)
                    }
                }
            }

            PrimaryButton(
                text = if (entry is HistoryEntry.Transfer) "Restore transfer" else "Restore entry",
                enabled = !isBusy,
                onClick = onRestore,
            )

            OutlinedButton(
                enabled = !isBusy,
                onClick = onRequestPermanentDelete,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, extended.negative),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = extended.negative),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteForever,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Delete permanently", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
