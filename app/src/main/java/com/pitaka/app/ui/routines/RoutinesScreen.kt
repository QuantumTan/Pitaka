package com.pitaka.app.ui.routines

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.pitaka.app.ui.components.PitakaLoadingState
import com.pitaka.app.ui.components.ScreenTitle
import com.pitaka.app.ui.components.SectionHeader
import com.pitaka.app.ui.components.formatTransactionDateChipLabel
import com.pitaka.app.ui.components.pitakaScreenContentPadding
import com.pitaka.app.ui.components.rememberReducedMotionEnabled
import com.pitaka.app.ui.components.tactilePress
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaExtendedColors
import com.pitaka.app.ui.theme.PitakaThemeDefaults
import kotlinx.coroutines.launch
import java.time.LocalDate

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
    embedded: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    listState: LazyListState = rememberLazyListState(),
    openEditorSignal: Int = 0,
    onOpenEditorSignalConsumed: () -> Unit = {},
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
    var actionError by remember { mutableStateOf<String?>(null) }
    var confirmSkipItem by remember { mutableStateOf<PendingRoutineItem?>(null) }
    var showConfirmSkipMissed by remember { mutableStateOf(false) }
    var showConfirmAllDialog by remember { mutableStateOf(false) }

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

    LaunchedEffect(openEditorSignal) {
        if (openEditorSignal > 0) {
            editingRuleId = null
            activeDraft = null
            showEditorSheet = true
            onOpenEditorSignalConsumed()
        }
    }

    fun runRoutineAction(fallbackMessage: String, block: suspend () -> Result<*>) {
        if (actionBusy) return
        actionBusy = true
        actionError = null
        scope.launch {
            try {
                val result = block()
                if (result.isFailure) {
                    actionError = result.exceptionOrNull()?.message ?: fallbackMessage
                }
            } finally {
                actionBusy = false
            }
        }
    }

    val screenPadding = if (embedded) {
        pitakaScreenContentPadding(
            basePadding = contentPadding,
            topExtra = 4.dp,
            bottomExtra = 16.dp,
        )
    } else {
        pitakaScreenContentPadding(
            includeSystemBars = true,
            topExtra = 8.dp,
            bottomExtra = 28.dp,
        )
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = screenPadding,
    ) {
        item(key = "routines_title", contentType = "header") {
            if (!embedded) {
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
            } else if (largeFont) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Daily & weekly check-ins",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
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
                        Text("Add routine", style = MaterialTheme.typography.labelLarge)
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Daily & weekly check-ins",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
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
                        Text("Add routine", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            if (state.routines.isEmpty() && !state.isLoading) {
                Text(
                    text = "Schedule daily fare, meals, or baon. Pitaka queues a check-in so balances update only once you confirm.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp, bottom = 14.dp),
                )
            } else if (!state.isLoading) {
                TodaysRhythmStrip(
                    state = state,
                    largeFont = largeFont,
                    extended = extended,
                    modifier = Modifier.padding(top = 6.dp, bottom = 14.dp),
                )
            }
        }

        if (actionError != null) {
            item(key = "routines_error", contentType = "error") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                        .clip(MaterialTheme.shapes.small)
                        .background(extended.negativeContainer)
                        .border(1.dp, extended.negative.copy(alpha = 0.35f), MaterialTheme.shapes.small)
                        .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = actionError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = extended.negative,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { actionError = null }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss error",
                            tint = extended.negative,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        if (state.isLoading) {
            item(key = "routines_loading", contentType = "loading") {
                PitakaLoadingState("Loading routines…")
            }
            return@LazyColumn
        }

        if (state.pendingOccurrences.isNotEmpty()) {
            item(key = "pending_header", contentType = "section_header") {
                SectionHeader(
                    title = "Due routines (${state.pendingOccurrences.size})",
                    actionLabel = if (state.pendingOccurrences.size >= 2) "Confirm all" else null,
                    onActionClick = {
                        if (!actionBusy) showConfirmAllDialog = true
                    },
                )
            }

            if (state.missedPendingCount > 0) {
                item(key = "pending_skip_old", contentType = "missed_banner") {
                    val missedLabel = if (state.missedPendingCount == 1) {
                        "1 missed from earlier days"
                    } else {
                        "${state.missedPendingCount} missed from earlier days"
                    }
                    if (largeFont) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = missedLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = extended.warning,
                            )
                            TextButton(
                                enabled = !actionBusy,
                                onClick = {
                                    if (!actionBusy) showConfirmSkipMissed = true
                                },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text("Skip missed", color = extended.warning)
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = missedLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = extended.warning,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                enabled = !actionBusy,
                                onClick = {
                                    if (!actionBusy) showConfirmSkipMissed = true
                                },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text("Skip missed", color = extended.warning)
                            }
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
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                runRoutineAction("Could not confirm routine") {
                                    onConfirmOccurrence(
                                        item.occurrence.id,
                                        item.occurrence.expectedAmountCentavos,
                                        walletIdForOneTap,
                                        null,
                                    )
                                }
                            } else {
                                confirmingOccurrenceId = item.occurrence.id
                            }
                        },
                        onSkip = {
                            if (!actionBusy) confirmSkipItem = item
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

        item(key = "configured_header", contentType = "section_header") {
            SectionHeader(title = "Your routines (${state.routines.size})")
        }

        if (state.routines.isEmpty()) {
            item(key = "routines_empty", contentType = "empty") {
                EmptyState(
                    title = "No routines yet",
                    body = "Set up everyday expenses like jeepney fare or lunch so you can confirm them in one tap.",
                    actionLabel = "Create routine",
                    icon = Icons.Rounded.EventRepeat,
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
                    largeFont = largeFont,
                    actionsEnabled = !actionBusy,
                    onClick = {
                        activeDraft = null
                        editingRuleId = ruleItem.rule.id
                        showEditorSheet = true
                    },
                    onToggleActive = { enabled ->
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        runRoutineAction("Could not update routine") {
                            onSetRoutineActive(ruleItem.rule.id, enabled)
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

    confirmSkipItem?.let { item ->
        AlertDialog(
            onDismissRequest = { confirmSkipItem = null },
            shape = MaterialTheme.shapes.large,
            title = { Text("Skip ${item.rule.title}?", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    text = "Skips this routine check-in without logging a transaction.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmSkipItem = null },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Cancel")
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !actionBusy,
                    onClick = {
                        confirmSkipItem = null
                        runRoutineAction("Could not skip routine") {
                            onSkipOccurrence(item.occurrence.id)
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Skip", color = MaterialTheme.colorScheme.error)
                }
            },
        )
    }

    if (showConfirmSkipMissed && state.missedPendingCount > 0) {
        val missedCount = state.missedPendingCount
        AlertDialog(
            onDismissRequest = { showConfirmSkipMissed = false },
            shape = MaterialTheme.shapes.large,
            title = {
                Text(
                    text = if (missedCount == 1) "Skip 1 missed routine?" else "Skip $missedCount missed routines?",
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Text(
                    text = "Skips all missed check-ins from earlier days without logging transactions.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            dismissButton = {
                TextButton(
                    onClick = { showConfirmSkipMissed = false },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Cancel")
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !actionBusy,
                    onClick = {
                        showConfirmSkipMissed = false
                        runRoutineAction("Could not skip missed check-ins") { onSkipOlderPending() }
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Skip", color = MaterialTheme.colorScheme.error)
                }
            },
        )
    }

    if (showConfirmAllDialog && state.pendingOccurrences.size >= 2) {
        val pendingCount = state.pendingOccurrences.size
        AlertDialog(
            onDismissRequest = { showConfirmAllDialog = false },
            shape = MaterialTheme.shapes.large,
            title = {
                Text(
                    text = "Confirm all $pendingCount routines?",
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Text(
                    text = "Logs all $pendingCount due routines using their default amounts and wallets.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            dismissButton = {
                TextButton(
                    onClick = { showConfirmAllDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Cancel")
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !actionBusy,
                    onClick = {
                        showConfirmAllDialog = false
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        runRoutineAction("Could not confirm routines") { onConfirmAllPending() }
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Confirm")
                }
            },
        )
    }
}

@Composable
private fun TodaysRhythmStrip(
    state: RoutinesUiState,
    largeFont: Boolean,
    extended: PitakaExtendedColors,
    modifier: Modifier = Modifier,
) {
    val todayDayOfWeek = remember(state.todayEpochDay) {
        LocalDate.ofEpochDay(state.todayEpochDay).dayOfWeek
    }
    val scheduledToday = remember(state.activeRoutines, todayDayOfWeek) {
        state.activeRoutines.count { RoutineScheduleCalculator.matchesDay(it.rule.daysOfWeekMask, todayDayOfWeek) }
    }
    val pendingCount = state.pendingOccurrences.size
    val statusLine = when {
        pendingCount > 0 -> "$pendingCount due to confirm"
        scheduledToday > 0 -> "All caught up for today"
        else -> "No routines scheduled today"
    }
    val countLine = buildString {
        append("${state.activeRoutines.size} active")
        if (state.pausedRoutines.isNotEmpty()) {
            append(", ${state.pausedRoutines.size} paused")
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
    ) {
        PitakaDivider()
        if (largeFont) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "Today's rhythm",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = statusLine,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (pendingCount > 0) MaterialTheme.colorScheme.primary else extended.positive,
                )
                Text(
                    text = countLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "Today's rhythm",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = statusLine,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (pendingCount > 0) MaterialTheme.colorScheme.primary else extended.positive,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = countLine,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
        PitakaDivider()
    }
}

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
    val reducedMotion = rememberReducedMotionEnabled()
    val largeFont = LocalDensity.current.fontScale >= 1.35f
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
    val metaText = remember(isMissed, dayLabel, timeLabel, item.defaultWalletName) {
        buildString {
            if (isMissed) {
                append(dayLabel)
                append(" at ")
            }
            append(timeLabel)
            if (!item.defaultWalletName.isNullOrBlank()) {
                append(", ")
                append(item.defaultWalletName)
            }
        }
    }
    val amountText = (if (isIncome) "+" else "") + Money.formatPhp(item.occurrence.expectedAmountCentavos)
    val amountColor = if (isIncome) extended.positive else MaterialTheme.colorScheme.onSurface
    val confirmInteraction = remember { MutableInteractionSource() }

    if (largeFont) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(MaterialTheme.shapes.small)
                    .clickable(
                        role = Role.Button,
                        onClickLabel = "Adjust ${item.rule.title}",
                        onClick = onTapEdit,
                    )
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CategoryIcon(
                    categoryName = item.categoryName,
                    transactionType = if (isIncome) TransactionType.INCOME else TransactionType.EXPENSE,
                    iconHint = item.categoryIconKey,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = item.rule.title,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = amountText,
                        style = PitakaAmountStyles.row,
                        color = amountColor,
                        maxLines = 1,
                    )
                    Text(
                        text = metaText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isMissed) extended.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RoutineCheckOffButton(
                    title = item.rule.title,
                    enabled = actionsEnabled,
                    reducedMotion = reducedMotion,
                    interactionSource = confirmInteraction,
                    onClick = onQuickConfirm,
                )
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
    } else {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(MaterialTheme.shapes.small)
                    .clickable(
                        role = Role.Button,
                        onClickLabel = "Adjust ${item.rule.title}",
                        onClick = onTapEdit,
                    )
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CategoryIcon(
                    categoryName = item.categoryName,
                    transactionType = if (isIncome) TransactionType.INCOME else TransactionType.EXPENSE,
                    iconHint = item.categoryIconKey,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = item.rule.title,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = amountText,
                            style = PitakaAmountStyles.compact,
                            color = amountColor,
                            maxLines = 1,
                        )
                        Text(
                            text = metaText,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isMissed) extended.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                }
            }
            IconButton(
                enabled = actionsEnabled,
                onClick = onSkip,
                modifier = Modifier.semantics { contentDescription = "Skip ${item.rule.title}" },
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
            RoutineCheckOffButton(
                title = item.rule.title,
                enabled = actionsEnabled,
                reducedMotion = reducedMotion,
                interactionSource = confirmInteraction,
                onClick = onQuickConfirm,
            )
        }
    }
}

@Composable
private fun RoutineCheckOffButton(
    title: String,
    enabled: Boolean,
    reducedMotion: Boolean,
    interactionSource: MutableInteractionSource,
    onClick: () -> Unit,
) {
    val containerColor = MaterialTheme.colorScheme.primaryContainer
    val contentColor = MaterialTheme.colorScheme.onPrimaryContainer
    val borderColor = MaterialTheme.colorScheme.primary

    Box(
        modifier = Modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clip(CircleShape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = borderColor),
                role = Role.Button,
                onClick = onClick,
            )
            .clearAndSetSemantics {
                contentDescription = "Confirm $title"
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .tactilePress(
                    interactionSource = interactionSource,
                    pressedScale = 0.90f,
                    reducedMotion = reducedMotion,
                )
                .clip(CircleShape)
                .background(containerColor)
                .border(1.5.dp, borderColor, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp),
            )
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
        color = extended.control,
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
                    Text(
                        text = suggestion.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = if (largeFont) 2 else 1,
                        overflow = TextOverflow.Ellipsis,
                    )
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
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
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
                OutlinedButton(
                    onClick = onSetUp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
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
    largeFont: Boolean,
    actionsEnabled: Boolean,
    onClick: () -> Unit,
    onToggleActive: (Boolean) -> Unit,
) {
    val extended = PitakaThemeDefaults.colors
    val isIncome = item.rule.direction == PlannedFlowDirection.INCOME
    val timeSummary = remember(item.rule.triggerMinuteOfDay) {
        RoutineScheduleCalculator.formatTimeOfDay(item.rule.triggerMinuteOfDay)
    }
    val scheduleSubtitle = remember(item.rule.isActive, timeSummary, item.defaultWalletName) {
        buildString {
            if (!item.rule.isActive) {
                append("Paused, ")
            }
            append(timeSummary)
            if (!item.defaultWalletName.isNullOrBlank()) {
                append(", ")
                append(item.defaultWalletName)
            }
        }
    }
    val amountText = (if (isIncome) "+" else "") + Money.formatPhp(item.rule.defaultAmountCentavos)
    val amountColor = when {
        !item.rule.isActive -> MaterialTheme.colorScheme.onSurfaceVariant
        isIncome -> extended.positive
        else -> MaterialTheme.colorScheme.onSurface
    }
    val titleColor = if (item.rule.isActive) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    if (largeFont) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(MaterialTheme.shapes.small)
                    .clickable(
                        role = Role.Button,
                        onClickLabel = "Edit ${item.rule.title}",
                        onClick = onClick,
                    )
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CategoryIcon(
                    categoryName = item.categoryName,
                    transactionType = if (isIncome) TransactionType.INCOME else TransactionType.EXPENSE,
                    iconHint = item.categoryIconKey,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = item.rule.title,
                        style = MaterialTheme.typography.bodyLarge,
                        color = titleColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    RoutineDaysMiniStrip(
                        daysMask = item.rule.daysOfWeekMask,
                        isActive = item.rule.isActive,
                        extended = extended,
                    )
                    Text(
                        text = scheduleSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = amountText,
                    style = PitakaAmountStyles.row,
                    color = amountColor,
                    maxLines = 1,
                )
                Switch(
                    checked = item.rule.isActive,
                    enabled = actionsEnabled,
                    onCheckedChange = onToggleActive,
                    modifier = Modifier.semantics {
                        contentDescription = "Enable ${item.rule.title}"
                    },
                )
            }
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 68.dp)
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(MaterialTheme.shapes.small)
                    .clickable(
                        role = Role.Button,
                        onClickLabel = "Edit ${item.rule.title}",
                        onClick = onClick,
                    )
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CategoryIcon(
                    categoryName = item.categoryName,
                    transactionType = if (isIncome) TransactionType.INCOME else TransactionType.EXPENSE,
                    iconHint = item.categoryIconKey,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = item.rule.title,
                        style = MaterialTheme.typography.bodyLarge,
                        color = titleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    RoutineDaysMiniStrip(
                        daysMask = item.rule.daysOfWeekMask,
                        isActive = item.rule.isActive,
                        extended = extended,
                    )
                    Text(
                        text = scheduleSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = amountText,
                    style = PitakaAmountStyles.row,
                    color = amountColor,
                    maxLines = 1,
                )
                Switch(
                    checked = item.rule.isActive,
                    enabled = actionsEnabled,
                    onCheckedChange = onToggleActive,
                    modifier = Modifier.semantics {
                        contentDescription = "Enable ${item.rule.title}"
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoutineDaysMiniStrip(
    daysMask: Int,
    isActive: Boolean,
    extended: PitakaExtendedColors,
    modifier: Modifier = Modifier,
) {
    val largeFont = LocalDensity.current.fontScale >= 1.35f
    val summary = remember(daysMask) { RoutineScheduleCalculator.formatDaysSummary(daysMask) }
    val activeBg = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    val activeFg = if (isActive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.surface
    val inactiveBorder = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)

    val dayBadges: @Composable () -> Unit = {
        RoutineScheduleCalculator.ORDERED_DAYS.forEach { day ->
            val selected = RoutineScheduleCalculator.matchesDay(daysMask, day)
            Box(
                modifier = Modifier
                    .sizeIn(minWidth = 18.dp, minHeight = 18.dp)
                    .clip(CircleShape)
                    .background(if (selected) activeBg else extended.control)
                    .then(
                        if (selected) {
                            Modifier
                        } else {
                            Modifier.border(0.75.dp, inactiveBorder, CircleShape)
                        },
                    )
                    .padding(
                        horizontal = if (largeFont) 6.dp else 2.dp,
                        vertical = if (largeFont) 2.dp else 0.dp,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = RoutineScheduleCalculator.singleLetterDay(day),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    ),
                    color = if (selected) activeFg else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }

    if (largeFont) {
        FlowRow(
            modifier = modifier.clearAndSetSemantics {
                contentDescription = summary
            },
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            dayBadges()
        }
    } else {
        Row(
            modifier = modifier.clearAndSetSemantics {
                contentDescription = summary
            },
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            dayBadges()
        }
    }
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
