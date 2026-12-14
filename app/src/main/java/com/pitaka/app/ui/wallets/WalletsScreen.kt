package com.pitaka.app.ui.wallets

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.pitaka.app.data.local.model.WalletKind
import com.pitaka.app.domain.Money
import com.pitaka.app.domain.WalletWithBalance
import com.pitaka.app.ui.PitakaUiState
import com.pitaka.app.ui.components.displayLabel
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaThemeDefaults
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalletsScreen(
    state: PitakaUiState,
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
    var showAddWalletSheet by rememberSaveable { mutableStateOf(false) }
    var editingOpeningWalletId by rememberSaveable { mutableStateOf<String?>(null) }
    var adjustingWalletId by rememberSaveable { mutableStateOf<String?>(null) }

    val editingOpeningWallet = state.wallets.firstOrNull { it.wallet.id == editingOpeningWalletId }
    val adjustingWallet = state.wallets.firstOrNull { it.wallet.id == adjustingWalletId }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Wallets") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back to Home",
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onOpenTransfer) {
                        Icon(
                            imageVector = Icons.Outlined.SwapHoriz,
                            contentDescription = "Transfer between wallets",
                        )
                    }
                    IconButton(onClick = { showAddWalletSheet = true }) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = "Add wallet",
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .consumeWindowInsets(innerPadding),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 32.dp,
                start = 20.dp,
                end = 20.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "wallets_actions") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onOpenBatchOpeningBalances,
                        modifier = Modifier
                            .weight(1f)
                            .sizeIn(minHeight = 48.dp),
                    ) {
                        Text("Opening balances")
                    }
                    Button(
                        onClick = onOpenTransfer,
                        modifier = Modifier
                            .weight(1f)
                            .sizeIn(minHeight = 48.dp),
                    ) {
                        Text("Transfer")
                    }
                }
            }

            item(key = "everyday_header") {
                Spacer(modifier = Modifier.height(4.dp))
                WalletGroupHeader(
                    title = "Everyday wallets",
                    subtotalCentavos = state.overview.everydayTotalCentavos,
                )
            }

            items(items = state.everydayWallets, key = { it.wallet.id }) { item ->
                WalletRow(
                    item = item,
                    onEditOpening = { editingOpeningWalletId = item.wallet.id },
                    onAdjustBalance = { adjustingWalletId = item.wallet.id },
                )
                HorizontalDivider(color = extended.hairlineRule)
            }

            item(key = "savings_header") {
                Spacer(modifier = Modifier.height(8.dp))
                WalletGroupHeader(
                    title = "Savings wallets",
                    subtotalCentavos = state.overview.totalSavingsCentavos,
                )
            }

            items(items = state.savingsWallets, key = { it.wallet.id }) { item ->
                WalletRow(
                    item = item,
                    onEditOpening = { editingOpeningWalletId = item.wallet.id },
                    onAdjustBalance = { adjustingWalletId = item.wallet.id },
                )
                HorizontalDivider(color = extended.hairlineRule)
            }
        }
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
private fun WalletGroupHeader(
    title: String,
    subtotalCentavos: Long,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = Money.formatPhp(subtotalCentavos),
            style = PitakaAmountStyles.row,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun WalletRow(
    item: WalletWithBalance,
    onEditOpening: () -> Unit,
    onAdjustBalance: () -> Unit,
) {
    val extended = PitakaThemeDefaults.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = item.wallet.name,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "${item.wallet.kind.displayLabel()} · Opening ${Money.formatPhp(item.wallet.openingBalanceCentavos)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = Money.formatPhp(item.balanceCentavos),
                style = PitakaAmountStyles.section,
                color = if (item.wallet.kind == WalletKind.SAVINGS) {
                    extended.savingsAccent
                } else {
                    MaterialTheme.colorScheme.onBackground
                },
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TextButton(
                onClick = onEditOpening,
                modifier = Modifier.sizeIn(minHeight = 48.dp),
            ) {
                Text("Set opening")
            }
            TextButton(
                onClick = onAdjustBalance,
                modifier = Modifier.sizeIn(minHeight = 48.dp),
            ) {
                Text("Adjust balance")
            }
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
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Set starting balances",
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = "Enter how much each wallet starts with. Opening balances never count as income.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            wallets.forEach { item ->
                OutlinedTextField(
                    value = inputs[item.wallet.id].orEmpty(),
                    onValueChange = {
                        inputs[item.wallet.id] = it
                        errorMessage = null
                    },
                    label = { Text("${item.wallet.name} (${item.wallet.kind.displayLabel()})") },
                    prefix = { Text("₱ ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (errorMessage != null) {
                Text(
                    text = errorMessage!!,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .sizeIn(minHeight = 48.dp),
                ) {
                    Text("Cancel")
                }
                Button(
                    enabled = !isSaving,
                    onClick = {
                        val parsed = linkedMapOf<String, Long>()
                        for (item in wallets) {
                            val raw = inputs[item.wallet.id].orEmpty().trim()
                            val centavos = if (raw.isEmpty()) 0L else Money.parsePesosToCentavos(raw)
                            if (centavos == null) {
                                errorMessage = "Enter a valid non-negative peso amount for ${item.wallet.name}."
                                return@Button
                            }
                            parsed[item.wallet.id] = centavos
                        }
                        isSaving = true
                        scope.launch {
                            onSaveAll(parsed)
                                .onSuccess { onDismiss() }
                                .onFailure { err ->
                                    errorMessage = err.message ?: "Could not save opening balances."
                                    isSaving = false
                                }
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .sizeIn(minHeight = 48.dp),
                ) {
                    Text("Save balances")
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddWalletSheet(
    onDismiss: () -> Unit,
    onSave: suspend (String, WalletKind, Long) -> Result<Unit>,
) {
    val scope = rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf("") }
    var kind by rememberSaveable { mutableStateOf(WalletKind.EWALLET) }
    var openingInput by rememberSaveable { mutableStateOf("0") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Add wallet",
                style = MaterialTheme.typography.titleLarge,
            )

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    errorMessage = null
                },
                label = { Text("Wallet name") },
                placeholder = { Text("e.g., Maya, BPI, Alkansya") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Text(
                text = "Wallet type",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                WalletKind.entries.forEach { option ->
                    FilterChip(
                        selected = kind == option,
                        onClick = { kind = option },
                        label = { Text(option.displayLabel()) },
                    )
                }
            }

            OutlinedTextField(
                value = openingInput,
                onValueChange = {
                    openingInput = it
                    errorMessage = null
                },
                label = { Text("Opening balance (not counted as income)") },
                prefix = { Text("₱ ") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )

            if (errorMessage != null) {
                Text(
                    text = errorMessage!!,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Button(
                enabled = !isSaving,
                onClick = {
                    val trimmedName = name.trim()
                    if (trimmedName.isEmpty()) {
                        errorMessage = "Enter a wallet name."
                        return@Button
                    }
                    val opening = if (openingInput.trim().isEmpty()) {
                        0L
                    } else {
                        Money.parsePesosToCentavos(openingInput)
                    }
                    if (opening == null) {
                        errorMessage = "Enter a valid non-negative opening balance."
                        return@Button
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
                modifier = Modifier
                    .fillMaxWidth()
                    .sizeIn(minHeight = 48.dp),
            ) {
                Text("Save wallet")
            }
            Spacer(modifier = Modifier.height(12.dp))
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

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Opening balance: ${item.wallet.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Changing an opening balance updates your wallet total without counting as income.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = {
                        input = it
                        errorMessage = null
                    },
                    label = { Text("Opening balance") },
                    prefix = { Text("₱ ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                if (errorMessage != null) {
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val centavos = if (input.trim().isEmpty()) 0L else Money.parsePesosToCentavos(input)
                    if (centavos == null) {
                        errorMessage = "Enter a valid non-negative peso amount."
                        return@TextButton
                    }
                    scope.launch {
                        onSave(item.wallet.id, centavos)
                            .onSuccess { onDismiss() }
                            .onFailure { err ->
                                errorMessage = err.message ?: "Could not update opening balance."
                            }
                    }
                },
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
    var actualInput by rememberSaveable(item.wallet.id) {
        mutableStateOf(formatCentavosForInput(item.balanceCentavos.coerceAtLeast(0L)))
    }
    var note by rememberSaveable(item.wallet.id) { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val parsedActual = if (actualInput.trim().isEmpty()) null else Money.parsePesosToCentavos(actualInput)
    val diff = parsedActual?.let { it - item.balanceCentavos }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Adjust ${item.wallet.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Current balance: ${Money.formatPhp(item.balanceCentavos)}. Adjustments reconcile your real balance and never count as income or expenses.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = actualInput,
                    onValueChange = {
                        actualInput = it
                        errorMessage = null
                    },
                    label = { Text("Actual counted balance") },
                    prefix = { Text("₱ ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                if (diff != null && diff != 0L) {
                    Text(
                        text = "Difference: ${Money.formatPhp(diff, showSign = true)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    singleLine = true,
                )
                if (errorMessage != null) {
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val actual = Money.parsePesosToCentavos(actualInput)
                    if (actual == null) {
                        errorMessage = "Enter a valid non-negative peso amount."
                        return@TextButton
                    }
                    scope.launch {
                        onSave(item.wallet.id, actual, note, System.currentTimeMillis())
                            .onSuccess { onDismiss() }
                            .onFailure { err ->
                                errorMessage = err.message ?: "Could not adjust balance."
                            }
                    }
                },
            ) {
                Text("Save adjustment")
            }
        },
    )
}

private fun formatCentavosForInput(centavos: Long): String {
    if (centavos == 0L) return "0"
    val pesos = centavos / 100L
    val cents = centavos % 100L
    return if (cents == 0L) {
        pesos.toString()
    } else {
        "$pesos.${cents.toString().padStart(2, '0')}"
    }
}
