package com.pitaka.app.ui.history

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.pitaka.app.data.media.ReceiptStorageManager
import com.pitaka.app.domain.calculator.Money
import com.pitaka.app.domain.model.Category
import com.pitaka.app.domain.model.HistoryEntry
import com.pitaka.app.domain.model.TransactionType
import com.pitaka.app.domain.model.WalletWithBalance
import com.pitaka.app.ui.app.LocalSuppressNextAppLock
import com.pitaka.app.ui.components.CategoryIcon
import com.pitaka.app.ui.components.LabelValueRow
import com.pitaka.app.ui.components.PitakaChip
import com.pitaka.app.ui.components.PitakaDatePickerDialog
import com.pitaka.app.ui.components.PitakaDivider
import com.pitaka.app.ui.components.PitakaModalSheet
import com.pitaka.app.ui.components.PitakaMotion
import com.pitaka.app.ui.components.PrimaryButton
import com.pitaka.app.ui.components.ScreenPadding
import com.pitaka.app.ui.components.categoryVectorFor
import com.pitaka.app.ui.components.rememberReducedMotionEnabled
import com.pitaka.app.ui.components.walletKindIcon
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaThemeDefaults
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ReadableEditDateFormatter = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.US)

private fun resolveEditedOccurredAtMillis(
    editedDate: LocalDate,
    originalMillis: Long,
    zoneId: ZoneId = ZoneId.systemDefault(),
): Long {
    val originalZoned = Instant.ofEpochMilli(originalMillis).atZone(zoneId)
    return if (editedDate == originalZoned.toLocalDate()) {
        originalMillis
    } else {
        editedDate.atTime(originalZoned.toLocalTime()).atZone(zoneId).toInstant().toEpochMilli()
    }
}


