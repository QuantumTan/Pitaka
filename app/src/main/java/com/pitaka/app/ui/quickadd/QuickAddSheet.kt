package com.pitaka.app.ui.quickadd

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pitaka.app.domain.model.Category
import com.pitaka.app.domain.calculator.AmountExpressionEvaluator
import com.pitaka.app.domain.calculator.Money
import com.pitaka.app.domain.model.WalletWithBalance
import com.pitaka.app.ui.components.PitakaChip
import com.pitaka.app.ui.components.PitakaModalSheet
import com.pitaka.app.ui.components.PitakaSlidingSegmentBar
import com.pitaka.app.ui.components.PrimaryButton
import com.pitaka.app.ui.components.RollingPesoText
import com.pitaka.app.ui.components.ScreenPadding
import com.pitaka.app.ui.components.categoryVectorFor
import com.pitaka.app.ui.components.rememberReducedMotionEnabled
import com.pitaka.app.ui.components.walletKindIcon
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
    expenseCategories: List<Category>,
    incomeCategories: List<Category>,
    onDismiss: () -> Unit,
    onSaveExpense: suspend (walletId: String, categoryId: String, amountCentavos: Long, note: String, occurredAtMillis: Long) -> Result<Unit>,
    onSaveIncome: suspend (walletId: String, categoryId: String, amountCentavos: Long, note: String, occurredAtMillis: Long) -> Result<Unit>,
    onSaveTransfer: suspend (fromWalletId: String, toWalletId: String, amountCentavos: Long, feeCentavos: Long, note: String, occurredAtMillis: Long) -> Result<Unit>,
) {
    val reducedMotion = rememberReducedMotionEnabled()
    var mode by rememberSaveable { mutableStateOf(initialMode) }

    PitakaModalSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PitakaSlidingSegmentBar(
                options = QuickAddMode.entries,
                selectedOption = mode,
                labelFor = { it.label },
                onSelect = { mode = it },
                reducedMotion = reducedMotion,
            )

            AnimatedContent(
                targetState = mode,
                transitionSpec = {
                    if (reducedMotion) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        fadeIn(tween(160)) togetherWith fadeOut(tween(110))
                    }
                },
                label = "quickAddModeBody",
            ) { currentMode ->
                when (currentMode) {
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
    categories: List<Category>,
    onDismiss: () -> Unit,
    onSave: suspend (walletId: String, categoryId: String, amountCentavos: Long, note: String, occurredAtMillis: Long) -> Result<Unit>,
) {
    val scope = rememberCoroutineScope()
    val extended = PitakaThemeDefaults.colors
    val reducedMotion = rememberReducedMotionEnabled()
    val haptics = LocalHapticFeedback.current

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
    val hasOperator = expression.contains('+') || expression.contains('-')

    fun appendKey(key: String) {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        errorMessage = null
        expression = applyKeypadInput(expression, key)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Amount directly on the sheet surface, auto-fitting long expressions and large fonts.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            RollingPesoText(
                text = if (expression.isEmpty()) "₱0" else "₱$expression",
                style = PitakaAmountStyles.keypadDisplay,
                color = if (expression.isEmpty()) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                reducedMotion = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (hasOperator && evaluatedCentavos != null) {
                Text(
                    text = "= ${Money.formatPhp(evaluatedCentavos)}",
                    style = PitakaAmountStyles.row,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                )
            }
        }

        // Compact 1-tap Wallet, Date, Note row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PitakaChip(
                label = selectedWallet?.wallet?.name ?: "Wallet",
                selected = showWalletPicker,
                leadingIcon = selectedWallet?.wallet?.kind?.let(::walletKindIcon),
                onClick = { showWalletPicker = !showWalletPicker },
                reducedMotion = reducedMotion,
            )
            PitakaChip(
                label = if (useYesterday) "Yesterday" else "Today",
                selected = useYesterday,
                onClick = { useYesterday = !useYesterday },
                reducedMotion = reducedMotion,
            )
            PitakaChip(
                label = if (note.isNotBlank()) "Note added" else "+ Note",
                selected = showNoteField || note.isNotBlank(),
                onClick = { showNoteField = !showNoteField },
                reducedMotion = reducedMotion,
            )
        }

        AnimatedVisibility(
            visible = showWalletPicker,
            enter = if (reducedMotion) EnterTransition.None else expandVertically(tween(160)) + fadeIn(tween(120)),
            exit = if (reducedMotion) ExitTransition.None else shrinkVertically(tween(120)) + fadeOut(tween(90)),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                wallets.forEach { item ->
                    PitakaChip(
                        label = "${item.wallet.name} (${Money.formatPhp(item.balanceCentavos)})",
                        selected = item.wallet.id == selectedWalletId,
                        onClick = {
                            selectedWalletId = item.wallet.id
                            showWalletPicker = false
                            errorMessage = null
                        },
                        reducedMotion = reducedMotion,
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = showNoteField,
            enter = if (reducedMotion) EnterTransition.None else expandVertically(tween(160)) + fadeIn(tween(120)),
            exit = if (reducedMotion) ExitTransition.None else shrinkVertically(tween(120)) + fadeOut(tween(90)),
        ) {
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note (optional)") },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // Category strip (always starts unselected so entries aren't miscategorized)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            categories.forEach { category ->
                val isSelected = category.id == selectedCategoryId
                val iconTint = if (isExpense) {
                    extended.categoryToneFor(category.name).content
                } else {
                    extended.positive
                }
                PitakaChip(
                    label = category.name,
                    selected = isSelected,
                    leadingIcon = categoryVectorFor(category.iconKey, category.name),
                    leadingIconTint = iconTint,
                    onClick = {
                        selectedCategoryId = category.id
                        errorMessage = null
                    },
                    reducedMotion = reducedMotion,
                )
            }
        }

        if (errorMessage != null) {
            Text(
                text = errorMessage!!,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }

        // Thumb-zone 4x4 numeric expression keypad
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                KeypadButton("1", Modifier.weight(1f).fillMaxHeight()) { appendKey("1") }
                KeypadButton("2", Modifier.weight(1f).fillMaxHeight()) { appendKey("2") }
                KeypadButton("3", Modifier.weight(1f).fillMaxHeight()) { appendKey("3") }
                Surface(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        errorMessage = null
                        if (expression.isNotEmpty()) expression = expression.dropLast(1)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .heightIn(min = 52.dp),
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Backspace,
                            contentDescription = "Backspace",
                        )
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                KeypadButton("4", Modifier.weight(1f).fillMaxHeight()) { appendKey("4") }
                KeypadButton("5", Modifier.weight(1f).fillMaxHeight()) { appendKey("5") }
                KeypadButton("6", Modifier.weight(1f).fillMaxHeight()) { appendKey("6") }
                KeypadButton("+", Modifier.weight(1f).fillMaxHeight(), isOperator = true) { appendKey("+") }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                KeypadButton("7", Modifier.weight(1f).fillMaxHeight()) { appendKey("7") }
                KeypadButton("8", Modifier.weight(1f).fillMaxHeight()) { appendKey("8") }
                KeypadButton("9", Modifier.weight(1f).fillMaxHeight()) { appendKey("9") }
                KeypadButton("-", Modifier.weight(1f).fillMaxHeight(), isOperator = true) { appendKey("-") }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                KeypadButton(".", Modifier.weight(1f).fillMaxHeight()) { appendKey(".") }
                KeypadButton("0", Modifier.weight(1f).fillMaxHeight()) { appendKey("0") }
                KeypadButton("00", Modifier.weight(1f).fillMaxHeight()) { appendKey("00") }
                Button(
                    enabled = !isSaving,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    shape = MaterialTheme.shapes.small,
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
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
                        .fillMaxHeight()
                        .heightIn(min = 52.dp),
                ) {
                    val saveLabelStyle = if (LocalDensity.current.fontScale >= 1.35f) {
                        MaterialTheme.typography.labelMedium
                    } else {
                        MaterialTheme.typography.labelLarge
                    }
                    Text(
                        text = "Save",
                        style = saveLabelStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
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
    val extended = PitakaThemeDefaults.colors
    val containerColor = if (isOperator) MaterialTheme.colorScheme.primaryContainer else extended.control
    val contentColor = if (isOperator) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface

    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 52.dp),
        shape = MaterialTheme.shapes.small,
        color = containerColor,
        contentColor = contentColor,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(vertical = 8.dp),
        ) {
            Text(
                text = label,
                style = PitakaAmountStyles.keypadKey,
                color = contentColor,
                maxLines = 1,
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
    val reducedMotion = rememberReducedMotionEnabled()

    var fromWalletId by rememberSaveable { mutableStateOf(defaultFromWalletId ?: wallets.firstOrNull()?.wallet?.id) }
    var toWalletId by rememberSaveable {
        mutableStateOf(wallets.firstOrNull { it.wallet.id != fromWalletId }?.wallet?.id)
    }
    var amountInput by rememberSaveable { mutableStateOf("") }
    var feeInput by rememberSaveable { mutableStateOf("0") }
    var note by rememberSaveable { mutableStateOf("") }
    var amountError by remember { mutableStateOf<String?>(null) }
    var feeError by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showInsufficientWarning by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }

    LaunchedEffect(wallets, defaultFromWalletId) {
        if (fromWalletId == null || wallets.none { it.wallet.id == fromWalletId }) {
            fromWalletId = defaultFromWalletId ?: wallets.firstOrNull()?.wallet?.id
        }
        if (toWalletId == null || toWalletId == fromWalletId || wallets.none { it.wallet.id == toWalletId }) {
            toWalletId = wallets.firstOrNull { it.wallet.id != fromWalletId }?.wallet?.id
        }
    }

    val fromWallet = wallets.firstOrNull { it.wallet.id == fromWalletId }
    val parsedAmount = Money.parsePesosToCentavos(amountInput)
    val parsedFee = if (feeInput.trim().isEmpty()) 0L else Money.parsePesosToCentavos(feeInput)

    fun clearErrors() {
        amountError = null
        feeError = null
        errorMessage = null
        showInsufficientWarning = false
    }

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
            amountError = "Enter a transfer amount greater than ₱0.00."
            return
        }
        val fee = parsedFee
        if (fee == null || fee < 0L) {
            feeError = "Enter a valid non-negative transfer fee."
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
        verticalArrangement = Arrangement.spacedBy(12.dp),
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
                PitakaChip(
                    label = "${item.wallet.name} (${Money.formatPhp(item.balanceCentavos)})",
                    selected = item.wallet.id == fromWalletId,
                    onClick = {
                        fromWalletId = item.wallet.id
                        if (toWalletId == item.wallet.id) {
                            toWalletId = wallets.firstOrNull { it.wallet.id != item.wallet.id }?.wallet?.id
                        }
                        clearErrors()
                    },
                    reducedMotion = reducedMotion,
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
                PitakaChip(
                    label = item.wallet.name,
                    selected = item.wallet.id == toWalletId,
                    onClick = {
                        toWalletId = item.wallet.id
                        clearErrors()
                    },
                    reducedMotion = reducedMotion,
                )
            }
        }

        OutlinedTextField(
            value = amountInput,
            onValueChange = {
                amountInput = it
                clearErrors()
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
                clearErrors()
            },
            label = { Text("Fee (optional)") },
            prefix = { Text("₱ ") },
            isError = feeError != null,
            supportingText = feeError?.let { err -> { Text(err) } },
            singleLine = true,
            shape = MaterialTheme.shapes.small,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf("0" to "₱0", "15" to "₱15", "25" to "₱25").forEach { (value, label) ->
                PitakaChip(
                    label = label,
                    selected = feeInput.trim() == value,
                    onClick = {
                        feeInput = value
                        clearErrors()
                    },
                    reducedMotion = reducedMotion,
                )
            }
        }

        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("Note (optional)") },
            singleLine = true,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth(),
        )

        if (showInsufficientWarning && fromWallet != null && parsedAmount != null && parsedFee != null) {
            val totalOut = parsedAmount + parsedFee
            val shortfall = totalOut - fromWallet.balanceCentavos
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .background(extended.warningContainer)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Low balance",
                    style = MaterialTheme.typography.titleSmall,
                    color = extended.warning,
                )
                Text(
                    text = "Total (${Money.formatPhp(totalOut)}) is ${Money.formatPhp(shortfall)} more than ${fromWallet.wallet.name}'s current balance (${Money.formatPhp(fromWallet.balanceCentavos)}).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                PrimaryButton(
                    text = "Save anyway",
                    enabled = !isSaving,
                    onClick = { submit(ignoreLowBalanceWarning = true) },
                )
                TextButton(
                    onClick = { showInsufficientWarning = false },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Text(
                        text = "Edit amount",
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        if (errorMessage != null) {
            Text(
                text = errorMessage!!,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }

        if (!showInsufficientWarning) {
            PrimaryButton(
                text = "Save transfer",
                enabled = !isSaving,
                onClick = { submit(ignoreLowBalanceWarning = false) },
            )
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
