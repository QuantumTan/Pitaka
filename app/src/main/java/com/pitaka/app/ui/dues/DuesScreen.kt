package com.pitaka.app.ui.dues

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pitaka.app.domain.model.Category
import com.pitaka.app.domain.model.DebtPayment
import com.pitaka.app.domain.model.Person
import com.pitaka.app.domain.model.BillOccurrenceStatus
import com.pitaka.app.domain.model.BillRecurrence
import com.pitaka.app.domain.model.DebtDirection
import com.pitaka.app.domain.model.BillOccurrenceItem
import com.pitaka.app.domain.model.DebtWithBalance
import com.pitaka.app.domain.calculator.Money
import com.pitaka.app.domain.model.PersonUtangGroup
import com.pitaka.app.domain.model.WalletWithBalance
import com.pitaka.app.ui.components.DebtPersonRow
import com.pitaka.app.ui.components.EmptyState
import com.pitaka.app.ui.components.LabelValueRow
import com.pitaka.app.ui.components.PaidLabel
import com.pitaka.app.ui.components.PitakaChip
import com.pitaka.app.ui.components.PitakaDivider
import com.pitaka.app.ui.components.PitakaListRow
import com.pitaka.app.ui.components.PitakaMotion
import com.pitaka.app.ui.components.PitakaSlidingSegmentBar
import com.pitaka.app.ui.components.PrimaryButton
import com.pitaka.app.ui.components.RollingPesoText
import com.pitaka.app.ui.components.ScreenPadding
import com.pitaka.app.ui.components.ScreenTitle
import com.pitaka.app.ui.components.SectionHeader
import com.pitaka.app.ui.components.ToneIcon
import com.pitaka.app.ui.components.billIcon
import com.pitaka.app.ui.components.rememberReducedMotionEnabled
import com.pitaka.app.ui.theme.CategoryTone
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaThemeDefaults
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class BillsUtangSection(val label: String) {
    BILLS("Bills"),
    UTANG("Utang"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BillsUtangScreen(
    billOccurrences: List<BillOccurrenceItem>,
    debts: List<DebtWithBalance>,
    people: List<Person>,
    wallets: List<WalletWithBalance>,
    expenseCategories: List<Category>,
    defaultWalletId: String?,
    contentPadding: PaddingValues,
    paymentsByDebtId: Map<String, List<DebtPayment>> = emptyMap(),
    onInspectDebtIds: (List<String>) -> Unit = {},
    onCreateBill: suspend (
        title: String,
        amountCentavos: Long,
        categoryId: String,
        defaultWalletId: String?,
        recurrence: BillRecurrence,
        dueEpochDay: Long,
        remindDaysBefore: Int,
    ) -> Result<Unit>,
    onUpdateBillRule: suspend (
        ruleId: String,
        title: String,
        amountCentavos: Long,
        categoryId: String,
        defaultWalletId: String?,
        recurrence: BillRecurrence,
        remindDaysBefore: Int,
        anchorDueEpochDay: Long?,
    ) -> Result<Unit>,
    onPayBill: suspend (
        occurrenceId: String,
        actualAmountCentavos: Long,
        walletId: String,
    ) -> Result<Unit>,
    onSkipBill: suspend (occurrenceId: String) -> Result<Unit>,
    onDeleteBillRule: suspend (ruleId: String) -> Result<Unit>,
    onRecordDebt: suspend (
        personName: String,
        direction: DebtDirection,
        principalCentavos: Long,
        dueEpochDay: Long?,
        note: String,
        updateWalletBalance: Boolean,
        walletId: String?,
    ) -> Result<Unit>,
    onRecordDebtPayment: suspend (
        debtId: String,
        amountCentavos: Long,
        walletId: String,
        note: String,
    ) -> Result<Unit>,
    onUpdateDebtDueDate: suspend (debtId: String, dueEpochDay: Long?) -> Result<Unit>,
    onDeleteDebtPayment: suspend (paymentId: String) -> Result<Unit>,
    onDeleteDebt: suspend (debtId: String) -> Result<Unit>,
    todayEpochDay: Long = LocalDate.now().toEpochDay(),
    initialSection: BillsUtangSection = BillsUtangSection.BILLS,
    modifier: Modifier = Modifier,
) {
    val extended = PitakaThemeDefaults.colors
    val reducedMotion = rememberReducedMotionEnabled()
    val scope = rememberCoroutineScope()

    var section by rememberSaveable { mutableStateOf(initialSection) }
    var debtDirection by rememberSaveable { mutableStateOf(DebtDirection.I_OWE) }
    var showPaidBills by rememberSaveable { mutableStateOf(false) }
    var showSettledUtang by rememberSaveable { mutableStateOf(false) }

    var showCreateBillSheet by remember { mutableStateOf(false) }
    var editingBillItem by remember { mutableStateOf<BillOccurrenceItem?>(null) }
    var payingBillItem by remember { mutableStateOf<BillOccurrenceItem?>(null) }

    var showAddUtangSheet by remember { mutableStateOf(false) }
    var prefilledPersonName by remember { mutableStateOf("") }
    var selectedPersonKey by remember { mutableStateOf<Pair<String, DebtDirection>?>(null) }
    var payingDebtItem by remember { mutableStateOf<DebtWithBalance?>(null) }

    val unpaidBills = remember(billOccurrences) {
        billOccurrences.filter { it.occurrence.status == BillOccurrenceStatus.UNPAID }
    }
    val overdueBills = remember(unpaidBills, todayEpochDay) {
        unpaidBills.filter { it.occurrence.dueEpochDay < todayEpochDay }
            .sortedBy { it.occurrence.dueEpochDay }
    }
    val upcomingBills = remember(unpaidBills, todayEpochDay) {
        unpaidBills.filter { it.occurrence.dueEpochDay >= todayEpochDay }
            .sortedBy { it.occurrence.dueEpochDay }
    }
    val paidBills = remember(billOccurrences) {
        billOccurrences.filter { it.occurrence.status == BillOccurrenceStatus.PAID }
            .sortedByDescending { it.occurrence.paidAtMillis ?: 0L }
    }
    val unpaidBillsTotal = remember(unpaidBills) {
        unpaidBills.sumOf { it.occurrence.expectedAmountCentavos }
    }
    val overdueBillsTotal = remember(overdueBills) {
        overdueBills.sumOf { it.occurrence.expectedAmountCentavos }
    }

    val iOweTotal = remember(debts) {
        debts.filter { it.debt.direction == DebtDirection.I_OWE }.sumOf { it.remainingCentavos }
    }
    val owedToMeTotal = remember(debts) {
        debts.filter { it.debt.direction == DebtDirection.OWED_TO_ME }.sumOf { it.remainingCentavos }
    }

    val personGroupsForDirection = remember(debts, debtDirection) {
        debts.filter { it.debt.direction == debtDirection }
            .groupBy { it.debt.personId }
            .map { (personId, personDebts) ->
                PersonUtangGroup(
                    personId = personId,
                    personName = personDebts.first().personName,
                    direction = debtDirection,
                    debts = personDebts,
                )
            }
    }
    val openWithDateGroups = remember(personGroupsForDirection) {
        personGroupsForDirection
            .filter { !it.allSettled && it.earliestOpenDueEpochDay != null }
            .sortedBy { it.earliestOpenDueEpochDay }
    }
    val openNoDateGroups = remember(personGroupsForDirection) {
        personGroupsForDirection
            .filter { !it.allSettled && it.earliestOpenDueEpochDay == null }
            .sortedBy { it.personName.lowercase(Locale.US) }
    }
    val settledGroups = remember(personGroupsForDirection) {
        personGroupsForDirection
            .filter { it.allSettled }
            .sortedBy { it.personName.lowercase(Locale.US) }
    }

    val selectedPersonGroup = remember(debts, selectedPersonKey) {
        val (pid, dir) = selectedPersonKey ?: return@remember null
        val matching = debts.filter { it.debt.personId == pid && it.debt.direction == dir }
        if (matching.isEmpty()) {
            null
        } else {
            PersonUtangGroup(
                personId = pid,
                personName = matching.first().personName,
                direction = dir,
                debts = matching,
            )
        }
    }

    val inspectedIds = remember(selectedPersonGroup) {
        selectedPersonGroup?.debts?.map { it.debt.id }.orEmpty()
    }
    LaunchedEffect(inspectedIds) {
        onInspectDebtIds(inspectedIds)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 16.dp,
            start = ScreenPadding,
            end = ScreenPadding,
        ),
    ) {
        item(key = "bills_utang_header", contentType = "header") {
            ScreenTitle(title = "Bills & Utang")
            Spacer(modifier = Modifier.height(8.dp))
            PitakaSlidingSegmentBar(
                options = BillsUtangSection.entries,
                selectedOption = section,
                labelFor = { it.label },
                onSelect = { section = it },
                reducedMotion = reducedMotion,
            )
        }

        if (section == BillsUtangSection.BILLS) {
            if (overdueBills.isEmpty() && upcomingBills.isEmpty() && paidBills.isEmpty()) {
                item(key = "bills_empty", contentType = "empty") {
                    Spacer(modifier = Modifier.height(16.dp))
                    EmptyState(
                        title = "No bills yet",
                        body = "Track recurring or one-time bills so due dates don't sneak up.",
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    PrimaryButton(
                        text = "Add bill",
                        onClick = { showCreateBillSheet = true },
                    )
                }
            } else {
                item(key = "bills_hero", contentType = "hero") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Unpaid bills",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        RollingPesoText(
                            text = Money.formatPhp(unpaidBillsTotal),
                            style = PitakaAmountStyles.hero,
                            color = MaterialTheme.colorScheme.onBackground,
                            reducedMotion = reducedMotion,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (overdueBillsTotal > 0L) {
                            Text(
                                text = "Includes ${Money.formatPhp(overdueBillsTotal)} overdue",
                                style = MaterialTheme.typography.bodySmall,
                                color = extended.negative,
                            )
                        }
                        PrimaryButton(
                            text = "Add bill",
                            onClick = { showCreateBillSheet = true },
                        )
                    }
                    PitakaDivider()
                }

                if (overdueBills.isNotEmpty()) {
                    item(key = "overdue_header", contentType = "section_header") {
                        Spacer(modifier = Modifier.height(12.dp))
                        SectionHeader(title = "Overdue (${overdueBills.size})")
                    }
                    itemsIndexed(
                        items = overdueBills,
                        key = { _, item -> "overdue_${item.occurrence.id}" },
                        contentType = { _, _ -> "bill_row" },
                    ) { index, item ->
                        BillOccurrenceRow(
                            item = item,
                            todayEpochDay = todayEpochDay,
                            onPay = { payingBillItem = item },
                            onSkip = { scope.launch { onSkipBill(item.occurrence.id) } },
                            onEdit = { editingBillItem = item },
                        )
                        if (index < overdueBills.lastIndex) {
                            PitakaDivider(startIndent = 54.dp)
                        }
                    }
                }

                if (upcomingBills.isNotEmpty()) {
                    item(key = "upcoming_header", contentType = "section_header") {
                        Spacer(modifier = Modifier.height(12.dp))
                        SectionHeader(title = "Upcoming (${upcomingBills.size})")
                    }
                    itemsIndexed(
                        items = upcomingBills,
                        key = { _, item -> "upcoming_${item.occurrence.id}" },
                        contentType = { _, _ -> "bill_row" },
                    ) { index, item ->
                        BillOccurrenceRow(
                            item = item,
                            todayEpochDay = todayEpochDay,
                            onPay = { payingBillItem = item },
                            onSkip = { scope.launch { onSkipBill(item.occurrence.id) } },
                            onEdit = { editingBillItem = item },
                        )
                        if (index < upcomingBills.lastIndex) {
                            PitakaDivider(startIndent = 54.dp)
                        }
                    }
                }

                if (paidBills.isNotEmpty()) {
                    item(key = "paid_toggle", contentType = "toggle") {
                        Spacer(modifier = Modifier.height(12.dp))
                        CollapsibleSectionBar(
                            title = "Paid (${paidBills.size})",
                            expanded = showPaidBills,
                            reducedMotion = reducedMotion,
                            onToggle = { showPaidBills = !showPaidBills },
                        )
                    }
                    if (showPaidBills) {
                        itemsIndexed(
                            items = paidBills,
                            key = { _, item -> "paid_${item.occurrence.id}" },
                            contentType = { _, _ -> "paid_bill_row" },
                        ) { index, item ->
                            PaidBillRow(
                                item = item,
                                onClick = { editingBillItem = item },
                            )
                            if (index < paidBills.lastIndex) {
                                PitakaDivider(startIndent = 54.dp)
                            }
                        }
                    }
                }
            }
        } else {
            item(key = "utang_hero", contentType = "hero") {
                val activeTotal = if (debtDirection == DebtDirection.I_OWE) iOweTotal else owedToMeTotal
                val otherLabel = if (debtDirection == DebtDirection.I_OWE) "Owed to me" else "I owe"
                val otherTotal = if (debtDirection == DebtDirection.I_OWE) owedToMeTotal else iOweTotal

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PitakaChip(
                            label = "I owe",
                            selected = debtDirection == DebtDirection.I_OWE,
                            onClick = { debtDirection = DebtDirection.I_OWE },
                            reducedMotion = reducedMotion,
                        )
                        PitakaChip(
                            label = "Owed to me",
                            selected = debtDirection == DebtDirection.OWED_TO_ME,
                            onClick = { debtDirection = DebtDirection.OWED_TO_ME },
                            reducedMotion = reducedMotion,
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (debtDirection == DebtDirection.I_OWE) "Total you owe" else "Total owed to you",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        RollingPesoText(
                            text = Money.formatPhp(activeTotal),
                            style = PitakaAmountStyles.hero,
                            color = if (debtDirection == DebtDirection.OWED_TO_ME && activeTotal > 0L) {
                                extended.positive
                            } else {
                                MaterialTheme.colorScheme.onBackground
                            },
                            reducedMotion = reducedMotion,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    if (otherTotal > 0L) {
                        LabelValueRow(
                            label = otherLabel,
                            value = Money.formatPhp(otherTotal),
                            valueColor = if (debtDirection == DebtDirection.I_OWE) {
                                extended.positive
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                    }

                    PrimaryButton(
                        text = "Add utang",
                        onClick = {
                            prefilledPersonName = ""
                            showAddUtangSheet = true
                        },
                    )
                }
                PitakaDivider()
            }

            val hasAnyInDirection =
                openWithDateGroups.isNotEmpty() || openNoDateGroups.isNotEmpty() || settledGroups.isNotEmpty()

            if (!hasAnyInDirection) {
                item(key = "utang_empty", contentType = "empty") {
                    EmptyState(
                        title = if (debtDirection == DebtDirection.I_OWE) "Nothing owed" else "Nothing to collect",
                        body = "Log personal utang or store tabs and track partial repayments.",
                    )
                }
            } else {
                if (openWithDateGroups.isNotEmpty()) {
                    item(key = "utang_due_header", contentType = "section_header") {
                        Spacer(modifier = Modifier.height(12.dp))
                        SectionHeader(title = "With due date")
                    }
                    itemsIndexed(
                        items = openWithDateGroups,
                        key = { _, g -> "utang_due_${g.personId}_${g.direction}" },
                        contentType = { _, _ -> "utang_row" },
                    ) { index, group ->
                        UtangGroupRow(
                            group = group,
                            todayEpochDay = todayEpochDay,
                            onClick = { selectedPersonKey = group.personId to group.direction },
                        )
                        if (index < openWithDateGroups.lastIndex) {
                            PitakaDivider(startIndent = 54.dp)
                        }
                    }
                }

                if (openNoDateGroups.isNotEmpty()) {
                    item(key = "utang_nodate_header", contentType = "section_header") {
                        Spacer(modifier = Modifier.height(12.dp))
                        SectionHeader(title = "No due date")
                    }
                    itemsIndexed(
                        items = openNoDateGroups,
                        key = { _, g -> "utang_nodate_${g.personId}_${g.direction}" },
                        contentType = { _, _ -> "utang_row" },
                    ) { index, group ->
                        UtangGroupRow(
                            group = group,
                            todayEpochDay = todayEpochDay,
                            onClick = { selectedPersonKey = group.personId to group.direction },
                        )
                        if (index < openNoDateGroups.lastIndex) {
                            PitakaDivider(startIndent = 54.dp)
                        }
                    }
                }

                if (settledGroups.isNotEmpty()) {
                    val onlySettled = openWithDateGroups.isEmpty() && openNoDateGroups.isEmpty()
                    val showSettledNow = onlySettled || showSettledUtang
                    item(key = "utang_settled_header", contentType = "toggle") {
                        Spacer(modifier = Modifier.height(12.dp))
                        if (onlySettled) {
                            SectionHeader(title = "Settled (${settledGroups.size})")
                        } else {
                            CollapsibleSectionBar(
                                title = "Settled (${settledGroups.size})",
                                expanded = showSettledNow,
                                reducedMotion = reducedMotion,
                                onToggle = { showSettledUtang = !showSettledNow },
                            )
                        }
                    }
                    if (showSettledNow) {
                        itemsIndexed(
                            items = settledGroups,
                            key = { _, g -> "utang_settled_${g.personId}_${g.direction}" },
                            contentType = { _, _ -> "utang_row" },
                        ) { index, group ->
                            UtangGroupRow(
                                group = group,
                                todayEpochDay = todayEpochDay,
                                onClick = { selectedPersonKey = group.personId to group.direction },
                            )
                            if (index < settledGroups.lastIndex) {
                                PitakaDivider(startIndent = 54.dp)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateBillSheet) {
        BillEditorSheet(
            existing = null,
            wallets = wallets,
            expenseCategories = expenseCategories,
            defaultWalletId = defaultWalletId,
            todayEpochDay = todayEpochDay,
            onDismiss = { showCreateBillSheet = false },
            onSaveNew = { title, amount, catId, walletId, recurrence, dueDay, remindDays ->
                onCreateBill(title, amount, catId, walletId, recurrence, dueDay, remindDays)
            },
            onSaveEdit = { _, _, _, _, _, _, _, _ -> Result.success(Unit) },
            onDelete = null,
        )
    }

    editingBillItem?.let { editing ->
        BillEditorSheet(
            existing = editing,
            wallets = wallets,
            expenseCategories = expenseCategories,
            defaultWalletId = defaultWalletId,
            todayEpochDay = todayEpochDay,
            onDismiss = { editingBillItem = null },
            onSaveNew = { _, _, _, _, _, _, _ -> Result.success(Unit) },
            onSaveEdit = { ruleId, title, amount, catId, walletId, recurrence, remindDays, anchorDay ->
                onUpdateBillRule(ruleId, title, amount, catId, walletId, recurrence, remindDays, anchorDay)
            },
            onDelete = { ruleId -> onDeleteBillRule(ruleId) },
        )
    }

    payingBillItem?.let { item ->
        PayBillSheet(
            item = item,
            wallets = wallets,
            fallbackWalletId = defaultWalletId,
            onDismiss = { payingBillItem = null },
            onConfirmPay = { amountCentavos, walletId ->
                onPayBill(item.occurrence.id, amountCentavos, walletId)
            },
        )
    }

    if (showAddUtangSheet) {
        AddUtangSheet(
            initialDirection = debtDirection,
            initialPersonName = prefilledPersonName,
            people = people,
            wallets = wallets,
            defaultWalletId = defaultWalletId,
            todayEpochDay = todayEpochDay,
            onDismiss = { showAddUtangSheet = false },
            onSave = onRecordDebt,
        )
    }

    selectedPersonGroup?.let { group ->
        PersonUtangSheet(
            group = group,
            todayEpochDay = todayEpochDay,
            paymentsByDebtId = paymentsByDebtId,
            onDismiss = { selectedPersonKey = null },
            onAddAnotherForPerson = {
                prefilledPersonName = group.personName
                debtDirection = group.direction
                showAddUtangSheet = true
            },
            onStartPayment = { debt -> payingDebtItem = debt },
            onUpdateDueDate = onUpdateDebtDueDate,
            onDeletePayment = onDeleteDebtPayment,
            onDeleteDebt = onDeleteDebt,
        )
    }

    payingDebtItem?.let { debt ->
        RecordDebtPaymentSheet(
            debt = debt,
            wallets = wallets,
            defaultWalletId = defaultWalletId,
            onDismiss = { payingDebtItem = null },
            onConfirmPayment = { amount, walletId, note ->
                onRecordDebtPayment(debt.debt.id, amount, walletId, note)
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BillOccurrenceRow(
    item: BillOccurrenceItem,
    todayEpochDay: Long,
    onPay: () -> Unit,
    onSkip: () -> Unit,
    onEdit: () -> Unit,
) {
    val extended = PitakaThemeDefaults.colors
    val diff = item.occurrence.dueEpochDay - todayEpochDay
    val isOverdue = diff < 0L
    val isSoon = diff in 0L..2L
    val dueText = formatDueBadge(item.occurrence.dueEpochDay, todayEpochDay)

    val tone = when {
        isOverdue -> CategoryTone(extended.negative, extended.negativeContainer)
        isSoon -> CategoryTone(extended.warning, extended.warningContainer)
        else -> extended.categoryTone(0)
    }
    val subtitleColor = when {
        isOverdue -> extended.negative
        isSoon -> extended.warning
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
    ) {
        PitakaListRow(
            title = item.rule.title,
            subtitle = "$dueText · ${item.rule.recurrence.shortLabel()} · ${item.categoryName}",
            subtitleColor = subtitleColor,
            onClick = onEdit,
            contentPadding = PaddingValues(vertical = 4.dp),
            leading = { ToneIcon(icon = billIcon(), tone = tone) },
            trailing = {
                Text(
                    text = Money.formatPhp(item.occurrence.expectedAmountCentavos),
                    style = PitakaAmountStyles.row,
                    color = if (isOverdue) extended.negative else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
            },
        )

        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 42.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            TextButton(
                onClick = onPay,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Pay", color = MaterialTheme.colorScheme.primary)
            }
            TextButton(
                onClick = onSkip,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Skip", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(
                onClick = onEdit,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Edit", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun PaidBillRow(
    item: BillOccurrenceItem,
    onClick: () -> Unit,
) {
    val extended = PitakaThemeDefaults.colors
    val paidAmount = item.occurrence.paidAmountCentavos ?: item.occurrence.expectedAmountCentavos
    val paidDateLabel = item.occurrence.paidAtMillis?.let { formatShortDate(it) } ?: "Paid"

    PitakaListRow(
        title = item.rule.title,
        subtitle = "Paid $paidDateLabel · ${item.categoryName}",
        onClick = onClick,
        leading = {
            ToneIcon(
                icon = billIcon(),
                tone = CategoryTone(extended.positive, extended.positiveContainer),
            )
        },
        trailing = {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = Money.formatPhp(paidAmount),
                    style = PitakaAmountStyles.row,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                PaidLabel()
            }
        },
    )
}

@Composable
private fun UtangGroupRow(
    group: PersonUtangGroup,
    todayEpochDay: Long,
    onClick: () -> Unit,
) {
    val extended = PitakaThemeDefaults.colors
    val openCount = group.debts.count { it.remainingCentavos > 0L }
    val earliestDue = group.earliestOpenDueEpochDay
    val diff = earliestDue?.let { it - todayEpochDay }

    val subtitle = when {
        group.allSettled -> "Paid ${Money.formatPhp(group.totalPrincipalCentavos)}"
        earliestDue != null -> {
            val due = formatDueBadge(earliestDue, todayEpochDay)
            if (openCount > 1) "$due · $openCount items" else due
        }
        else -> if (openCount > 1) "No due date · $openCount items" else "No due date"
    }
    val subtitleColor = when {
        group.allSettled -> MaterialTheme.colorScheme.onSurfaceVariant
        diff != null && diff < 0L -> extended.negative
        diff != null && diff <= 2L -> extended.warning
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    DebtPersonRow(
        leftTitle = group.personName,
        leftSubtitle = subtitle,
        rightAmount = Money.formatPhp(group.totalRemainingCentavos),
        isSettled = group.allSettled,
        subtitleColor = subtitleColor,
        onClick = onClick,
    )
}

@Composable
private fun CollapsibleSectionBar(
    title: String,
    expanded: Boolean,
    reducedMotion: Boolean,
    onToggle: () -> Unit,
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = if (reducedMotion) snap() else tween(PitakaMotion.StateMs, easing = PitakaMotion.EaseOutExpo),
        label = "collapsibleChevron",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onToggle)
            .semantics(mergeDescendants = true) {
                heading()
                stateDescription = if (expanded) "Expanded" else "Collapsed"
            }
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = Icons.Rounded.ExpandMore,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.graphicsLayer { rotationZ = chevronRotation },
        )
    }
}

internal fun BillRecurrence.shortLabel(): String = when (this) {
    BillRecurrence.ONE_TIME -> "One-time"
    BillRecurrence.WEEKLY -> "Weekly"
    BillRecurrence.SEMI_MONTHLY -> "15th & 30th"
    BillRecurrence.MONTHLY -> "Monthly"
    BillRecurrence.YEARLY -> "Yearly"
}

internal fun formatDueBadge(dueEpochDay: Long, todayEpochDay: Long): String {
    val diff = dueEpochDay - todayEpochDay
    return when {
        diff < 0L -> "Overdue ${-diff}d"
        diff == 0L -> "Due today"
        diff == 1L -> "Due tomorrow"
        diff <= 7L -> "Due in ${diff}d"
        else -> {
            val date = LocalDate.ofEpochDay(dueEpochDay)
            "Due ${date.format(DateTimeFormatter.ofPattern("MMM d", Locale.US))}"
        }
    }
}

internal fun formatShortDate(epochMillis: Long): String {
    val date = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).toLocalDate()
    return date.format(DateTimeFormatter.ofPattern("MMM d", Locale.US))
}

internal fun centavosToPlainInput(centavos: Long): String {
    val safe = centavos.coerceAtLeast(0L)
    val pesos = safe / 100L
    val cents = safe % 100L
    return if (cents == 0L) pesos.toString() else String.format(Locale.US, "%d.%02d", pesos, cents)
}
