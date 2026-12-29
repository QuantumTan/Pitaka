package com.pitaka.app.ui.dues

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.core.content.ContextCompat
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
import com.pitaka.app.ui.components.DebtPersonRow
import com.pitaka.app.ui.components.EmptyState
import com.pitaka.app.ui.components.LabelValueRow
import com.pitaka.app.ui.components.PaidLabel
import com.pitaka.app.ui.components.PitakaDivider
import com.pitaka.app.ui.components.PitakaListRow
import com.pitaka.app.ui.components.PitakaLoadingState
import com.pitaka.app.ui.components.PitakaMotion
import com.pitaka.app.ui.components.PitakaSlidingSegmentBar
import com.pitaka.app.ui.components.PrimaryButton
import com.pitaka.app.ui.components.RollingPesoText
import com.pitaka.app.ui.components.ScreenTitle
import com.pitaka.app.ui.components.SectionHeader
import com.pitaka.app.ui.components.ToneIcon
import com.pitaka.app.ui.components.billIcon
import com.pitaka.app.ui.components.pitakaScreenContentPadding
import com.pitaka.app.ui.components.rememberReducedMotionEnabled
import com.pitaka.app.ui.components.tactilePress
import com.pitaka.app.ui.theme.CategoryTone
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaThemeDefaults
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val MonthDayFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.US)
private val MonthShortFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM", Locale.US)
private val MonthFullFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM", Locale.US)

enum class BillsUtangSection(val label: String) {
    TIMELINE("Timeline"),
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
    incomeCategories: List<Category> = emptyList(),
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
    onCreatePlannedIncome: suspend (
        title: String,
        amountCentavos: Long,
        categoryId: String,
        defaultWalletId: String?,
        recurrence: BillRecurrence,
        dueEpochDay: Long,
        remindDaysBefore: Int,
    ) -> Result<Unit> = onCreateBill,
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
    onUpdateDebtNote: suspend (debtId: String, note: String) -> Result<Unit> = { _, _ -> Result.success(Unit) },
    onDeleteDebtPayment: suspend (paymentId: String) -> Result<Unit>,
    onDeleteDebt: suspend (debtId: String) -> Result<Unit>,
    onNotify: (String) -> Unit = {},
    todayEpochDay: Long = LocalDate.now().toEpochDay(),
    initialSection: BillsUtangSection = BillsUtangSection.BILLS,
    requestedSection: BillsUtangSection? = null,
    requestedDebtDirection: DebtDirection? = null,
    onNavigationRequestConsumed: () -> Unit = {},
    isLoading: Boolean = false,
    precomputed: DuesDerivedSnapshot? = null,
    listState: LazyListState = rememberLazyListState(),
    embedded: Boolean = false,
    forcedSection: BillsUtangSection? = null,
    onOpenAddRoutine: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val extended = PitakaThemeDefaults.colors
    val reducedMotion = rememberReducedMotionEnabled()
    val largeFont = LocalDensity.current.fontScale >= 1.35f
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var promptedNotificationPermission by rememberSaveable { mutableStateOf(false) }
    val billNotificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { /* non-blocking one-time request */ }

    var section by rememberSaveable { mutableStateOf(initialSection) }
    var debtDirection by rememberSaveable { mutableStateOf(DebtDirection.I_OWE) }

    if (requestedSection != null || requestedDebtDirection != null) {
        LaunchedEffect(requestedSection, requestedDebtDirection) {
            requestedSection?.let { section = it }
            requestedDebtDirection?.let { debtDirection = it }
            onNavigationRequestConsumed()
        }
    }

