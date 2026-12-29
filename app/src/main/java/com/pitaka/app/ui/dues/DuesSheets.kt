package com.pitaka.app.ui.dues

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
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
import com.pitaka.app.domain.model.PlannedFlowDirection
import com.pitaka.app.domain.model.WalletWithBalance
import com.pitaka.app.ui.components.BayadStamp
import com.pitaka.app.ui.components.LabelValueRow
import com.pitaka.app.ui.components.PitakaChip
import com.pitaka.app.ui.components.PitakaDatePickerDialog
import com.pitaka.app.ui.components.PitakaDivider
import com.pitaka.app.ui.components.PitakaModalSheet
import com.pitaka.app.ui.components.PitakaSlidingSegmentBar
import com.pitaka.app.ui.components.PrimaryButton
import com.pitaka.app.ui.components.clearFocusOnDone
import com.pitaka.app.ui.components.ScreenPadding
import com.pitaka.app.ui.components.rememberReducedMotionEnabled
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaThemeDefaults
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ReadableDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun BillEditorSheet(
    existing: BillOccurrenceItem?,
    wallets: List<WalletWithBalance>,
    expenseCategories: List<Category>,
    defaultWalletId: String?,
    todayEpochDay: Long,
    isPlannedIncome: Boolean = false,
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

    val defaultBillsCatId = if (isPlannedIncome) {
        expenseCategories.firstOrNull { it.id == StarterIds.CAT_INCOME_SALARY_ID }?.id
            ?: expenseCategories.firstOrNull()?.id.orEmpty()
    } else {
        expenseCategories.firstOrNull {
            it.id == StarterIds.CAT_EXPENSE_BILLS_ID
        }?.id ?: expenseCategories.firstOrNull()?.id.orEmpty()
    }

    val formKey = existing?.rule?.id ?: if (isPlannedIncome) "new_income" else "new_bill"
    var title by rememberSaveable(formKey) { mutableStateOf(existing?.rule?.title.orEmpty()) }
    var amountInput by rememberSaveable(formKey) {
        mutableStateOf(
            existing?.rule?.defaultAmountCentavos?.let { centavosToPlainInput(it) }.orEmpty(),
        )
    }
    var categoryId by rememberSaveable(formKey) { mutableStateOf(existing?.rule?.categoryId ?: defaultBillsCatId) }
    var walletId by rememberSaveable(formKey) { mutableStateOf(existing?.rule?.defaultWalletId ?: defaultWalletId) }
    var recurrence by rememberSaveable(formKey) { mutableStateOf(existing?.rule?.recurrence ?: BillRecurrence.MONTHLY) }
    var dueEpochDay by rememberSaveable(formKey) {
        mutableStateOf(existing?.occurrence?.dueEpochDay ?: (todayEpochDay + 7L))
    }
    var remindDays by rememberSaveable(formKey) { mutableIntStateOf(existing?.rule?.remindDaysBefore ?: 2) }
    var titleError by remember { mutableStateOf<String?>(null) }
    var amountError by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showDatePicker by rememberSaveable(formKey) { mutableStateOf(false) }
    var showDeleteConfirm by rememberSaveable(formKey) { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var showScheduleOptions by rememberSaveable(formKey) { mutableStateOf(false) }
    var showCategoryWalletOptions by rememberSaveable(formKey) { mutableStateOf(false) }
    val amountFocusRequester = remember { FocusRequester() }

    val extended = PitakaThemeDefaults.colors
    val dueDateLabel = remember(dueEpochDay) {
        LocalDate.ofEpochDay(dueEpochDay).format(ReadableDateFormatter)
    }
    val selectedCategoryName = expenseCategories.firstOrNull { it.id == categoryId }?.name ?: "Pick category"
    val selectedWalletName = wallets.firstOrNull { it.wallet.id == walletId }?.wallet?.name ?: "Any wallet"
    val remindSummary = when (remindDays) {
        0 -> "remind on due day"
        1 -> "remind 1 day before"
        else -> "remind $remindDays days before"
    }
    val scheduleSummary = "${recurrence.shortLabel()}, $remindSummary"
    val categoryWalletSummary = if (wallets.isNotEmpty()) {
        "$selectedCategoryName, $selectedWalletName"
    } else {
        selectedCategoryName
    }

    PitakaModalSheet(
        onDismissRequest = { if (!isSaving) onDismiss() },
        dismissOnBackPress = !isSaving,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = when {
                    existing != null && isPlannedIncome -> "Edit planned income"
                    existing != null -> "Edit bill"
                    isPlannedIncome -> "New planned income"
                    else -> "New bill"
                },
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
                label = { Text(if (isPlannedIncome) "Income name" else "Bill name") },
                placeholder = { Text(if (isPlannedIncome) "Sweldo, Allowance, Freelance" else "Meralco, Internet, Rent") },
                isError = titleError != null,
                supportingText = titleError?.let { err -> { Text(err) } },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Next,
                ),
                keyboardActions = KeyboardActions(
                    onNext = { amountFocusRequester.requestFocus() },
                ),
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
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = clearFocusOnDone(),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(amountFocusRequester),
            )

            Text(
                text = if (isPlannedIncome) "Expected date" else "Due date",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Surface(
                shape = MaterialTheme.shapes.small,
                color = extended.fill,
                border = BorderStroke(1.dp, extended.divider),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.small)
                    .clickable(
                        role = Role.Button,
                        onClickLabel = "Pick due date",
                        onClick = { showDatePicker = true },
                    ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = dueDateLabel,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Icon(
                        imageVector = Icons.Rounded.CalendarToday,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    0L to "Today",
                    7L to "In 1 week",
                    15L to "In 15 days",
                    30L to "In 30 days",
                ).forEach { (offset, lbl) ->
                    val target = todayEpochDay + offset
                    PitakaChip(
                        label = lbl,
                        selected = dueEpochDay == target,
                        onClick = { dueEpochDay = target },
                        reducedMotion = reducedMotion,
                    )
                }
            }

            CollapsibleSheetSelectorCard(
                label = "Repeat & reminder",
                summary = scheduleSummary,
                expanded = showScheduleOptions,
                reducedMotion = reducedMotion,
                onToggle = { showScheduleOptions = !showScheduleOptions },
            ) {
                Text(
                    text = "Repeat",
                    style = MaterialTheme.typography.labelMedium,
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
                Text(
                    text = "Remind before",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(
                        0 to "On due day",
                        1 to "1 day",
                        2 to "2 days",
                        3 to "3 days",
                    ).forEach { (days, lbl) ->
                        PitakaChip(
                            label = lbl,
                            selected = remindDays == days,
                            onClick = { remindDays = days },
                            reducedMotion = reducedMotion,
                        )
                    }
                }
            }

            CollapsibleSheetSelectorCard(
                label = if (wallets.isNotEmpty()) "Category & wallet" else "Category",
                summary = categoryWalletSummary,
                expanded = showCategoryWalletOptions,
                reducedMotion = reducedMotion,
                onToggle = { showCategoryWalletOptions = !showCategoryWalletOptions },
            ) {
                Text(
                    text = "Category",
                    style = MaterialTheme.typography.labelMedium,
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
                        style = MaterialTheme.typography.labelMedium,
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
                text = when {
                    existing != null -> "Save changes"
                    isPlannedIncome -> "Save income"
                    else -> "Save bill"
                },
                enabled = !isSaving,
                isLoading = isSaving,
                onClick = {
                    if (isSaving) return@PrimaryButton
                    val centavos = Money.parsePesosToCentavos(amountInput)
                    when {
                        title.trim().isEmpty() -> titleError = if (isPlannedIncome) {
                            "Enter an income name"
                        } else {
                            "Enter a bill name"
                        }
                        centavos == null || centavos <= 0L -> amountError = "Enter an amount above ₱0"
                        categoryId.isBlank() -> errorMessage = "Pick a category"
                        else -> {
                            isSaving = true
                            scope.launch {
                                try {
                                    val res = if (existing == null) {
                                        onSaveNew(
                                            title,
                                            centavos,
                                            categoryId,
                                            walletId,
                                            recurrence,
                                            dueEpochDay,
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
                                            dueEpochDay,
                                        )
                                    }
                                    if (res.isSuccess) {
                                        onDismiss()
                                    } else {
                                        errorMessage = res.exceptionOrNull()?.message ?: "Could not save schedule."
                                    }
                                } finally {
                                    isSaving = false
                                }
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
                    Text(
                        text = if (isPlannedIncome) "Delete income" else "Delete bill",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (showDatePicker) {
        val initialMillis = LocalDate.ofEpochDay(dueEpochDay)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
        PitakaDatePickerDialog(
            initialSelectedMillis = initialMillis,
            onConfirmDate = { selectedDate ->
                dueEpochDay = selectedDate.toEpochDay()
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false },
        )
    }

    if (showDeleteConfirm && existing != null && onDelete != null) {
        AlertDialog(
            onDismissRequest = { if (!isSaving) showDeleteConfirm = false },
            shape = MaterialTheme.shapes.large,
            title = { Text("Delete ${existing.rule.title}?", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        text = if (isPlannedIncome) {
                            "Removes this planned income schedule. Already logged transactions stay in History."
                        } else {
                            "Removes this bill schedule. Already paid transactions stay in History."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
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
                        if (isSaving) return@TextButton
                        isSaving = true
                        showDeleteConfirm = false
                        scope.launch {
                            try {
                                val res = onDelete(existing.rule.id)
                                if (res.isSuccess) {
                                    onDismiss()
                                } else {
                                    errorMessage = res.exceptionOrNull()?.message ?: "Could not delete schedule."
                                }
                            } finally {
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

    var amountInput by rememberSaveable(item.occurrence.id) {
        mutableStateOf(centavosToPlainInput(item.occurrence.expectedAmountCentavos))
    }
    var selectedWalletId by rememberSaveable(item.occurrence.id) {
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
    val isIncome = item.rule.direction == PlannedFlowDirection.INCOME

    PitakaModalSheet(
        onDismissRequest = { if (!isSaving) onDismiss() },
        dismissOnBackPress = !isSaving,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (isIncome) "Receive ${item.rule.title}" else "Pay ${item.rule.title}",
                style = MaterialTheme.typography.titleLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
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
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = clearFocusOnDone(),
                modifier = Modifier.fillMaxWidth(),
            )

            Text(
                text = if (isIncome) "Deposit to" else "Pay from",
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
                text = if (isIncome) "Mark received" else "Mark paid",
                enabled = !isSaving,
                isLoading = isSaving,
                onClick = {
                    if (isSaving) return@PrimaryButton
                    val centavos = Money.parsePesosToCentavos(amountInput)
                    when {
                        centavos == null || centavos <= 0L -> amountError = "Enter an amount above ₱0"
                        selectedWalletId.isBlank() -> errorMessage = "Pick a wallet"
                        else -> {
                            isSaving = true
                            scope.launch {
                                try {
                                    val res = onConfirmPay(centavos, selectedWalletId)
                                    if (res.isSuccess) {
                                        onDismiss()
                                    } else {
                                        errorMessage = res.exceptionOrNull()?.message ?: "Could not save payment."
                                    }
                                } finally {
                                    isSaving = false
                                }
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
    val extended = PitakaThemeDefaults.colors
    val reducedMotion = rememberReducedMotionEnabled()

    var direction by rememberSaveable { mutableStateOf(initialDirection) }
    var personName by rememberSaveable { mutableStateOf(initialPersonName) }
    var amountInput by rememberSaveable { mutableStateOf("") }
    var dueEpochDay by rememberSaveable { mutableStateOf<Long?>(null) }
    var note by rememberSaveable { mutableStateOf("") }
    var updateWallet by rememberSaveable { mutableStateOf(false) }
    var selectedWalletId by rememberSaveable {
        mutableStateOf(defaultWalletId ?: wallets.firstOrNull()?.wallet?.id.orEmpty())
    }
    var personError by remember { mutableStateOf<String?>(null) }
    var amountError by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    val amountFocusRequester = remember { FocusRequester() }
    val noteFocusRequester = remember { FocusRequester() }

    val matchingPeople = remember(people, personName) {
        val query = personName.trim()
        if (query.isEmpty()) people else people.filter { it.name.contains(query, ignoreCase = true) }
    }
    val dueDateLabel = remember(dueEpochDay) {
        dueEpochDay?.let { LocalDate.ofEpochDay(it).format(ReadableDateFormatter) } ?: "No due date"
    }

    PitakaModalSheet(
        onDismissRequest = { if (!isSaving) onDismiss() },
        dismissOnBackPress = !isSaving,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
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
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next,
                ),
                keyboardActions = KeyboardActions(
                    onNext = { amountFocusRequester.requestFocus() },
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            if (matchingPeople.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    matchingPeople.take(8).forEach { person ->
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
                if (matchingPeople.size > 8) {
                    Text(
                        text = "Showing 8 of ${matchingPeople.size} people. Type to filter.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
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
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Next,
                ),
                keyboardActions = KeyboardActions(
                    onNext = { noteFocusRequester.requestFocus() },
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(amountFocusRequester),
            )

            Text(
                text = "Due date (optional)",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Surface(
                shape = MaterialTheme.shapes.small,
                color = extended.fill,
                border = BorderStroke(1.dp, extended.divider),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.small)
                    .clickable(
                        role = Role.Button,
                        onClickLabel = "Pick due date",
                        onClick = { showDatePicker = true },
                    ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = dueDateLabel,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (dueEpochDay != null) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    Icon(
                        imageVector = Icons.Rounded.CalendarToday,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PitakaChip(
                    label = "No date",
                    selected = dueEpochDay == null,
                    onClick = { dueEpochDay = null },
                    reducedMotion = reducedMotion,
                )
                listOf(
                    7L to "In 1 week",
                    15L to "In 15 days",
                    30L to "In 30 days",
                ).forEach { (offset, lbl) ->
                    val target = todayEpochDay + offset
                    PitakaChip(
                        label = lbl,
                        selected = dueEpochDay == target,
                        onClick = { dueEpochDay = target },
                        reducedMotion = reducedMotion,
                    )
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note (optional)") },
                placeholder = { Text("e.g. Samgyup, shared bills, grocery") },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = clearFocusOnDone(),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(noteFocusRequester),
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
                isLoading = isSaving,
                onClick = {
                    if (isSaving) return@PrimaryButton
                    val centavos = Money.parsePesosToCentavos(amountInput)
                    when {
                        personName.trim().isEmpty() -> personError = "Enter a person's name"
                        centavos == null || centavos <= 0L -> amountError = "Enter an amount above ₱0"
                        updateWallet && selectedWalletId.isBlank() -> errorMessage = "Pick a wallet"
                        else -> {
                            isSaving = true
                            scope.launch {
                                try {
                                    val res = onSave(
                                        personName,
                                        direction,
                                        centavos,
                                        dueEpochDay,
                                        note,
                                        updateWallet,
                                        if (updateWallet) selectedWalletId else null,
                                    )
                                    if (res.isSuccess) {
                                        onDismiss()
                                    } else {
                                        errorMessage = res.exceptionOrNull()?.message ?: "Could not save utang."
                                    }
                                } finally {
                                    isSaving = false
                                }
                            }
                        }
                    }
                },
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (showDatePicker) {
        val initialMillis = LocalDate.ofEpochDay(dueEpochDay ?: (todayEpochDay + 7L))
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
        PitakaDatePickerDialog(
            initialSelectedMillis = initialMillis,
            onConfirmDate = { selectedDate ->
                dueEpochDay = selectedDate.toEpochDay()
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false },
        )
    }
}

internal val LocalUtangNoteDialogProperties = staticCompositionLocalOf { DialogProperties() }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun PersonUtangSheet(
    group: PersonUtangGroup,
    todayEpochDay: Long,
    paymentsByDebtId: Map<String, List<DebtPayment>>,
    justSettledDebtIds: Set<String> = emptySet(),
    defaultWalletId: String? = null,
    defaultWalletName: String? = null,
    onDismiss: () -> Unit,
    onAddAnotherForPerson: () -> Unit,
    onStartPayment: (DebtWithBalance) -> Unit,
    onQuickSettleFull: (suspend (DebtWithBalance, String) -> Result<Unit>)? = null,
    onUpdateDueDate: suspend (debtId: String, dueEpochDay: Long?) -> Result<Unit>,
    onUpdateNote: suspend (debtId: String, note: String) -> Result<Unit> = { _, _ -> Result.success(Unit) },
    onDeletePayment: suspend (paymentId: String) -> Result<Unit>,
    onDeleteDebt: suspend (debtId: String) -> Result<Unit>,
    onNotify: (String) -> Unit = {},
) {
    val extended = PitakaThemeDefaults.colors
    val context = LocalContext.current
    val largeFont = LocalDensity.current.fontScale >= 1.35f
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotionEnabled()
    val sheetKey = "${group.personId}_${group.direction.name}"
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var datePickerDebtId by rememberSaveable(sheetKey) { mutableStateOf<String?>(null) }
    var editingNoteDebtId by rememberSaveable(sheetKey) { mutableStateOf<String?>(null) }
    var editingNoteDraft by rememberSaveable(sheetKey) { mutableStateOf("") }
    var confirmQuickSettleDebtId by rememberSaveable(sheetKey) { mutableStateOf<String?>(null) }
    var confirmClearDueDateDebtId by rememberSaveable(sheetKey) { mutableStateOf<String?>(null) }
    var confirmDeleteDebtId by rememberSaveable(sheetKey) { mutableStateOf<String?>(null) }
    var confirmDeletePaymentId by rememberSaveable(sheetKey) { mutableStateOf<String?>(null) }
    var isSettlingId by remember { mutableStateOf<String?>(null) }
    var isBusy by remember { mutableStateOf(false) }

    val datePickerDebt = remember(group.debts, datePickerDebtId) {
        datePickerDebtId?.let { id -> group.debts.firstOrNull { it.debt.id == id } }
    }
    val editingNoteDebt = remember(group.debts, editingNoteDebtId) {
        editingNoteDebtId?.let { id -> group.debts.firstOrNull { it.debt.id == id } }
    }
    val confirmQuickSettleDebt = remember(group.debts, confirmQuickSettleDebtId) {
        confirmQuickSettleDebtId?.let { id -> group.debts.firstOrNull { it.debt.id == id } }
    }
    val confirmClearDueDateDebt = remember(group.debts, confirmClearDueDateDebtId) {
        confirmClearDueDateDebtId?.let { id -> group.debts.firstOrNull { it.debt.id == id } }
    }
    val confirmDeleteDebt = remember(group.debts, confirmDeleteDebtId) {
        confirmDeleteDebtId?.let { id -> group.debts.firstOrNull { it.debt.id == id } }
    }
    val confirmDeletePayment = remember(paymentsByDebtId, confirmDeletePaymentId) {
        confirmDeletePaymentId?.let { id ->
            paymentsByDebtId.values.asSequence().flatten().firstOrNull { it.id == id }
        }
    }

    PitakaModalSheet(
        onDismissRequest = { if (!isBusy && isSettlingId == null) onDismiss() },
        dismissOnBackPress = !isBusy && isSettlingId == null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (largeFont) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = group.personName,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        text = if (group.direction == DebtDirection.I_OWE) "I owe" else "Owed to me",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (group.allSettled) {
                        BayadStamp(
                            compact = false,
                            animateSlam = group.debts.any { it.debt.id in justSettledDebtIds },
                        )
                    } else {
                        Text(
                            text = Money.formatPhp(group.totalRemainingCentavos),
                            style = PitakaAmountStyles.section,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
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
                            text = group.personName,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(
                            text = if (group.direction == DebtDirection.I_OWE) "I owe" else "Owed to me",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (group.allSettled) {
                        BayadStamp(
                            compact = false,
                            animateSlam = group.debts.any { it.debt.id in justSettledDebtIds },
                        )
                    } else {
                        Text(
                            text = Money.formatPhp(group.totalRemainingCentavos),
                            style = PitakaAmountStyles.section,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PitakaChip(
                    label = "Add entry",
                    selected = false,
                    onClick = onAddAnotherForPerson,
                    reducedMotion = reducedMotion,
                )
                PitakaChip(
                    label = "Copy summary",
                    selected = false,
                    leadingIcon = Icons.Outlined.ContentCopy,
                    onClick = {
                        val summary = formatUtangSummaryForClipboard(group = group, todayEpochDay = todayEpochDay)
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        clipboard?.setPrimaryClip(ClipData.newPlainText("Pitaka utang summary", summary))
                        onNotify("Copied summary for ${group.personName}")
                    },
                    reducedMotion = reducedMotion,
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

            group.debts.forEachIndexed { index, debt ->
                val payments = paymentsByDebtId[debt.debt.id].orEmpty()

                val isSettled = debt.remainingCentavos == 0L
                val dueEpoch = debt.debt.dueEpochDay
                val dueLabel = dueEpoch?.let { formatDueBadge(it, todayEpochDay) } ?: "Set due date"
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
                    if (largeFont) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = debt.debt.note.ifBlank { "Utang" },
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "Principal ${Money.formatPhp(debt.debt.principalCentavos)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (isSettled) {
                                BayadStamp(
                                    compact = true,
                                    animateSlam = debt.debt.id in justSettledDebtIds,
                                )
                            } else {
                                Text(
                                    text = Money.formatPhp(debt.remainingCentavos),
                                    style = PitakaAmountStyles.row,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    } else {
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
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "Principal ${Money.formatPhp(debt.debt.principalCentavos)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (isSettled) {
                                BayadStamp(
                                    compact = true,
                                    animateSlam = debt.debt.id in justSettledDebtIds,
                                )
                            } else {
                                Text(
                                    text = Money.formatPhp(debt.remainingCentavos),
                                    style = PitakaAmountStyles.row,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    if (!isSettled) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = if (isOverdue) extended.negativeContainer else extended.control,
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (isOverdue) extended.negative.copy(alpha = 0.35f) else extended.divider,
                                ),
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .clip(MaterialTheme.shapes.small)
                                    .clickable(
                                        role = Role.Button,
                                        onClickLabel = if (dueEpoch == null) "Set due date" else "Change due date",
                                        onClick = { datePickerDebtId = debt.debt.id },
                                    ),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CalendarToday,
                                        contentDescription = null,
                                        tint = if (isOverdue) extended.negative else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Text(
                                        text = dueLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isOverdue) extended.negative else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (dueEpoch != null) {
                                IconButton(
                                    enabled = !isBusy && isSettlingId == null,
                                    onClick = { confirmClearDueDateDebtId = debt.debt.id },
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear due date",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FlowRow(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            itemVerticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (!isSettled) {
                                FilledTonalButton(
                                    onClick = { onStartPayment(debt) },
                                    shape = MaterialTheme.shapes.small,
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    ),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Text(
                                        text = if (group.direction == DebtDirection.I_OWE) "Pay" else "Collect",
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                                if (onQuickSettleFull != null && defaultWalletId != null) {
                                    TextButton(
                                        enabled = !isBusy && isSettlingId == null,
                                        onClick = { confirmQuickSettleDebtId = debt.debt.id },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) {
                                        Text(
                                            text = if (isSettlingId == debt.debt.id) "Settling…" else "Mark BAYAD",
                                            color = extended.positive,
                                        )
                                    }
                                }
                            }
                            TextButton(
                                enabled = !isBusy && isSettlingId == null,
                                onClick = {
                                    editingNoteDebtId = debt.debt.id
                                    editingNoteDraft = debt.debt.note
                                    errorMessage = null
                                },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text(
                                    text = if (debt.debt.note.isBlank()) "Add note" else "Edit note",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        IconButton(
                            enabled = !isBusy && isSettlingId == null,
                            onClick = { confirmDeleteDebtId = debt.debt.id },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete ${debt.debt.note.ifBlank { "utang" }}",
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
                            val paymentDetails = buildString {
                                append(formatShortDate(p.paidAtMillis))
                                if (p.note.isNotBlank()) append(", ${p.note}")
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .semantics(mergeDescendants = true) {},
                                ) {
                                    Text(
                                        text = Money.formatPhp(p.amountCentavos),
                                        style = PitakaAmountStyles.row,
                                        color = extended.positive,
                                    )
                                    Text(
                                        text = paymentDetails,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(
                                    enabled = !isBusy && isSettlingId == null,
                                    onClick = { confirmDeletePaymentId = p.id },
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete ${Money.formatPhp(p.amountCentavos)} payment",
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

    confirmQuickSettleDebt?.let { debt ->
        val walletId = defaultWalletId
        if (walletId != null && onQuickSettleFull != null) {
            val walletLabel = defaultWalletName ?: "default wallet"
            val verbPhrase = if (group.direction == DebtDirection.I_OWE) {
                "Record a full payment of ${Money.formatPhp(debt.remainingCentavos)} from $walletLabel?"
            } else {
                "Record full collection of ${Money.formatPhp(debt.remainingCentavos)} into $walletLabel?"
            }
            AlertDialog(
                onDismissRequest = { if (!isBusy && isSettlingId == null) confirmQuickSettleDebtId = null },
                shape = MaterialTheme.shapes.large,
                title = { Text("Mark BAYAD in full?", style = MaterialTheme.typography.titleLarge) },
                text = {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        Text(text = verbPhrase, style = MaterialTheme.typography.bodyMedium)
                    }
                },
                dismissButton = {
                    TextButton(
                        enabled = !isBusy && isSettlingId == null,
                        onClick = { confirmQuickSettleDebtId = null },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Cancel")
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = !isBusy && isSettlingId == null,
                        onClick = {
                            if (isBusy || isSettlingId != null) return@TextButton
                            isSettlingId = debt.debt.id
                            confirmQuickSettleDebtId = null
                            scope.launch {
                                try {
                                    val res = onQuickSettleFull(debt, walletId)
                                    if (res.isFailure) {
                                        errorMessage = res.exceptionOrNull()?.message ?: "Could not settle utang."
                                    }
                                } finally {
                                    isSettlingId = null
                                }
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Mark BAYAD", color = extended.positive)
                    }
                },
            )
        }
    }

    confirmClearDueDateDebt?.let { debt ->
        AlertDialog(
            onDismissRequest = { if (!isBusy && isSettlingId == null) confirmClearDueDateDebtId = null },
            shape = MaterialTheme.shapes.large,
            title = { Text("Clear due date?", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        text = "Remove the due date for ${debt.debt.note.ifBlank { "this utang" }}?",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isBusy && isSettlingId == null,
                    onClick = { confirmClearDueDateDebtId = null },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Cancel")
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isBusy && isSettlingId == null,
                    onClick = {
                        if (isBusy || isSettlingId != null) return@TextButton
                        isBusy = true
                        confirmClearDueDateDebtId = null
                        scope.launch {
                            try {
                                val res = onUpdateDueDate(debt.debt.id, null)
                                if (res.isFailure) {
                                    errorMessage = res.exceptionOrNull()?.message ?: "Could not clear due date."
                                }
                            } finally {
                                isBusy = false
                            }
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Clear", color = MaterialTheme.colorScheme.error)
                }
            },
        )
    }

    datePickerDebt?.let { debt ->
        val initialMillis = LocalDate.ofEpochDay(debt.debt.dueEpochDay ?: (todayEpochDay + 14L))
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
        PitakaDatePickerDialog(
            initialSelectedMillis = initialMillis,
            onConfirmDate = { selectedDate ->
                if (isBusy || isSettlingId != null) return@PitakaDatePickerDialog
                isBusy = true
                datePickerDebtId = null
                scope.launch {
                    try {
                        val res = onUpdateDueDate(debt.debt.id, selectedDate.toEpochDay())
                        if (res.isFailure) {
                            errorMessage = res.exceptionOrNull()?.message ?: "Could not update due date."
                        }
                    } finally {
                        isBusy = false
                    }
                }
            },
            onDismiss = { datePickerDebtId = null },
        )
    }

    editingNoteDebt?.let { debt ->
        AlertDialog(
            onDismissRequest = { if (!isBusy && isSettlingId == null) editingNoteDebtId = null },
            properties = LocalUtangNoteDialogProperties.current,
            shape = MaterialTheme.shapes.large,
            title = {
                Text(
                    text = if (debt.debt.note.isBlank()) "Add utang note" else "Edit utang note",
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                ) {
                    OutlinedTextField(
                        value = editingNoteDraft,
                        onValueChange = { editingNoteDraft = it },
                        label = { Text("Note") },
                        placeholder = { Text("e.g. Samgyup, shared bills, grocery") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.small,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = clearFocusOnDone(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isBusy && isSettlingId == null,
                    onClick = { editingNoteDebtId = null },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Cancel")
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isBusy && isSettlingId == null,
                    onClick = {
                        if (isBusy || isSettlingId != null) return@TextButton
                        val trimmed = editingNoteDraft.trim()
                        isBusy = true
                        editingNoteDebtId = null
                        scope.launch {
                            try {
                                val res = onUpdateNote(debt.debt.id, trimmed)
                                if (res.isFailure) {
                                    errorMessage = res.exceptionOrNull()?.message ?: "Could not update note."
                                }
                            } finally {
                                isBusy = false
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

    confirmDeleteDebt?.let { debt ->
        AlertDialog(
            onDismissRequest = { if (!isBusy && isSettlingId == null) confirmDeleteDebtId = null },
            shape = MaterialTheme.shapes.large,
            title = { Text("Delete this utang?", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text("Removes this utang entry and its payment history.", style = MaterialTheme.typography.bodyMedium)
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isBusy && isSettlingId == null,
                    onClick = { confirmDeleteDebtId = null },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Cancel")
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isBusy && isSettlingId == null,
                    onClick = {
                        if (isBusy || isSettlingId != null) return@TextButton
                        isBusy = true
                        confirmDeleteDebtId = null
                        scope.launch {
                            try {
                                val res = onDeleteDebt(debt.debt.id)
                                if (res.isFailure) {
                                    errorMessage = res.exceptionOrNull()?.message ?: "Could not delete utang."
                                }
                            } finally {
                                isBusy = false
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

    confirmDeletePayment?.let { payment ->
        AlertDialog(
            onDismissRequest = { if (!isBusy && isSettlingId == null) confirmDeletePaymentId = null },
            shape = MaterialTheme.shapes.large,
            title = { Text("Delete this payment?", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text("Removes ${Money.formatPhp(payment.amountCentavos)} and updates the remaining balance.", style = MaterialTheme.typography.bodyMedium)
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isBusy && isSettlingId == null,
                    onClick = { confirmDeletePaymentId = null },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Cancel")
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isBusy && isSettlingId == null,
                    onClick = {
                        if (isBusy || isSettlingId != null) return@TextButton
                        isBusy = true
                        confirmDeletePaymentId = null
                        scope.launch {
                            try {
                                val res = onDeletePayment(payment.id)
                                if (res.isFailure) {
                                    errorMessage = res.exceptionOrNull()?.message ?: "Could not delete payment."
                                }
                            } finally {
                                isBusy = false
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

    var amountInput by rememberSaveable(debt.debt.id) { mutableStateOf(centavosToPlainInput(debt.remainingCentavos)) }
    var selectedWalletId by rememberSaveable(debt.debt.id) {
        mutableStateOf(defaultWalletId ?: wallets.firstOrNull()?.wallet?.id.orEmpty())
    }
    var note by rememberSaveable(debt.debt.id) { mutableStateOf("") }
    var amountError by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    val noteFocusRequester = remember { FocusRequester() }

    val selectedWallet = wallets.firstOrNull { it.wallet.id == selectedWalletId }
    val verb = if (debt.debt.direction == DebtDirection.I_OWE) "Pay" else "Collect from"

    PitakaModalSheet(
        onDismissRequest = { if (!isSaving) onDismiss() },
        dismissOnBackPress = !isSaving,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "$verb ${debt.personName}",
                style = MaterialTheme.typography.titleLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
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
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Next,
                ),
                keyboardActions = KeyboardActions(
                    onNext = { noteFocusRequester.requestFocus() },
                ),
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

            if (selectedWallet != null) {
                LabelValueRow(
                    label = "${selectedWallet.wallet.name} balance",
                    value = Money.formatPhp(selectedWallet.balanceCentavos),
                )
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note (optional)") },
                placeholder = { Text("e.g. GCash transfer, partial cash") },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = clearFocusOnDone(),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(noteFocusRequester),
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
                isLoading = isSaving,
                onClick = {
                    if (isSaving) return@PrimaryButton
                    val centavos = Money.parsePesosToCentavos(amountInput)
                    when {
                        centavos == null || centavos <= 0L -> amountError = "Enter an amount above ₱0"
                        centavos > debt.remainingCentavos ->
                            amountError = "Max is ${Money.formatPhp(debt.remainingCentavos)}"
                        selectedWalletId.isBlank() -> errorMessage = "Pick a wallet"
                        else -> {
                            isSaving = true
                            scope.launch {
                                try {
                                    val res = onConfirmPayment(centavos, selectedWalletId, note)
                                    if (res.isSuccess) {
                                        onDismiss()
                                    } else {
                                        errorMessage = res.exceptionOrNull()?.message ?: "Could not save payment."
                                    }
                                } finally {
                                    isSaving = false
                                }
                            }
                        }
                    }
                },
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

internal fun formatUtangSummaryForClipboard(
    group: PersonUtangGroup,
    todayEpochDay: Long,
): String = buildString {
    val header = if (group.direction == DebtDirection.I_OWE) {
        "Pitaka utang summary (I owe ${group.personName})"
    } else {
        "Pitaka utang summary (${group.personName})"
    }
    appendLine(header)
    val openDebts = group.debts.filter { it.remainingCentavos > 0L }
    if (openDebts.isEmpty()) {
        appendLine("Status: BAYAD in full")
    } else {
        openDebts.forEach { d ->
            val label = d.debt.note.ifBlank { "Utang" }
            val due = d.debt.dueEpochDay?.let { " (${formatDueBadge(it, todayEpochDay)})" }.orEmpty()
            appendLine("- $label$due: ${Money.formatPhp(d.remainingCentavos)}")
        }
        append("Total remaining: ${Money.formatPhp(group.totalRemainingCentavos)}")
    }
}.trim()

@Composable
private fun CollapsibleSheetSelectorCard(
    label: String,
    summary: String,
    expanded: Boolean,
    reducedMotion: Boolean,
    onToggle: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val extended = PitakaThemeDefaults.colors
    Surface(
        shape = MaterialTheme.shapes.small,
        color = extended.fill,
        border = BorderStroke(1.dp, extended.divider),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clickable(
                        role = Role.Button,
                        onClickLabel = if (expanded) "Hide $label options" else "Edit $label",
                        onClick = onToggle,
                    )
                    .semantics(mergeDescendants = true) {
                        stateDescription = if (expanded) "Expanded" else "Collapsed"
                    }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            AnimatedVisibility(
                visible = expanded,
                enter = if (reducedMotion) EnterTransition.None else expandVertically() + fadeIn(),
                exit = if (reducedMotion) ExitTransition.None else shrinkVertically() + fadeOut(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PitakaDivider()
                    content()
                }
            }
        }
    }
}
