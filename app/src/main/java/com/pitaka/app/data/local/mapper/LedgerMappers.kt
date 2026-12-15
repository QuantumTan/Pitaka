package com.pitaka.app.data.local.mapper

import com.pitaka.app.data.local.dao.HistoryTransactionRow
import com.pitaka.app.data.local.dao.RecentTransactionRow
import com.pitaka.app.data.local.entity.BillOccurrenceEntity
import com.pitaka.app.data.local.entity.BillRuleEntity
import com.pitaka.app.data.local.entity.CategoryEntity
import com.pitaka.app.data.local.entity.DebtEntity
import com.pitaka.app.data.local.entity.DebtPaymentEntity
import com.pitaka.app.data.local.entity.PersonEntity
import com.pitaka.app.data.local.entity.SavingsGoalAllocationEntity
import com.pitaka.app.data.local.entity.SavingsGoalEntity
import com.pitaka.app.data.local.entity.TransactionEntity
import com.pitaka.app.data.local.entity.WalletEntity
import com.pitaka.app.domain.model.BillOccurrence
import com.pitaka.app.domain.model.BillRule
import com.pitaka.app.domain.model.Category
import com.pitaka.app.domain.model.Debt
import com.pitaka.app.domain.model.DebtPayment
import com.pitaka.app.domain.model.Person
import com.pitaka.app.domain.model.RecentTransaction
import com.pitaka.app.domain.model.SavingsGoal
import com.pitaka.app.domain.model.SavingsGoalAllocation
import com.pitaka.app.domain.model.TransactionRecord
import com.pitaka.app.domain.model.Wallet
import com.pitaka.app.domain.model.WalletCashFlowPoint

fun WalletEntity.toDomain(): Wallet = Wallet(
    id = id,
    name = name,
    kind = kind,
    openingBalanceCentavos = openingBalanceCentavos,
    isArchived = isArchived,
    sortOrder = sortOrder,
)

fun CategoryEntity.toDomain(): Category = Category(
    id = id,
    name = name,
    direction = direction,
    iconKey = iconKey,
    isSystem = isSystem,
    sortOrder = sortOrder,
)

fun SavingsGoalEntity.toDomain(): SavingsGoal = SavingsGoal(
    id = id,
    walletId = walletId,
    name = name,
    targetCentavos = targetCentavos,
    deadlineEpochDay = deadlineEpochDay,
    isArchived = isArchived,
    sortOrder = sortOrder,
)

fun SavingsGoalAllocationEntity.toDomain(): SavingsGoalAllocation = SavingsGoalAllocation(
    id = id,
    goalId = goalId,
    amountCentavos = amountCentavos,
    direction = direction,
    linkedTransferGroupId = linkedTransferGroupId,
    note = note,
    occurredAtMillis = occurredAtMillis,
)

fun BillRuleEntity.toDomain(): BillRule = BillRule(
    id = id,
    title = title,
    defaultAmountCentavos = defaultAmountCentavos,
    categoryId = categoryId,
    defaultWalletId = defaultWalletId,
    recurrence = recurrence,
    dayOfMonth = dayOfMonth,
    secondDayOfMonth = secondDayOfMonth,
    remindDaysBefore = remindDaysBefore,
    isActive = isActive,
)

fun BillOccurrenceEntity.toDomain(): BillOccurrence = BillOccurrence(
    id = id,
    billRuleId = billRuleId,
    dueEpochDay = dueEpochDay,
    expectedAmountCentavos = expectedAmountCentavos,
    status = status,
    paidAmountCentavos = paidAmountCentavos,
    paidAtMillis = paidAtMillis,
)

fun PersonEntity.toDomain(): Person = Person(
    id = id,
    name = name,
    normalizedName = normalizedName,
    note = note,
)

fun DebtEntity.toDomain(): Debt = Debt(
    id = id,
    personId = personId,
    direction = direction,
    principalCentavos = principalCentavos,
    dueEpochDay = dueEpochDay,
    originTransactionId = originTransactionId,
    note = note,
    status = status,
    createdAtMillis = createdAtMillis,
)

fun DebtPaymentEntity.toDomain(): DebtPayment = DebtPayment(
    id = id,
    debtId = debtId,
    amountCentavos = amountCentavos,
    paidAtMillis = paidAtMillis,
    note = note,
)

fun RecentTransactionRow.toDomain(): RecentTransaction = RecentTransaction(
    id = id,
    type = type,
    amountCentavos = amountCentavos,
    walletId = walletId,
    walletName = walletName,
    categoryName = categoryName,
    transferGroupId = transferGroupId,
    note = note,
    occurredAtMillis = occurredAtMillis,
)

fun HistoryTransactionRow.toDomain(): TransactionRecord = TransactionRecord(
    id = id,
    type = type,
    amountCentavos = amountCentavos,
    walletId = walletId,
    walletName = walletName,
    categoryId = categoryId,
    categoryName = categoryName,
    transferGroupId = transferGroupId,
    billOccurrenceId = billOccurrenceId,
    debtPaymentId = debtPaymentId,
    note = note,
    occurredAtMillis = occurredAtMillis,
    createdAtMillis = createdAtMillis,
)

fun TransactionEntity.toCashFlowPoint(): WalletCashFlowPoint = WalletCashFlowPoint(
    type = type,
    amountCentavos = amountCentavos,
    occurredAtMillis = occurredAtMillis,
)
