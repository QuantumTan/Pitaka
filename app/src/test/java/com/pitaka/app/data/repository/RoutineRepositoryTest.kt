package com.pitaka.app.data.repository

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.StarterDataSeeder
import com.pitaka.app.domain.calculator.RoutineScheduleCalculator
import com.pitaka.app.domain.model.PlannedFlowDirection
import com.pitaka.app.domain.model.RoutineOccurrenceStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class RoutineRepositoryTest {

    private lateinit var database: PitakaDatabase
    private lateinit var walletRepository: WalletRepository
    private lateinit var transactionRepository: TransactionRepository
    private lateinit var routineRepository: RoutineRepository

    private val zone = ZoneOffset.UTC

    @Before
    fun setUp() = runTest {
        val context = ApplicationProvider.getApplicationContext<Application>()
        database = Room.inMemoryDatabaseBuilder(context, PitakaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        StarterDataSeeder.seedIfNeeded(database)
        walletRepository = WalletRepository(database)
        transactionRepository = TransactionRepository(database)
        routineRepository = RoutineRepository(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun createMaterializeAndConfirmRoutine_updatesBalanceOnlyAfterConfirmation() = runTest {
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_CASH_ID, 50_000L)
        // Monday 2026-12-14 at 8:00 AM (after 7:00 AM trigger)
        val monday8am = ZonedDateTime.of(2026, 12, 14, 8, 0, 0, 0, zone)

        val ruleId = routineRepository.createRoutine(
            title = "Morning fare",
            direction = PlannedFlowDirection.EXPENSE,
            amountCentavos = 15_00L,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FARE_ID,
            defaultWalletId = StarterDataSeeder.WALLET_CASH_ID,
            note = "Jeepney to school",
            daysOfWeekMask = RoutineScheduleCalculator.DAYS_WEEKDAYS,
            triggerMinuteOfDay = 7 * 60,
            includeTodayIfPassed = true,
            now = monday8am,
        )

        // Pending check-in exists, but Cash balance is untouched until confirmed!
        val pending = routineRepository.observePendingOccurrences().first()
        assertEquals(1, pending.size)
        assertEquals(ruleId, pending.first().rule.id)
        val cashBefore = walletRepository.observeWalletBalances().first()
            .first { it.wallet.id == StarterDataSeeder.WALLET_CASH_ID }.balanceCentavos
        assertEquals(50_000L, cashBefore)

        // Re-running materialization is strictly idempotent
        val secondPassInserted = routineRepository.materializeDueOccurrences(now = monday8am)
        assertEquals(0, secondPassInserted)
        assertEquals(1, routineRepository.observePendingOccurrences().first().size)

        // Confirm with adjusted amount (took tricycle ₱25 instead of ₱15)
        val occId = pending.first().occurrence.id
        val txnId = routineRepository.confirmOccurrence(
            occurrenceId = occId,
            actualAmountCentavos = 25_00L,
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            noteOverride = "Tricycle to school",
            nowMillis = monday8am.toInstant().toEpochMilli(),
            zoneId = zone,
        )

        assertTrue(routineRepository.observePendingOccurrences().first().isEmpty())
        val occ = database.routineDao().getOccurrenceById(occId)!!
        assertEquals(RoutineOccurrenceStatus.CONFIRMED, occ.status)
        assertEquals(25_00L, occ.confirmedAmountCentavos)
        assertEquals(txnId, occ.transactionId)

        val cashAfter = walletRepository.observeWalletBalances().first()
            .first { it.wallet.id == StarterDataSeeder.WALLET_CASH_ID }.balanceCentavos
        assertEquals(47_500L, cashAfter)

        // Deleting the confirmed transaction reverts the occurrence to PENDING, and Undo restores CONFIRMED
        val deleteResult = transactionRepository.deleteTransactionWithUndo(txnId)
        assertNotNull(deleteResult.undoSnapshotId)
        val revertedOcc = database.routineDao().getOccurrenceById(occId)!!
        assertEquals(RoutineOccurrenceStatus.PENDING, revertedOcc.status)
        assertNull(revertedOcc.transactionId)

        transactionRepository.restoreDeletedEntry(deleteResult.undoSnapshotId!!)
        val restoredOcc = database.routineDao().getOccurrenceById(occId)!!
        assertEquals(RoutineOccurrenceStatus.CONFIRMED, restoredOcc.status)
        assertEquals(txnId, restoredOcc.transactionId)
    }

    @Test
    fun sevenDayCatchUpExpiresOlderPendingAndSkipOldKeepsToday() = runTest {
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_CASH_ID, 100_000L)
        // Create on Mon Dec 7 at 6:00 AM
        val monDec7 = ZonedDateTime.of(2026, 12, 7, 6, 0, 0, 0, zone)
        routineRepository.createRoutine(
            title = "Daily baon",
            direction = PlannedFlowDirection.INCOME,
            amountCentavos = 150_00L,
            categoryId = StarterDataSeeder.CAT_INCOME_ALLOWANCE_ID,
            defaultWalletId = StarterDataSeeder.WALLET_CASH_ID,
            note = "",
            daysOfWeekMask = RoutineScheduleCalculator.DAYS_EVERY_DAY,
            triggerMinuteOfDay = 7 * 60,
            includeTodayIfPassed = true,
            now = monDec7,
        )

        // Materialize on Dec 8 -> Dec 7 & Dec 8 pending
        routineRepository.materializeDueOccurrences(now = ZonedDateTime.of(2026, 12, 8, 8, 0, 0, 0, zone))
        assertEquals(2, routineRepository.observePendingOccurrences().first().size)

        // Jump to Dec 17 at 8:00 AM -> Dec 7, 8, 9 (> 7 days before Dec 17) expire; Dec 10..17 (8 days) stay pending
        val dec17 = ZonedDateTime.of(2026, 12, 17, 8, 0, 0, 0, zone)
        routineRepository.materializeDueOccurrences(now = dec17)

        val allOccs = database.routineDao().getAllOccurrences()
        val expiredCount = allOccs.count { it.status == RoutineOccurrenceStatus.EXPIRED }
        assertEquals(2, expiredCount) // Dec 7 and Dec 8 were previously pending and are now expired

        val pendingBeforeSkipOld = routineRepository.observePendingOccurrences().first()
        assertEquals(8, pendingBeforeSkipOld.size) // Dec 10..Dec 17 inclusive

        val skippedOld = routineRepository.skipOlderPending(todayEpochDay = LocalDate.of(2026, 12, 17).toEpochDay())
        assertEquals(7, skippedOld)

        val remainingPending = routineRepository.observePendingOccurrences().first()
        assertEquals(1, remainingPending.size)
        assertEquals(LocalDate.of(2026, 12, 17).toEpochDay(), remainingPending.first().occurrence.scheduledEpochDay)
    }

    @Test
    fun confirmAllPending_logsAllAndUpdatesWalletBalances() = runTest {
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_CASH_ID, 20_000L)
        val tue8pm = ZonedDateTime.of(2026, 12, 15, 20, 0, 0, 0, zone)

        routineRepository.createRoutine(
            title = "Morning fare",
            direction = PlannedFlowDirection.EXPENSE,
            amountCentavos = 15_00L,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FARE_ID,
            defaultWalletId = StarterDataSeeder.WALLET_CASH_ID,
            note = "",
            daysOfWeekMask = RoutineScheduleCalculator.DAYS_WEEKDAYS,
            triggerMinuteOfDay = 7 * 60,
            includeTodayIfPassed = true,
            now = tue8pm,
        )
        routineRepository.createRoutine(
            title = "Going home fare",
            direction = PlannedFlowDirection.EXPENSE,
            amountCentavos = 15_00L,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FARE_ID,
            defaultWalletId = StarterDataSeeder.WALLET_CASH_ID,
            note = "",
            daysOfWeekMask = RoutineScheduleCalculator.DAYS_WEEKDAYS,
            triggerMinuteOfDay = 17 * 60,
            includeTodayIfPassed = true,
            now = tue8pm,
        )

        val result = routineRepository.confirmAllPending(
            fallbackWalletId = StarterDataSeeder.WALLET_CASH_ID,
            nowMillis = tue8pm.toInstant().toEpochMilli(),
            zoneId = zone,
        )
        assertEquals(2, result.confirmedCount)
        assertTrue(routineRepository.observePendingOccurrences().first().isEmpty())

        val cashAfter = walletRepository.observeWalletBalances().first()
            .first { it.wallet.id == StarterDataSeeder.WALLET_CASH_ID }.balanceCentavos
        assertEquals(17_000L, cashAfter)
    }

    @Test
    fun pausedRoutineExcludedFromPendingAndScheduleEditPrunesStalePending() = runTest {
        val monday9am = ZonedDateTime.of(2026, 12, 14, 9, 0, 0, 0, zone)
        val ruleId = routineRepository.createRoutine(
            title = "Morning coffee",
            direction = PlannedFlowDirection.EXPENSE,
            amountCentavos = 10_000L,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            defaultWalletId = StarterDataSeeder.WALLET_CASH_ID,
            note = "Kape",
            daysOfWeekMask = RoutineScheduleCalculator.BIT_MONDAY,
            triggerMinuteOfDay = 8 * 60,
            includeTodayIfPassed = true,
            now = monday9am,
        )
        assertEquals(1, routineRepository.observePendingOccurrences().first().size)

        // Pausing hides pending check-in and excludes it from confirmAllPending
        routineRepository.setRoutineActive(ruleId, isActive = false, now = monday9am)
        assertTrue(routineRepository.observePendingOccurrences().first().isEmpty())
        val confirmResult = routineRepository.confirmAllPending(
            fallbackWalletId = StarterDataSeeder.WALLET_CASH_ID,
            nowMillis = monday9am.toInstant().toEpochMilli(),
            zoneId = zone,
        )
        assertEquals(0, confirmResult.confirmedCount)

        // Re-enable and edit schedule to Tuesday only -> Monday's stale PENDING occurrence is pruned
        routineRepository.setRoutineActive(ruleId, isActive = true, now = monday9am)
        assertEquals(1, routineRepository.observePendingOccurrences().first().size)

        routineRepository.updateRoutine(
            ruleId = ruleId,
            title = "Morning coffee",
            direction = PlannedFlowDirection.EXPENSE,
            amountCentavos = 10_000L,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            defaultWalletId = StarterDataSeeder.WALLET_CASH_ID,
            note = "Kape",
            daysOfWeekMask = RoutineScheduleCalculator.BIT_TUESDAY,
            triggerMinuteOfDay = 8 * 60,
            now = monday9am,
        )
        assertTrue(routineRepository.observePendingOccurrences().first().isEmpty())
    }

    @Test
    fun resumingPausedRoutineAdvancesStartEpochDayAndDoesNotBackfillPausedDays() = runTest {
        val monday9am = ZonedDateTime.of(2026, 12, 7, 9, 0, 0, 0, zone)
        val ruleId = routineRepository.createRoutine(
            title = "Daily jeepney",
            direction = PlannedFlowDirection.EXPENSE,
            amountCentavos = 15_00L,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FARE_ID,
            defaultWalletId = StarterDataSeeder.WALLET_CASH_ID,
            note = "Commute",
            daysOfWeekMask = RoutineScheduleCalculator.DAYS_EVERY_DAY,
            triggerMinuteOfDay = 8 * 60,
            includeTodayIfPassed = true,
            now = monday9am,
        )
        // Skip Monday's initial pending check-in and pause the routine
        val mondayOcc = routineRepository.observePendingOccurrences().first().single()
        routineRepository.skipOccurrence(mondayOcc.occurrence.id)
        routineRepository.setRoutineActive(ruleId, isActive = false, now = monday9am)

        // Resume 4 days later on Friday Dec 11 at 9:00 AM -> must NOT backfill Tue/Wed/Thu (Dec 8..10)
        val friday9am = ZonedDateTime.of(2026, 12, 11, 9, 0, 0, 0, zone)
        routineRepository.setRoutineActive(ruleId, isActive = true, now = friday9am)

        val ruleAfterResume = database.routineDao().getRuleById(ruleId)!!
        assertEquals(LocalDate.of(2026, 12, 11).toEpochDay(), ruleAfterResume.startEpochDay)

        val pendingOnFriday = routineRepository.observePendingOccurrences().first()
        assertEquals(
            listOf(LocalDate.of(2026, 12, 11).toEpochDay()),
            pendingOnFriday.map { it.occurrence.scheduledEpochDay },
        )

        // Subsequent catch-up materialization on Saturday Dec 12 still never backfills paused days
        val saturday9am = ZonedDateTime.of(2026, 12, 12, 9, 0, 0, 0, zone)
        routineRepository.materializeDueOccurrences(now = saturday9am)
        val pendingOnSaturday = routineRepository.observePendingOccurrences().first()
        assertEquals(
            setOf(
                LocalDate.of(2026, 12, 11).toEpochDay(),
                LocalDate.of(2026, 12, 12).toEpochDay(),
            ),
            pendingOnSaturday.map { it.occurrence.scheduledEpochDay }.toSet(),
        )
    }
}
