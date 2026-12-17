package com.pitaka.app.domain.calculator

import com.pitaka.app.domain.model.Category
import com.pitaka.app.domain.model.CategoryDirection
import com.pitaka.app.domain.model.PlannedFlowDirection
import com.pitaka.app.domain.model.RoutineRule
import com.pitaka.app.domain.model.StarterIds
import com.pitaka.app.domain.model.TransactionRecord
import com.pitaka.app.domain.model.TransactionType
import com.pitaka.app.domain.model.Wallet
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.domain.model.WalletWithBalance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class RoutineSuggestionEngineTest {

    private val zone = ZoneOffset.UTC
    private val today = LocalDate.of(2026, 12, 17) // Thursday

    private val categories = listOf(
        Category(StarterIds.CAT_EXPENSE_FARE_ID, "Fare & transport", CategoryDirection.EXPENSE, "directions_bus", false, 1),
        Category(StarterIds.CAT_EXPENSE_FOOD_ID, "Food", CategoryDirection.EXPENSE, "restaurant", false, 0),
        Category(StarterIds.CAT_INCOME_ALLOWANCE_ID, "Allowance", CategoryDirection.INCOME, "account_balance_wallet", false, 0),
    )

    private val wallets = listOf(
        WalletWithBalance(Wallet(StarterIds.WALLET_CASH_ID, "Cash", WalletKind.CASH, 0L), 50_000L),
        WalletWithBalance(Wallet(StarterIds.WALLET_GCASH_ID, "GCash", WalletKind.EWALLET, 0L), 100_000L),
    )

    private fun txn(
        id: String,
        date: LocalDate,
        hour: Int,
        minute: Int,
        amountCentavos: Long,
        categoryId: String = StarterIds.CAT_EXPENSE_FARE_ID,
        type: TransactionType = TransactionType.EXPENSE,
        walletId: String = StarterIds.WALLET_CASH_ID,
        note: String = "Jeepney",
    ): TransactionRecord {
        val millis = date.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()
        return TransactionRecord(
            id = id,
            type = type,
            amountCentavos = amountCentavos,
            walletId = walletId,
            walletName = wallets.first { it.wallet.id == walletId }.wallet.name,
            categoryId = categoryId,
            categoryName = categories.first { it.id == categoryId }.name,
            transferGroupId = null,
            billOccurrenceId = null,
            debtPaymentId = null,
            note = note,
            occurredAtMillis = millis,
            createdAtMillis = millis,
        )
    }

    @Test
    fun detectsWeekdayCommuteFareWithInferredAmountTimeAndWallet() {
        val txns = listOf(
            txn("t1", LocalDate.of(2026, 12, 7), 7, 25, 15_00L, note = "Jeepney fare"),  // Mon
            txn("t2", LocalDate.of(2026, 12, 8), 7, 30, 15_00L, note = "jeepney fare"),  // Tue
            txn("t3", LocalDate.of(2026, 12, 9), 7, 35, 15_00L, note = "Jeepney fare"),  // Wed
            txn("t4", LocalDate.of(2026, 12, 14), 7, 28, 15_00L, note = "Jeepney fare"), // Mon
            txn("t5", LocalDate.of(2026, 12, 16), 7, 32, 18_00L, note = "Jeepney fare"), // Wed
        )

        val suggestions = RoutineSuggestionEngine.detect(
            transactions = txns,
            existingRules = emptyList(),
            categories = categories,
            wallets = wallets,
            dismissedSignatures = emptySet(),
            todayEpochDay = today.toEpochDay(),
            zoneId = zone,
        )

        assertEquals(1, suggestions.size)
        val fare = suggestions.first()
        assertEquals("Jeepney fare", fare.title)
        assertEquals(PlannedFlowDirection.EXPENSE, fare.direction)
        assertEquals(15_00L, fare.suggestedAmountCentavos)
        assertEquals(RoutineScheduleCalculator.DAYS_WEEKDAYS, fare.suggestedDaysOfWeekMask)
        assertEquals(7 * 60 + 30, fare.suggestedTriggerMinuteOfDay)
        assertEquals(StarterIds.WALLET_CASH_ID, fare.suggestedWalletId)
        assertEquals(5, fare.matchedDaysCount)
        assertTrue(fare.reasonSummary.contains("5 days"))
    }

    @Test
    fun detectsBlankNoteConsistentAmountClusterAndIgnoresIrregularWildAmounts() {
        val txns = listOf(
            // Consistent blank-note fare (~₱15)
            txn("f1", LocalDate.of(2026, 12, 10), 8, 0, 15_00L, note = ""),
            txn("f2", LocalDate.of(2026, 12, 11), 8, 5, 15_00L, note = ""),
            txn("f3", LocalDate.of(2026, 12, 14), 8, 0, 15_00L, note = ""),
            txn("f4", LocalDate.of(2026, 12, 15), 8, 10, 15_00L, note = ""),
            // Irregular food spending with wild amounts -> should NOT be recommended
            txn("m1", LocalDate.of(2026, 12, 10), 12, 0, 50_00L, categoryId = StarterIds.CAT_EXPENSE_FOOD_ID, note = "Eat"),
            txn("m2", LocalDate.of(2026, 12, 12), 18, 0, 450_00L, categoryId = StarterIds.CAT_EXPENSE_FOOD_ID, note = "Eat"),
            txn("m3", LocalDate.of(2026, 12, 15), 14, 0, 1200_00L, categoryId = StarterIds.CAT_EXPENSE_FOOD_ID, note = "Eat"),
        )

        val suggestions = RoutineSuggestionEngine.detect(
            transactions = txns,
            existingRules = emptyList(),
            categories = categories,
            wallets = wallets,
            dismissedSignatures = emptySet(),
            todayEpochDay = today.toEpochDay(),
            zoneId = zone,
        )

        assertEquals(1, suggestions.size)
        assertEquals(StarterIds.CAT_EXPENSE_FARE_ID, suggestions.first().categoryId)
        assertEquals("Fare & transport", suggestions.first().title)
    }

    @Test
    fun filtersOutDismissedAndAlreadyConfiguredRoutines() {
        val txns = listOf(
            txn("t1", LocalDate.of(2026, 12, 10), 7, 0, 20_00L, note = "Tricycle"),
            txn("t2", LocalDate.of(2026, 12, 11), 7, 0, 20_00L, note = "Tricycle"),
            txn("t3", LocalDate.of(2026, 12, 14), 7, 0, 20_00L, note = "Tricycle"),
            txn("t4", LocalDate.of(2026, 12, 15), 7, 0, 20_00L, note = "Tricycle"),
        )

        val initial = RoutineSuggestionEngine.detect(
            transactions = txns,
            existingRules = emptyList(),
            categories = categories,
            wallets = wallets,
            dismissedSignatures = emptySet(),
            todayEpochDay = today.toEpochDay(),
            zoneId = zone,
        )
        assertEquals(1, initial.size)

        // Dismissing the primary suggestion must not regenerate a category-level fallback for those same entries
        val afterDismiss = RoutineSuggestionEngine.detect(
            transactions = txns,
            existingRules = emptyList(),
            categories = categories,
            wallets = wallets,
            dismissedSignatures = setOf(initial.first().signature),
            todayEpochDay = today.toEpochDay(),
            zoneId = zone,
        )
        assertTrue(afterDismiss.isEmpty())

        // Existing routine covering the same category + title also suppresses suggestion
        val existingRule = RoutineRule(
            id = "r1",
            title = "Tricycle",
            direction = PlannedFlowDirection.EXPENSE,
            defaultAmountCentavos = 20_00L,
            categoryId = StarterIds.CAT_EXPENSE_FARE_ID,
            defaultWalletId = StarterIds.WALLET_CASH_ID,
            note = "Tricycle",
            daysOfWeekMask = RoutineScheduleCalculator.DAYS_WEEKDAYS,
            triggerMinuteOfDay = 7 * 60,
            isActive = true,
            startEpochDay = today.toEpochDay(),
            createdAtMillis = 1L,
        )

        val withRule = RoutineSuggestionEngine.detect(
            transactions = txns,
            existingRules = listOf(existingRule),
            categories = categories,
            wallets = wallets,
            dismissedSignatures = emptySet(),
            todayEpochDay = today.toEpochDay(),
            zoneId = zone,
        )
        assertTrue(withRule.isEmpty())
    }
}
