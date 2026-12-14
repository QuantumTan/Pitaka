package com.pitaka.app.ui.quickadd

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pitaka.app.data.local.entity.CategoryEntity
import com.pitaka.app.domain.AmountExpressionEvaluator
import com.pitaka.app.domain.Money
import com.pitaka.app.domain.WalletWithBalance
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaThemeDefaults
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

enum class QuickAddMode(val label: String) {
    EXPENSE("Expense"),
    INCOME("Income"),
    TRANSFER("Transfer"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickAddSheet(
    initialMode: QuickAddMode,
    wallets: List<WalletWithBalance>,
    defaultWalletId: String?,
    expenseCategories: List<CategoryEntity>,
    incomeCategories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onSaveExpense: suspend (walletId: String, categoryId: String, amountCentavos: Long, note: String, occurredAtMillis: Long) -> Result<Unit>,
    onSaveIncome: suspend (walletId: String, categoryId: String, amountCentavos: Long, note: String, occurredAtMillis: Long) -> Result<Unit>,
    onSaveTransfer: suspend (fromWalletId: String, toWalletId: String, amountCentavos: Long, feeCentavos: Long, note: String, occurredAtMillis: Long) -> Result<Unit>,
) {
    var mode by rememberSaveable { mutableStateOf(initialMode) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                QuickAddMode.entries.forEachIndexed { index, option ->
                    SegmentedButton(
                        selected = mode == option,
                        onClick = { mode = option },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = QuickAddMode.entries.size,
                        ),
                    ) {
                        Text(option.label)
                    }
                }
            }

            when (mode) {
                QuickAddMode.EXPENSE -> FastEntryForm(
                    isExpense = true,
                    wallets = wallets,
                    defaultWalletId = defaultWalletId,
                    categories = expenseCategories,
                    onDismiss = onDismiss,
                    onSave = onSaveExpense,
                )

                QuickAddMode.INCOME -> FastEntryForm(
                    isExpense = false,
                    wallets = wallets,
                    defaultWalletId = defaultWalletId,
                    categories = incomeCategories,
                    onDismiss = onDismiss,
                    onSave = onSaveIncome,
                )

                QuickAddMode.TRANSFER -> TransferEntryForm(
                    wallets = wallets,
                    defaultFromWalletId = defaultWalletId,
                    onDismiss = onDismiss,
                    onSaveTransfer = onSaveTransfer,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
internal fun FastEntryForm(
    isExpense: Boolean,
    wallets: List<WalletWithBalance>,
    defaultWalletId: String?,
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onSave: suspend (walletId: String, categoryId: String, amountCentavos: Long, note: String, occurredAtMillis: Long) -> Result<Unit>,
) {
    val scope = rememberCoroutineScope()
    val extended = PitakaThemeDefaults.colors

    var expression by rememberSaveable(isExpense) { mutableStateOf("") }
    var selectedWalletId by rememberSaveable(isExpense) { mutableStateOf(defaultWalletId) }
    var selectedCategoryId by rememberSaveable(isExpense) { mutableStateOf<String?>(null) }
    var useYesterday by rememberSaveable(isExpense) { mutableStateOf(false) }
    var showWalletPicker by rememberSaveable(isExpense) { mutableStateOf(false) }
    var showNoteField by rememberSaveable(isExpense) { mutableStateOf(false) }
    var note by rememberSaveable(isExpense) { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    LaunchedEffect(wallets, defaultWalletId) {
        if (selectedWalletId == null || wallets.none { it.wallet.id == selectedWalletId }) {
            selectedWalletId = defaultWalletId ?: wallets.firstOrNull()?.wallet?.id
        }
    }
    LaunchedEffect(categories) {
        if (selectedCategoryId != null && categories.none { it.id == selectedCategoryId }) {
            selectedCategoryId = null
        }
    }

    val evaluatedCentavos = remember(expression) { AmountExpressionEvaluator.evaluateCentavos(expression) }
    val selectedWallet = wallets.firstOrNull { it.wallet.id == selectedWalletId }

    fun appendKey(key: String) {
        errorMessage = null
        expression = applyKeypadInput(expression, key)
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Amount readout
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (expression.isEmpty()) "₱0" else "₱$expression",
                    style = PitakaAmountStyles.hero,
                    color = if (expression.isEmpty()) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if ((expression.contains('+') || expression.contains('-')) && evaluatedCentavos != null) {
                    Text(
                        text = "= ${Money.formatPhp(evaluatedCentavos)}",
                        style = PitakaAmountStyles.row,
                        color = extended.savingsAccent,
                    )
                }
            }
        }

        // Compact 1-tap Wallet, Date, Note row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = showWalletPicker,
                onClick = { showWalletPicker = !showWalletPicker },
                label = { Text("Wallet: ${selectedWallet?.wallet?.name ?: "Pick"}") },
            )
            FilterChip(
                selected = useYesterday,
                onClick = { useYesterday = !useYesterday },
                label = { Text(if (useYesterday) "Yesterday" else "Today") },
            )
            FilterChip(
                selected = showNoteField || note.isNotBlank(),
                onClick = { showNoteField = !showNoteField },
                label = { Text(if (note.isNotBlank()) "Note added" else "+ Note") },
            )
        }

        if (showWalletPicker) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                wallets.forEach { item ->
                    FilterChip(
                        selected = item.wallet.id == selectedWalletId,
                        onClick = {
                            selectedWalletId = item.wallet.id
                            showWalletPicker = false
                            errorMessage = null
                        },
                        label = {
                            Text("${item.wallet.name} (${Money.formatPhp(item.balanceCentavos)})")
                        },
                    )
                }
            }
        }

