package com.pitaka.app.ui.routines

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pitaka.app.domain.calculator.Money
import com.pitaka.app.domain.calculator.RoutineScheduleCalculator
import com.pitaka.app.domain.calculator.toDraft
import com.pitaka.app.domain.model.PendingRoutineItem
import com.pitaka.app.domain.model.PlannedFlowDirection
import com.pitaka.app.domain.model.RoutineDraft
import com.pitaka.app.domain.model.RoutineRuleItem
import com.pitaka.app.domain.model.RoutineSuggestion
import com.pitaka.app.domain.model.TransactionType
import com.pitaka.app.ui.components.CategoryIcon
import com.pitaka.app.ui.components.EmptyState
import com.pitaka.app.ui.components.PitakaDivider
import com.pitaka.app.ui.components.PitakaListRow
import com.pitaka.app.ui.components.PitakaLoadingState
import com.pitaka.app.ui.components.ScreenTitle
import com.pitaka.app.ui.components.SectionHeader
import com.pitaka.app.ui.components.formatTransactionDateChipLabel
import com.pitaka.app.ui.components.pitakaScreenContentPadding
import com.pitaka.app.ui.components.rememberReducedMotionEnabled
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaThemeDefaults
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZonedDateTime

@Composable
fun RoutinesScreen(
    state: RoutinesUiState,
    initialDraft: RoutineDraft? = null,
    onInitialDraftConsumed: () -> Unit = {},
    onBack: () -> Unit,
    onCreateRoutine: suspend (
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
    onUpdateRoutine: suspend (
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
    onSetRoutineActive: suspend (ruleId: String, isActive: Boolean) -> Result<*>,
    onDeleteRoutine: suspend (ruleId: String) -> Result<*>,
    onConfirmOccurrence: suspend (occurrenceId: String, amountCentavos: Long, walletId: String, noteOverride: String?) -> Result<*>,
    onConfirmAllPending: suspend () -> Result<*>,
    onSkipOccurrence: suspend (occurrenceId: String) -> Result<*>,
    onSkipOlderPending: suspend () -> Result<*>,
    onDismissSuggestion: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = PitakaThemeDefaults.colors
    val reducedMotion = rememberReducedMotionEnabled()
    val largeFont = LocalDensity.current.fontScale >= 1.35f
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var showEditorSheet by rememberSaveable { mutableStateOf(false) }
    var editingRuleId by rememberSaveable { mutableStateOf<String?>(null) }
    var activeDraft by rememberSaveable(stateSaver = RoutineDraftSaver) { mutableStateOf<RoutineDraft?>(null) }
    var confirmingOccurrenceId by rememberSaveable { mutableStateOf<String?>(null) }
    var actionBusy by remember { mutableStateOf(false) }

    val editingRule = remember(state.routines, editingRuleId) {
        editingRuleId?.let { id -> state.routines.firstOrNull { it.rule.id == id } }
    }
    val confirmingItem = remember(state.pendingOccurrences, confirmingOccurrenceId) {
        confirmingOccurrenceId?.let { id -> state.pendingOccurrences.firstOrNull { it.occurrence.id == id } }
    }

    LaunchedEffect(initialDraft) {
        if (initialDraft != null) {
            editingRuleId = null
            activeDraft = initialDraft
            showEditorSheet = true
            onInitialDraftConsumed()
        }
    }

    val screenPadding = pitakaScreenContentPadding(
        includeSystemBars = true,
        topExtra = 8.dp,
        bottomExtra = 28.dp,
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = screenPadding,
    ) {
        item(key = "routines_title", contentType = "header") {
            ScreenTitle(
                title = "Routines",
                onBack = onBack,
                actions = {
                    FilledTonalButton(
                        onClick = {
                            editingRuleId = null
                            activeDraft = null
                            showEditorSheet = true
                        },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add", style = MaterialTheme.typography.labelLarge)
                    }
                },
            )
            Text(
                text = "Schedule daily fare, meals, or baon. Pitaka queues a check-in so your balances only update once you confirm.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 14.dp),
            )
        }

        if (state.isLoading) {
            item(key = "routines_loading", contentType = "loading") {
                PitakaLoadingState("Loading routines…")
            }
            return@LazyColumn
        }

        // 1. Pending check-ins queue
        if (state.pendingOccurrences.isNotEmpty()) {
            item(key = "pending_header", contentType = "section_header") {
                SectionHeader(
                    title = "Needs confirmation (${state.pendingOccurrences.size})",
                    actionLabel = if (state.pendingOccurrences.size >= 2) "Confirm all" else null,
                    onActionClick = {
                        if (!actionBusy) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            actionBusy = true
                            scope.launch {
                                try {
                                    onConfirmAllPending()
                                } finally {
                                    actionBusy = false
                                }
                            }
                        }
                    },
                )
            }

            if (state.missedPendingCount > 0) {
                item(key = "pending_skip_old", contentType = "missed_banner") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${state.missedPendingCount} from earlier days (up to 7d catch-up)",
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.warning,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            enabled = !actionBusy,
                            onClick = {
                                if (!actionBusy) {
                                    actionBusy = true
                                    scope.launch {
                                        try {
                                            onSkipOlderPending()
                                        } finally {
                                            actionBusy = false
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Skip old")
                        }
                    }
                }
            }

            itemsIndexed(
                items = state.pendingOccurrences,
                key = { _, it -> "pending_${it.occurrence.id}" },
                contentType = { _, _ -> "pending_routine_row" },
            ) { index, item ->
                val walletIdForOneTap = item.rule.defaultWalletId ?: state.defaultWalletId
                Column(modifier = if (reducedMotion) Modifier else Modifier.animateItem()) {
                    PendingRoutineQueueRow(
                        item = item,
                        todayEpochDay = state.todayEpochDay,
                        actionsEnabled = !actionBusy,
                        onTapEdit = { confirmingOccurrenceId = item.occurrence.id },
                        onQuickConfirm = {
                            if (walletIdForOneTap != null) {
                                if (!actionBusy) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    actionBusy = true
                                    scope.launch {
                                        try {
                                            onConfirmOccurrence(
                                                item.occurrence.id,
                                                item.occurrence.expectedAmountCentavos,
                                                walletIdForOneTap,
                                                null,
                                            )
                                        } finally {
                                            actionBusy = false
                                        }
                                    }
                                }
                            } else {
                                confirmingOccurrenceId = item.occurrence.id
                            }
                        },
                        onSkip = {
                            if (!actionBusy) {
                                actionBusy = true
                                scope.launch {
                                    try {
                                        onSkipOccurrence(item.occurrence.id)
                                    } finally {
                                        actionBusy = false
                                    }
                                }
                            }
                        },
                    )
                    if (index < state.pendingOccurrences.lastIndex) {
                        PitakaDivider(startIndent = 54.dp)
                    }
                }
            }

            item(key = "pending_spacer", contentType = "spacer") {
                Spacer(modifier = Modifier.height(18.dp))
                PitakaDivider()
                Spacer(modifier = Modifier.height(8.dp))
            }
        }

        // 2. Smart recommendations from real transaction history
        if (state.suggestions.isNotEmpty()) {
            item(key = "suggestions_header", contentType = "section_header") {
                SectionHeader(title = "Recommended from your history")
            }

            itemsIndexed(
                items = state.suggestions,
                key = { _, it -> "suggestion_${it.signature}" },
                contentType = { _, _ -> "suggestion_card" },
            ) { index, suggestion ->
                RoutineSuggestionCard(
                    suggestion = suggestion,
                    largeFont = largeFont,
                    onSetUp = {
                        editingRuleId = null
                        activeDraft = suggestion.toDraft()
                        showEditorSheet = true
                    },
                    onDismiss = { onDismissSuggestion(suggestion.signature) },
                )
                if (index < state.suggestions.lastIndex) {
                    Spacer(modifier = Modifier.height(10.dp))
                }
            }

            item(key = "suggestions_spacer", contentType = "spacer") {
                Spacer(modifier = Modifier.height(18.dp))
            }
        }

        // 3. Starter quick-start presets (only when user has no routines and no history suggestions yet)
        if (state.showStarterPresets) {
            item(key = "presets_header", contentType = "section_header") {
                SectionHeader(title = "Quick-start templates")
                Text(
                    text = "Tap any template to customize your amount, wallet, and schedule.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 10.dp),
                )
            }

            itemsIndexed(
                items = state.starterPresets,
                key = { _, it -> "preset_${it.signature}" },
                contentType = { _, _ -> "preset_card" },
            ) { index, preset ->
                RoutineSuggestionCard(
                    suggestion = preset,
                    largeFont = largeFont,
                    onSetUp = {
                        editingRuleId = null
                        activeDraft = preset.toDraft()
                        showEditorSheet = true
                    },
                    onDismiss = null,
                )
                if (index < state.starterPresets.lastIndex) {
                    Spacer(modifier = Modifier.height(10.dp))
                }
            }

            item(key = "presets_spacer", contentType = "spacer") {
                Spacer(modifier = Modifier.height(18.dp))
            }
        }

        // 4. Configured Routines (Active & Paused)
        item(key = "configured_header", contentType = "section_header") {
            SectionHeader(title = "Your routines (${state.routines.size})")
        }

        if (state.routines.isEmpty()) {
            item(key = "routines_empty", contentType = "empty") {
                EmptyState(
                    title = "No routines yet",
                    body = "Set up everyday expenses like jeepney fare or lunch so you can confirm them in one tap.",
                    actionLabel = "Create routine",
                    onAction = {
                        editingRuleId = null
                        activeDraft = null
                        showEditorSheet = true
                    },
                )
            }
        } else {
            itemsIndexed(
                items = state.routines,
                key = { _, it -> "rule_${it.rule.id}" },
                contentType = { _, _ -> "configured_routine_row" },
            ) { index, ruleItem ->
                ConfiguredRoutineRow(
                    item = ruleItem,
                    todayEpochDay = state.todayEpochDay,
                    actionsEnabled = !actionBusy,
                    onClick = {
                        activeDraft = null
                        editingRuleId = ruleItem.rule.id
                        showEditorSheet = true
                    },
                    onToggleActive = { enabled ->
                        if (!actionBusy) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            actionBusy = true
                            scope.launch {
                                try {
                                    onSetRoutineActive(ruleItem.rule.id, enabled)
                                } finally {
                                    actionBusy = false
                                }
                            }
                        }
                    },
                )
                if (index < state.routines.lastIndex) {
                    PitakaDivider(startIndent = 54.dp)
                }
            }
        }
    }

    if (showEditorSheet) {
        RoutineEditorSheet(
            editingItem = editingRule,
            initialDraft = activeDraft,
            wallets = state.wallets,
            expenseCategories = state.expenseCategories,
            incomeCategories = state.incomeCategories,
            defaultWalletId = state.defaultWalletId,
            onDismiss = {
                showEditorSheet = false
                editingRuleId = null
                activeDraft = null
            },
            onCreate = onCreateRoutine,
            onUpdate = onUpdateRoutine,
            onDelete = onDeleteRoutine,
        )
    }

    confirmingItem?.let { item ->
        ConfirmRoutineSheet(
            item = item,
            wallets = state.wallets,
            fallbackWalletId = state.defaultWalletId,
            todayEpochDay = state.todayEpochDay,
            onDismiss = { confirmingOccurrenceId = null },
            onConfirm = onConfirmOccurrence,
            onSkip = onSkipOccurrence,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PendingRoutineQueueRow(
    item: PendingRoutineItem,
    todayEpochDay: Long,
    onTapEdit: () -> Unit,
    onQuickConfirm: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
    actionsEnabled: Boolean = true,
) {
    val extended = PitakaThemeDefaults.colors
    val isIncome = item.rule.direction == PlannedFlowDirection.INCOME
    val isMissed = item.isMissedFromPreviousDay(todayEpochDay)
    val dayLabel = remember(item.occurrence.scheduledEpochDay, todayEpochDay) {
        formatTransactionDateChipLabel(
            date = LocalDate.ofEpochDay(item.occurrence.scheduledEpochDay),
            today = LocalDate.ofEpochDay(todayEpochDay),
        )
    }
    val timeLabel = remember(item.occurrence.triggerMinuteOfDay) {
        RoutineScheduleCalculator.formatTimeOfDay(item.occurrence.triggerMinuteOfDay)
    }
    val walletPart = item.defaultWalletName?.let { " · $it" }.orEmpty()
    val subtitle = if (isMissed) {
        "$dayLabel · $timeLabel$walletPart · Tap to adjust"
    } else {
        "$timeLabel$walletPart · Tap to adjust"
    }
    val amountText = (if (isIncome) "+" else "") + Money.formatPhp(item.occurrence.expectedAmountCentavos)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        PitakaListRow(
            title = item.rule.title,
            subtitle = subtitle,
            subtitleColor = if (isMissed) extended.warning else MaterialTheme.colorScheme.onSurfaceVariant,
            onClick = onTapEdit,
            onClickLabel = "Adjust ${item.rule.title}",
            contentPadding = PaddingValues(vertical = 6.dp),
            leading = {
                CategoryIcon(
                    categoryName = item.categoryName,
                    transactionType = if (isIncome) TransactionType.INCOME else TransactionType.EXPENSE,
                    iconHint = item.categoryIconKey,
                )
            },
            trailing = {
                Text(
                    text = amountText,
                    style = PitakaAmountStyles.row,
                    color = if (isIncome) extended.positive else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
            },
        )
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 52.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            FilledTonalButton(
                enabled = actionsEnabled,
                onClick = onQuickConfirm,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .semantics { contentDescription = "Confirm ${item.rule.title}" },
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Confirm",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.clearAndSetSemantics {},
                )
            }
            TextButton(
                enabled = actionsEnabled,
                onClick = onSkip,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .semantics { contentDescription = "Skip ${item.rule.title}" },
            ) {
                Text(
                    text = "Skip",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clearAndSetSemantics {},
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoutineSuggestionCard(
    suggestion: RoutineSuggestion,
    largeFont: Boolean,
    onSetUp: () -> Unit,
    onDismiss: (() -> Unit)?,
) {
    val extended = PitakaThemeDefaults.colors
    val isIncome = suggestion.direction == PlannedFlowDirection.INCOME
    val amountText = (if (isIncome) "+" else "") + Money.formatPhp(suggestion.suggestedAmountCentavos)

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = extended.fill,
        border = BorderStroke(1.dp, extended.divider),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = if (largeFont) Alignment.Top else Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CategoryIcon(
                    categoryName = suggestion.categoryName,
                    transactionType = if (isIncome) TransactionType.INCOME else TransactionType.EXPENSE,
                    iconHint = suggestion.categoryIconKey,
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (!suggestion.isPreset) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        Text(
                            text = suggestion.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = if (largeFont) 2 else 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (largeFont) {
                        Text(
                            text = amountText,
                            style = PitakaAmountStyles.row,
                            color = if (isIncome) extended.positive else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                    }
                    Text(
                        text = suggestion.reasonSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = if (largeFont) 3 else 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!largeFont) {
                    Text(
                        text = amountText,
                        style = PitakaAmountStyles.row,
                        color = if (isIncome) extended.positive else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (onDismiss != null) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(
                            text = "Dismiss",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                FilledTonalButton(
                    onClick = onSetUp,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(if (suggestion.isPreset) "Customize" else "Set up routine")
                }
            }
        }
    }
}

@Composable
private fun ConfiguredRoutineRow(
    item: RoutineRuleItem,
    todayEpochDay: Long,
    actionsEnabled: Boolean,
    onClick: () -> Unit,
    onToggleActive: (Boolean) -> Unit,
) {
    val extended = PitakaThemeDefaults.colors
    val isIncome = item.rule.direction == PlannedFlowDirection.INCOME
    val daysSummary = remember(item.rule.daysOfWeekMask) {
        RoutineScheduleCalculator.formatDaysSummary(item.rule.daysOfWeekMask)
    }
    val timeSummary = remember(item.rule.triggerMinuteOfDay) {
        RoutineScheduleCalculator.formatTimeOfDay(item.rule.triggerMinuteOfDay)
    }
    val nextLabel = remember(item.rule, todayEpochDay) {
        if (!item.rule.isActive) {
            "Paused"
        } else {
            val next = RoutineScheduleCalculator.nextScheduledTrigger(item.rule, ZonedDateTime.now())
            if (next != null) {
                val dayText = formatTransactionDateChipLabel(
                    date = next.toLocalDate(),
                    today = LocalDate.ofEpochDay(todayEpochDay),
                )
                "Next: $dayText · ${RoutineScheduleCalculator.formatTimeOfDay(next.hour * 60 + next.minute)}"
            } else {
                "$daysSummary · $timeSummary"
            }
        }
    }
    val walletPart = item.defaultWalletName?.let { " · $it" }.orEmpty()
    val subtitle = "$daysSummary · $timeSummary$walletPart\n$nextLabel"
    val amountText = (if (isIncome) "+" else "") + Money.formatPhp(item.rule.defaultAmountCentavos)

    PitakaListRow(
        title = item.rule.title,
        subtitle = subtitle,
        subtitleMaxLines = 3,
        enabled = true,
        titleColor = if (item.rule.isActive) {
            MaterialTheme.colorScheme.onSurface
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        onClick = onClick,
        onClickLabel = "Edit ${item.rule.title}",
        leading = {
            CategoryIcon(
                categoryName = item.categoryName,
                transactionType = if (isIncome) TransactionType.INCOME else TransactionType.EXPENSE,
                iconHint = item.categoryIconKey,
            )
        },
        trailing = {
            Text(
                text = amountText,
                style = PitakaAmountStyles.row,
                color = when {
                    !item.rule.isActive -> MaterialTheme.colorScheme.onSurfaceVariant
                    isIncome -> extended.positive
                    else -> MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
            )
            Spacer(modifier = Modifier.width(6.dp))
            Switch(
                checked = item.rule.isActive,
                enabled = actionsEnabled,
                onCheckedChange = onToggleActive,
                modifier = Modifier.semantics {
                    contentDescription = "Enable ${item.rule.title}"
                },
            )
        },
    )
}

private val RoutineDraftSaver = listSaver<RoutineDraft?, Any?>(
    save = { draft ->
        if (draft == null) {
            emptyList()
        } else {
            listOf(
                draft.title,
                draft.direction.name,
                draft.amountCentavos,
                draft.categoryId,
                draft.walletId,
                draft.note,
                draft.daysOfWeekMask,
                draft.triggerMinuteOfDay,
                draft.sourceSuggestionSignature,
            )
        }
    },
    restore = { saved ->
        if (saved.size < 9) {
            null
        } else {
            RoutineDraft(
                title = saved[0] as String,
                direction = PlannedFlowDirection.valueOf(saved[1] as String),
                amountCentavos = (saved[2] as Number).toLong(),
                categoryId = saved[3] as String,
                walletId = saved[4] as String?,
                note = saved[5] as String,
                daysOfWeekMask = (saved[6] as Number).toInt(),
                triggerMinuteOfDay = (saved[7] as Number).toInt(),
                sourceSuggestionSignature = saved[8] as String?,
            )
        }
    },
)
