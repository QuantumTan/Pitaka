package com.pitaka.app.ui.wallets

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.domain.calculator.Money
import com.pitaka.app.domain.model.WalletWithBalance
import com.pitaka.app.ui.components.EmptyState
import com.pitaka.app.ui.components.LabelValueRow
import com.pitaka.app.ui.components.PitakaChip
import com.pitaka.app.ui.components.PitakaDivider
import com.pitaka.app.ui.components.PitakaListRow
import com.pitaka.app.ui.components.PitakaModalSheet
import com.pitaka.app.ui.components.PrimaryButton
import com.pitaka.app.ui.components.RollingPesoText
import com.pitaka.app.ui.components.ScreenPadding
import com.pitaka.app.ui.components.ScreenTitle
import com.pitaka.app.ui.components.SecondaryButton
import com.pitaka.app.ui.components.SectionHeader
import com.pitaka.app.ui.components.WalletIcon
import com.pitaka.app.ui.components.displayLabel
import com.pitaka.app.ui.components.rememberReducedMotionEnabled
import com.pitaka.app.ui.components.walletKindIcon
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaThemeDefaults
import kotlinx.coroutines.launch

@Composable
fun WalletsScreen(
    state: WalletsUiState,
    onBack: () -> Unit,
    onOpenTransfer: () -> Unit,
    onOpenBatchOpeningBalances: () -> Unit,
    onCreateWallet: suspend (String, WalletKind, Long) -> Result<Unit>,
    onUpdateOpeningBalance: suspend (String, Long) -> Result<Unit>,
    onAdjustBalance: suspend (String, Long, String, Long) -> Result<Unit>,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val extended = PitakaThemeDefaults.colors
    val reducedMotion = rememberReducedMotionEnabled()
    val largeFont = LocalDensity.current.fontScale >= 1.35f
    val systemInsets = WindowInsets.systemBars.asPaddingValues()

    var showAddWalletSheet by rememberSaveable { mutableStateOf(false) }
    var actionWalletId by rememberSaveable { mutableStateOf<String?>(null) }
    var editingOpeningWalletId by rememberSaveable { mutableStateOf<String?>(null) }
    var adjustingWalletId by rememberSaveable { mutableStateOf<String?>(null) }

    val actionWallet = state.wallets.firstOrNull { it.wallet.id == actionWalletId }
    val editingOpeningWallet = state.wallets.firstOrNull { it.wallet.id == editingOpeningWalletId }
    val adjustingWallet = state.wallets.firstOrNull { it.wallet.id == adjustingWalletId }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(
            top = systemInsets.calculateTopPadding() + 8.dp,
            bottom = systemInsets.calculateBottomPadding() + 32.dp,
            start = ScreenPadding,
            end = ScreenPadding,
        ),
    ) {
        item(key = "wallets_title", contentType = "header") {
            ScreenTitle(
                title = "Wallets",
                onBack = onBack,
            )
        }

        item(key = "wallets_hero", contentType = "hero") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Total balance",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    RollingPesoText(
                        text = Money.formatPhp(state.totalMoneyCentavos),
                        style = PitakaAmountStyles.hero,
                        color = MaterialTheme.colorScheme.onBackground,
                        reducedMotion = reducedMotion,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                LabelValueRow(
                    label = "Everyday",
                    value = Money.formatPhp(state.everydayTotalCentavos),
                )
                PitakaDivider()
                LabelValueRow(
                    label = "Savings",
                    value = Money.formatPhp(state.totalSavingsCentavos),
                    valueColor = extended.positive,
                )

                Spacer(modifier = Modifier.height(4.dp))

                if (largeFont) {
                    PrimaryButton(
                        text = "Add wallet",
                        onClick = { showAddWalletSheet = true },
                    )
                    SecondaryButton(
                        text = "Transfer",
                        onClick = onOpenTransfer,
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        PrimaryButton(
                            text = "Add wallet",
                            onClick = { showAddWalletSheet = true },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                        SecondaryButton(
                            text = "Transfer",
                            onClick = onOpenTransfer,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                    }
                }

                if (state.wallets.isNotEmpty()) {
                    TextButton(
                        onClick = onOpenBatchOpeningBalances,
                        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 8.dp),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Set starting balances")
                    }
                }
            }
            PitakaDivider()
        }

        if (state.wallets.isEmpty()) {
            item(key = "wallets_empty", contentType = "empty") {
                EmptyState(
                    title = "No wallets yet",
                    body = "Add Cash, an e-wallet, a bank account, or a savings wallet.",
                )
            }
        } else {
            if (state.everydayWallets.isNotEmpty()) {
                item(key = "everyday_header", contentType = "section_header") {
                    Spacer(modifier = Modifier.height(16.dp))
                    SectionHeader(title = "Everyday")
                }
                itemsIndexed(
                    items = state.everydayWallets,
                    key = { _, item -> item.wallet.id },
                    contentType = { _, item -> item.wallet.kind },
                ) { index, item ->
                    WalletRow(
                        item = item,
                        onClick = { actionWalletId = item.wallet.id },
                    )
                    if (index < state.everydayWallets.lastIndex) {
                        PitakaDivider(startIndent = 54.dp)
                    }
                }
            }

            if (state.savingsWallets.isNotEmpty()) {
                item(key = "savings_header", contentType = "section_header") {
                    Spacer(modifier = Modifier.height(20.dp))
                    SectionHeader(title = "Savings")
                }
                itemsIndexed(
                    items = state.savingsWallets,
                    key = { _, item -> item.wallet.id },
                    contentType = { _, item -> item.wallet.kind },
                ) { index, item ->
                    WalletRow(
                        item = item,
                        onClick = { actionWalletId = item.wallet.id },
                    )
                    if (index < state.savingsWallets.lastIndex) {
                        PitakaDivider(startIndent = 54.dp)
                    }
                }
            }
        }
    }

    if (actionWallet != null) {
        WalletActionsSheet(
            item = actionWallet,
            onDismiss = { actionWalletId = null },
            onAdjustBalance = {
                val id = actionWallet.wallet.id
                actionWalletId = null
                adjustingWalletId = id
            },
            onEditOpeningBalance = {
                val id = actionWallet.wallet.id
                actionWalletId = null
                editingOpeningWalletId = id
            },
        )
    }

    if (showAddWalletSheet) {
        AddWalletSheet(
            onDismiss = { showAddWalletSheet = false },
            onSave = onCreateWallet,
        )
    }

    if (editingOpeningWallet != null) {
        SingleOpeningBalanceDialog(
            item = editingOpeningWallet,
            onDismiss = { editingOpeningWalletId = null },
            onSave = onUpdateOpeningBalance,
        )
    }

    if (adjustingWallet != null) {
        AdjustBalanceDialog(
            item = adjustingWallet,
            onDismiss = { adjustingWalletId = null },
            onSave = onAdjustBalance,
        )
    }
}

