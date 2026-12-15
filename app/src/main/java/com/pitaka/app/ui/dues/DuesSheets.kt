package com.pitaka.app.ui.dues

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pitaka.app.domain.model.StarterIds
import com.pitaka.app.domain.model.Category
import com.pitaka.app.domain.model.DebtPayment
import com.pitaka.app.domain.model.Person
import com.pitaka.app.domain.model.BillRecurrence
import com.pitaka.app.domain.model.DebtDirection
import com.pitaka.app.domain.model.BillOccurrenceItem
import com.pitaka.app.domain.model.DebtWithBalance
import com.pitaka.app.domain.calculator.Money
import com.pitaka.app.domain.model.PersonUtangGroup
import com.pitaka.app.domain.model.WalletWithBalance
import com.pitaka.app.ui.components.LabelValueRow
import com.pitaka.app.ui.components.PaidLabel
import com.pitaka.app.ui.components.PitakaChip
import com.pitaka.app.ui.components.PitakaDivider
import com.pitaka.app.ui.components.PitakaModalSheet
import com.pitaka.app.ui.components.PitakaSlidingSegmentBar
import com.pitaka.app.ui.components.PrimaryButton
import com.pitaka.app.ui.components.ScreenPadding
import com.pitaka.app.ui.components.SecondaryButton
import com.pitaka.app.ui.components.rememberReducedMotionEnabled
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaThemeDefaults
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun BillEditorSheet(
    existing: BillOccurrenceItem?,
    wallets: List<WalletWithBalance>,
    expenseCategories: List<Category>,
    defaultWalletId: String?,
    todayEpochDay: Long,
    onDismiss: () -> Unit,
    onSaveNew: suspend (
        title: String,
        amountCentavos: Long,
        categoryId: String,
        defaultWalletId: String?,
        recurrence: BillRecurrence,
        dueEpochDay: Long,
        remindDaysBefore: Int,
    ) -> Result<Unit>,
    onSaveEdit: suspend (
        ruleId: String,
        title: String,
        amountCentavos: Long,
        categoryId: String,
        defaultWalletId: String?,
        recurrence: BillRecurrence,
        remindDaysBefore: Int,
        anchorDueEpochDay: Long?,
    ) -> Result<Unit>,
    onDelete: (suspend (ruleId: String) -> Result<Unit>)?,
) {
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotionEnabled()

    val defaultBillsCatId = expenseCategories.firstOrNull {
        it.id == StarterIds.CAT_EXPENSE_BILLS_ID
    }?.id ?: expenseCategories.firstOrNull()?.id.orEmpty()

    var title by remember { mutableStateOf(existing?.rule?.title.orEmpty()) }
    var amountInput by remember {
        mutableStateOf(
            existing?.rule?.defaultAmountCentavos?.let { centavosToPlainInput(it) }.orEmpty(),
        )
    }
    var categoryId by remember { mutableStateOf(existing?.rule?.categoryId ?: defaultBillsCatId) }
    var walletId by remember { mutableStateOf(existing?.rule?.defaultWalletId ?: defaultWalletId) }
    var recurrence by remember { mutableStateOf(existing?.rule?.recurrence ?: BillRecurrence.MONTHLY) }
    var dueDateInput by remember {
        mutableStateOf(
            LocalDate.ofEpochDay(existing?.occurrence?.dueEpochDay ?: (todayEpochDay + 7L)).toString(),
        )
    }
    var remindDays by remember { mutableIntStateOf(existing?.rule?.remindDaysBefore ?: 2) }
    var titleError by remember { mutableStateOf<String?>(null) }
    var amountError by remember { mutableStateOf<String?>(null) }
    var dueDateError by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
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
                text = if (existing == null) "New bill" else "Edit bill",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )

            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    titleError = null
                    errorMessage = null
                },
                label = { Text("Bill name") },
                placeholder = { Text("Meralco, Internet, Rent") },
                isError = titleError != null,
                supportingText = titleError?.let { err -> { Text(err) } },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth(),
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

            Text(
                text = "Repeat",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BillRecurrence.entries.forEach { rec ->
                    PitakaChip(
                        label = rec.shortLabel(),
                        selected = recurrence == rec,
                        onClick = { recurrence = rec },
                        reducedMotion = reducedMotion,
                    )
                }
            }

            if (existing == null) {
                OutlinedTextField(
                    value = dueDateInput,
                    onValueChange = {
                        dueDateInput = it
                        dueDateError = null
                        errorMessage = null
                    },
                    label = { Text("Due date (YYYY-MM-DD)") },
                    trailingIcon = {
                        IconButton(onClick = { showDatePicker = true }) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarToday,
                                contentDescription = "Pick due date",
                            )
                        }
                    },
                    isError = dueDateError != null,
                    supportingText = dueDateError?.let { err -> { Text(err) } },
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(0L to "Today", 7L to "+7d", 15L to "+15d", 30L to "+30d").forEach { (offset, lbl) ->
                        val target = LocalDate.ofEpochDay(todayEpochDay + offset).toString()
                        PitakaChip(
                            label = lbl,
                            selected = dueDateInput == target,
                            onClick = {
                                dueDateInput = target
                                dueDateError = null
                            },
                            reducedMotion = reducedMotion,
                        )
                    }
                }
            }

            Text(
                text = "Remind before",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(0 to "On day", 1 to "1d", 2 to "2d", 3 to "3d").forEach { (days, lbl) ->
                    PitakaChip(
                        label = lbl,
                        selected = remindDays == days,
                        onClick = { remindDays = days },
                        reducedMotion = reducedMotion,
                    )
                }
            }

            Text(
                text = "Category",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                expenseCategories.forEach { cat ->
                    PitakaChip(
                        label = cat.name,
                        selected = categoryId == cat.id,
                        onClick = {
                            categoryId = cat.id
                            errorMessage = null
                        },
                        reducedMotion = reducedMotion,
                    )
                }
            }

            if (wallets.isNotEmpty()) {
                Text(
                    text = "Default wallet",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    wallets.forEach { w ->
                        PitakaChip(
                            label = w.wallet.name,
                            selected = walletId == w.wallet.id,
                            onClick = { walletId = w.wallet.id },
                            reducedMotion = reducedMotion,
                        )
                    }
                }
            }

            errorMessage?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }

            PrimaryButton(
                text = if (existing == null) "Save bill" else "Save changes",
                enabled = !isSaving,
                onClick = {
                    val centavos = Money.parsePesosToCentavos(amountInput)
                    val parsedDate = runCatching { LocalDate.parse(dueDateInput.trim()) }.getOrNull()
                    when {
                        title.trim().isEmpty() -> titleError = "Enter a bill name"
                        centavos == null || centavos <= 0L -> amountError = "Enter an amount above ₱0"
                        categoryId.isBlank() -> errorMessage = "Pick a category"
                        existing == null && parsedDate == null -> dueDateError = "Use YYYY-MM-DD for due date"
                        else -> {
                            scope.launch {
                                isSaving = true
                                val res = if (existing == null) {
                                    onSaveNew(
                                        title,
                                        centavos,
                                        categoryId,
                                        walletId,
                                        recurrence,
                                        parsedDate!!.toEpochDay(),
                                        remindDays,
                                    )
                                } else {
                                    onSaveEdit(
                                        existing.rule.id,
                                        title,
                                        centavos,
                                        categoryId,
                                        walletId,
                                        recurrence,
                                        remindDays,
                                        existing.occurrence.dueEpochDay,
                                    )
                                }
                                isSaving = false
                                if (res.isSuccess) onDismiss() else errorMessage = res.exceptionOrNull()?.message
                            }
                        }
                    }
                },
            )

            if (existing != null && onDelete != null) {
                TextButton(
                    enabled = !isSaving,
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Text("Delete bill", color = MaterialTheme.colorScheme.error)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (showDatePicker) {
        val initialMillis = runCatching { LocalDate.parse(dueDateInput.trim()) }
            .getOrElse { LocalDate.ofEpochDay(todayEpochDay + 7L) }
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
        PitakaDatePickerDialog(
            initialSelectedMillis = initialMillis,
            onConfirmDate = { selectedDate ->
                dueDateInput = selectedDate.toString()
                dueDateError = null
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false },
        )
    }

    if (showDeleteConfirm && existing != null && onDelete != null) {
        AlertDialog(
            onDismissRequest = { if (!isSaving) showDeleteConfirm = false },
            title = { Text("Delete ${existing.rule.title}?", style = MaterialTheme.typography.titleLarge) },
            text = { Text("Removes this bill schedule. Already paid transactions stay in History.", style = MaterialTheme.typography.bodyMedium) },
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
                        scope.launch {
                            isSaving = true
                            val res = onDelete(existing.rule.id)
                            isSaving = false
                            if (res.isSuccess) onDismiss() else errorMessage = res.exceptionOrNull()?.message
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun PayBillSheet(
    item: BillOccurrenceItem,
    wallets: List<WalletWithBalance>,
    fallbackWalletId: String?,
    onDismiss: () -> Unit,
    onConfirmPay: suspend (actualAmountCentavos: Long, walletId: String) -> Result<Unit>,
) {
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotionEnabled()

    var amountInput by remember { mutableStateOf(centavosToPlainInput(item.occurrence.expectedAmountCentavos)) }
    var selectedWalletId by remember {
        mutableStateOf(
            item.rule.defaultWalletId?.takeIf { id -> wallets.any { it.wallet.id == id } }
                ?: fallbackWalletId
                ?: wallets.firstOrNull()?.wallet?.id.orEmpty(),
        )
    }
    var amountError by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    val selectedWallet = wallets.firstOrNull { it.wallet.id == selectedWalletId }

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
                text = "Pay ${item.rule.title}",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )

            OutlinedTextField(
                value = amountInput,
                onValueChange = {
                    amountInput = it
                    amountError = null
                    errorMessage = null
                },
                label = { Text("Actual amount") },
                prefix = { Text("₱ ") },
                isError = amountError != null,
                supportingText = amountError?.let { err -> { Text(err) } },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )

            Text(
                text = "Pay from",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                wallets.forEach { w ->
                    PitakaChip(
                        label = w.wallet.name,
                        selected = selectedWalletId == w.wallet.id,
                        onClick = {
                            selectedWalletId = w.wallet.id
                            errorMessage = null
                        },
                        reducedMotion = reducedMotion,
                    )
                }
            }

            if (selectedWallet != null) {
                LabelValueRow(
                    label = "${selectedWallet.wallet.name} balance",
                    value = Money.formatPhp(selectedWallet.balanceCentavos),
                )
            }

            errorMessage?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }

            PrimaryButton(
                text = "Mark paid",
                enabled = !isSaving,
                onClick = {
                    val centavos = Money.parsePesosToCentavos(amountInput)
                    when {
                        centavos == null || centavos <= 0L -> amountError = "Enter an amount above ₱0"
                        selectedWalletId.isBlank() -> errorMessage = "Pick a wallet"
                        else -> {
                            scope.launch {
                                isSaving = true
                                val res = onConfirmPay(centavos, selectedWalletId)
                                isSaving = false
                                if (res.isSuccess) onDismiss() else errorMessage = res.exceptionOrNull()?.message
                            }
                        }
                    }
                },
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun AddUtangSheet(
    initialDirection: DebtDirection,
    initialPersonName: String,
    people: List<Person>,
    wallets: List<WalletWithBalance>,
    defaultWalletId: String?,
    todayEpochDay: Long,
    onDismiss: () -> Unit,
    onSave: suspend (
        personName: String,
        direction: DebtDirection,
        principalCentavos: Long,
        dueEpochDay: Long?,
        note: String,
        updateWalletBalance: Boolean,
        walletId: String?,
    ) -> Result<Unit>,
) {
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotionEnabled()

    var direction by remember { mutableStateOf(initialDirection) }
    var personName by remember { mutableStateOf(initialPersonName) }
    var amountInput by remember { mutableStateOf("") }
    var dueDateInput by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var updateWallet by remember { mutableStateOf(false) }
    var selectedWalletId by remember {
        mutableStateOf(defaultWalletId ?: wallets.firstOrNull()?.wallet?.id.orEmpty())
    }
    var personError by remember { mutableStateOf<String?>(null) }
    var amountError by remember { mutableStateOf<String?>(null) }
    var dueDateError by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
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
                text = "New utang",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )

            PitakaSlidingSegmentBar(
                options = listOf(DebtDirection.I_OWE, DebtDirection.OWED_TO_ME),
                selectedOption = direction,
                labelFor = { if (it == DebtDirection.I_OWE) "I owe" else "Owed to me" },
                onSelect = { direction = it },
                reducedMotion = reducedMotion,
            )

            OutlinedTextField(
                value = personName,
                onValueChange = {
                    personName = it
                    personError = null
                    errorMessage = null
                },
                label = { Text("Person") },
                isError = personError != null,
                supportingText = personError?.let { err -> { Text(err) } },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth(),
            )

            if (people.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    people.take(8).forEach { person ->
                        PitakaChip(
                            label = person.name,
                            selected = personName.equals(person.name, ignoreCase = true),
                            onClick = {
                                personName = person.name
                                personError = null
                            },
                            reducedMotion = reducedMotion,
                        )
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
                value = dueDateInput,
                onValueChange = {
                    dueDateInput = it
                    dueDateError = null
                    errorMessage = null
                },
                label = { Text("Due date (optional, YYYY-MM-DD)") },
                trailingIcon = {
                    IconButton(onClick = { showDatePicker = true }) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarToday,
                            contentDescription = "Pick due date",
                        )
                    }
                },
                isError = dueDateError != null,
                supportingText = dueDateError?.let { err -> { Text(err) } },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth(),
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PitakaChip(
                    label = "No date",
                    selected = dueDateInput.isBlank(),
                    onClick = {
                        dueDateInput = ""
                        dueDateError = null
                    },
                    reducedMotion = reducedMotion,
                )
                listOf(7L to "+7d", 15L to "+15d", 30L to "+30d").forEach { (offset, lbl) ->
                    val target = LocalDate.ofEpochDay(todayEpochDay + offset).toString()
                    PitakaChip(
                        label = lbl,
                        selected = dueDateInput == target,
                        onClick = {
                            dueDateInput = target
                            dueDateError = null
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

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .toggleable(
                        value = updateWallet,
                        role = Role.Switch,
                        onValueChange = { updateWallet = it },
                    )
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Update wallet balance",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (updateWallet) "Changes chosen wallet now" else "Off for existing or store tab",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = updateWallet,
                    onCheckedChange = null,
                )
            }

            if (updateWallet) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    wallets.forEach { w ->
                        PitakaChip(
                            label = w.wallet.name,
                            selected = selectedWalletId == w.wallet.id,
                            onClick = {
                                selectedWalletId = w.wallet.id
                                errorMessage = null
                            },
                            reducedMotion = reducedMotion,
                        )
                    }
                }
            }

            errorMessage?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }

            PrimaryButton(
                text = "Save utang",
                enabled = !isSaving,
                onClick = {
                    val centavos = Money.parsePesosToCentavos(amountInput)
                    val dueDay = if (dueDateInput.isBlank()) {
                        null
                    } else {
                        runCatching { LocalDate.parse(dueDateInput.trim()).toEpochDay() }.getOrNull()
                    }
                    when {
                        personName.trim().isEmpty() -> personError = "Enter a person's name"
                        centavos == null || centavos <= 0L -> amountError = "Enter an amount above ₱0"
                        dueDateInput.isNotBlank() && dueDay == null -> dueDateError = "Use YYYY-MM-DD for due date"
                        updateWallet && selectedWalletId.isBlank() -> errorMessage = "Pick a wallet"
                        else -> {
                            scope.launch {
                                isSaving = true
                                val res = onSave(
                                    personName,
                                    direction,
                                    centavos,
                                    dueDay,
                                    note,
                                    updateWallet,
                                    if (updateWallet) selectedWalletId else null,
                                )
                                isSaving = false
                                if (res.isSuccess) onDismiss() else errorMessage = res.exceptionOrNull()?.message
                            }
                        }
                    }
                },
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (showDatePicker) {
        val initialMillis = runCatching { LocalDate.parse(dueDateInput.trim()) }
            .getOrElse { LocalDate.ofEpochDay(todayEpochDay + 7L) }
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
        PitakaDatePickerDialog(
            initialSelectedMillis = initialMillis,
            onConfirmDate = { selectedDate ->
                dueDateInput = selectedDate.toString()
                dueDateError = null
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun PersonUtangSheet(
    group: PersonUtangGroup,
    todayEpochDay: Long,
    paymentsByDebtId: Map<String, List<DebtPayment>>,
    onDismiss: () -> Unit,
    onAddAnotherForPerson: () -> Unit,
    onStartPayment: (DebtWithBalance) -> Unit,
    onUpdateDueDate: suspend (debtId: String, dueEpochDay: Long?) -> Result<Unit>,
    onDeletePayment: suspend (paymentId: String) -> Result<Unit>,
    onDeleteDebt: suspend (debtId: String) -> Result<Unit>,
) {
    val extended = PitakaThemeDefaults.colors
    val scope = rememberCoroutineScope()
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var datePickerDebt by remember { mutableStateOf<DebtWithBalance?>(null) }
    var confirmDeleteDebt by remember { mutableStateOf<DebtWithBalance?>(null) }
    var confirmDeletePayment by remember { mutableStateOf<DebtPayment?>(null) }

    PitakaModalSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = group.personName,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        text = if (group.direction == DebtDirection.I_OWE) "I owe" else "Owed to me",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (group.allSettled) {
                    PaidLabel()
                } else {
                    Text(
                        text = Money.formatPhp(group.totalRemainingCentavos),
                        style = PitakaAmountStyles.section,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                }
            }

            SecondaryButton(
                text = "Add entry for ${group.personName}",
                onClick = onAddAnotherForPerson,
            )

            errorMessage?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }

            group.debts.forEachIndexed { index, debt ->
                val payments = paymentsByDebtId[debt.debt.id].orEmpty()

                val isSettled = debt.remainingCentavos == 0L
                val dueEpoch = debt.debt.dueEpochDay
                val dueLabel = dueEpoch?.let { formatDueBadge(it, todayEpochDay) } ?: "No due date"
                val isOverdue = !isSettled && dueEpoch != null && dueEpoch < todayEpochDay

                if (index > 0) {
                    PitakaDivider()
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = debt.debt.note.ifBlank { "Utang" },
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "$dueLabel · Principal ${Money.formatPhp(debt.debt.principalCentavos)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isOverdue) extended.negative else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (isSettled) {
                            PaidLabel()
                        } else {
                            Text(
                                text = Money.formatPhp(debt.remainingCentavos),
                                style = PitakaAmountStyles.row,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                            )
                        }
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!isSettled) {
                            TextButton(
                                onClick = { onStartPayment(debt) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text(
                                    text = if (group.direction == DebtDirection.I_OWE) "Pay" else "Collect",
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            TextButton(
                                onClick = { datePickerDebt = debt },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text(
                                    text = if (debt.debt.dueEpochDay == null) "Set due date" else "Change due",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (debt.debt.dueEpochDay != null) {
                                TextButton(
                                    onClick = {
                                        scope.launch {
                                            val res = onUpdateDueDate(debt.debt.id, null)
                                            if (res.isFailure) errorMessage = res.exceptionOrNull()?.message
                                        }
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Text("Clear due", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        IconButton(onClick = { confirmDeleteDebt = debt }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete utang",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }

                    if (payments.isNotEmpty()) {
                        Text(
                            text = "Payments",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                        payments.forEach { p ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = Money.formatPhp(p.amountCentavos),
                                        style = PitakaAmountStyles.row,
                                        color = extended.positive,
                                    )
                                    Text(
                                        text = buildString {
                                            append(formatShortDate(p.paidAtMillis))
                                            if (p.note.isNotBlank()) append(" · ${p.note}")
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(onClick = { confirmDeletePayment = p }) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete payment",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    datePickerDebt?.let { debt ->
        val initialMillis = LocalDate.ofEpochDay(debt.debt.dueEpochDay ?: (todayEpochDay + 14L))
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
        PitakaDatePickerDialog(
            initialSelectedMillis = initialMillis,
            onConfirmDate = { selectedDate ->
                datePickerDebt = null
                scope.launch {
                    val res = onUpdateDueDate(debt.debt.id, selectedDate.toEpochDay())
                    if (res.isFailure) errorMessage = res.exceptionOrNull()?.message
                }
            },
            onDismiss = { datePickerDebt = null },
        )
    }

    confirmDeleteDebt?.let { debt ->
        AlertDialog(
            onDismissRequest = { confirmDeleteDebt = null },
            title = { Text("Delete this utang?", style = MaterialTheme.typography.titleLarge) },
            text = { Text("Removes this utang entry and its payment history.", style = MaterialTheme.typography.bodyMedium) },
            dismissButton = {
                TextButton(
                    onClick = { confirmDeleteDebt = null },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Cancel")
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDeleteDebt = null
                        scope.launch {
                            val res = onDeleteDebt(debt.debt.id)
                            if (res.isFailure) errorMessage = res.exceptionOrNull()?.message
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
        )
    }

    confirmDeletePayment?.let { payment ->
        AlertDialog(
            onDismissRequest = { confirmDeletePayment = null },
            title = { Text("Delete this payment?", style = MaterialTheme.typography.titleLarge) },
            text = { Text("Removes ${Money.formatPhp(payment.amountCentavos)} and updates the remaining balance.", style = MaterialTheme.typography.bodyMedium) },
            dismissButton = {
                TextButton(
                    onClick = { confirmDeletePayment = null },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Cancel")
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDeletePayment = null
                        scope.launch {
                            val res = onDeletePayment(payment.id)
                            if (res.isFailure) errorMessage = res.exceptionOrNull()?.message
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun RecordDebtPaymentSheet(
    debt: DebtWithBalance,
    wallets: List<WalletWithBalance>,
    defaultWalletId: String?,
    onDismiss: () -> Unit,
    onConfirmPayment: suspend (amountCentavos: Long, walletId: String, note: String) -> Result<Unit>,
) {
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotionEnabled()

    var amountInput by remember { mutableStateOf(centavosToPlainInput(debt.remainingCentavos)) }
    var selectedWalletId by remember {
        mutableStateOf(defaultWalletId ?: wallets.firstOrNull()?.wallet?.id.orEmpty())
    }
    var note by remember { mutableStateOf("") }
    var amountError by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    val verb = if (debt.debt.direction == DebtDirection.I_OWE) "Pay" else "Collect from"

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
                text = "$verb ${debt.personName}",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            LabelValueRow(
                label = "Remaining",
                value = Money.formatPhp(debt.remainingCentavos),
            )

            OutlinedTextField(
                value = amountInput,
                onValueChange = {
                    amountInput = it
                    amountError = null
                    errorMessage = null
                },
                label = { Text("Payment amount") },
                prefix = { Text("₱ ") },
                isError = amountError != null,
                supportingText = amountError?.let { err -> { Text(err) } },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val fullText = centavosToPlainInput(debt.remainingCentavos)
                PitakaChip(
                    label = "Full",
                    selected = amountInput == fullText,
                    onClick = {
                        amountInput = fullText
                        amountError = null
                    },
                    reducedMotion = reducedMotion,
                )
                if (debt.remainingCentavos >= 200L) {
                    val half = debt.remainingCentavos / 2L
                    val halfText = centavosToPlainInput(half)
                    PitakaChip(
                        label = "Half (${Money.formatPhp(half)})",
                        selected = amountInput == halfText,
                        onClick = {
                            amountInput = halfText
                            amountError = null
                        },
                        reducedMotion = reducedMotion,
                    )
                }
            }

            Text(
                text = "Wallet",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                wallets.forEach { w ->
                    PitakaChip(
                        label = w.wallet.name,
                        selected = selectedWalletId == w.wallet.id,
                        onClick = {
                            selectedWalletId = w.wallet.id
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

            errorMessage?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }

            PrimaryButton(
                text = "Save payment",
                enabled = !isSaving,
                onClick = {
                    val centavos = Money.parsePesosToCentavos(amountInput)
                    when {
                        centavos == null || centavos <= 0L -> amountError = "Enter an amount above ₱0"
                        centavos > debt.remainingCentavos ->
                            amountError = "Max is ${Money.formatPhp(debt.remainingCentavos)}"
                        selectedWalletId.isBlank() -> errorMessage = "Pick a wallet"
                        else -> {
                            scope.launch {
                                isSaving = true
                                val res = onConfirmPayment(centavos, selectedWalletId, note)
                                isSaving = false
                                if (res.isSuccess) onDismiss() else errorMessage = res.exceptionOrNull()?.message
                            }
                        }
                    }
                },
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PitakaDatePickerDialog(
    initialSelectedMillis: Long,
    onConfirmDate: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialSelectedMillis)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val millis = datePickerState.selectedDateMillis
                    if (millis != null) {
                        val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        onConfirmDate(picked)
                    } else {
                        onDismiss()
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Select")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Cancel")
            }
        },
    ) {
        DatePicker(state = datePickerState)
    }
}
