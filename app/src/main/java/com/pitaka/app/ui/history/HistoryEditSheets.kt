package com.pitaka.app.ui.history

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pitaka.app.domain.model.Category
import com.pitaka.app.domain.model.TransactionType
import com.pitaka.app.domain.model.CategorySpend
import com.pitaka.app.domain.model.HistoryEntry
import com.pitaka.app.domain.model.HistoryTypeFilter
import com.pitaka.app.domain.calculator.Money
import com.pitaka.app.domain.model.MonthlySummary
import com.pitaka.app.domain.model.WalletWithBalance
import com.pitaka.app.ui.components.CategoryIcon
import com.pitaka.app.ui.components.EmptyState
import com.pitaka.app.ui.components.LabelValueRow
import com.pitaka.app.ui.components.PitakaChip
import com.pitaka.app.ui.components.PitakaDivider
import com.pitaka.app.ui.components.PitakaListRow
import com.pitaka.app.ui.components.PitakaModalSheet
import com.pitaka.app.ui.components.PitakaMotion
import com.pitaka.app.ui.components.PrimaryButton
import com.pitaka.app.ui.components.RollingPesoText
import com.pitaka.app.ui.components.ScreenPadding
import com.pitaka.app.ui.components.ScreenTitle
import com.pitaka.app.ui.components.SectionHeader
import com.pitaka.app.ui.components.rememberReducedMotionEnabled
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaThemeDefaults
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt


@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun EditTransactionSheet(
    entry: HistoryEntry.Single,
    wallets: List<WalletWithBalance>,
    expenseCategories: List<Category>,
    incomeCategories: List<Category>,
    onDismiss: () -> Unit,
    onSave: suspend (id: String, amountCentavos: Long, walletId: String, categoryId: String?, note: String, occurredAtMillis: Long) -> Result<Unit>,
    onDelete: suspend (id: String) -> Result<Unit>,
) {
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotionEnabled()
    val isLinked = entry.transferGroupId != null || entry.debtPaymentId != null
    val categories = when (entry.type) {
        TransactionType.EXPENSE -> expenseCategories
        TransactionType.INCOME -> incomeCategories
        else -> emptyList()
    }

    var amountInput by rememberSaveable(entry.id) { mutableStateOf(formatCentavosForEdit(entry.amountCentavos)) }
    var selectedWalletId by rememberSaveable(entry.id) { mutableStateOf(entry.walletId) }
    var selectedCategoryId by rememberSaveable(entry.id) { mutableStateOf(entry.categoryId) }
    var note by rememberSaveable(entry.id) { mutableStateOf(entry.note) }
    var dateInput by rememberSaveable(entry.id) {
        mutableStateOf(
            Instant.ofEpochMilli(entry.occurredAtMillis).atZone(ZoneId.systemDefault()).toLocalDate().toString(),
        )
    }
    var amountError by remember { mutableStateOf<String?>(null) }
    var dateError by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }

    PitakaModalSheet(onDismissRequest = { if (!isSaving) onDismiss() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (isLinked) "Linked entry" else "Edit entry",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )

            if (isLinked) {
                Text(
                    text = "This entry is linked to a transfer or utang payment.",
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
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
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
                                onClick = {
                                    selectedCategoryId = cat.id
                                    errorMessage = null
                                },
                                reducedMotion = reducedMotion,
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = dateInput,
                    onValueChange = {
                        dateInput = it
                        dateError = null
                        errorMessage = null
                    },
                    label = { Text("Date (YYYY-MM-DD)") },
                    isError = dateError != null,
                    supportingText = dateError?.let { err -> { Text(err) } },
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                )

                PrimaryButton(
                    text = "Save changes",
                    enabled = !isSaving,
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
                        val millis = runCatching {
                            LocalDate.parse(dateInput.trim())
                                .atTime(12, 0)
                                .atZone(ZoneId.systemDefault())
                                .toInstant()
                                .toEpochMilli()
                        }.getOrElse {
                            dateError = "Use YYYY-MM-DD for the date."
                            return@PrimaryButton
                        }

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

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { if (!isSaving) showDeleteConfirm = false },
            title = { Text("Delete this entry?", style = MaterialTheme.typography.titleLarge) },
            text = { Text("Wallet balances and monthly totals will update automatically.", style = MaterialTheme.typography.bodyMedium) },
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
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EditTransferSheet(
    entry: HistoryEntry.Transfer,
    onDismiss: () -> Unit,
    onSave: suspend (groupId: String, amountCentavos: Long, feeCentavos: Long, note: String, occurredAtMillis: Long) -> Result<Unit>,
    onDelete: suspend (groupId: String) -> Result<Unit>,
) {
    val scope = rememberCoroutineScope()
    var amountInput by rememberSaveable(entry.transferGroupId) {
        mutableStateOf(formatCentavosForEdit(entry.amountCentavos))
    }
    var feeInput by rememberSaveable(entry.transferGroupId) {
        mutableStateOf(formatCentavosForEdit(entry.feeCentavos))
    }
    var note by rememberSaveable(entry.transferGroupId) { mutableStateOf(entry.note) }
    var dateInput by rememberSaveable(entry.transferGroupId) {
        mutableStateOf(
            Instant.ofEpochMilli(entry.occurredAtMillis).atZone(ZoneId.systemDefault()).toLocalDate().toString(),
        )
    }
    var amountError by remember { mutableStateOf<String?>(null) }
    var feeError by remember { mutableStateOf<String?>(null) }
    var dateError by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }

    PitakaModalSheet(onDismissRequest = { if (!isSaving) onDismiss() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Edit transfer",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = "${entry.fromWalletName} -> ${entry.toWalletName}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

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
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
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
                prefix = { Text("₱ ") },
                isError = feeError != null,
                supportingText = feeError?.let { err -> { Text(err) } },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = dateInput,
                onValueChange = {
                    dateInput = it
                    dateError = null
                    errorMessage = null
                },
                label = { Text("Date (YYYY-MM-DD)") },
                isError = dateError != null,
                supportingText = dateError?.let { err -> { Text(err) } },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note (optional)") },
                singleLine = true,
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
                enabled = !isSaving,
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
                    val millis = runCatching {
                        LocalDate.parse(dateInput.trim())
                            .atTime(12, 0)
                            .atZone(ZoneId.systemDefault())
                            .toInstant()
                            .toEpochMilli()
                    }.getOrElse {
                        dateError = "Use YYYY-MM-DD for the date."
                        return@PrimaryButton
                    }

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

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { if (!isSaving) showDeleteConfirm = false },
            title = { Text("Delete this transfer?", style = MaterialTheme.typography.titleLarge) },
            text = { Text("Both wallet legs and any linked transfer fee will be removed together.", style = MaterialTheme.typography.bodyMedium) },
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
}

private fun formatCentavosForEdit(centavos: Long): String {
    val safe = centavos.coerceAtLeast(0L)
    if (safe == 0L) return "0"
    val pesos = safe / 100L
    val cents = safe % 100L
    return if (cents == 0L) pesos.toString() else "$pesos.${cents.toString().padStart(2, '0')}"
}
