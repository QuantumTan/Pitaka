package com.pitaka.app.data.local.model

import androidx.room.TypeConverter
import com.pitaka.app.domain.model.BillOccurrenceStatus
import com.pitaka.app.domain.model.BillRecurrence
import com.pitaka.app.domain.model.BudgetPeriod
import com.pitaka.app.domain.model.CategoryDirection
import com.pitaka.app.domain.model.DebtDirection
import com.pitaka.app.domain.model.DebtStatus
import com.pitaka.app.domain.model.GoalAllocationDirection
import com.pitaka.app.domain.model.PlannedFlowDirection
import com.pitaka.app.domain.model.RoutineOccurrenceStatus
import com.pitaka.app.domain.model.TransactionType
import com.pitaka.app.domain.model.WalletKind

class LedgerTypeConverters {
    @TypeConverter
    fun fromWalletKind(value: WalletKind): String = value.name

    @TypeConverter
    fun toWalletKind(value: String): WalletKind = WalletKind.valueOf(value)

    @TypeConverter
    fun fromCategoryDirection(value: CategoryDirection): String = value.name

    @TypeConverter
    fun toCategoryDirection(value: String): CategoryDirection = CategoryDirection.valueOf(value)

    @TypeConverter
    fun fromTransactionType(value: TransactionType): String = value.name

    @TypeConverter
    fun toTransactionType(value: String): TransactionType = TransactionType.valueOf(value)

    @TypeConverter
    fun fromBillRecurrence(value: BillRecurrence): String = value.name

    @TypeConverter
    fun toBillRecurrence(value: String): BillRecurrence = BillRecurrence.valueOf(value)

    @TypeConverter
    fun fromBillOccurrenceStatus(value: BillOccurrenceStatus): String = value.name

    @TypeConverter
    fun toBillOccurrenceStatus(value: String): BillOccurrenceStatus = BillOccurrenceStatus.valueOf(value)

    @TypeConverter
    fun fromDebtDirection(value: DebtDirection): String = value.name

    @TypeConverter
    fun toDebtDirection(value: String): DebtDirection = DebtDirection.valueOf(value)

    @TypeConverter
    fun fromDebtStatus(value: DebtStatus): String = value.name

    @TypeConverter
    fun toDebtStatus(value: String): DebtStatus = DebtStatus.valueOf(value)

    @TypeConverter
    fun fromGoalAllocationDirection(value: GoalAllocationDirection): String = value.name

    @TypeConverter
    fun toGoalAllocationDirection(value: String): GoalAllocationDirection =
        GoalAllocationDirection.valueOf(value)

    @TypeConverter
    fun fromPlannedFlowDirection(value: PlannedFlowDirection): String = value.name

    @TypeConverter
    fun toPlannedFlowDirection(value: String): PlannedFlowDirection =
        PlannedFlowDirection.valueOf(value)

    @TypeConverter
    fun fromRoutineOccurrenceStatus(value: RoutineOccurrenceStatus): String = value.name

    @TypeConverter
    fun toRoutineOccurrenceStatus(value: String): RoutineOccurrenceStatus =
        RoutineOccurrenceStatus.valueOf(value)

    @TypeConverter
    fun fromBudgetPeriod(value: BudgetPeriod): String = value.name

    @TypeConverter
    fun toBudgetPeriod(value: String): BudgetPeriod =
        runCatching { BudgetPeriod.valueOf(value) }.getOrDefault(BudgetPeriod.MONTHLY)
}