    fun requestNotificationPermissionIfNeeded() {
        if (
            !promptedNotificationPermission &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            promptedNotificationPermission = true
            runCatching {
                billNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
    var showPaidBills by rememberSaveable { mutableStateOf(false) }
    var showSettledUtang by rememberSaveable { mutableStateOf(false) }

    var showScheduleMenu by remember { mutableStateOf(false) }
    var showCreateBillSheet by rememberSaveable { mutableStateOf(false) }
    var showCreateIncomeSheet by rememberSaveable { mutableStateOf(false) }
    var editingBillOccurrenceId by rememberSaveable { mutableStateOf<String?>(null) }
    var payingBillOccurrenceId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingSkipBillOccurrenceId by rememberSaveable { mutableStateOf<String?>(null) }
    var isSkippingBill by remember { mutableStateOf(false) }

    var showAddUtangSheet by rememberSaveable { mutableStateOf(false) }
    var prefilledPersonName by rememberSaveable { mutableStateOf("") }
    var selectedPersonId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedPersonDirectionName by rememberSaveable { mutableStateOf<String?>(null) }
    var payingDebtId by rememberSaveable { mutableStateOf<String?>(null) }
    var justSettledDebtIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    val editingBillItem = remember(billOccurrences, editingBillOccurrenceId) {
        editingBillOccurrenceId?.let { id -> billOccurrences.firstOrNull { it.occurrence.id == id } }
    }
    val payingBillItem = remember(billOccurrences, payingBillOccurrenceId) {
        payingBillOccurrenceId?.let { id -> billOccurrences.firstOrNull { it.occurrence.id == id } }
    }
    val pendingSkipBillItem = remember(billOccurrences, pendingSkipBillOccurrenceId) {
        pendingSkipBillOccurrenceId?.let { id -> billOccurrences.firstOrNull { it.occurrence.id == id } }
    }
    val payingDebtItem = remember(debts, payingDebtId) {
        payingDebtId?.let { id -> debts.firstOrNull { it.debt.id == id } }
    }
    val selectedPersonKey = remember(selectedPersonId, selectedPersonDirectionName) {
        val pid = selectedPersonId ?: return@remember null
        val dir = selectedPersonDirectionName?.let { runCatching { DebtDirection.valueOf(it) }.getOrNull() }
            ?: return@remember null
        pid to dir
    }

    val derived = if (precomputed != null && precomputed.todayEpochDay == todayEpochDay) {
        precomputed
    } else {
        remember(billOccurrences, debts, wallets, todayEpochDay) {
            computeDuesDerivedSnapshot(
                billOccurrences = billOccurrences,
                debts = debts,
                wallets = wallets,
                todayEpochDay = todayEpochDay,
            )
        }
    }
    val unpaidBills = derived.unpaidBills
    val paydayForecast = derived.paydayForecast
    val overdueBills = derived.overdueBills
    val upcomingBills = derived.upcomingBills
    val paidBills = derived.paidBills
    val unpaidBillsTotal = derived.unpaidBillsTotal
    val overdueBillsTotal = derived.overdueBillsTotal
    val iOweTotal = derived.iOweTotal
    val owedToMeTotal = derived.owedToMeTotal
    val directionGroups = derived.groupsFor(debtDirection)
    val openWithDateGroups = directionGroups.openWithDate
    val openNoDateGroups = directionGroups.openNoDate
    val settledGroups = directionGroups.settled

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

    LaunchedEffect(selectedPersonGroup, selectedPersonId) {
        if (selectedPersonId != null && selectedPersonGroup == null) {
            selectedPersonId = null
            selectedPersonDirectionName = null
            justSettledDebtIds = emptySet()
        }
    }

    val currentOnInspectDebtIds by rememberUpdatedState(onInspectDebtIds)
    val inspectedIds = remember(selectedPersonGroup) {
        selectedPersonGroup?.debts?.map { it.debt.id }.orEmpty()
    }
    val timelineItems = derived.timelineItems
    val lastInspectedIdsRef = remember { mutableListOf<String>() }
    if (inspectedIds != lastInspectedIdsRef) {
        LaunchedEffect(inspectedIds) {
            lastInspectedIdsRef.clear()
            lastInspectedIdsRef.addAll(inspectedIds)
            currentOnInspectDebtIds(inspectedIds)
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            lastInspectedIdsRef.clear()
            currentOnInspectDebtIds(emptyList())
        }
    }

    val screenPadding = pitakaScreenContentPadding(
        basePadding = contentPadding,
        topExtra = if (embedded) 4.dp else 8.dp,
        bottomExtra = 16.dp,
    )
    val activeSection = forcedSection ?: section

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = screenPadding,
    ) {
        if (!embedded) {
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
        }

        if (isLoading) {
            item(key = "dues_loading", contentType = "loading") {
                PitakaLoadingState("Loading bills & utang…")
            }
            return@LazyColumn
        }

        if (activeSection == BillsUtangSection.TIMELINE) {
            item(key = "timeline_forecast_hero", contentType = "hero") {
                val paydayDateLabel = remember(paydayForecast.nextPaydayEpochDay) {
                    LocalDate.ofEpochDay(paydayForecast.nextPaydayEpochDay).format(MonthDayFormatter)
                }
                val totalCommittedBeforePayday = (
                    paydayForecast.billsDueBeforePaydayCentavos +
                        paydayForecast.iOweDueBeforePaydayCentavos
                    ).coerceAtLeast(0L)
                val everydayPositive = paydayForecast.everydayBalanceCentavos.coerceAtLeast(0L)
                val runwayDenominator = maxOf(everydayPositive, totalCommittedBeforePayday, 1L)
                val committedFraction = (totalCommittedBeforePayday.toFloat() / runwayDenominator.toFloat()).coerceIn(0f, 1f)
                val remainingBeforePayday = (everydayPositive - totalCommittedBeforePayday).coerceAtLeast(0L)
                val remainingFraction = (remainingBeforePayday.toFloat() / runwayDenominator.toFloat()).coerceIn(0f, 1f)
                val isShortfall = paydayForecast.projectedLeftBeforePaydayCentavos < 0L
                val committedColor = if (isShortfall) extended.negative else extended.warning
                val remainingColor = extended.positive
                val trackColor = extended.control

                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = extended.fill,
                    border = BorderStroke(1.dp, extended.divider),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Projected before $paydayDateLabel ${paydayForecast.nextPaydayTitle.lowercase(Locale.US)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            RollingPesoText(
                                text = Money.formatPhp(paydayForecast.projectedLeftBeforePaydayCentavos),
                                style = PitakaAmountStyles.hero,
                                color = if (isShortfall) {
                                    extended.negative
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                reducedMotion = reducedMotion,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            if (everydayPositive > 0L || totalCommittedBeforePayday > 0L) {
                                val runwayDescription = buildString {
                                    append("Cash runway: Everyday wallets ")
                                    append(Money.formatPhp(paydayForecast.everydayBalanceCentavos))
                                    if (totalCommittedBeforePayday > 0L) {
                                        append(", upcoming dues ")
                                        append(Money.formatPhp(totalCommittedBeforePayday))
                                    }
                                    append(", projected left ")
                                    append(Money.formatPhp(paydayForecast.projectedLeftBeforePaydayCentavos))
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(MaterialTheme.shapes.extraSmall)
                                        .semantics { contentDescription = runwayDescription }
                                        .drawBehind {
                                            val radius = CornerRadius(size.height / 2f, size.height / 2f)
                                            drawRoundRect(color = trackColor, cornerRadius = radius)
                                            val gapPx = if (committedFraction > 0f && remainingFraction > 0f) 2.dp.toPx() else 0f
                                            val usableW = (size.width - gapPx).coerceAtLeast(1f)
                                            val committedW = usableW * committedFraction
                                            val remainingW = usableW * remainingFraction
                                            if (committedW > 0.5f) {
                                                drawRoundRect(
                                                    color = committedColor,
                                                    topLeft = Offset.Zero,
                                                    size = Size(committedW, size.height),
                                                    cornerRadius = radius,
                                                )
                                            }
                                            if (remainingW > 0.5f) {
                                                drawRoundRect(
                                                    color = remainingColor,
                                                    topLeft = Offset(committedW + gapPx, 0f),
                                                    size = Size(remainingW, size.height),
                                                    cornerRadius = radius,
                                                )
                                            }
                                        },
                                )
                            }
                        }
                        PitakaDivider()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(extended.control.copy(alpha = 0.45f))
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            LabelValueRow(
                                label = "Everyday wallets",
                                value = Money.formatPhp(paydayForecast.everydayBalanceCentavos),
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                valueColor = MaterialTheme.colorScheme.onSurface,
                            )
                            if (paydayForecast.billsDueBeforePaydayCentavos > 0L) {
                                LabelValueRow(
                                    label = "Bills due before $paydayDateLabel",
                                    value = Money.formatPhp(-paydayForecast.billsDueBeforePaydayCentavos),
                                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    valueColor = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            if (paydayForecast.iOweDueBeforePaydayCentavos > 0L) {
                                LabelValueRow(
                                    label = "Utang due before $paydayDateLabel",
                                    value = Money.formatPhp(-paydayForecast.iOweDueBeforePaydayCentavos),
                                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    valueColor = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            if (paydayForecast.expectedIncomeOnPaydayCentavos > 0L) {
                                LabelValueRow(
                                    label = "Expected on $paydayDateLabel",
                                    value = Money.formatPhp(paydayForecast.expectedIncomeOnPaydayCentavos, showSign = true),
                                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    valueColor = extended.positive,
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                val scheduleButtonBox: @Composable () -> Unit = {
                    Box {
                        FilledTonalButton(
                            onClick = { showScheduleMenu = true },
                            shape = MaterialTheme.shapes.small,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Schedule",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                            )
                        }
                        DropdownMenu(
                            expanded = showScheduleMenu,
                            onDismissRequest = { showScheduleMenu = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("Add bill") },
                                onClick = {
                                    showScheduleMenu = false
                                    showCreateBillSheet = true
                                },
                            )
                            if (incomeCategories.isNotEmpty()) {
                                DropdownMenuItem(
                                    text = { Text("Add planned income") },
                                    onClick = {
                                        showScheduleMenu = false
                                        showCreateIncomeSheet = true
                                    },
                                )
                            }
                            if (onOpenAddRoutine != null) {
                                DropdownMenuItem(
                                    text = { Text("Add routine") },
                                    onClick = {
                                        showScheduleMenu = false
                                        onOpenAddRoutine()
                                    },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Add utang") },
                                onClick = {
                                    showScheduleMenu = false
                                    prefilledPersonName = ""
                                    showAddUtangSheet = true
                                },
                            )
                        }
                    }
                }
                if (largeFont) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        scheduleButtonBox()
                        if (timelineItems.isNotEmpty()) {
                            Text(
                                text = if (timelineItems.size == 1) "1 upcoming item" else "${timelineItems.size} upcoming items",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        scheduleButtonBox()
                        if (timelineItems.isNotEmpty()) {
                            Text(
                                text = if (timelineItems.size == 1) "1 upcoming item" else "${timelineItems.size} upcoming items",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.End,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            if (timelineItems.isEmpty()) {
                item(key = "timeline_empty", contentType = "empty") {
                    Spacer(modifier = Modifier.height(12.dp))
                    EmptyState(
                        title = "Timeline is clear",
                        body = "Add a recurring bill, planned payday income, or dated utang to preview what's coming.",
                        icon = Icons.Rounded.CalendarToday,
                        actionLabel = "Add bill",
                        onAction = { showCreateBillSheet = true },
                    )
                }
            } else {
                itemsIndexed(
                    items = timelineItems,
                    key = { _, entry -> entry.key },
                    contentType = { _, entry ->
                        when (entry) {
                            is DuesTimelineItem.Bill -> "timeline_rail_row"
                            is DuesTimelineItem.Utang -> "timeline_utang_row"
                        }
                    },
                ) { index, entry ->
                    when (entry) {
                        is DuesTimelineItem.Bill -> TimelineRailRow(
                            item = entry.item,
                            todayEpochDay = todayEpochDay,
                            showConnectorBelow = index < timelineItems.lastIndex,
                            largeFont = largeFont,
                            onPay = { payingBillOccurrenceId = entry.item.occurrence.id },
                            onSkip = { pendingSkipBillOccurrenceId = entry.item.occurrence.id },
                            onEdit = { editingBillOccurrenceId = entry.item.occurrence.id },
                        )

                        is DuesTimelineItem.Utang -> TimelineUtangRailRow(
                            debt = entry.debt,
                            todayEpochDay = todayEpochDay,
                            showConnectorBelow = index < timelineItems.lastIndex,
                            largeFont = largeFont,
                            onRecordPayment = { payingDebtId = entry.debt.debt.id },
                            onInspectPerson = {
                                selectedPersonId = entry.debt.debt.personId
                                selectedPersonDirectionName = entry.debt.debt.direction.name
                            },
                        )
                    }
                }

                item(key = "timeline_payday_banner", contentType = "payday_banner") {
                    val daysLeft = (paydayForecast.nextPaydayEpochDay - todayEpochDay).coerceAtLeast(0L)
                    val paydayLabel = remember(paydayForecast.nextPaydayEpochDay) {
                        LocalDate.ofEpochDay(paydayForecast.nextPaydayEpochDay).format(MonthDayFormatter)
                    }
                    val countdownText = when (daysLeft) {
                        0L -> "Today ($paydayLabel)"
                        1L -> "1 day to $paydayLabel"
                        else -> "$daysLeft days to $paydayLabel"
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, extended.divider),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (largeFont) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "Days until ${paydayForecast.nextPaydayTitle.lowercase(Locale.US)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = countdownText,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                if (paydayForecast.expectedIncomeOnPaydayCentavos > 0L) {
                                    Text(
                                        text = Money.formatPhp(paydayForecast.expectedIncomeOnPaydayCentavos, showSign = true),
                                        style = PitakaAmountStyles.row,
                                        color = extended.positive,
                                    )
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = "Days until ${paydayForecast.nextPaydayTitle.lowercase(Locale.US)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = countdownText,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (paydayForecast.expectedIncomeOnPaydayCentavos > 0L) {
                                    Text(
                                        text = Money.formatPhp(paydayForecast.expectedIncomeOnPaydayCentavos, showSign = true),
                                        style = PitakaAmountStyles.row,
                                        color = extended.positive,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else if (activeSection == BillsUtangSection.BILLS) {
            if (overdueBills.isEmpty() && upcomingBills.isEmpty() && paidBills.isEmpty()) {
                item(key = "bills_empty", contentType = "empty") {
                    Spacer(modifier = Modifier.height(16.dp))
                    EmptyState(
                        title = "No bills yet",
                        body = "Track recurring or one-time bills so due dates don't sneak up.",
                        icon = billIcon(),
                        actionLabel = "Add bill",
                        onAction = { showCreateBillSheet = true },
                    )
                }
            } else {
                item(key = "bills_hero", contentType = "hero") {
                    val dashColor = extended.divider
                    Spacer(modifier = Modifier.height(14.dp))
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = extended.fill,
                        border = BorderStroke(1.dp, extended.divider),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 18.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "Unpaid bills",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                RollingPesoText(
                                    text = Money.formatPhp(unpaidBillsTotal),
                                    style = PitakaAmountStyles.hero,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    reducedMotion = reducedMotion,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                if (overdueBillsTotal > 0L) {
                                    Text(
                                        text = "Includes ${Money.formatPhp(overdueBillsTotal)} overdue",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = extended.negative,
                                        modifier = Modifier
                                            .clip(MaterialTheme.shapes.extraSmall)
                                            .background(extended.negativeContainer)
                                            .padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                            }
                            DashedPerforationRule(color = dashColor)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 14.dp),
                            ) {
                                PrimaryButton(
                                    text = "Add bill",
                                    onClick = { showCreateBillSheet = true },
                                )
                            }
                        }
                    }
                }

                if (overdueBills.isNotEmpty()) {
                    item(key = "overdue_header", contentType = "section_header") {
                        Spacer(modifier = Modifier.height(14.dp))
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
                            onPay = { payingBillOccurrenceId = item.occurrence.id },
                            onSkip = { pendingSkipBillOccurrenceId = item.occurrence.id },
                            onEdit = { editingBillOccurrenceId = item.occurrence.id },
                        )
                        if (index < overdueBills.lastIndex) {
                            Spacer(modifier = Modifier.height(10.dp))
                        }
                    }
                }

                if (upcomingBills.isNotEmpty()) {
                    item(key = "upcoming_header", contentType = "section_header") {
                        Spacer(modifier = Modifier.height(14.dp))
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
                            onPay = { payingBillOccurrenceId = item.occurrence.id },
                            onSkip = { pendingSkipBillOccurrenceId = item.occurrence.id },
                            onEdit = { editingBillOccurrenceId = item.occurrence.id },
                        )
                        if (index < upcomingBills.lastIndex) {
                            Spacer(modifier = Modifier.height(10.dp))
                        }
                    }
                }

                if (paidBills.isNotEmpty()) {
                    item(key = "paid_toggle", contentType = "toggle") {
                        Spacer(modifier = Modifier.height(14.dp))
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
                                onClick = { editingBillOccurrenceId = item.occurrence.id },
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
                val ruleColor = extended.divider.copy(alpha = 0.55f)
                val marginRuleColor = extended.negative.copy(alpha = 0.24f)

                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = extended.resiboPaper,
                    border = BorderStroke(1.dp, extended.resiboBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        val inactiveTabContainer = utangTabContainerColor(
                            isSelected = false,
                            isDark = extended.isDark,
                            resiboPaper = extended.resiboPaper,
                            surfaceContainerLowest = MaterialTheme.colorScheme.surfaceContainerLowest,
                            control = extended.control,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(inactiveTabContainer)
                                .selectableGroup(),
                        ) {
                            listOf(
                                DebtDirection.I_OWE to "I owe",
                                DebtDirection.OWED_TO_ME to "Owed to me",
                            ).forEach { (dirOption, label) ->
                                val isSelected = debtDirection == dirOption
                                val tabInteraction = remember { MutableInteractionSource() }
                                val primaryColor = MaterialTheme.colorScheme.primary
                                val tabContainer = utangTabContainerColor(
                                    isSelected = isSelected,
                                    isDark = extended.isDark,
                                    resiboPaper = extended.resiboPaper,
                                    surfaceContainerLowest = MaterialTheme.colorScheme.surfaceContainerLowest,
                                    control = extended.control,
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .tactilePress(
                                            interactionSource = tabInteraction,
                                            pressedScale = 0.98f,
                                            reducedMotion = reducedMotion,
                                        )
                                        .background(tabContainer)
                                        .drawBehind {
                                            if (isSelected) {
                                                val indicatorPx = 3.dp.toPx()
                                                val y = size.height - indicatorPx / 2f
                                                drawLine(
                                                    color = primaryColor,
                                                    start = Offset(0f, y),
                                                    end = Offset(size.width, y),
                                                    strokeWidth = indicatorPx,
                                                )
                                            } else {
                                                val borderPx = 1.dp.toPx()
                                                val y = size.height - borderPx / 2f
                                                drawLine(
                                                    color = extended.resiboBorder,
                                                    start = Offset(0f, y),
                                                    end = Offset(size.width, y),
                                                    strokeWidth = borderPx,
                                                )
                                            }
                                        }
                                        .selectable(
                                            selected = isSelected,
                                            interactionSource = tabInteraction,
                                            indication = androidx.compose.material3.ripple(),
                                            role = Role.Tab,
                                            onClick = {
                                                if (!isSelected) {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    debtDirection = dirOption
                                                }
                                            },
                                        )
                                        .padding(horizontal = 12.dp, vertical = 12.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .drawBehind {
                                    val marginX = 16.dp.toPx()
                                    drawLine(
                                        color = marginRuleColor,
                                        start = Offset(marginX, 0f),
                                        end = Offset(marginX, size.height),
                                        strokeWidth = 1.dp.toPx(),
                                    )
                                    val step = 28.dp.toPx()
                                    var y = step
                                    while (y < size.height - 10.dp.toPx()) {
                                        drawLine(
                                            color = ruleColor,
                                            start = Offset(0f, y),
                                            end = Offset(size.width, y),
                                            strokeWidth = 0.75.dp.toPx(),
                                        )
                                        y += step
                                    }
                                }
                                .padding(start = 26.dp, end = 20.dp, top = 18.dp, bottom = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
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
                                        extended.resiboInk
                                    },
                                    reducedMotion = reducedMotion,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }

                            if (otherTotal > 0L) {
                                PitakaDivider()
                                LabelValueRow(
                                    label = otherLabel,
                                    value = Money.formatPhp(otherTotal),
                                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    valueColor = if (debtDirection == DebtDirection.I_OWE) {
                                        extended.positive
                                    } else {
                                        extended.resiboInk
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
                    }
                }
            }

            val hasAnyInDirection =
                openWithDateGroups.isNotEmpty() || openNoDateGroups.isNotEmpty() || settledGroups.isNotEmpty()

            if (!hasAnyInDirection) {
                item(key = "utang_empty", contentType = "empty") {
                    Spacer(modifier = Modifier.height(12.dp))
                    EmptyState(
                        title = if (debtDirection == DebtDirection.I_OWE) "Nothing owed" else "Nothing to collect",
                        body = "Log personal utang or store tabs and track partial repayments.",
                        icon = Icons.Rounded.Handshake,
                        actionLabel = "Add utang",
                        onAction = {
                            prefilledPersonName = ""
                            showAddUtangSheet = true
                        },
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
                            animateSettledSlam = group.debts.any { it.debt.id in justSettledDebtIds },
                            onClick = {
                                selectedPersonId = group.personId
                                selectedPersonDirectionName = group.direction.name
                            },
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
                            animateSettledSlam = group.debts.any { it.debt.id in justSettledDebtIds },
                            onClick = {
                                selectedPersonId = group.personId
                                selectedPersonDirectionName = group.direction.name
                            },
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
                                animateSettledSlam = group.debts.any { it.debt.id in justSettledDebtIds },
                                onClick = {
                                    selectedPersonId = group.personId
                                    selectedPersonDirectionName = group.direction.name
                                },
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
                val result = onCreateBill(title, amount, catId, walletId, recurrence, dueDay, remindDays)
                if (result.isSuccess) {
                    requestNotificationPermissionIfNeeded()
                }
                result
            },
            onSaveEdit = { _, _, _, _, _, _, _, _ -> Result.success(Unit) },
            onDelete = null,
        )
    }

    if (showCreateIncomeSheet && incomeCategories.isNotEmpty()) {
        BillEditorSheet(
            existing = null,
            wallets = wallets,
            expenseCategories = incomeCategories,
            defaultWalletId = defaultWalletId,
            todayEpochDay = todayEpochDay,
            isPlannedIncome = true,
            onDismiss = { showCreateIncomeSheet = false },
            onSaveNew = { title, amount, catId, walletId, recurrence, dueDay, remindDays ->
                val result = onCreatePlannedIncome(title, amount, catId, walletId, recurrence, dueDay, remindDays)
                if (result.isSuccess) {
                    requestNotificationPermissionIfNeeded()
                }
                result
            },
            onSaveEdit = { _, _, _, _, _, _, _, _ -> Result.success(Unit) },
            onDelete = null,
        )
    }

    editingBillItem?.let { editing ->
        val isIncomeRule = editing.rule.direction == PlannedFlowDirection.INCOME
        BillEditorSheet(
            existing = editing,
            wallets = wallets,
            expenseCategories = if (isIncomeRule && incomeCategories.isNotEmpty()) incomeCategories else expenseCategories,
            defaultWalletId = defaultWalletId,
            todayEpochDay = todayEpochDay,
            isPlannedIncome = isIncomeRule,
            onDismiss = { editingBillOccurrenceId = null },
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
            onDismiss = { payingBillOccurrenceId = null },
            onConfirmPay = { amountCentavos, walletId ->
                onPayBill(item.occurrence.id, amountCentavos, walletId)
            },
        )
    }

    pendingSkipBillItem?.let { item ->
        val isIncome = item.rule.direction == PlannedFlowDirection.INCOME
        AlertDialog(
            onDismissRequest = { if (!isSkippingBill) pendingSkipBillOccurrenceId = null },
            shape = MaterialTheme.shapes.large,
            title = {
                Text(
                    text = "Skip ${item.rule.title}?",
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        text = if (isIncome) {
                            "Skips this expected date without logging income."
                        } else {
                            "Skips this due date without logging a payment."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isSkippingBill,
                    onClick = { pendingSkipBillOccurrenceId = null },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Cancel")
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isSkippingBill,
                    onClick = {
                        isSkippingBill = true
                        scope.launch {
                            try {
                                val res = onSkipBill(item.occurrence.id)
                                if (res.isFailure) {
                                    onNotify(res.exceptionOrNull()?.message ?: "Could not skip schedule.")
                                }
                            } finally {
                                isSkippingBill = false
                                pendingSkipBillOccurrenceId = null
                            }
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Skip", color = MaterialTheme.colorScheme.primary)
                }
            },
        )
    }

    selectedPersonGroup?.let { group ->
        val resolvedDefaultWallet = wallets.firstOrNull { it.wallet.id == defaultWalletId }
            ?: wallets.firstOrNull()
        PersonUtangSheet(
            group = group,
            todayEpochDay = todayEpochDay,
            paymentsByDebtId = paymentsByDebtId,
            justSettledDebtIds = justSettledDebtIds,
            defaultWalletId = resolvedDefaultWallet?.wallet?.id,
            defaultWalletName = resolvedDefaultWallet?.wallet?.name,
            onDismiss = {
                selectedPersonId = null
                selectedPersonDirectionName = null
                justSettledDebtIds = emptySet()
            },
            onAddAnotherForPerson = {
                prefilledPersonName = group.personName
                debtDirection = group.direction
                showAddUtangSheet = true
            },
            onStartPayment = { debt -> payingDebtId = debt.debt.id },
            onQuickSettleFull = { debt, walletId ->
                val res = onRecordDebtPayment(debt.debt.id, debt.remainingCentavos, walletId, "BAYAD in full")
                if (res.isSuccess) {
                    justSettledDebtIds = justSettledDebtIds + debt.debt.id
                }
                res
            },
            onUpdateDueDate = onUpdateDebtDueDate,
            onUpdateNote = onUpdateDebtNote,
            onDeletePayment = onDeleteDebtPayment,
            onDeleteDebt = onDeleteDebt,
            onNotify = onNotify,
        )
    }

    // Compose child sheets strictly after PersonUtangSheet so they layer above it and close first on Back.
    if (showAddUtangSheet) {
        AddUtangSheet(
            initialDirection = debtDirection,
            initialPersonName = prefilledPersonName,
            people = people,
            wallets = wallets,
            defaultWalletId = defaultWalletId,
            todayEpochDay = todayEpochDay,
            onDismiss = { showAddUtangSheet = false },
            onSave = { person, dir, principal, dueEpochDay, note, updateWallet, walletId ->
                val result = onRecordDebt(person, dir, principal, dueEpochDay, note, updateWallet, walletId)
                if (result.isSuccess && dueEpochDay != null) {
                    requestNotificationPermissionIfNeeded()
                }
                result
            },
        )
    }

    payingDebtItem?.let { debt ->
        RecordDebtPaymentSheet(
            debt = debt,
            wallets = wallets,
            defaultWalletId = defaultWalletId,
            onDismiss = { payingDebtId = null },
            onConfirmPayment = { amount, walletId, note ->
                val res = onRecordDebtPayment(debt.debt.id, amount, walletId, note)
                if (res.isSuccess && amount >= debt.remainingCentavos) {
                    justSettledDebtIds = justSettledDebtIds + debt.debt.id
                }
                res
            },
        )
    }
}

@Composable
private fun DashedPerforationRule(
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Spacer(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .drawBehind {
                val dash = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))
                drawLine(
                    color = color,
                    start = Offset(0f, size.height / 2f),
                    end = Offset(size.width, size.height / 2f),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = dash,
                    cap = StrokeCap.Round,
                )
            },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimelineRailRow(
    item: BillOccurrenceItem,
    todayEpochDay: Long,
    showConnectorBelow: Boolean,
    largeFont: Boolean,
    onPay: () -> Unit,
    onSkip: () -> Unit,
    onEdit: () -> Unit,
) {
    val extended = PitakaThemeDefaults.colors
    val isIncome = item.rule.direction == PlannedFlowDirection.INCOME
    val diff = item.occurrence.dueEpochDay - todayEpochDay
    val isOverdue = !isIncome && diff < 0L
    val isToday = !isIncome && diff == 0L
    val date = remember(item.occurrence.dueEpochDay) { LocalDate.ofEpochDay(item.occurrence.dueEpochDay) }
    val monthShort = remember(date) { date.format(MonthShortFormatter) }
    val monthFull = remember(date) { date.format(MonthFullFormatter) }
    val dayNum = date.dayOfMonth.toString()
    val urgencyText = when {
        isOverdue -> formatDueBadge(item.occurrence.dueEpochDay, todayEpochDay)
        isToday -> "Due today"
        else -> null
    }
    val urgencyBg = if (isOverdue) extended.negativeContainer else extended.warningContainer
    val urgencyFg = if (isOverdue) extended.negative else extended.warning

    val amountText = if (isIncome) {
        Money.formatPhp(item.occurrence.expectedAmountCentavos, showSign = true)
    } else {
        Money.formatPhp(item.occurrence.expectedAmountCentavos)
    }
    val amountColor = when {
        isIncome -> extended.positive
        isOverdue -> extended.negative
        else -> MaterialTheme.colorScheme.onSurface
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .padding(top = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.widthIn(min = 48.dp),
        ) {
            Column(
                modifier = Modifier
                    .widthIn(min = 48.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(if (isIncome) extended.positiveContainer else extended.fill)
                    .semantics(mergeDescendants = true) {
                        contentDescription = "Due $monthFull $dayNum"
                    }
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = monthShort,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isIncome) extended.positive else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = dayNum,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isIncome) extended.positive else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
            }
            if (showConnectorBelow) {
                Box(
                    modifier = Modifier
                        .width(1.5.dp)
                        .weight(1f)
                        .padding(top = 4.dp)
                        .background(extended.divider),
                )
            }
        }

        Surface(
            onClick = onEdit,
            shape = MaterialTheme.shapes.medium,
            color = extended.fill,
            border = BorderStroke(1.dp, if (isOverdue) extended.negative.copy(alpha = 0.45f) else extended.divider),
            modifier = Modifier
                .weight(1f)
                .padding(bottom = 6.dp)
                .semantics { onClick(label = "Edit ${item.rule.title}", action = null) },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (largeFont) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                            overflow = TextOverflow.Ellipsis,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            itemVerticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (urgencyText != null) {
                                Text(
                                    text = urgencyText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = urgencyFg,
                                    modifier = Modifier
                                        .clip(MaterialTheme.shapes.extraSmall)
                                        .background(urgencyBg)
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                            Text(
                                text = item.categoryName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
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
                                if (urgencyText != null) {
                                    Text(
                                        text = urgencyText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = urgencyFg,
                                        modifier = Modifier
                                            .clip(MaterialTheme.shapes.extraSmall)
                                            .background(urgencyBg)
                                            .padding(horizontal = 8.dp, vertical = 2.dp),
                                    )
                                }
                                Text(
                                    text = item.categoryName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Text(
                            text = amountText,
                            style = PitakaAmountStyles.row,
                            color = amountColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = onPay,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(if (isIncome) "Receive" else "Pay", color = MaterialTheme.colorScheme.primary)
                    }
                    TextButton(
                        onClick = onSkip,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Skip", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimelineUtangRailRow(
    debt: DebtWithBalance,
    todayEpochDay: Long,
    showConnectorBelow: Boolean,
    largeFont: Boolean,
    onRecordPayment: () -> Unit,
    onInspectPerson: () -> Unit,
) {
    val extended = PitakaThemeDefaults.colors
    val dueDay = debt.debt.dueEpochDay ?: return
    val isOwedToMe = debt.debt.direction == DebtDirection.OWED_TO_ME
    val diff = dueDay - todayEpochDay
    val isOverdue = diff < 0L
    val isToday = diff == 0L
    val date = remember(dueDay) { LocalDate.ofEpochDay(dueDay) }
    val monthShort = remember(date) { date.format(MonthShortFormatter) }
    val monthFull = remember(date) { date.format(MonthFullFormatter) }
    val dayNum = date.dayOfMonth.toString()
    val urgencyText = when {
        isOverdue -> formatDueBadge(dueDay, todayEpochDay)
        isToday -> "Due today"
        else -> null
    }
    val urgencyBg = if (isOverdue) extended.negativeContainer else extended.warningContainer
    val urgencyFg = if (isOverdue) extended.negative else extended.warning
    val directionLabel = if (isOwedToMe) "Owed to me" else "I owe"
    val detailSubtitle = if (debt.debt.note.isNotBlank()) "$directionLabel, ${debt.debt.note}" else directionLabel

    val amountText = if (isOwedToMe) {
        Money.formatPhp(debt.remainingCentavos, showSign = true)
    } else {
        Money.formatPhp(debt.remainingCentavos)
    }
    val amountColor = when {
        isOwedToMe -> extended.positive
        isOverdue -> extended.negative
        else -> MaterialTheme.colorScheme.onSurface
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .padding(top = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.widthIn(min = 48.dp),
        ) {
            Column(
                modifier = Modifier
                    .widthIn(min = 48.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(if (isOwedToMe) extended.positiveContainer else extended.fill)
                    .semantics(mergeDescendants = true) {
                        contentDescription = "Due $monthFull $dayNum"
                    }
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = monthShort,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isOwedToMe) extended.positive else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = dayNum,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isOwedToMe) extended.positive else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
            }
            if (showConnectorBelow) {
                Box(
                    modifier = Modifier
                        .width(1.5.dp)
                        .weight(1f)
                        .padding(top = 4.dp)
                        .background(extended.divider),
                )
            }
        }

        Surface(
            onClick = onInspectPerson,
            shape = MaterialTheme.shapes.medium,
            color = extended.fill,
            border = BorderStroke(1.dp, if (isOverdue) extended.negative.copy(alpha = 0.45f) else extended.divider),
            modifier = Modifier
                .weight(1f)
                .padding(bottom = 6.dp)
                .semantics { onClick(label = "View ${debt.personName} utang", action = null) },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (largeFont) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = debt.personName,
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
                            overflow = TextOverflow.Ellipsis,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            itemVerticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (urgencyText != null) {
                                Text(
                                    text = urgencyText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = urgencyFg,
                                    modifier = Modifier
                                        .clip(MaterialTheme.shapes.extraSmall)
                                        .background(urgencyBg)
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                            Text(
                                text = detailSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = debt.personName,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (urgencyText != null) {
                                    Text(
                                        text = urgencyText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = urgencyFg,
                                        modifier = Modifier
                                            .clip(MaterialTheme.shapes.extraSmall)
                                            .background(urgencyBg)
                                            .padding(horizontal = 8.dp, vertical = 2.dp),
                                    )
                                }
                                Text(
                                    text = detailSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Text(
                            text = amountText,
                            style = PitakaAmountStyles.row,
                            color = amountColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = onRecordPayment,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(
                            text = if (isOwedToMe) "Collect" else "Pay",
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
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
    val isIncome = item.rule.direction == PlannedFlowDirection.INCOME
    val diff = item.occurrence.dueEpochDay - todayEpochDay
    val isOverdue = !isIncome && diff < 0L
    val isSoon = !isIncome && diff in 0L..2L
    val dueText = formatDueBadge(item.occurrence.dueEpochDay, todayEpochDay)
    val amountFormatted = Money.formatPhp(item.occurrence.expectedAmountCentavos)

    val tone = when {
        isIncome -> CategoryTone(extended.positive, extended.positiveContainer)
        isOverdue -> CategoryTone(extended.negative, extended.negativeContainer)
        isSoon -> CategoryTone(extended.warning, extended.warningContainer)
        else -> extended.categoryTone(0)
    }
    val subtitleColor = when {
        isIncome -> extended.positive
        isOverdue -> extended.negative
        isSoon -> extended.warning
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = extended.fill,
        border = BorderStroke(
            width = 1.dp,
            color = if (isOverdue) extended.negative.copy(alpha = 0.45f) else extended.divider,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            PitakaListRow(
                title = item.rule.title,
                subtitle = "$dueText, ${item.rule.recurrence.shortLabel().lowercase(Locale.US)} (${item.categoryName})",
                subtitleColor = subtitleColor,
                onClick = onEdit,
                onClickLabel = "Edit ${item.rule.title}",
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                leading = { ToneIcon(icon = billIcon(), tone = tone) },
                trailing = {
                    Text(
                        text = if (isIncome) {
                            Money.formatPhp(item.occurrence.expectedAmountCentavos, showSign = true)
                        } else {
                            amountFormatted
                        },
                        style = PitakaAmountStyles.row,
                        color = when {
                            isIncome -> extended.positive
                            isOverdue -> extended.negative
                            else -> MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )

            DashedPerforationRule(
                color = extended.divider,
                modifier = Modifier.padding(horizontal = 14.dp),
            )

            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalButton(
                    onClick = onPay,
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = if (isIncome) extended.positiveContainer else MaterialTheme.colorScheme.primaryContainer,
                        contentColor = if (isIncome) extended.positive else MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(
                        text = if (isIncome) "Receive $amountFormatted" else "Pay $amountFormatted",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                TextButton(
                    onClick = onSkip,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Skip", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
internal fun PaidBillRow(
    item: BillOccurrenceItem,
    onClick: () -> Unit,
) {
    val extended = PitakaThemeDefaults.colors
    val isIncome = item.rule.direction == PlannedFlowDirection.INCOME
    val paidAmount = item.occurrence.paidAmountCentavos ?: item.occurrence.expectedAmountCentavos
    val paidDateLabel = item.occurrence.paidAtMillis?.let { formatShortDate(it) }
    val statusLine = if (isIncome) {
        if (paidDateLabel != null) "Received $paidDateLabel, ${item.categoryName}" else "Received, ${item.categoryName}"
    } else {
        if (paidDateLabel != null) "Paid $paidDateLabel, ${item.categoryName}" else "Paid, ${item.categoryName}"
    }

    PitakaListRow(
        title = item.rule.title,
        subtitle = statusLine,
        onClick = onClick,
        onClickLabel = "Edit ${item.rule.title}",
        leading = {
            ToneIcon(
                icon = billIcon(),
                tone = CategoryTone(extended.positive, extended.positiveContainer),
            )
        },
        trailing = {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (isIncome) Money.formatPhp(paidAmount, showSign = true) else Money.formatPhp(paidAmount),
                    style = PitakaAmountStyles.row,
                    color = if (isIncome) extended.positive else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (isIncome) {
                    Surface(
                        shape = MaterialTheme.shapes.extraSmall,
                        color = extended.positiveContainer,
                        border = BorderStroke(1.dp, extended.positive.copy(alpha = 0.35f)),
                        modifier = Modifier.clearAndSetSemantics { contentDescription = "Received" },
                    ) {
                        Text(
                            text = "Received",
                            style = MaterialTheme.typography.labelSmall,
                            color = extended.positive,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                } else {
                    PaidLabel()
                }
            }
        },
    )
}

internal fun utangTabContainerColor(
    isSelected: Boolean,
    isDark: Boolean,
    resiboPaper: Color,
    surfaceContainerLowest: Color,
    control: Color,
): Color = when {
    isSelected -> resiboPaper
    isDark -> surfaceContainerLowest
    else -> control
}

@Composable
internal fun UtangGroupRow(
    group: PersonUtangGroup,
    todayEpochDay: Long,
    animateSettledSlam: Boolean,
    onClick: () -> Unit,
) {
    val extended = PitakaThemeDefaults.colors
    val openCount = group.debts.count { it.remainingCentavos > 0L }
    val earliestDue = group.earliestOpenDueEpochDay
    val diff = earliestDue?.let { it - todayEpochDay }
    val openNotes = group.debts
        .asSequence()
        .filter { it.remainingCentavos > 0L }
        .map { it.debt.note.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
        .toList()
    val dueStatus = when {
        earliestDue != null -> {
            val due = formatDueBadge(earliestDue, todayEpochDay)
            if (openCount > 1) "$due ($openCount items)" else due
        }
        else -> if (openCount > 1) "No due date ($openCount items)" else "No due date"
    }

    val subtitle = when {
        group.allSettled -> "Paid ${Money.formatPhp(group.totalPrincipalCentavos)}"
        openNotes.isEmpty() -> dueStatus
        openNotes.size == 1 -> "${openNotes.first()}, $dueStatus"
        else -> "${openNotes.first()} (+${openNotes.size - 1}), $dueStatus"
    }
    val subtitleColor = when {
        group.allSettled -> MaterialTheme.colorScheme.onSurfaceVariant
        diff != null && diff < 0L -> extended.negative
        diff != null && diff <= 2L -> extended.warning
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    if (group.allSettled && animateSettledSlam) {
        val initial = group.personName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
        val personTone = extended.categoryToneFor(group.personName)
        PitakaListRow(
            title = group.personName,
            subtitle = subtitle,
            subtitleColor = subtitleColor,
            onClick = onClick,
            onClickLabel = "Open ${group.personName} utang",
            leading = {
                Surface(
                    modifier = Modifier
                        .sizeIn(minWidth = 40.dp, minHeight = 40.dp)
                        .clearAndSetSemantics { testTag = "utang_settled_avatar" },
                    shape = CircleShape,
                    color = personTone.container,
                    border = BorderStroke(1.dp, personTone.content.copy(alpha = 0.24f)),
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = initial,
                            style = MaterialTheme.typography.titleSmall,
                            color = personTone.content,
                            maxLines = 1,
                        )
                    }
                }
            },
            trailing = {
                BayadStamp(compact = true, animateSlam = true)
            },
        )
    } else {
        DebtPersonRow(
            leftTitle = group.personName,
            leftSubtitle = subtitle,
            rightAmount = Money.formatPhp(group.totalRemainingCentavos),
            isSettled = group.allSettled,
            subtitleColor = subtitleColor,
            onClick = onClick,
        )
    }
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
            .clickable(
                role = Role.Button,
                onClickLabel = if (expanded) "Collapse $title" else "Expand $title",
                onClick = onToggle,
            )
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
        diff < 0L -> {
            val days = -diff
            if (days == 1L) "1 day overdue" else "$days days overdue"
        }
        diff == 0L -> "Due today"
        diff == 1L -> "Due tomorrow"
        diff <= 7L -> "Due in $diff days"
        else -> {
            val date = LocalDate.ofEpochDay(dueEpochDay)
            "Due ${date.format(MonthDayFormatter)}"
        }
    }
}

internal fun formatShortDate(epochMillis: Long): String {
    val date = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).toLocalDate()
    return date.format(MonthDayFormatter)
}

internal fun centavosToPlainInput(centavos: Long): String {
    val safe = centavos.coerceAtLeast(0L)
    val pesos = safe / 100L
    val cents = safe % 100L
    return if (cents == 0L) pesos.toString() else String.format(Locale.US, "%d.%02d", pesos, cents)
}
