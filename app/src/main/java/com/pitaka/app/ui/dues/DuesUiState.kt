package com.pitaka.app.ui.dues

import com.pitaka.app.domain.calculator.PaydayForecastCalculator
import com.pitaka.app.domain.model.BillOccurrenceItem
import com.pitaka.app.domain.model.BillOccurrenceStatus
import com.pitaka.app.domain.model.Category
import com.pitaka.app.domain.model.DebtDirection
import com.pitaka.app.domain.model.DebtPayment
import com.pitaka.app.domain.model.DebtWithBalance
import com.pitaka.app.domain.model.PaydayForecast
import com.pitaka.app.domain.model.Person
import com.pitaka.app.domain.model.PersonUtangGroup
import com.pitaka.app.domain.model.PlannedFlowDirection
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.domain.model.WalletWithBalance
import com.pitaka.app.ui.quickadd.resolveDefaultWalletId
import java.util.Locale

sealed interface DuesTimelineItem {
    val dueEpochDay: Long
    val key: String

    data class Bill(val item: BillOccurrenceItem) : DuesTimelineItem {
        override val dueEpochDay: Long get() = item.occurrence.dueEpochDay
        override val key: String get() = "tl_bill_${item.occurrence.id}"
    }

    data class Utang(val debt: DebtWithBalance) : DuesTimelineItem {
        override val dueEpochDay: Long get() = debt.debt.dueEpochDay ?: Long.MAX_VALUE
        override val key: String get() = "tl_utang_${debt.debt.id}"
    }
}

data class DuesUtangDirectionGroups(
    val openWithDate: List<PersonUtangGroup> = emptyList(),
    val openNoDate: List<PersonUtangGroup> = emptyList(),
    val settled: List<PersonUtangGroup> = emptyList(),
)

data class DuesDerivedSnapshot(
    val todayEpochDay: Long,
    val unpaidBills: List<BillOccurrenceItem>,
    val plannedIncomeOccurrences: List<BillOccurrenceItem>,
    val overdueBills: List<BillOccurrenceItem>,
    val upcomingBills: List<BillOccurrenceItem>,
    val paidBills: List<BillOccurrenceItem>,
    val unpaidBillsTotal: Long,
    val overdueBillsTotal: Long,
    val iOweTotal: Long,
    val owedToMeTotal: Long,
    val paydayForecast: PaydayForecast,
    val timelineItems: List<DuesTimelineItem>,
    val iOweGroups: DuesUtangDirectionGroups,
    val owedToMeGroups: DuesUtangDirectionGroups,
) {
    fun groupsFor(direction: DebtDirection): DuesUtangDirectionGroups = when (direction) {
        DebtDirection.I_OWE -> iOweGroups
        DebtDirection.OWED_TO_ME -> owedToMeGroups
    }
}