@Composable
private fun WalletRow(
    item: WalletWithBalance,
    onClick: () -> Unit,
) {
    PitakaListRow(
        title = item.wallet.name,
        subtitle = item.wallet.kind.displayLabel(),
        onClick = onClick,
        leading = { WalletIcon(kind = item.wallet.kind) },
        trailing = {
            Text(
                text = Money.formatPhp(item.balanceCentavos),
                style = PitakaAmountStyles.row,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WalletActionsSheet(
    item: WalletWithBalance,
    onDismiss: () -> Unit,
    onAdjustBalance: () -> Unit,
    onEditOpeningBalance: () -> Unit,
) {
    PitakaModalSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding, vertical = 8.dp),
        ) {
            Text(
                text = item.wallet.name,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(modifier = Modifier.height(4.dp))
            LabelValueRow(
                label = item.wallet.kind.displayLabel(),
                value = Money.formatPhp(item.balanceCentavos),
            )
            Spacer(modifier = Modifier.height(12.dp))
            PitakaDivider()
            PitakaListRow(
                title = "Adjust balance",
                subtitle = "Match your actual balance without counting as income or expense",
                onClick = onAdjustBalance,
            )
            PitakaDivider()
            PitakaListRow(
                title = "Edit starting balance",
                subtitle = "Current starting balance: ${Money.formatPhp(item.wallet.openingBalanceCentavos)}",
                onClick = onEditOpeningBalance,
            )
            Spacer(modifier = Modifier.height(8.dp))
            TextButton(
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
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpeningBalancesSheet(
    wallets: List<WalletWithBalance>,
    onDismiss: () -> Unit,
    onSaveAll: suspend (Map<String, Long>) -> Result<Unit>,
) {
    val scope = rememberCoroutineScope()
    val inputs = remember(wallets) {
        mutableStateMapOf<String, String>().apply {
            wallets.forEach { item ->
                put(item.wallet.id, formatCentavosForInput(item.wallet.openingBalanceCentavos))
            }
        }
    }
    val fieldErrors = remember(wallets) { mutableStateMapOf<String, String>() }
    var errorMessage by remember { mutableStateOf<String?>(null) }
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
                text = "Starting balances",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = "Not counted as income.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (wallets.isEmpty()) {
                EmptyState(
                    title = "No wallets yet",
                    body = "Add a wallet first to set its starting balance.",
                )
            } else {
                wallets.forEach { item ->
                    val err = fieldErrors[item.wallet.id]
                    OutlinedTextField(
                        value = inputs[item.wallet.id].orEmpty(),
                        onValueChange = {
                            inputs[item.wallet.id] = it
                            fieldErrors.remove(item.wallet.id)
                            errorMessage = null
                        },
                        label = { Text("${item.wallet.name} (${item.wallet.kind.displayLabel()})") },
                        prefix = { Text("₱ ") },
                        isError = err != null,
                        supportingText = err?.let { msg -> { Text(msg) } },
                        singleLine = true,
                        shape = MaterialTheme.shapes.small,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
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

                PrimaryButton(
                    text = "Save",
                    enabled = !isSaving,
                    onClick = {
                        fieldErrors.clear()
                        val parsed = linkedMapOf<String, Long>()
                        var hasInvalid = false
                        for (item in wallets) {
                            val raw = inputs[item.wallet.id].orEmpty().trim()
                            val centavos = if (raw.isEmpty()) 0L else Money.parsePesosToCentavos(raw)
                            if (centavos == null) {
                                fieldErrors[item.wallet.id] = "Enter a valid amount."
                                hasInvalid = true
                            } else {
                                parsed[item.wallet.id] = centavos
                            }
                        }
                        if (hasInvalid) return@PrimaryButton
                        isSaving = true
                        scope.launch {
                            onSaveAll(parsed)
                                .onSuccess { onDismiss() }
                                .onFailure { err ->
                                    errorMessage = err.message ?: "Could not save."
                                    isSaving = false
                                }
                        }
                    },
                )
            }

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
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AddWalletSheet(
    onDismiss: () -> Unit,
    onSave: suspend (String, WalletKind, Long) -> Result<Unit>,
) {
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotionEnabled()
    var name by rememberSaveable { mutableStateOf("") }
    var kind by rememberSaveable { mutableStateOf(WalletKind.EWALLET) }
    var openingInput by rememberSaveable { mutableStateOf("0") }
    var nameError by remember { mutableStateOf<String?>(null) }
    var openingError by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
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
                text = "New wallet",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    nameError = null
                    errorMessage = null
                },
                label = { Text("Name") },
                placeholder = { Text("Maya, BPI, Alkansya") },
                isError = nameError != null,
                supportingText = nameError?.let { err -> { Text(err) } },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth(),
            )

            Text(
                text = "Type",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                WalletKind.entries.forEach { option ->
                    PitakaChip(
                        label = option.displayLabel(),
                        selected = kind == option,
                        leadingIcon = walletKindIcon(option),
                        onClick = { kind = option },
                        reducedMotion = reducedMotion,
                    )
                }
            }

            OutlinedTextField(
                value = openingInput,
                onValueChange = {
                    openingInput = it
                    openingError = null
                    errorMessage = null
                },
                label = { Text("Starting balance") },
                prefix = { Text("₱ ") },
                isError = openingError != null,
                supportingText = { Text(openingError ?: "Not counted as income.") },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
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
                text = "Save wallet",
                enabled = !isSaving,
                onClick = {
                    val trimmedName = name.trim()
                    if (trimmedName.isEmpty()) {
                        nameError = "Enter a wallet name."
                        return@PrimaryButton
                    }
                    val opening = if (openingInput.trim().isEmpty()) {
                        0L
                    } else {
                        Money.parsePesosToCentavos(openingInput)
                    }
                    if (opening == null) {
                        openingError = "Enter a valid amount."
                        return@PrimaryButton
                    }
                    isSaving = true
                    scope.launch {
                        onSave(trimmedName, kind, opening)
                            .onSuccess { onDismiss() }
                            .onFailure { err ->
                                errorMessage = err.message ?: "Could not add wallet."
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
}

@Composable
private fun SingleOpeningBalanceDialog(
    item: WalletWithBalance,
    onDismiss: () -> Unit,
    onSave: suspend (String, Long) -> Result<Unit>,
) {
    val scope = rememberCoroutineScope()
    var input by rememberSaveable(item.wallet.id) {
        mutableStateOf(formatCentavosForInput(item.wallet.openingBalanceCentavos))
    }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = { Text(item.wallet.name, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Not counted as income.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = {
                        input = it
                        errorMessage = null
                    },
                    label = { Text("Starting balance") },
                    prefix = { Text("₱ ") },
                    isError = errorMessage != null,
                    supportingText = errorMessage?.let { err -> { Text(err) } },
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        dismissButton = {
            TextButton(
                enabled = !isSaving,
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Cancel")
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isSaving,
                onClick = {
                    val centavos = if (input.trim().isEmpty()) 0L else Money.parsePesosToCentavos(input)
                    if (centavos == null) {
                        errorMessage = "Enter a valid amount."
                        return@TextButton
                    }
                    isSaving = true
                    scope.launch {
                        onSave(item.wallet.id, centavos)
                            .onSuccess { onDismiss() }
                            .onFailure { err ->
                                errorMessage = err.message ?: "Could not update."
                                isSaving = false
                            }
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Save")
            }
        },
    )
}

@Composable
private fun AdjustBalanceDialog(
    item: WalletWithBalance,
    onDismiss: () -> Unit,
    onSave: suspend (String, Long, String, Long) -> Result<Unit>,
) {
    val scope = rememberCoroutineScope()
    val extended = PitakaThemeDefaults.colors
    var actualInput by rememberSaveable(item.wallet.id) {
        mutableStateOf(formatCentavosForInput(item.balanceCentavos.coerceAtLeast(0L)))
    }
    var note by rememberSaveable(item.wallet.id) { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    val parsedActual = if (actualInput.trim().isEmpty()) null else Money.parsePesosToCentavos(actualInput)
    val diff = parsedActual?.let { it - item.balanceCentavos }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = { Text("Adjust ${item.wallet.name}", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LabelValueRow(
                    label = "Current balance",
                    value = Money.formatPhp(item.balanceCentavos),
                )
                if (diff != null && diff != 0L) {
                    LabelValueRow(
                        label = "Adjustment",
                        value = Money.formatPhp(diff, showSign = true),
                        valueColor = if (diff > 0L) extended.positive else MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text(
                    text = "Not counted as income or expense.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = actualInput,
                    onValueChange = {
                        actualInput = it
                        errorMessage = null
                    },
                    label = { Text("Actual balance") },
                    prefix = { Text("₱ ") },
                    isError = errorMessage != null,
                    supportingText = errorMessage?.let { err -> { Text(err) } },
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
            }
        },
        dismissButton = {
            TextButton(
                enabled = !isSaving,
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Cancel")
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isSaving,
                onClick = {
                    val actual = Money.parsePesosToCentavos(actualInput)
                    if (actual == null) {
                        errorMessage = "Enter a valid amount."
                        return@TextButton
                    }
                    isSaving = true
                    scope.launch {
                        onSave(item.wallet.id, actual, note, System.currentTimeMillis())
                            .onSuccess { onDismiss() }
                            .onFailure { err ->
                                errorMessage = err.message ?: "Could not adjust."
                                isSaving = false
                            }
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Save")
            }
        },
    )
}

private fun formatCentavosForInput(centavos: Long): String {
    val safe = centavos.coerceAtLeast(0L)
    if (safe == 0L) return "0"
    val pesos = safe / 100L
    val cents = safe % 100L
    return if (cents == 0L) {
        pesos.toString()
    } else {
        "$pesos.${cents.toString().padStart(2, '0')}"
    }
}
