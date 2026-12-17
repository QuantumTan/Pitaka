package com.pitaka.app.domain.model

data class PaydayForecast(
    val nextPaydayEpochDay: Long,
    val nextPaydayTitle: String,
    val isFromPlannedIncome: Boolean,
    val everydayBalanceCentavos: Long,
    val billsDueBeforePaydayCentavos: Long,
    val iOweDueBeforePaydayCentavos: Long,
    val expectedIncomeOnPaydayCentavos: Long,
    val dueItemCount: Int,
) {
    val totalOutflowBeforePaydayCentavos: Long =
        billsDueBeforePaydayCentavos + iOweDueBeforePaydayCentavos

    val projectedLeftBeforePaydayCentavos: Long =
        everydayBalanceCentavos - totalOutflowBeforePaydayCentavos
}