        if (showNoteField) {
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // Category 1-tap horizontal strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            categories.forEach { category ->
                FilterChip(
                    selected = category.id == selectedCategoryId,
                    onClick = {
                        selectedCategoryId = category.id
                        errorMessage = null
                    },
                    label = { Text(category.name) },
                )
            }
        }

        if (errorMessage != null) {
            Text(
                text = errorMessage!!,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        HorizontalDivider(color = extended.hairlineRule)

        // Thumb-zone custom numeric keypad (4 x 4)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                KeypadButton("1", Modifier.weight(1f)) { appendKey("1") }
                KeypadButton("2", Modifier.weight(1f)) { appendKey("2") }
                KeypadButton("3", Modifier.weight(1f)) { appendKey("3") }
                Surface(
                    onClick = {
                        errorMessage = null
                        if (expression.isNotEmpty()) expression = expression.dropLast(1)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Backspace,
                            contentDescription = "Backspace",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                KeypadButton("4", Modifier.weight(1f)) { appendKey("4") }
                KeypadButton("5", Modifier.weight(1f)) { appendKey("5") }
                KeypadButton("6", Modifier.weight(1f)) { appendKey("6") }
                KeypadButton("+", Modifier.weight(1f), isOperator = true) { appendKey("+") }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                KeypadButton("7", Modifier.weight(1f)) { appendKey("7") }
                KeypadButton("8", Modifier.weight(1f)) { appendKey("8") }
                KeypadButton("9", Modifier.weight(1f)) { appendKey("9") }
                KeypadButton("-", Modifier.weight(1f), isOperator = true) { appendKey("-") }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                KeypadButton(".", Modifier.weight(1f)) { appendKey(".") }
                KeypadButton("0", Modifier.weight(1f)) { appendKey("0") }
                KeypadButton("00", Modifier.weight(1f)) { appendKey("00") }
                Button(
                    enabled = !isSaving,
                    onClick = {
                        val centavos = evaluatedCentavos
                        val walletId = selectedWalletId
                        val categoryId = selectedCategoryId
                        if (centavos == null || centavos <= 0L) {
                            errorMessage = "Enter an amount greater than ₱0.00."
                            return@Button
                        }
                        if (walletId == null) {
                            errorMessage = "Select a wallet first."
                            return@Button
                        }
                        if (categoryId == null) {
                            errorMessage = "Pick a category to save."
                            return@Button
                        }
                        val occurredAt = if (useYesterday) {
                            LocalDate.now().minusDays(1)
                                .atTime(12, 0)
                                .atZone(ZoneId.systemDefault())
                                .toInstant()
                                .toEpochMilli()
                        } else {
                            System.currentTimeMillis()
                        }
                        isSaving = true
                        scope.launch {
                            onSave(walletId, categoryId, centavos, note, occurredAt)
                                .onSuccess { onDismiss() }
                                .onFailure { err ->
                                    errorMessage = err.message ?: "Could not save entry."
                                    isSaving = false
                                }
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(
                        text = "Save",
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun KeypadButton(
    label: String,
    modifier: Modifier = Modifier,
    isOperator: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(52.dp),
        shape = RoundedCornerShape(8.dp),
        color = if (isOperator) {
            MaterialTheme.colorScheme.surfaceVariant
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(1.dp, PitakaThemeDefaults.colors.hairlineRule),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(
                text = label,
                style = PitakaAmountStyles.section,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun TransferEntryForm(
    wallets: List<WalletWithBalance>,
    defaultFromWalletId: String?,
    onDismiss: () -> Unit,
    onSaveTransfer: suspend (fromWalletId: String, toWalletId: String, amountCentavos: Long, feeCentavos: Long, note: String, occurredAtMillis: Long) -> Result<Unit>,
) {
    val scope = rememberCoroutineScope()
    val extended = PitakaThemeDefaults.colors

    var fromWalletId by rememberSaveable { mutableStateOf(defaultFromWalletId ?: wallets.firstOrNull()?.wallet?.id) }
    var toWalletId by rememberSaveable {
        mutableStateOf(wallets.firstOrNull { it.wallet.id != fromWalletId }?.wallet?.id)
    }
    var amountInput by rememberSaveable { mutableStateOf("") }
    var feeInput by rememberSaveable { mutableStateOf("0") }
    var note by rememberSaveable { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showInsufficientWarning by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }

    val fromWallet = wallets.firstOrNull { it.wallet.id == fromWalletId }
    val parsedAmount = Money.parsePesosToCentavos(amountInput)
    val parsedFee = if (feeInput.trim().isEmpty()) 0L else Money.parsePesosToCentavos(feeInput)

    fun submit(ignoreLowBalanceWarning: Boolean) {
        val fromId = fromWalletId
        val toId = toWalletId
        if (fromId == null || toId == null) {
            errorMessage = "Choose both sending and receiving wallets."
            return
        }
        if (fromId == toId) {
            errorMessage = "Sending and receiving wallets must be different."
            return
        }
        val amount = parsedAmount
        if (amount == null || amount <= 0L) {
            errorMessage = "Enter a transfer amount greater than ₱0.00."
            return
        }
        val fee = parsedFee
        if (fee == null || fee < 0L) {
            errorMessage = "Enter a valid non-negative transfer fee."
            return
        }
        val totalOut = amount + fee
        if (!ignoreLowBalanceWarning && fromWallet != null && totalOut > fromWallet.balanceCentavos) {
            showInsufficientWarning = true
            return
        }

        isSaving = true
        scope.launch {
            onSaveTransfer(fromId, toId, amount, fee, note, System.currentTimeMillis())
                .onSuccess { onDismiss() }
                .onFailure { err ->
                    errorMessage = err.message ?: "Could not save transfer."
                    showInsufficientWarning = false
                    isSaving = false
                }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "From wallet",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            wallets.forEach { item ->
                FilterChip(
                    selected = item.wallet.id == fromWalletId,
                    onClick = {
                        fromWalletId = item.wallet.id
                        if (toWalletId == item.wallet.id) {
                            toWalletId = wallets.firstOrNull { it.wallet.id != item.wallet.id }?.wallet?.id
                        }
                        showInsufficientWarning = false
                        errorMessage = null
                    },
                    label = { Text("${item.wallet.name} (${Money.formatPhp(item.balanceCentavos)})") },
                )
            }
        }

        Text(
            text = "To wallet",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            wallets.forEach { item ->
                FilterChip(
                    selected = item.wallet.id == toWalletId,
                    onClick = {
                        toWalletId = item.wallet.id
                        showInsufficientWarning = false
                        errorMessage = null
                    },
                    label = { Text(item.wallet.name) },
                )
            }
        }

        OutlinedTextField(
            value = amountInput,
            onValueChange = {
                amountInput = it
                showInsufficientWarning = false
                errorMessage = null
            },
            label = { Text("Transfer amount") },
            prefix = { Text("₱ ") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
            value = feeInput,
            onValueChange = {
                feeInput = it
                showInsufficientWarning = false
                errorMessage = null
            },
            label = { Text("Transfer fee (optional, recorded under Transfer fees)") },
            prefix = { Text("₱ ") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf("0" to "₱0", "15" to "₱15", "25" to "₱25").forEach { (value, label) ->
                FilterChip(
                    selected = feeInput.trim() == value,
                    onClick = {
                        feeInput = value
                        showInsufficientWarning = false
                        errorMessage = null
                    },
                    label = { Text(label) },
                )
            }
        }

        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("Note (optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        if (showInsufficientWarning && fromWallet != null && parsedAmount != null && parsedFee != null) {
            val totalOut = parsedAmount + parsedFee
            val shortfall = totalOut - fromWallet.balanceCentavos
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, extended.dueSoonWarning),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Total (${Money.formatPhp(totalOut)}) is ${Money.formatPhp(shortfall)} more than ${fromWallet.wallet.name}'s current balance (${Money.formatPhp(fromWallet.balanceCentavos)}).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { showInsufficientWarning = false },
                            modifier = Modifier
                                .weight(1f)
                                .sizeIn(minHeight = 48.dp),
                        ) {
                            Text("Edit amount")
                        }
                        Button(
                            enabled = !isSaving,
                            onClick = { submit(ignoreLowBalanceWarning = true) },
                            modifier = Modifier
                                .weight(1f)
                                .sizeIn(minHeight = 48.dp),
                        ) {
                            Text("Save anyway")
                        }
                    }
                }
            }
        }

        if (errorMessage != null) {
            Text(
                text = errorMessage!!,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        if (!showInsufficientWarning) {
            Button(
                enabled = !isSaving,
                onClick = { submit(ignoreLowBalanceWarning = false) },
                modifier = Modifier
                    .fillMaxWidth()
                    .sizeIn(minHeight = 48.dp),
            ) {
                Text("Save transfer")
            }
        }
    }
}

private fun applyKeypadInput(current: String, key: String): String {
    if (key == "+" || key == "-") {
        if (current.isEmpty()) return current
        return if (current.endsWith('+') || current.endsWith('-')) {
            current.dropLast(1) + key
        } else {
            current + key
        }
    }
    val currentSegment = current.substringAfterLast('+').substringAfterLast('-')
    if (key == ".") {
        if (currentSegment.contains('.')) return current
        return if (currentSegment.isEmpty()) "${current}0." else "$current."
    }
    if (currentSegment.contains('.')) {
        val decimals = currentSegment.substringAfter('.')
        val allowed = (2 - decimals.length).coerceAtLeast(0)
        if (allowed == 0) return current
        return current + key.take(allowed)
    }
    if (currentSegment == "0" && (key == "0" || key == "00")) return current
    return current + key
}
