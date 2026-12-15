package com.pitaka.app.ui.savings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pitaka.app.domain.model.GoalAllocationDirection
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.domain.calculator.Money
import com.pitaka.app.domain.model.SavingsGoalProgress
import com.pitaka.app.domain.model.SavingsMonthPoint
import com.pitaka.app.domain.model.SavingsOverview
import com.pitaka.app.domain.model.SavingsWalletBreakdown
import com.pitaka.app.domain.model.WalletWithBalance
import com.pitaka.app.ui.components.EmptyState
import com.pitaka.app.ui.components.LabelValueRow
import com.pitaka.app.ui.components.PitakaChip
import com.pitaka.app.ui.components.PitakaDivider
import com.pitaka.app.ui.components.PitakaListRow
import com.pitaka.app.ui.components.PitakaModalSheet
import com.pitaka.app.ui.components.PitakaMotion
import com.pitaka.app.ui.components.PitakaSlidingSegmentBar
import com.pitaka.app.ui.components.PrimaryButton
import com.pitaka.app.ui.components.RollingPesoText
import com.pitaka.app.ui.components.ScreenPadding
import com.pitaka.app.ui.components.ScreenTitle
import com.pitaka.app.ui.components.SecondaryButton
import com.pitaka.app.ui.components.SectionHeader
import com.pitaka.app.ui.components.WalletIcon
import com.pitaka.app.ui.components.rememberReducedMotionEnabled
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaThemeDefaults
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun GoalEditorSheet(
    savingsWallets: List<SavingsWalletBreakdown>,
    initialWalletId: String?,
    existingGoal: SavingsGoalProgress?,
    onDismiss: () -> Unit,
    onCreate: suspend (walletId: String, name: String, targetCentavos: Long?, deadlineEpochDay: Long?) -> Result<Unit>,
    onUpdate: suspend (goalId: String, name: String, targetCentavos: Long?, deadlineEpochDay: Long?) -> Result<Unit>,
    onDelete: suspend (goalId: String, goalName: String) -> Result<Unit>,
) {
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotionEnabled()
    val isEdit = existingGoal != null

    var selectedWalletId by rememberSaveable {
        mutableStateOf(initialWalletId ?: savingsWallets.firstOrNull()?.wallet?.id)
    }
    var name by rememberSaveable { mutableStateOf(existingGoal?.goal?.name.orEmpty()) }
    var targetInput by rememberSaveable {
        mutableStateOf(existingGoal?.goal?.targetCentavos?.let(::formatCentavosInput).orEmpty())
    }
    var dateInput by rememberSaveable {
        mutableStateOf(
            existingGoal?.goal?.deadlineEpochDay?.let { LocalDate.ofEpochDay(it).toString() }.orEmpty(),
        )
    }
    var nameError by remember { mutableStateOf<String?>(null) }
    var targetError by remember { mutableStateOf<String?>(null) }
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
                text = if (isEdit) "Edit goal" else "New savings goal",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )

            if (!isEdit && savingsWallets.size > 1) {
                Text(
                    text = "Savings wallet",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    savingsWallets.forEach { item ->
                        PitakaChip(
                            label = item.wallet.name,
                            selected = item.wallet.id == selectedWalletId,
                            onClick = { selectedWalletId = item.wallet.id },
                            reducedMotion = reducedMotion,
                        )
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    nameError = null
                    errorMessage = null
                },
                label = { Text("Goal name") },
                placeholder = { Text("Emergency fund, New laptop") },
                isError = nameError != null,
                supportingText = nameError?.let { err -> { Text(err) } },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = targetInput,
                onValueChange = {
                    targetInput = it
                    targetError = null
                    errorMessage = null
                },
                label = { Text("Target amount (optional)") },
                prefix = { Text("₱ ") },
                isError = targetError != null,
                supportingText = targetError?.let { err -> { Text(err) } },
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
                label = { Text("Target date (optional, YYYY-MM-DD)") },
                placeholder = { Text("2027-06-30") },
                isError = dateError != null,
                supportingText = dateError?.let { err -> { Text(err) } },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth(),
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val today = remember { LocalDate.now() }
                PitakaChip(
                    label = "No date",
                    selected = dateInput.isBlank(),
                    onClick = {
                        dateInput = ""
                        dateError = null
                    },
                    reducedMotion = reducedMotion,
                )
                listOf(
                    today.plusMonths(3).toString() to "+3 months",
                    today.plusMonths(6).toString() to "+6 months",
                    today.plusYears(1).toString() to "+1 year",
                ).forEach { (iso, label) ->
                    PitakaChip(
                        label = label,
                        selected = dateInput == iso,
                        onClick = {
                            dateInput = iso
                            dateError = null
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
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }

            PrimaryButton(
                text = if (isEdit) "Save changes" else "Create goal",
                enabled = !isSaving,
                onClick = {
                    val trimmedName = name.trim()
                    if (trimmedName.isEmpty()) {
                        nameError = "Enter a goal name."
                        return@PrimaryButton
                    }
                    val targetCentavos = if (targetInput.trim().isEmpty()) {
                        null
                    } else {
                        val parsed = Money.parsePesosToCentavos(targetInput)
                        if (parsed == null || parsed <= 0L) {
                            targetError = "Target amount must be greater than ₱0.00, or leave it blank."
                            return@PrimaryButton
                        }
                        parsed
                    }
                    val deadlineEpochDay = if (dateInput.trim().isEmpty()) {
                        null
                    } else {
                        runCatching { LocalDate.parse(dateInput.trim()).toEpochDay() }.getOrElse {
                            dateError = "Use YYYY-MM-DD for the target date, or tap No date."
                            return@PrimaryButton
                        }
                    }

                    isSaving = true
                    scope.launch {
                        val result = if (existingGoal != null) {
                            onUpdate(existingGoal.goal.id, trimmedName, targetCentavos, deadlineEpochDay)
                        } else {
                            val walletId = selectedWalletId
                            if (walletId == null) {
                                Result.failure(IllegalStateException("Select a savings wallet first."))
                            } else {
                                onCreate(walletId, trimmedName, targetCentavos, deadlineEpochDay)
                            }
                        }
                        result
                            .onSuccess { onDismiss() }
                            .onFailure { err ->
                                errorMessage = err.message ?: "Could not save goal."
                                isSaving = false
                            }
                    }
                },
            )

            if (existingGoal != null) {
                TextButton(
                    enabled = !isSaving,
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Text(
                        text = "Delete goal",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (showDeleteConfirm && existingGoal != null) {
        val parentName = savingsWallets.firstOrNull { it.wallet.id == existingGoal.goal.walletId }?.wallet?.name ?: "your savings wallet"
        AlertDialog(
            onDismissRequest = { if (!isSaving) showDeleteConfirm = false },
            title = { Text("Delete ${existingGoal.goal.name}?", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    "Its ${Money.formatPhp(existingGoal.allocatedCentavos)} will return to unallocated savings in $parentName. No real money or transaction history will be deleted.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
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
                            onDelete(existingGoal.goal.id, existingGoal.goal.name)
                                .onSuccess { onDismiss() }
                                .onFailure { err ->
                                    errorMessage = err.message ?: "Could not delete goal."
                                    isSaving = false
                                }
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Delete goal", color = MaterialTheme.colorScheme.error)
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AllocateWithinSavingsSheet(
    wallet: SavingsWalletBreakdown,
    goal: SavingsGoalProgress,
    onDismiss: () -> Unit,
    onSave: suspend (goalId: String, amountCentavos: Long, direction: GoalAllocationDirection, note: String) -> Result<Unit>,
) {
    PitakaModalSheet(onDismissRequest = onDismiss) {
        AllocateWithinSavingsContent(
            wallet = wallet,
            goal = goal,
            onDismiss = onDismiss,
            onSave = onSave,
        )
    }
}

@Composable
internal fun AllocateWithinSavingsContent(
    wallet: SavingsWalletBreakdown,
    goal: SavingsGoalProgress,
    onDismiss: () -> Unit,
    onSave: suspend (goalId: String, amountCentavos: Long, direction: GoalAllocationDirection, note: String) -> Result<Unit>,
) {
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotionEnabled()
    var direction by rememberSaveable { mutableStateOf(GoalAllocationDirection.ALLOCATE) }
    var amountInput by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var amountError by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    val availableCentavos = if (direction == GoalAllocationDirection.ALLOCATE) {
        wallet.unallocatedCentavos
    } else {
        goal.allocatedCentavos
    }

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
            text = goal.goal.name,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = "Internal split only. Wallet balance stays the same.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        PitakaSlidingSegmentBar(
            options = listOf(GoalAllocationDirection.ALLOCATE, GoalAllocationDirection.RELEASE),
            selectedOption = direction,
            labelFor = { if (it == GoalAllocationDirection.ALLOCATE) "Set aside" else "Release" },
            onSelect = {
                direction = it
                amountError = null
                errorMessage = null
            },
            reducedMotion = reducedMotion,
        )

        Text(
            text = if (direction == GoalAllocationDirection.ALLOCATE) {
                "Unallocated available: ${Money.formatPhp(availableCentavos)}"
            } else {
                "In ${goal.goal.name}: ${Money.formatPhp(availableCentavos)}"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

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
            text = "Save",
            enabled = !isSaving,
            onClick = {
                val centavos = Money.parsePesosToCentavos(amountInput)
                if (centavos == null || centavos <= 0L) {
                    amountError = "Enter an amount greater than ₱0.00."
                    return@PrimaryButton
                }
                if (centavos > availableCentavos) {
                    amountError = if (direction == GoalAllocationDirection.ALLOCATE) {
                        "Only ${Money.formatPhp(availableCentavos)} unallocated in ${wallet.wallet.name}."
                    } else {
                        "Only ${Money.formatPhp(availableCentavos)} currently in ${goal.goal.name}."
                    }
                    return@PrimaryButton
                }
                isSaving = true
                scope.launch {
                    onSave(goal.goal.id, centavos, direction, note)
                        .onSuccess { onDismiss() }
                        .onFailure { err ->
                            errorMessage = err.message ?: "Could not update goal allocation."
                            isSaving = false
                        }
                }
            },
        )
        TextButton(
            enabled = !isSaving,
            onClick = onDismiss,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            Text("Cancel")
        }
        Spacer(modifier = Modifier.height(8.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun SavingsTransferSheet(
    savingsWallet: SavingsWalletBreakdown,
    allSavingsWallets: List<SavingsWalletBreakdown>,
    goal: SavingsGoalProgress?,
    isDeposit: Boolean,
    everydayWallets: List<WalletWithBalance>,
    onDismiss: () -> Unit,
    onSaveTransfer: suspend (
        fromWalletId: String,
        toWalletId: String,
        amountCentavos: Long,
        feeCentavos: Long,
        note: String,
        targetGoalId: String?,
        sourceGoalId: String?,
    ) -> Result<Unit>,
) {
    val scope = rememberCoroutineScope()
    val extended = PitakaThemeDefaults.colors
    val reducedMotion = rememberReducedMotionEnabled()

    var selectedSavingsId by rememberSaveable { mutableStateOf(savingsWallet.wallet.id) }
    val activeSavingsWallet = allSavingsWallets.firstOrNull { it.wallet.id == selectedSavingsId } ?: savingsWallet

    var counterpartWalletId by rememberSaveable {
        mutableStateOf(everydayWallets.firstOrNull()?.wallet?.id)
    }
    var amountInput by rememberSaveable { mutableStateOf("") }
    var feeInput by rememberSaveable { mutableStateOf("0") }
    var note by rememberSaveable { mutableStateOf("") }
    var amountError by remember { mutableStateOf<String?>(null) }
    var feeError by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showLowBalanceWarning by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }

    val counterpartWallet = everydayWallets.firstOrNull { it.wallet.id == counterpartWalletId }
    val parsedAmount = Money.parsePesosToCentavos(amountInput)
    val parsedFee = if (feeInput.trim().isEmpty()) 0L else Money.parsePesosToCentavos(feeInput)

    val title = when {
        isDeposit && goal != null -> "Add money to ${goal.goal.name}"
        isDeposit -> "Add money to ${activeSavingsWallet.wallet.name}"
        goal != null -> "Withdraw from ${goal.goal.name}"
        else -> "Withdraw from ${activeSavingsWallet.wallet.name}"
    }

    fun submit(ignoreLowBalanceWarning: Boolean) {
        val otherWallet = counterpartWallet
        if (otherWallet == null) {
            errorMessage = "Add an everyday wallet (like Cash or GCash) first to transfer real money."
            return
        }
        val amount = parsedAmount
        if (amount == null || amount <= 0L) {
            amountError = "Enter an amount greater than ₱0.00."
            return
        }
        val fee = parsedFee
        if (fee == null || fee < 0L) {
            feeError = "Enter a valid non-negative transfer fee."
            return
        }

        val sendingBalance = if (isDeposit) otherWallet.balanceCentavos else activeSavingsWallet.walletBalanceCentavos
        val totalOut = amount + fee
        if (!ignoreLowBalanceWarning && totalOut > sendingBalance) {
            showLowBalanceWarning = true
            return
        }

        val fromId = if (isDeposit) otherWallet.wallet.id else activeSavingsWallet.wallet.id
        val toId = if (isDeposit) activeSavingsWallet.wallet.id else otherWallet.wallet.id
        val targetGoalId = if (isDeposit) goal?.goal?.id else null
        val sourceGoalId = if (!isDeposit) goal?.goal?.id else null

        isSaving = true
        scope.launch {
            onSaveTransfer(fromId, toId, amount, fee, note, targetGoalId, sourceGoalId)
                .onSuccess { onDismiss() }
                .onFailure { err ->
                    errorMessage = err.message ?: "Could not complete transfer."
                    showLowBalanceWarning = false
                    isSaving = false
                }
        }
    }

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
                text = title,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = "Transfer only. Not counted as income or expense.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (everydayWallets.isEmpty()) {
                Text(
                    text = "No everyday wallet found. Add Cash or GCash in Wallets first.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            } else {
                if (allSavingsWallets.size > 1 && goal == null) {
                    Text(
                        text = "To savings wallet",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        allSavingsWallets.forEach { item ->
                            PitakaChip(
                                label = item.wallet.name,
                                selected = item.wallet.id == selectedSavingsId,
                                onClick = {
                                    selectedSavingsId = item.wallet.id
                                    showLowBalanceWarning = false
                                    errorMessage = null
                                },
                                reducedMotion = reducedMotion,
                            )
                        }
                    }
                }

                Text(
                    text = if (isDeposit) "From wallet" else "To wallet",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    everydayWallets.forEach { item ->
                        PitakaChip(
                            label = item.wallet.name,
                            selected = item.wallet.id == counterpartWalletId,
                            onClick = {
                                counterpartWalletId = item.wallet.id
                                showLowBalanceWarning = false
                                errorMessage = null
                            },
                            reducedMotion = reducedMotion,
                        )
                    }
                }

                if (counterpartWallet != null && isDeposit) {
                    LabelValueRow(
                        label = "${counterpartWallet.wallet.name} balance",
                        value = Money.formatPhp(counterpartWallet.balanceCentavos),
                    )
                }

                if (!isDeposit) {
                    val available = goal?.allocatedCentavos ?: activeSavingsWallet.unallocatedCentavos
                    val label = if (goal != null) {
                        "Available in ${goal.goal.name}"
                    } else {
                        "Unallocated in ${activeSavingsWallet.wallet.name}"
                    }
                    LabelValueRow(label = label, value = Money.formatPhp(available))
                }

                OutlinedTextField(
                    value = amountInput,
                    onValueChange = {
                        amountInput = it
                        amountError = null
                        showLowBalanceWarning = false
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

                OutlinedTextField(
                    value = feeInput,
                    onValueChange = {
                        feeInput = it
                        feeError = null
                        showLowBalanceWarning = false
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

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("0" to "₱0", "15" to "₱15", "25" to "₱25").forEach { (value, label) ->
                        PitakaChip(
                            label = label,
                            selected = feeInput.trim() == value,
                            onClick = {
                                feeInput = value
                                feeError = null
                                showLowBalanceWarning = false
                                errorMessage = null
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

                if (showLowBalanceWarning && parsedAmount != null && parsedFee != null && counterpartWallet != null) {
                    val senderName = if (isDeposit) counterpartWallet.wallet.name else activeSavingsWallet.wallet.name
                    val senderBal = if (isDeposit) counterpartWallet.balanceCentavos else activeSavingsWallet.walletBalanceCentavos
                    val totalOut = parsedAmount + parsedFee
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
                            text = "Total (${Money.formatPhp(totalOut)}) exceeds $senderName's current balance (${Money.formatPhp(senderBal)}).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        PrimaryButton(
                            text = "Save anyway",
                            enabled = !isSaving,
                            onClick = { submit(ignoreLowBalanceWarning = true) },
                        )
                        TextButton(
                            onClick = { showLowBalanceWarning = false },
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

                if (!showLowBalanceWarning) {
                    PrimaryButton(
                        text = if (isDeposit) "Confirm deposit" else "Confirm withdrawal",
                        enabled = !isSaving,
                        onClick = { submit(ignoreLowBalanceWarning = false) },
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

private fun formatCentavosInput(centavos: Long): String {
    val safe = centavos.coerceAtLeast(0L)
    val pesos = safe / 100L
    val cents = safe % 100L
    return if (cents == 0L) pesos.toString() else "$pesos.${cents.toString().padStart(2, '0')}"
}
