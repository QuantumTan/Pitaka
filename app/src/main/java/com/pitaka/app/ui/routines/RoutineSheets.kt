package com.pitaka.app.ui.routines

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pitaka.app.domain.calculator.AmountExpressionEvaluator
import com.pitaka.app.domain.calculator.RoutineScheduleCalculator
import com.pitaka.app.domain.model.Category
import com.pitaka.app.domain.model.PendingRoutineItem
import com.pitaka.app.domain.model.PlannedFlowDirection
import com.pitaka.app.domain.model.RoutineDraft
import com.pitaka.app.domain.model.RoutineRuleItem
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.domain.model.WalletWithBalance
import com.pitaka.app.ui.components.PitakaChip
import com.pitaka.app.ui.components.PitakaModalSheet
import com.pitaka.app.ui.components.PitakaSlidingSegmentBar
import com.pitaka.app.ui.components.PrimaryButton
import com.pitaka.app.ui.components.clearFocusOnDone
import com.pitaka.app.ui.components.ScreenPadding
import com.pitaka.app.ui.components.SecondaryButton
import com.pitaka.app.ui.components.categoryVectorFor
import com.pitaka.app.ui.components.formatTransactionDateChipLabel
import com.pitaka.app.ui.components.rememberReducedMotionEnabled
import com.pitaka.app.ui.components.walletKindIcon
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaThemeDefaults
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale

private val TimePresets: List<Pair<Int, String>> = listOf(
    7 * 60 to "7:00 AM",
    12 * 60 to "12:00 PM",
    17 * 60 to "5:00 PM",
    20 * 60 to "8:00 PM",
)