internal fun computeDuesDerivedSnapshot(
    billOccurrences: List<BillOccurrenceItem>,
    debts: List<DebtWithBalance>,
    wallets: List<WalletWithBalance>,
    todayEpochDay: Long,
): DuesDerivedSnapshot {
    val unpaidBills = ArrayList<BillOccurrenceItem>()
    val plannedIncomeOccurrences = ArrayList<BillOccurrenceItem>()
    val paidBills = ArrayList<BillOccurrenceItem>()
    var unpaidBillsTotal = 0L

    for (item in billOccurrences) {
        val status = item.occurrence.status
        val direction = item.rule.direction
        if (status == BillOccurrenceStatus.UNPAID) {
            if (direction == PlannedFlowDirection.EXPENSE) {
                unpaidBills.add(item)
                unpaidBillsTotal += item.occurrence.expectedAmountCentavos
            } else {
                plannedIncomeOccurrences.add(item)
            }
        } else if (status == BillOccurrenceStatus.PAID && direction == PlannedFlowDirection.EXPENSE) {
            paidBills.add(item)
        }
    }

    plannedIncomeOccurrences.sortBy { it.occurrence.dueEpochDay }
    paidBills.sortByDescending { it.occurrence.paidAtMillis ?: 0L }

    val overdueBills = ArrayList<BillOccurrenceItem>()
    val upcomingBills = ArrayList<BillOccurrenceItem>()
    var overdueBillsTotal = 0L
    for (item in unpaidBills) {
        if (item.occurrence.dueEpochDay < todayEpochDay) {
            overdueBills.add(item)
            overdueBillsTotal += item.occurrence.expectedAmountCentavos
        } else {
            upcomingBills.add(item)
        }
    }
    overdueBills.sortBy { it.occurrence.dueEpochDay }
    upcomingBills.sortBy { it.occurrence.dueEpochDay }

    var everydayBalanceCentavos = 0L
    for (w in wallets) {
        if (
            !w.wallet.isArchived &&
            !w.wallet.excludeFromTotal &&
            w.wallet.kind != WalletKind.SAVINGS &&
            w.wallet.kind != WalletKind.CREDIT_CARD
        ) {
            everydayBalanceCentavos += w.balanceCentavos
        }
    }

    val paydayForecast = PaydayForecastCalculator.compute(
        everydayBalanceCentavos = everydayBalanceCentavos,
        bills = billOccurrences,
        debts = debts,
        todayEpochDay = todayEpochDay,
    )

    var iOweTotal = 0L
    var owedToMeTotal = 0L
    for (d in debts) {
        when (d.debt.direction) {
            DebtDirection.I_OWE -> iOweTotal += d.remainingCentavos
            DebtDirection.OWED_TO_ME -> owedToMeTotal += d.remainingCentavos
        }
    }

    val timelineItems = ArrayList<DuesTimelineItem>(unpaidBills.size + plannedIncomeOccurrences.size + debts.size)
    for (b in unpaidBills) timelineItems.add(DuesTimelineItem.Bill(b))
    for (inc in plannedIncomeOccurrences) timelineItems.add(DuesTimelineItem.Bill(inc))
    for (d in debts) {
        if (d.remainingCentavos > 0L && d.debt.dueEpochDay != null) {
            timelineItems.add(DuesTimelineItem.Utang(d))
        }
    }
    timelineItems.sortBy { it.dueEpochDay }

    fun buildGroups(direction: DebtDirection): DuesUtangDirectionGroups {
        val grouped = debts
            .filter { it.debt.direction == direction }
            .groupBy { it.debt.personId }
            .map { (personId, personDebts) ->
                PersonUtangGroup(
                    personId = personId,
                    personName = personDebts.first().personName,
                    direction = direction,
                    debts = personDebts,
                )
            }
        val openWithDate = grouped
            .filter { !it.allSettled && it.earliestOpenDueEpochDay != null }
            .sortedBy { it.earliestOpenDueEpochDay }
        val openNoDate = grouped
            .filter { !it.allSettled && it.earliestOpenDueEpochDay == null }
            .sortedBy { it.personName.lowercase(Locale.US) }
        val settled = grouped
            .filter { it.allSettled }
            .sortedBy { it.personName.lowercase(Locale.US) }
        return DuesUtangDirectionGroups(
            openWithDate = openWithDate,
            openNoDate = openNoDate,
            settled = settled,
        )
    }

    return DuesDerivedSnapshot(
        todayEpochDay = todayEpochDay,
        unpaidBills = unpaidBills,
        plannedIncomeOccurrences = plannedIncomeOccurrences,
        overdueBills = overdueBills,
        upcomingBills = upcomingBills,
        paidBills = paidBills,
        unpaidBillsTotal = unpaidBillsTotal,
        overdueBillsTotal = overdueBillsTotal,
        iOweTotal = iOweTotal,
        owedToMeTotal = owedToMeTotal,
        paydayForecast = paydayForecast,
        timelineItems = timelineItems,
        iOweGroups = buildGroups(DebtDirection.I_OWE),
        owedToMeGroups = buildGroups(DebtDirection.OWED_TO_ME),
    )
}

data class DuesUiState(
    val billOccurrences: List<BillOccurrenceItem> = emptyList(),
    val debts: List<DebtWithBalance> = emptyList(),
    val people: List<Person> = emptyList(),
    val wallets: List<WalletWithBalance> = emptyList(),
    val expenseCategories: List<Category> = emptyList(),
    val incomeCategories: List<Category> = emptyList(),
    val lastUsedWalletId: String? = null,
    val paymentsByDebtId: Map<String, List<DebtPayment>> = emptyMap(),
    val derived: DuesDerivedSnapshot? = null,
    val isLoading: Boolean = false,
) {
    val defaultWalletId: String?
        get() = resolveDefaultWalletId(wallets, lastUsedWalletId)
}