private sealed interface ReceiptDecodeState {
    data object None : ReceiptDecodeState
    data object Loading : ReceiptDecodeState
    data class Loaded(val bitmap: ImageBitmap) : ReceiptDecodeState
    data object Missing : ReceiptDecodeState
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntryRemoveChoiceSheet(
    title: String,
    summary: String,
    canArchive: Boolean,
    nonArchivableReason: String? = null,
    archiveLabel: String = "Archive entry",
    deleteLabel: String = "Delete entry",
    onDismiss: () -> Unit,
    onArchive: () -> Unit,
    onDelete: () -> Unit,
) {
    val extended = PitakaThemeDefaults.colors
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
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = if (canArchive) {
                    "Archive hides this from Ledger and wallet balances so you can restore or permanently delete it later."
                } else {
                    nonArchivableReason ?: "This linked entry cannot be archived separately. Delete it to update the linked record."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (canArchive) {
                PrimaryButton(
                    text = archiveLabel,
                    onClick = onArchive,
                )
            }
            OutlinedButton(
                onClick = onDelete,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, extended.negative),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = extended.negative),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = deleteLabel, style = MaterialTheme.typography.labelLarge)
            }
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text("Cancel")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun EditTransactionSheet(
    entry: HistoryEntry.Single,
    wallets: List<WalletWithBalance>,
    expenseCategories: List<Category>,
    incomeCategories: List<Category>,
    onDismiss: () -> Unit,
    onSave: suspend (id: String, amountCentavos: Long, walletId: String, categoryId: String?, note: String, occurredAtMillis: Long) -> Result<Unit>,
    onUpdateReceipt: suspend (id: String, receiptFileName: String?) -> Result<Unit> = { _, _ -> Result.success(Unit) },
    onArchive: (suspend (id: String) -> Result<Unit>)? = null,
    onDelete: suspend (id: String) -> Result<Unit>,
) {
    val context = LocalContext.current
    val suppressNextAppLock = LocalSuppressNextAppLock.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val reducedMotion = rememberReducedMotionEnabled()
    val extended = PitakaThemeDefaults.colors
    val isLinked = entry.transferGroupId != null ||
        entry.debtPaymentId != null ||
        entry.type == TransactionType.DEBT_LENT ||
        entry.type == TransactionType.DEBT_BORROWED
    val categories = when (entry.type) {
        TransactionType.EXPENSE -> expenseCategories
        TransactionType.INCOME -> incomeCategories
        else -> emptyList()
    }

    val initialAmountInput = remember(entry.id, entry.amountCentavos) {
        formatCentavosForEdit(entry.amountCentavos)
    }
    val initialEpochDay = remember(entry.id, entry.occurredAtMillis) {
        Instant.ofEpochMilli(entry.occurredAtMillis).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
    }
    var amountInput by rememberSaveable(entry.id) { mutableStateOf(initialAmountInput) }
    var selectedWalletId by rememberSaveable(entry.id) { mutableStateOf(entry.walletId) }
    var selectedCategoryId by rememberSaveable(entry.id) { mutableStateOf(entry.categoryId) }
    var note by rememberSaveable(entry.id) { mutableStateOf(entry.note) }
    var selectedEpochDay by rememberSaveable(entry.id) { mutableStateOf(initialEpochDay) }
    var amountError by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showDatePicker by rememberSaveable(entry.id) { mutableStateOf(false) }
    var showDeleteConfirm by rememberSaveable(entry.id) { mutableStateOf(false) }
    var showFullReceipt by rememberSaveable(entry.id) { mutableStateOf(false) }
    var showDiscardConfirm by rememberSaveable(entry.id) { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var isReceiptBusy by remember { mutableStateOf(false) }
    var currentReceiptFileName by rememberSaveable(entry.id) { mutableStateOf(entry.receiptFileName) }
    val selectedDate = remember(selectedEpochDay) { LocalDate.ofEpochDay(selectedEpochDay) }
    val largeFont = LocalDensity.current.fontScale >= 1.35f
    val isDirty = !isLinked && (
        amountInput != initialAmountInput ||
            selectedWalletId != entry.walletId ||
            selectedCategoryId != entry.categoryId ||
            note != entry.note ||
            selectedEpochDay != initialEpochDay
        )
    val currentIsBusy by rememberUpdatedState(isSaving || isReceiptBusy)
    val currentIsDirty by rememberUpdatedState(isDirty)
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { target ->
            if (target == SheetValue.Hidden) {
                when {
                    currentIsBusy -> false
                    currentIsDirty -> {
                        showDiscardConfirm = true
                        false
                    }
                    else -> true
                }
            } else {
                true
            }
        },
    )

    val receiptDecodeState by produceState<ReceiptDecodeState>(
        initialValue = if (currentReceiptFileName == null) ReceiptDecodeState.None else ReceiptDecodeState.Loading,
        key1 = currentReceiptFileName,
    ) {
        val fileName = currentReceiptFileName
        if (fileName == null) {
            value = ReceiptDecodeState.None
            return@produceState
        }
        value = ReceiptDecodeState.Loading
        val decoded = withContext(Dispatchers.IO) {
            val file = ReceiptStorageManager.resolveFile(context, fileName)
                ?: return@withContext null
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, bounds)
                val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
                var sample = 1
                while (maxDim / sample > 1600) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                BitmapFactory.decodeFile(file.absolutePath, opts)?.asImageBitmap()
            }.getOrNull()
        }
        value = if (decoded != null) ReceiptDecodeState.Loaded(decoded) else ReceiptDecodeState.Missing
    }
    val receiptBitmap = (receiptDecodeState as? ReceiptDecodeState.Loaded)?.bitmap
    val receiptPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null && !isReceiptBusy && !isSaving) {
            isReceiptBusy = true
            errorMessage = null
            scope.launch {
                try {
                    val imported = withContext(Dispatchers.IO) {
                        ReceiptStorageManager.importFromUri(context, uri)
                    }
                    if (imported != null) {
                        val previous = currentReceiptFileName
                        onUpdateReceipt(entry.id, imported)
                            .onSuccess {
                                currentReceiptFileName = imported
                                if (previous != null && previous != imported) {
                                    withContext(Dispatchers.IO) {
                                        ReceiptStorageManager.deleteReceipt(context, previous)
                                    }
                                }
                            }
                            .onFailure { err ->
                                withContext(Dispatchers.IO) {
                                    ReceiptStorageManager.deleteReceipt(context, imported)
                                }
                                errorMessage = err.message ?: "Could not attach receipt photo."
                            }
                    } else {
                        errorMessage = "Could not import receipt photo."
                    }
                } finally {
                    isReceiptBusy = false
                }
            }
        }
    }

    PitakaModalSheet(
        onDismissRequest = {
            if (!isSaving && !isReceiptBusy) {
                if (isDirty) {
                    showDiscardConfirm = true
                } else {
                    onDismiss()
                }
            }
        },
        dismissOnBackPress = !isSaving && !isReceiptBusy,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (isLinked) "Linked entry" else "Edit entry",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )

            val liveAmountCentavos = Money.parsePesosToCentavos(amountInput) ?: entry.amountCentavos
            val liveWalletName = wallets.firstOrNull { it.wallet.id == selectedWalletId }?.wallet?.name ?: entry.walletName
            val selectedCategory = categories.firstOrNull { it.id == selectedCategoryId }
            val liveCategoryName = selectedCategory?.name ?: entry.categoryName ?: when (entry.type) {
                TransactionType.INCOME -> "Income"
                TransactionType.EXPENSE -> "Expense"
                else -> "Entry"
            }
            val liveSignedCentavos = when (entry.type) {
                TransactionType.INCOME,
                TransactionType.TRANSFER_IN,
                TransactionType.DEBT_BORROWED,
                TransactionType.DEBT_REPAYMENT_IN,
                TransactionType.ADJUSTMENT_IN -> liveAmountCentavos
                else -> -liveAmountCentavos
            }
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = extended.resiboPaper,
                border = BorderStroke(1.dp, extended.resiboBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {},
            ) {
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
                            CategoryIcon(
                                categoryName = liveCategoryName,
                                transactionType = entry.type,
                                iconHint = selectedCategory?.iconKey,
                                size = 34.dp,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = liveCategoryName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = extended.resiboInk,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "$liveWalletName, ${selectedDate.format(ReadableEditDateFormatter)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Text(
                            text = Money.formatPhp(liveSignedCentavos, showSign = entry.type == TransactionType.INCOME),
                            style = PitakaAmountStyles.section,
                            color = if (entry.type == TransactionType.INCOME) extended.positive else extended.resiboInk,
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
                        CategoryIcon(
                            categoryName = liveCategoryName,
                            transactionType = entry.type,
                            iconHint = selectedCategory?.iconKey,
                            size = 36.dp,
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = liveCategoryName,
                                style = MaterialTheme.typography.titleSmall,
                                color = extended.resiboInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "$liveWalletName, ${selectedDate.format(ReadableEditDateFormatter)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = Money.formatPhp(liveSignedCentavos, showSign = entry.type == TransactionType.INCOME),
                            style = PitakaAmountStyles.row,
                            color = if (entry.type == TransactionType.INCOME) extended.positive else extended.resiboInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            when (val decodeState = receiptDecodeState) {
                ReceiptDecodeState.None -> Unit
                ReceiptDecodeState.Loading -> {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = extended.control,
                        border = BorderStroke(1.dp, extended.divider),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(112.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "Loading receipt photo…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                ReceiptDecodeState.Missing -> {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = extended.control,
                        border = BorderStroke(1.dp, extended.divider),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 84.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PhotoCamera,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = "Receipt photo could not be loaded. Replace or remove it below.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                is ReceiptDecodeState.Loaded -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .clip(MaterialTheme.shapes.medium)
                            .clickable(role = Role.Button, onClickLabel = "Zoom receipt photo") {
                                showFullReceipt = true
                            }
                            .semantics(mergeDescendants = true) {},
                    ) {
                        Image(
                            bitmap = decodeState.bitmap,
                            contentDescription = "Receipt photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(8.dp)
                                .clip(MaterialTheme.shapes.small)
                                .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.78f))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ZoomIn,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "Zoom",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                            )
                        }
                    }
                }
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    enabled = !isSaving && !isReceiptBusy,
                    onClick = {
                        if (isSaving || isReceiptBusy) return@OutlinedButton
                        suppressNextAppLock()
                        runCatching {
                            receiptPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PhotoCamera,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (currentReceiptFileName != null) "Replace receipt" else "Add receipt photo")
                }
                if (currentReceiptFileName != null) {
                    TextButton(
                        enabled = !isSaving && !isReceiptBusy,
                        onClick = {
                            if (isSaving || isReceiptBusy) return@TextButton
                            val removed = currentReceiptFileName
                            isReceiptBusy = true
                            errorMessage = null
                            scope.launch {
                                try {
                                    onUpdateReceipt(entry.id, null)
                                        .onSuccess {
                                            currentReceiptFileName = null
                                            withContext(Dispatchers.IO) {
                                                ReceiptStorageManager.deleteReceipt(context, removed)
                                            }
                                        }
                                        .onFailure { err ->
                                            errorMessage = err.message ?: "Could not remove receipt photo."
                                        }
                                } finally {
                                    isReceiptBusy = false
                                }
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Remove", color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            if (isLinked) {
                val linkedReason = when {
                    entry.transferGroupId != null -> "Part of a wallet transfer. Edit or delete it from the transfer entry in Ledger."
                    entry.debtPaymentId != null -> "Linked to an utang payment. Manage it from Bills & Utang."
                    entry.type == TransactionType.DEBT_LENT || entry.type == TransactionType.DEBT_BORROWED ->
                        "Linked to an utang record. Manage it from Bills & Utang."
                    else -> "Linked to another record."
                }
                Text(
                    text = linkedReason,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LabelValueRow(label = "Amount", value = Money.formatPhp(entry.amountCentavos))
                PitakaDivider()
                LabelValueRow(label = "Wallet", value = entry.walletName)
            } else {
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = {
                        amountInput = it
                        amountError = null
                        errorMessage = null
                    },
                    label = { Text("Amount") },
                    prefix = { Text("₱ ") },
                    isError = amountError != null,
                    supportingText = amountError?.let { err -> { Text(err) } },
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Next,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )

                Text(
                    text = "Wallet",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    wallets.forEach { item ->
                        PitakaChip(
                            label = item.wallet.name,
                            selected = item.wallet.id == selectedWalletId,
                            leadingIcon = walletKindIcon(item.wallet.kind),
                            onClick = {
                                selectedWalletId = item.wallet.id
                                errorMessage = null
                            },
                            reducedMotion = reducedMotion,
                        )
                    }
                }

                if (categories.isNotEmpty()) {
                    Text(
                        text = "Category",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        categories.forEach { cat ->
                            PitakaChip(
                                label = cat.name,
                                selected = cat.id == selectedCategoryId,
                                leadingIcon = categoryVectorFor(cat.iconKey, cat.name),
                                onClick = {
                                    selectedCategoryId = cat.id
                                    errorMessage = null
                                },
                                reducedMotion = reducedMotion,
                            )
                        }
                    }
                }

                val formattedEditDate = selectedDate.format(ReadableEditDateFormatter)
                Surface(
                    onClick = { showDatePicker = true },
                    shape = MaterialTheme.shapes.small,
                    color = extended.fill,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .semantics(mergeDescendants = true) {
                            contentDescription = "Date, $formattedEditDate"
                            onClick(label = "Change date", action = null)
                        },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "Date",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = formattedEditDate,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.CalendarToday,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                )

                PrimaryButton(
                    text = "Save changes",
                    isLoading = isSaving,
                    onClick = {
                        val centavos = Money.parsePesosToCentavos(amountInput)
                        if (centavos == null || centavos <= 0L) {
                            amountError = "Enter an amount greater than ₱0.00."
                            return@PrimaryButton
                        }
                        if (categories.isNotEmpty() && selectedCategoryId == null) {
                            errorMessage = "Pick a category."
                            return@PrimaryButton
                        }
                        val millis = resolveEditedOccurredAtMillis(
                            editedDate = selectedDate,
                            originalMillis = entry.occurredAtMillis,
                        )

                        isSaving = true
                        scope.launch {
                            onSave(entry.id, centavos, selectedWalletId, selectedCategoryId, note, millis)
                                .onSuccess { onDismiss() }
                                .onFailure { err ->
                                    errorMessage = err.message ?: "Could not save changes."
                                    isSaving = false
                                }
                        }
                    },
                )
            }

            if (errorMessage != null) {
                Text(
                    text = errorMessage!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }

            val canArchiveEntry = onArchive != null && !isLinked && entry.billOccurrenceId == null
            if (canArchiveEntry) {
                OutlinedButton(
                    enabled = !isSaving && !isReceiptBusy,
                    onClick = {
                        isSaving = true
                        errorMessage = null
                        scope.launch {
                            onArchive.invoke(entry.id)
                                .onSuccess { onDismiss() }
                                .onFailure { err ->
                                    errorMessage = err.message ?: "Could not archive entry."
                                    isSaving = false
                                }
                        }
                    },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Inventory2,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Archive entry")
                }
            } else if (onArchive != null && entry.billOccurrenceId != null) {
                Text(
                    text = "Paid bill entries can be edited or deleted, not archived.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            TextButton(
                enabled = !isSaving,
                onClick = { showDeleteConfirm = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text("Delete entry", color = MaterialTheme.colorScheme.error)
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (showDatePicker) {
        val today = LocalDate.now()
        val initialMillis = selectedDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        PitakaDatePickerDialog(
            initialSelectedMillis = initialMillis,
            maxEpochDay = today.toEpochDay(),
            onConfirmDate = { picked ->
                selectedEpochDay = picked.toEpochDay()
                errorMessage = null
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false },
        )
    }

    if (showDeleteConfirm) {
        val deleteTitle = when {
            entry.transferGroupId != null -> "Delete linked transfer?"
            entry.debtPaymentId != null -> "Delete linked utang payment?"
            entry.type == TransactionType.DEBT_LENT || entry.type == TransactionType.DEBT_BORROWED ->
                "Delete linked utang entry?"
            else -> "Delete this entry?"
        }
        val deleteMessage = when {
            entry.transferGroupId != null ->
                "Deleting this removes both transfer legs, any transfer fee, and linked savings allocations together."
            entry.debtPaymentId != null ->
                "Deleting this also removes the linked utang payment and updates the remaining utang balance."
            entry.type == TransactionType.DEBT_LENT || entry.type == TransactionType.DEBT_BORROWED ->
                "Deleting this removes the wallet transaction linked to this utang record."
            else ->
                "Wallet balances and monthly totals will update automatically."
        }
        AlertDialog(
            onDismissRequest = { if (!isSaving) showDeleteConfirm = false },
            shape = MaterialTheme.shapes.large,
            title = { Text(deleteTitle, style = MaterialTheme.typography.titleLarge) },
            text = { Text(deleteMessage, style = MaterialTheme.typography.bodyMedium) },
            dismissButton = {
                TextButton(
                    enabled = !isSaving,
                    onClick = { showDeleteConfirm = false },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Cancel")
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isSaving,
                    onClick = {
                        showDeleteConfirm = false
                        isSaving = true
                        scope.launch {
                            onDelete(entry.id)
                                .onSuccess { onDismiss() }
                                .onFailure { err ->
                                    errorMessage = err.message ?: "Could not delete entry."
                                    isSaving = false
                                }
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
        )
    }

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            shape = MaterialTheme.shapes.large,
            title = { Text("Discard changes?", style = MaterialTheme.typography.titleLarge) },
            text = { Text("You have unsaved edits to this entry.", style = MaterialTheme.typography.bodyMedium) },
            dismissButton = {
                TextButton(
                    onClick = { showDiscardConfirm = false },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Keep editing")
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardConfirm = false
                        onDismiss()
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Discard", color = MaterialTheme.colorScheme.error)
                }
            },
        )
    }

    val fullReceiptBitmap = receiptBitmap
    if (showFullReceipt && fullReceiptBitmap != null) {
        Dialog(
            onDismissRequest = { showFullReceipt = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            ),
        ) {
            val viewerScope = rememberCoroutineScope()
            val dialogView = LocalView.current
            SideEffect {
                val window = (dialogView.parent as? DialogWindowProvider)?.window
                if (window != null) {
                    val controller = WindowCompat.getInsetsController(window, dialogView)
                    controller.isAppearanceLightStatusBars = false
                    controller.isAppearanceLightNavigationBars = false
                }
            }
            val zoomAnim = remember { Animatable(1f) }
            var pan by remember { mutableStateOf(Offset.Zero) }
            val isZoomed by remember { derivedStateOf { zoomAnim.value > 1.05f } }
            val scrimBase = MaterialTheme.colorScheme.scrim

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scrimBase.copy(alpha = 0.94f))
                    .pointerInput(Unit) {
                        detectTransformGestures { _, panDelta, zoomDelta, _ ->
                            val nextZoom = (zoomAnim.value * zoomDelta).coerceIn(1f, 4f)
                            viewerScope.launch { zoomAnim.snapTo(nextZoom) }
                            pan = if (nextZoom <= 1.02f) {
                                Offset.Zero
                            } else {
                                val maxX = (size.width * (nextZoom - 1f) * 0.5f).coerceAtLeast(0f)
                                val maxY = (size.height * (nextZoom - 1f) * 0.5f).coerceAtLeast(0f)
                                Offset(
                                    x = (pan.x + panDelta.x).coerceIn(-maxX, maxX),
                                    y = (pan.y + panDelta.y).coerceIn(-maxY, maxY),
                                )
                            }
                        }
                    }
                    .pointerInput(reducedMotion) {
                        detectTapGestures(
                            onDoubleTap = {
                                viewerScope.launch {
                                    if (zoomAnim.value > 1.2f) {
                                        pan = Offset.Zero
                                        if (reducedMotion) zoomAnim.snapTo(1f) else zoomAnim.animateTo(1f, tween(200, easing = PitakaMotion.EaseOutExpo))
                                    } else {
                                        if (reducedMotion) zoomAnim.snapTo(2.2f) else zoomAnim.animateTo(2.2f, tween(220, easing = PitakaMotion.EaseOutExpo))
                                    }
                                }
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    bitmap = fullReceiptBitmap,
                    contentDescription = "Full receipt photo. Pinch to zoom or double tap to reset.",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                        .graphicsLayer {
                            val z = zoomAnim.value
                            scaleX = z
                            scaleY = z
                            translationX = pan.x
                            translationY = pan.y
                        }
                        .semantics {
                            customActions = listOf(
                                CustomAccessibilityAction(if (isZoomed) "Reset zoom" else "Zoom in") {
                                    viewerScope.launch {
                                        if (zoomAnim.value > 1.2f) {
                                            pan = Offset.Zero
                                            zoomAnim.snapTo(1f)
                                        } else {
                                            zoomAnim.snapTo(2.2f)
                                        }
                                    }
                                    true
                                },
                                CustomAccessibilityAction("Close receipt viewer") {
                                    showFullReceipt = false
                                    true
                                },
                            )
                        },
                )
                IconButton(
                    onClick = { showFullReceipt = false },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                        .padding(top = 12.dp, end = 16.dp)
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(scrimBase.copy(alpha = 0.68f)),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close receipt viewer",
                        tint = Color.White,
                    )
                }
                Text(
                    text = if (isZoomed) "Double-tap to reset zoom" else "Pinch to zoom",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 20.dp)
                        .clip(MaterialTheme.shapes.small)
                        .background(scrimBase.copy(alpha = 0.78f))
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EditTransferSheet(
    entry: HistoryEntry.Transfer,
    onDismiss: () -> Unit,
    onSave: suspend (groupId: String, amountCentavos: Long, feeCentavos: Long, note: String, occurredAtMillis: Long) -> Result<Unit>,
    onArchive: (suspend (groupId: String) -> Result<Unit>)? = null,
    onDelete: suspend (groupId: String) -> Result<Unit>,
) {
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val extended = PitakaThemeDefaults.colors
    val initialAmountInput = remember(entry.transferGroupId, entry.amountCentavos) {
        formatCentavosForEdit(entry.amountCentavos)
    }
    val initialFeeInput = remember(entry.transferGroupId, entry.feeCentavos) {
        if (entry.feeCentavos == 0L) "" else formatCentavosForEdit(entry.feeCentavos)
    }
    val initialEpochDay = remember(entry.transferGroupId, entry.occurredAtMillis) {
        Instant.ofEpochMilli(entry.occurredAtMillis).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
    }
    var amountInput by rememberSaveable(entry.transferGroupId) { mutableStateOf(initialAmountInput) }
    var feeInput by rememberSaveable(entry.transferGroupId) { mutableStateOf(initialFeeInput) }
    var note by rememberSaveable(entry.transferGroupId) { mutableStateOf(entry.note) }
    var selectedEpochDay by rememberSaveable(entry.transferGroupId) { mutableStateOf(initialEpochDay) }
    var amountError by remember { mutableStateOf<String?>(null) }
    var feeError by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showDatePicker by rememberSaveable(entry.transferGroupId) { mutableStateOf(false) }
    var showDeleteConfirm by rememberSaveable(entry.transferGroupId) { mutableStateOf(false) }
    var showDiscardConfirm by rememberSaveable(entry.transferGroupId) { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    val selectedDate = remember(selectedEpochDay) { LocalDate.ofEpochDay(selectedEpochDay) }
    val largeFont = LocalDensity.current.fontScale >= 1.35f
    val liveAmountCentavos = Money.parsePesosToCentavos(amountInput) ?: entry.amountCentavos
    val liveFeeCentavos = if (feeInput.trim().isEmpty()) 0L else Money.parsePesosToCentavos(feeInput) ?: entry.feeCentavos
    val isDirty = amountInput != initialAmountInput ||
        feeInput != initialFeeInput ||
        note != entry.note ||
        selectedEpochDay != initialEpochDay
    val currentIsSaving by rememberUpdatedState(isSaving)
    val currentIsDirty by rememberUpdatedState(isDirty)
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { target ->
            if (target == SheetValue.Hidden) {
                when {
                    currentIsSaving -> false
                    currentIsDirty -> {
                        showDiscardConfirm = true
                        false
                    }
                    else -> true
                }
            } else {
                true
            }
        },
    )

    PitakaModalSheet(
        onDismissRequest = {
            if (!isSaving) {
                if (isDirty) {
                    showDiscardConfirm = true
                } else {
                    onDismiss()
                }
            }
        },
        dismissOnBackPress = !isSaving,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Edit transfer",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = extended.resiboPaper,
                border = BorderStroke(1.dp, extended.resiboBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {},
            ) {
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
                            CategoryIcon(
                                categoryName = null,
                                transactionType = TransactionType.TRANSFER_OUT,
                                size = 34.dp,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "From ${entry.fromWalletName} to ${entry.toWalletName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = extended.resiboInk,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = selectedDate.format(ReadableEditDateFormatter),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Text(
                            text = Money.formatPhp(liveAmountCentavos),
                            style = PitakaAmountStyles.section,
                            color = extended.resiboInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (liveFeeCentavos > 0L) {
                            Text(
                                text = "Transfer fee: ${Money.formatPhp(liveFeeCentavos)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CategoryIcon(
                            categoryName = null,
                            transactionType = TransactionType.TRANSFER_OUT,
                            size = 36.dp,
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "From ${entry.fromWalletName} to ${entry.toWalletName}",
                                style = MaterialTheme.typography.titleSmall,
                                color = extended.resiboInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = selectedDate.format(ReadableEditDateFormatter),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = Money.formatPhp(liveAmountCentavos),
                                style = PitakaAmountStyles.row,
                                color = extended.resiboInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (liveFeeCentavos > 0L) {
                                Text(
                                    text = "Fee ${Money.formatPhp(liveFeeCentavos)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = amountInput,
                onValueChange = {
                    amountInput = it
                    amountError = null
                    errorMessage = null
                },
                label = { Text("Transfer amount") },
                prefix = { Text("₱ ") },
                isError = amountError != null,
                supportingText = amountError?.let { err -> { Text(err) } },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Next,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = feeInput,
                onValueChange = {
                    feeInput = it
                    feeError = null
                    errorMessage = null
                },
                label = { Text("Transfer fee (optional)") },
                placeholder = { Text("0") },
                prefix = { Text("₱ ") },
                isError = feeError != null,
                supportingText = feeError?.let { err -> { Text(err) } },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Next,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            val formattedTransferDate = selectedDate.format(ReadableEditDateFormatter)
            Surface(
                onClick = { showDatePicker = true },
                shape = MaterialTheme.shapes.small,
                color = extended.fill,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .semantics(mergeDescendants = true) {
                        contentDescription = "Date, $formattedTransferDate"
                        onClick(label = "Change date", action = null)
                    },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "Date",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = formattedTransferDate,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(
                        imageVector = Icons.Outlined.CalendarToday,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note (optional)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth(),
            )

            if (errorMessage != null) {
                Text(
                    text = errorMessage!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }

            PrimaryButton(
                text = "Save transfer",
                isLoading = isSaving,
                onClick = {
                    val amount = Money.parsePesosToCentavos(amountInput)
                    if (amount == null || amount <= 0L) {
                        amountError = "Enter a transfer amount greater than ₱0.00."
                        return@PrimaryButton
                    }
                    val fee = if (feeInput.trim().isEmpty()) 0L else Money.parsePesosToCentavos(feeInput)
                    if (fee == null || fee < 0L) {
                        feeError = "Enter a valid non-negative transfer fee."
                        return@PrimaryButton
                    }
                    val millis = resolveEditedOccurredAtMillis(
                        editedDate = selectedDate,
                        originalMillis = entry.occurredAtMillis,
                    )

                    isSaving = true
                    scope.launch {
                        onSave(entry.transferGroupId, amount, fee, note, millis)
                            .onSuccess { onDismiss() }
                            .onFailure { err ->
                                errorMessage = err.message ?: "Could not update transfer."
                                isSaving = false
                            }
                    }
                },
            )

            if (onArchive != null) {
                OutlinedButton(
                    enabled = !isSaving,
                    onClick = {
                        isSaving = true
                        errorMessage = null
                        scope.launch {
                            onArchive(entry.transferGroupId)
                                .onSuccess { onDismiss() }
                                .onFailure { err ->
                                    errorMessage = err.message ?: "Could not archive transfer."
                                    isSaving = false
                                }
                        }
                    },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Inventory2,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Archive transfer")
                }
            }

            TextButton(
                enabled = !isSaving,
                onClick = { showDeleteConfirm = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text("Delete transfer", color = MaterialTheme.colorScheme.error)
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (showDatePicker) {
        val today = LocalDate.now()
        val initialMillis = selectedDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        PitakaDatePickerDialog(
            initialSelectedMillis = initialMillis,
            maxEpochDay = today.toEpochDay(),
            onConfirmDate = { picked ->
                selectedEpochDay = picked.toEpochDay()
                errorMessage = null
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false },
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { if (!isSaving) showDeleteConfirm = false },
            shape = MaterialTheme.shapes.large,
            title = { Text("Delete this transfer?", style = MaterialTheme.typography.titleLarge) },
            text = { Text("Both wallet legs, any transfer fee, and linked savings allocations will be removed together.", style = MaterialTheme.typography.bodyMedium) },
            dismissButton = {
                TextButton(
                    enabled = !isSaving,
                    onClick = { showDeleteConfirm = false },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Cancel")
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isSaving,
                    onClick = {
                        showDeleteConfirm = false
                        isSaving = true
                        scope.launch {
                            onDelete(entry.transferGroupId)
                                .onSuccess { onDismiss() }
                                .onFailure { err ->
                                    errorMessage = err.message ?: "Could not delete transfer."
                                    isSaving = false
                                }
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
        )
    }

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            shape = MaterialTheme.shapes.large,
            title = { Text("Discard changes?", style = MaterialTheme.typography.titleLarge) },
            text = { Text("You have unsaved edits to this transfer.", style = MaterialTheme.typography.bodyMedium) },
            dismissButton = {
                TextButton(
                    onClick = { showDiscardConfirm = false },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Keep editing")
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardConfirm = false
                        onDismiss()
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Discard", color = MaterialTheme.colorScheme.error)
                }
            },
        )
    }
}

private fun formatCentavosForEdit(centavos: Long): String {
    val safe = centavos.coerceAtLeast(0L)
    if (safe == 0L) return "0"
    val pesos = safe / 100L
    val cents = safe % 100L
    return if (cents == 0L) pesos.toString() else "$pesos.${cents.toString().padStart(2, '0')}"
}