private val QuickAdjustDeltasCentavos: List<Pair<Long, String>> = listOf(
    10_00L to "+₱10",
    20_00L to "+₱20",
    50_00L to "+₱50",
    100_00L to "+₱100",
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ConfirmRoutineSheet(
    item: PendingRoutineItem,
    wallets: List<WalletWithBalance>,
    fallbackWalletId: String?,
    todayEpochDay: Long,
    onDismiss: () -> Unit,
    onConfirm: suspend (occurrenceId: String, amountCentavos: Long, walletId: String, noteOverride: String?) -> Result<*>,
    onSkip: suspend (occurrenceId: String) -> Result<*>,
) {
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotionEnabled()
    val selectableWallets = remember(wallets) {
        wallets.filter { !it.wallet.isArchived }
    }
    var amountText by rememberSaveable(item.occurrence.id) {
        mutableStateOf(formatCentavosInput(item.occurrence.expectedAmountCentavos))
    }
    var selectedWalletId by rememberSaveable(item.occurrence.id) {
        val preferred = item.rule.defaultWalletId?.takeIf { id -> selectableWallets.any { it.wallet.id == id } }
            ?: fallbackWalletId?.takeIf { id -> selectableWallets.any { it.wallet.id == id } }
            ?: selectableWallets.firstOrNull { it.wallet.kind != WalletKind.SAVINGS }?.wallet?.id
            ?: selectableWallets.firstOrNull()?.wallet?.id
        mutableStateOf(preferred)
    }
    LaunchedEffect(selectableWallets) {
        if (selectedWalletId == null || selectableWallets.none { it.wallet.id == selectedWalletId }) {
            selectedWalletId = fallbackWalletId?.takeIf { id -> selectableWallets.any { it.wallet.id == id } }
                ?: selectableWallets.firstOrNull { it.wallet.kind != WalletKind.SAVINGS }?.wallet?.id
                ?: selectableWallets.firstOrNull()?.wallet?.id
        }
    }
    var noteText by rememberSaveable(item.occurrence.id) {
        mutableStateOf(item.rule.note.ifBlank { item.rule.title })
    }
    var amountError by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    val noteFocusRequester = remember { FocusRequester() }

    val scheduledDateLabel = remember(item.occurrence.scheduledEpochDay, todayEpochDay) {
        formatTransactionDateChipLabel(
            date = LocalDate.ofEpochDay(item.occurrence.scheduledEpochDay),
            today = LocalDate.ofEpochDay(todayEpochDay),
        )
    }
    val timeLabel = remember(item.occurrence.triggerMinuteOfDay) {
        RoutineScheduleCalculator.formatTimeOfDay(item.occurrence.triggerMinuteOfDay)
    }

    PitakaModalSheet(
        onDismissRequest = { if (!isSaving) onDismiss() },
        dismissOnBackPress = !isSaving,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = item.rule.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = "${item.categoryName}, $scheduledDateLabel at $timeLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        amountError = null
                        errorMessage = null
                    },
                    label = { Text("Actual amount") },
                    prefix = {
                        Text(
                            text = "₱ ",
                            style = PitakaAmountStyles.row,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    isError = amountError != null,
                    supportingText = { Text(amountError ?: "Adjust if today's amount differed") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Next,
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { noteFocusRequester.requestFocus() },
                    ),
                    textStyle = PitakaAmountStyles.row,
                    modifier = Modifier.fillMaxWidth(),
                )

                val currentEvaluated = remember(amountText) {
                    AmountExpressionEvaluator.evaluateCentavos(amountText)
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    QuickAdjustDeltasCentavos.forEach { (deltaCentavos, label) ->
                        PitakaChip(
                            label = label,
                            selected = false,
                            onClick = {
                                val base = (currentEvaluated ?: 0L).coerceAtLeast(0L)
                                amountText = formatCentavosInput(base + deltaCentavos)
                                amountError = null
                                errorMessage = null
                            },
                            reducedMotion = reducedMotion,
                        )
                    }
                    if (currentEvaluated != item.occurrence.expectedAmountCentavos) {
                        PitakaChip(
                            label = "Reset",
                            selected = false,
                            onClick = {
                                amountText = formatCentavosInput(item.occurrence.expectedAmountCentavos)
                                amountError = null
                                errorMessage = null
                            },
                            reducedMotion = reducedMotion,
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (item.rule.direction == PlannedFlowDirection.INCOME) "Receive into wallet" else "Pay from wallet",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    selectableWallets.forEach { walletItem ->
                        PitakaChip(
                            label = walletItem.wallet.name,
                            selected = selectedWalletId == walletItem.wallet.id,
                            onClick = {
                                selectedWalletId = walletItem.wallet.id
                                errorMessage = null
                            },
                            leadingIcon = walletKindIcon(walletItem.wallet.kind),
                            reducedMotion = reducedMotion,
                        )
                    }
                }
            }

            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it },
                label = { Text("Note") },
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

            if (errorMessage != null) {
                Text(
                    text = errorMessage!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }

            PrimaryButton(
                text = if (item.rule.direction == PlannedFlowDirection.INCOME) "Confirm & add income" else "Confirm & log",
                enabled = !isSaving,
                isLoading = isSaving,
                onClick = {
                    val centavos = AmountExpressionEvaluator.evaluateCentavos(amountText)
                    val walletId = selectedWalletId
                    when {
                        centavos == null || centavos <= 0L -> amountError = "Enter a valid amount greater than ₱0"
                        walletId == null -> errorMessage = "Choose a wallet first"
                        else -> {
                            isSaving = true
                            scope.launch {
                                val result = onConfirm(item.occurrence.id, centavos, walletId, noteText.trim())
                                isSaving = false
                                if (result.isSuccess) {
                                    onDismiss()
                                } else {
                                    errorMessage = result.exceptionOrNull()?.message ?: "Could not confirm routine"
                                }
                            }
                        }
                    }
                },
            )

            SecondaryButton(
                text = "Skip this check-in",
                enabled = !isSaving,
                onClick = {
                    isSaving = true
                    errorMessage = null
                    scope.launch {
                        val result = onSkip(item.occurrence.id)
                        isSaving = false
                        if (result.isSuccess) {
                            onDismiss()
                        } else {
                            errorMessage = result.exceptionOrNull()?.message ?: "Could not skip check-in"
                        }
                    }
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RoutineEditorSheet(
    editingItem: RoutineRuleItem?,
    initialDraft: RoutineDraft?,
    wallets: List<WalletWithBalance>,
    expenseCategories: List<Category>,
    incomeCategories: List<Category>,
    defaultWalletId: String?,
    onDismiss: () -> Unit,
    onCreate: suspend (
        title: String,
        direction: PlannedFlowDirection,
        amountCentavos: Long,
        categoryId: String,
        defaultWalletId: String?,
        note: String,
        daysOfWeekMask: Int,
        triggerMinuteOfDay: Int,
        includeTodayIfPassed: Boolean,
        sourceSuggestionSignature: String?,
    ) -> Result<*>,
    onUpdate: suspend (
        ruleId: String,
        title: String,
        direction: PlannedFlowDirection,
        amountCentavos: Long,
        categoryId: String,
        defaultWalletId: String?,
        note: String,
        daysOfWeekMask: Int,
        triggerMinuteOfDay: Int,
    ) -> Result<*>,
    onDelete: (suspend (ruleId: String) -> Result<*>)? = null,
    todayEpochDay: Long = LocalDate.now().toEpochDay(),
    currentMinuteOfDay: Int = LocalTime.now().let { it.hour * 60 + it.minute },
) {
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotionEnabled()
    val largeFont = LocalDensity.current.fontScale >= 1.35f
    val wrapDayToggles = largeFont || LocalConfiguration.current.screenWidthDp < 400
    val extended = PitakaThemeDefaults.colors
    val isEditing = editingItem != null

    val activeWallets = remember(wallets) { wallets.filter { !it.wallet.isArchived } }
    val formKey = editingItem?.rule?.id ?: initialDraft?.sourceSuggestionSignature ?: "new_routine"
    val initialDirection = editingItem?.rule?.direction
        ?: initialDraft?.direction
        ?: PlannedFlowDirection.EXPENSE

    var direction by rememberSaveable(formKey) { mutableStateOf(initialDirection) }
    var title by rememberSaveable(formKey) {
        mutableStateOf(editingItem?.rule?.title ?: initialDraft?.title.orEmpty())
    }
    var amountText by rememberSaveable(formKey) {
        val initialCentavos = editingItem?.rule?.defaultAmountCentavos ?: initialDraft?.amountCentavos
        mutableStateOf(initialCentavos?.let(::formatCentavosInput).orEmpty())
    }
    val visibleCategories = remember(direction, expenseCategories, incomeCategories) {
        val raw = if (direction == PlannedFlowDirection.INCOME) incomeCategories else expenseCategories
        raw.filter { !it.isSystem }
    }
    var selectedCategoryId by rememberSaveable(formKey) {
        val desired = editingItem?.rule?.categoryId ?: initialDraft?.categoryId
        val matched = desired?.takeIf { id -> visibleCategories.any { it.id == id } }
        mutableStateOf(matched ?: visibleCategories.firstOrNull()?.id.orEmpty())
    }
    var selectedWalletId by rememberSaveable(formKey) {
        val preferred = editingItem?.rule?.defaultWalletId
            ?: initialDraft?.walletId
            ?: defaultWalletId
        mutableStateOf(
            preferred?.takeIf { id -> activeWallets.any { it.wallet.id == id } }
                ?: activeWallets.firstOrNull { it.wallet.kind != WalletKind.SAVINGS }?.wallet?.id
                ?: activeWallets.firstOrNull()?.wallet?.id,
        )
    }
    LaunchedEffect(visibleCategories) {
        if (selectedCategoryId.isBlank() || visibleCategories.none { it.id == selectedCategoryId }) {
            selectedCategoryId = visibleCategories.firstOrNull()?.id.orEmpty()
        }
    }
    LaunchedEffect(activeWallets) {
        if (selectedWalletId != null && activeWallets.none { it.wallet.id == selectedWalletId }) {
            selectedWalletId = defaultWalletId?.takeIf { id -> activeWallets.any { it.wallet.id == id } }
                ?: activeWallets.firstOrNull { it.wallet.kind != WalletKind.SAVINGS }?.wallet?.id
                ?: activeWallets.firstOrNull()?.wallet?.id
        }
    }
    var daysMask by rememberSaveable(formKey) {
        mutableIntStateOf(
            editingItem?.rule?.daysOfWeekMask
                ?: initialDraft?.daysOfWeekMask
                ?: RoutineScheduleCalculator.DAYS_WEEKDAYS,
        )
    }
    var triggerMinute by rememberSaveable(formKey) {
        mutableIntStateOf(
            editingItem?.rule?.triggerMinuteOfDay
                ?: initialDraft?.triggerMinuteOfDay
                ?: (7 * 60),
        )
    }
    var noteText by rememberSaveable(formKey) {
        mutableStateOf(editingItem?.rule?.note ?: initialDraft?.note.orEmpty())
    }
    var includeTodayIfPassed by rememberSaveable(formKey) { mutableStateOf(true) }
    var titleError by remember { mutableStateOf<String?>(null) }
    var amountError by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    var showDeleteConfirm by rememberSaveable(formKey) { mutableStateOf(false) }
    var showTimePicker by rememberSaveable(formKey) { mutableStateOf(false) }
    val noteFocusRequester = remember { FocusRequester() }

    val todayDayOfWeek = remember(todayEpochDay) { LocalDate.ofEpochDay(todayEpochDay).dayOfWeek }
    val showIncludeTodayOption = !isEditing &&
        RoutineScheduleCalculator.matchesDay(daysMask, todayDayOfWeek) &&
        currentMinuteOfDay >= triggerMinute

    PitakaModalSheet(
        onDismissRequest = { if (!isSaving) onDismiss() },
        dismissOnBackPress = !isSaving,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = if (isEditing) "Edit routine" else "New routine",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )

            PitakaSlidingSegmentBar(
                options = listOf(PlannedFlowDirection.EXPENSE, PlannedFlowDirection.INCOME),
                selectedOption = direction,
                labelFor = { if (it == PlannedFlowDirection.INCOME) "Income" else "Expense" },
                onSelect = { nextDir ->
                    if (direction != nextDir) {
                        direction = nextDir
                        val nextList = (if (nextDir == PlannedFlowDirection.INCOME) incomeCategories else expenseCategories)
                            .filter { !it.isSystem }
                        if (nextList.none { it.id == selectedCategoryId }) {
                            selectedCategoryId = nextList.firstOrNull()?.id.orEmpty()
                        }
                    }
                },
                reducedMotion = reducedMotion,
            )

            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    titleError = null
                    errorMessage = null
                },
                label = { Text("Routine name") },
                placeholder = {
                    Text(if (direction == PlannedFlowDirection.INCOME) "e.g. Daily baon" else "e.g. Morning fare")
                },
                isError = titleError != null,
                supportingText = titleError?.let { err -> { Text(err) } },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Next,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = amountText,
                onValueChange = {
                    amountText = it
                    amountError = null
                    errorMessage = null
                },
                label = { Text("Expected amount") },
                prefix = {
                    Text(
                        text = "₱ ",
                        style = PitakaAmountStyles.row,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                placeholder = { Text("15") },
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
                textStyle = PitakaAmountStyles.row,
                modifier = Modifier.fillMaxWidth(),
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (largeFont) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "Days",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = RoutineScheduleCalculator.formatDaysSummary(daysMask),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Days",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = RoutineScheduleCalculator.formatDaysSummary(daysMask),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.End,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PitakaChip(
                        label = "Weekdays",
                        selected = daysMask == RoutineScheduleCalculator.DAYS_WEEKDAYS,
                        onClick = {
                            daysMask = RoutineScheduleCalculator.DAYS_WEEKDAYS
                            errorMessage = null
                        },
                        reducedMotion = reducedMotion,
                    )
                    PitakaChip(
                        label = "Every day",
                        selected = daysMask == RoutineScheduleCalculator.DAYS_EVERY_DAY,
                        onClick = {
                            daysMask = RoutineScheduleCalculator.DAYS_EVERY_DAY
                            errorMessage = null
                        },
                        reducedMotion = reducedMotion,
                    )
                    PitakaChip(
                        label = "Mon–Sat",
                        selected = daysMask == RoutineScheduleCalculator.DAYS_MON_SAT,
                        onClick = {
                            daysMask = RoutineScheduleCalculator.DAYS_MON_SAT
                            errorMessage = null
                        },
                        reducedMotion = reducedMotion,
                    )
                }

                if (wrapDayToggles) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            RoutineScheduleCalculator.ORDERED_DAYS.take(4).forEach { day ->
                                RoutineDayToggleCell(
                                    day = day,
                                    isSelected = RoutineScheduleCalculator.matchesDay(daysMask, day),
                                    onToggle = {
                                        daysMask = RoutineScheduleCalculator.toggleDay(daysMask, day)
                                        errorMessage = null
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            RoutineScheduleCalculator.ORDERED_DAYS.drop(4).forEach { day ->
                                RoutineDayToggleCell(
                                    day = day,
                                    isSelected = RoutineScheduleCalculator.matchesDay(daysMask, day),
                                    onToggle = {
                                        daysMask = RoutineScheduleCalculator.toggleDay(daysMask, day)
                                        errorMessage = null
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        RoutineScheduleCalculator.ORDERED_DAYS.forEach { day ->
                            RoutineDayToggleCell(
                                day = day,
                                isSelected = RoutineScheduleCalculator.matchesDay(daysMask, day),
                                onToggle = {
                                    daysMask = RoutineScheduleCalculator.toggleDay(daysMask, day)
                                    errorMessage = null
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Check-in time",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = extended.fill,
                    border = BorderStroke(1.dp, extended.divider),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        IconButton(
                            onClick = {
                                triggerMinute = (triggerMinute - 30 + 1440) % 1440
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Remove,
                                contentDescription = "30 minutes earlier",
                            )
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(MaterialTheme.shapes.small)
                                .clickable(
                                    role = Role.Button,
                                    onClickLabel = "Choose exact check-in time",
                                    onClick = { showTimePicker = true },
                                )
                                .semantics(mergeDescendants = true) {
                                    liveRegion = LiveRegionMode.Polite
                                }
                                .padding(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = RoutineScheduleCalculator.formatTimeOfDay(triggerMinute),
                                style = PitakaAmountStyles.row,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        IconButton(
                            onClick = {
                                triggerMinute = (triggerMinute + 30) % 1440
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "30 minutes later",
                            )
                        }
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TimePresets.forEach { (presetMin, label) ->
                        PitakaChip(
                            label = label,
                            selected = triggerMinute == presetMin,
                            onClick = { triggerMinute = presetMin },
                            reducedMotion = reducedMotion,
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Category",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    visibleCategories.forEach { category ->
                        PitakaChip(
                            label = category.name,
                            selected = selectedCategoryId == category.id,
                            onClick = {
                                selectedCategoryId = category.id
                                errorMessage = null
                            },
                            leadingIcon = categoryVectorFor(category.iconKey, category.name),
                            reducedMotion = reducedMotion,
                        )
                    }
                }
            }

            if (activeWallets.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Default wallet",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        activeWallets.forEach { walletItem ->
                            PitakaChip(
                                label = walletItem.wallet.name,
                                selected = selectedWalletId == walletItem.wallet.id,
                                onClick = { selectedWalletId = walletItem.wallet.id },
                                leadingIcon = walletKindIcon(walletItem.wallet.kind),
                                reducedMotion = reducedMotion,
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it },
                label = { Text("Default note (optional)") },
                placeholder = { Text("Uses routine name if blank") },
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

            if (showIncludeTodayOption) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = extended.fill,
                    border = BorderStroke(1.dp, extended.divider),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .toggleable(
                            value = includeTodayIfPassed,
                            role = Role.Switch,
                            onValueChange = { includeTodayIfPassed = it },
                        ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Include today's check-in",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Adds today to your Home confirmation queue right away",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = includeTodayIfPassed,
                            onCheckedChange = null,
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

            PrimaryButton(
                text = if (isEditing) "Save changes" else "Save routine",
                enabled = !isSaving,
                isLoading = isSaving,
                onClick = {
                    val cleanTitle = title.trim()
                    val centavos = AmountExpressionEvaluator.evaluateCentavos(amountText)
                    when {
                        cleanTitle.isEmpty() -> titleError = "Enter a routine name"
                        centavos == null || centavos <= 0L -> amountError = "Enter an amount greater than ₱0"
                        daysMask == 0 -> errorMessage = "Pick at least one day of the week"
                        selectedCategoryId.isBlank() -> errorMessage = "Choose a category"
                        else -> {
                            isSaving = true
                            scope.launch {
                                val result = if (editingItem != null) {
                                    onUpdate(
                                        editingItem.rule.id,
                                        cleanTitle,
                                        direction,
                                        centavos,
                                        selectedCategoryId,
                                        selectedWalletId,
                                        noteText.trim(),
                                        daysMask,
                                        triggerMinute,
                                    )
                                } else {
                                    onCreate(
                                        cleanTitle,
                                        direction,
                                        centavos,
                                        selectedCategoryId,
                                        selectedWalletId,
                                        noteText.trim(),
                                        daysMask,
                                        triggerMinute,
                                        includeTodayIfPassed,
                                        initialDraft?.sourceSuggestionSignature,
                                    )
                                }
                                isSaving = false
                                if (result.isSuccess) {
                                    onDismiss()
                                } else {
                                    errorMessage = result.exceptionOrNull()?.message ?: "Could not save routine"
                                }
                            }
                        }
                    }
                },
            )

            if (isEditing && onDelete != null) {
                TextButton(
                    onClick = { showDeleteConfirm = true },
                    enabled = !isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Text(
                        text = "Delete routine",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }

    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = triggerMinute / 60,
            initialMinute = triggerMinute % 60,
            is24Hour = false,
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            shape = MaterialTheme.shapes.large,
            title = { Text("Check-in time", style = MaterialTheme.typography.titleLarge) },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    contentAlignment = Alignment.Center,
                ) {
                    TimePicker(state = timePickerState)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        triggerMinute = timePickerState.hour * 60 + timePickerState.minute
                        showTimePicker = false
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Set time")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showTimePicker = false },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Cancel")
                }
            },
        )
    }

    if (showDeleteConfirm && editingItem != null && onDelete != null) {
        AlertDialog(
            onDismissRequest = { if (!isSaving) showDeleteConfirm = false },
            shape = MaterialTheme.shapes.large,
            title = { Text("Delete \"${editingItem.rule.title}\"?", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        "Past transactions you already confirmed will stay in Ledger. Only this routine schedule and pending check-ins will be removed.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isSaving,
                    onClick = {
                        showDeleteConfirm = false
                        isSaving = true
                        errorMessage = null
                        scope.launch {
                            val result = onDelete(editingItem.rule.id)
                            isSaving = false
                            if (result.isSuccess) {
                                onDismiss()
                            } else {
                                errorMessage = result.exceptionOrNull()?.message ?: "Could not delete routine"
                            }
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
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
        )
    }
}

@Composable
private fun RoutineDayToggleCell(
    day: java.time.DayOfWeek,
    isSelected: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = PitakaThemeDefaults.colors
    val dayShort = RoutineScheduleCalculator.shortDayName(day)
    Surface(
        shape = MaterialTheme.shapes.small,
        color = if (isSelected) MaterialTheme.colorScheme.primary else extended.fill,
        border = BorderStroke(
            1.dp,
            if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(MaterialTheme.shapes.small)
            .toggleable(
                value = isSelected,
                role = Role.Checkbox,
                onValueChange = { onToggle() },
            )
            .semantics {
                contentDescription = dayShort
            },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 4.dp),
        ) {
            Text(
                text = RoutineScheduleCalculator.singleLetterDay(day),
                style = MaterialTheme.typography.labelLarge,
                color = if (isSelected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                modifier = Modifier.clearAndSetSemantics {},
            )
        }
    }
}

internal fun formatCentavosInput(centavos: Long): String {
    val pesos = centavos / 100L
    val remainder = centavos % 100L
    return if (remainder == 0L) {
        pesos.toString()
    } else {
        String.format(Locale.US, "%d.%02d", pesos, remainder)
    }
}
