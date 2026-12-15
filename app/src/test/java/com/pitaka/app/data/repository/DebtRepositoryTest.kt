package com.pitaka.app.data.repository

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.StarterDataSeeder
import com.pitaka.app.data.preferences.PitakaPreferences
import com.pitaka.app.domain.model.DebtDirection
import com.pitaka.app.domain.model.DebtStatus
import com.pitaka.app.domain.model.GoalAllocationDirection
import com.pitaka.app.domain.model.SavingsGoalOverAllocatedException
import com.pitaka.app.domain.usecase.ObserveHomeOverviewUseCase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class DebtRepositoryTest {

    private lateinit var database: PitakaDatabase
    private lateinit var walletRepository: WalletRepository
    private lateinit var transactionRepository: TransactionRepository
    private lateinit var savingsRepository: SavingsRepository
    private lateinit var debtRepository: DebtRepository
    private lateinit var observeHomeOverview: ObserveHomeOverviewUseCase

    private val dec2026 = YearMonth.of(2026, 12)
    private val dec14Millis = LocalDate.of(2026, 12, 14)
        .atStartOfDay(ZoneOffset.UTC)
        .toInstant()
        .toEpochMilli()

    @Before
    fun setUp() = runTest {
        val context = ApplicationProvider.getApplicationContext<Application>()
        database = Room.inMemoryDatabaseBuilder(context, PitakaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        StarterDataSeeder.seedIfNeeded(database)
        walletRepository = WalletRepository(database)
        transactionRepository = TransactionRepository(database)
        savingsRepository = SavingsRepository(database)
        debtRepository = DebtRepository(database)
        observeHomeOverview = ObserveHomeOverviewUseCase(
            walletRepository = walletRepository,
            transactionRepository = transactionRepository,
            billRepository = BillRepository(database),
            debtRepository = debtRepository,
            settingsRepository = SettingsRepository(PitakaPreferences(context)),
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun preExistingUtang_doesNotChangeWalletBalancesOrMonthlyIncomeExpenses() = runTest {
        database.walletDao().updateOpeningBalance(StarterDataSeeder.WALLET_CASH_ID, 100_000L)

        debtRepository.recordDebt(
            personName = "Ana Santos",
            direction = DebtDirection.I_OWE,
            principalCentavos = 40_000L,
            dueEpochDay = LocalDate.of(2026, 12, 20).toEpochDay(),
            note = "Pre-existing utang",
            updateWalletBalance = false,
            walletId = null,
            occurredAtMillis = dec14Millis,
        )
        debtRepository.recordDebt(
            personName = "Marco Cruz",
            direction = DebtDirection.OWED_TO_ME,
            principalCentavos = 65_000L,
            dueEpochDay = null,
            note = "Old lunch split",
            updateWalletBalance = false,
            walletId = null,
            occurredAtMillis = dec14Millis,
        )

        val overview = observeHomeOverview.observeLedgerOverview(dec2026).first()
        assertEquals(100_000L, overview.totalMoneyCentavos)
        assertEquals(0L, overview.monthlySummary.incomeCentavos)
        assertEquals(0L, overview.monthlySummary.expenseCentavos)

        val debts = debtRepository.observeDebtsWithBalances().first().associateBy { it.personName }
        assertEquals(40_000L, debts.getValue("Ana Santos").remainingCentavos)
        assertEquals(65_000L, debts.getValue("Marco Cruz").remainingCentavos)
    }

    @Test
    fun borrowingLendingAndPartialRepayments_updateBalances_neverCountAsIncomeOrExpense() = runTest {
        database.walletDao().updateOpeningBalance(StarterDataSeeder.WALLET_CASH_ID, 100_000L)

        val owedDebtId = debtRepository.recordDebt(
            personName = "Ana Santos",
            direction = DebtDirection.I_OWE,
            principalCentavos = 50_000L,
            dueEpochDay = LocalDate.of(2026, 12, 20).toEpochDay(),
            note = "Borrowed for prints",
            updateWalletBalance = true,
            walletId = StarterDataSeeder.WALLET_GCASH_ID,
            occurredAtMillis = dec14Millis,
        )
        val lentDebtId = debtRepository.recordDebt(
            personName = "Marco Cruz",
            direction = DebtDirection.OWED_TO_ME,
            principalCentavos = 30_000L,
            dueEpochDay = null,
            note = "Lent cash",
            updateWalletBalance = true,
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            occurredAtMillis = dec14Millis,
        )

        debtRepository.recordDebtPayment(
            debtId = owedDebtId,
            amountCentavos = 20_000L,
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            note = "First partial",
            paidAtMillis = dec14Millis,
        )
        debtRepository.recordDebtPayment(
            debtId = lentDebtId,
            amountCentavos = 15_000L,
            walletId = StarterDataSeeder.WALLET_GCASH_ID,
            note = "Marco partial",
            paidAtMillis = dec14Millis,
        )

        val wallets = walletRepository.observeWalletBalances().first().associateBy { it.wallet.id }
        assertEquals(65_000L, wallets.getValue(StarterDataSeeder.WALLET_GCASH_ID).balanceCentavos)
        assertEquals(50_000L, wallets.getValue(StarterDataSeeder.WALLET_CASH_ID).balanceCentavos)

        val summary = transactionRepository.observeMonthlySummary(dec2026).first()
        assertEquals(0L, summary.incomeCentavos)
        assertEquals(0L, summary.expenseCentavos)

        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking {
                debtRepository.recordDebtPayment(
                    debtId = owedDebtId,
                    amountCentavos = 35_000L,
                    walletId = StarterDataSeeder.WALLET_CASH_ID,
                    note = "Too much",
                    paidAtMillis = dec14Millis,
                )
            }
        }

        val finalPaymentId = debtRepository.recordDebtPayment(
            debtId = owedDebtId,
            amountCentavos = 30_000L,
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            note = "Final payment",
            paidAtMillis = dec14Millis,
        )
        val settledDebt = debtRepository.observeDebtsWithBalances().first().first { it.debt.id == owedDebtId }
        assertEquals(0L, settledDebt.remainingCentavos)
        assertEquals(DebtStatus.SETTLED, settledDebt.debt.status)

        debtRepository.deleteDebtPayment(finalPaymentId)
        val reopenedDebt = debtRepository.observeDebtsWithBalances().first().first { it.debt.id == owedDebtId }
        assertEquals(30_000L, reopenedDebt.remainingCentavos)
        assertEquals(DebtStatus.OPEN, reopenedDebt.debt.status)
        val cashAfterDelete = walletRepository.observeWalletBalances().first()
            .first { it.wallet.id == StarterDataSeeder.WALLET_CASH_ID }.balanceCentavos
        assertEquals(50_000L, cashAfterDelete)
    }

    @Test
    fun payingPreExistingUtang_changesWalletBalance_withoutCountingAsIncomeOrExpense() = runTest {
        database.walletDao().updateOpeningBalance(StarterDataSeeder.WALLET_CASH_ID, 100_000L)
        database.walletDao().updateOpeningBalance(StarterDataSeeder.WALLET_GCASH_ID, 50_000L)

        val preExistingOwed = debtRepository.recordDebt(
            personName = "Ana Santos",
            direction = DebtDirection.I_OWE,
            principalCentavos = 40_000L,
            dueEpochDay = LocalDate.of(2026, 12, 20).toEpochDay(),
            note = "Existed before install",
            updateWalletBalance = false,
            walletId = null,
            occurredAtMillis = dec14Millis,
        )
        val preExistingOwedToMe = debtRepository.recordDebt(
            personName = "Marco Cruz",
            direction = DebtDirection.OWED_TO_ME,
            principalCentavos = 30_000L,
            dueEpochDay = null,
            note = "Existed before install",
            updateWalletBalance = false,
            walletId = null,
            occurredAtMillis = dec14Millis,
        )

        debtRepository.recordDebtPayment(
            debtId = preExistingOwed,
            amountCentavos = 25_000L,
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            note = "Partial payback",
            paidAtMillis = dec14Millis,
        )
        debtRepository.recordDebtPayment(
            debtId = preExistingOwedToMe,
            amountCentavos = 30_000L,
            walletId = StarterDataSeeder.WALLET_GCASH_ID,
            note = "Collected in full",
            paidAtMillis = dec14Millis,
        )

        val wallets = walletRepository.observeWalletBalances().first().associateBy { it.wallet.id }
        assertEquals(75_000L, wallets.getValue(StarterDataSeeder.WALLET_CASH_ID).balanceCentavos)
        assertEquals(80_000L, wallets.getValue(StarterDataSeeder.WALLET_GCASH_ID).balanceCentavos)

        val summary = transactionRepository.observeMonthlySummary(dec2026).first()
        assertEquals(0L, summary.incomeCentavos)
        assertEquals(0L, summary.expenseCentavos)
    }

    @Test
    fun deletingDebtPaymentReopensDebtAndGuardsSavingsGoals() = runTest {
        val goalId = savingsRepository.createSavingsGoal(
            walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            name = "Emergency",
            targetCentavos = 100_000L,
            deadlineEpochDay = null,
        )
        val debtId = debtRepository.recordDebt(
            personName = "Ana",
            direction = DebtDirection.OWED_TO_ME,
            principalCentavos = 50_000L,
            dueEpochDay = null,
            note = "Fare",
            updateWalletBalance = false,
            walletId = null,
            occurredAtMillis = 1_700_000_000_000L,
        )
        val paymentId = debtRepository.recordDebtPayment(
            debtId = debtId,
            amountCentavos = 50_000L,
            walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            note = "Paid in full",
            paidAtMillis = 1_700_000_100_000L,
        )
        assertEquals(DebtStatus.SETTLED, debtRepository.observeDebtsWithBalances().first().first().debt.status)

        savingsRepository.allocateWithinSavings(
            goalId = goalId,
            amountCentavos = 50_000L,
            direction = GoalAllocationDirection.ALLOCATE,
            note = "Earmark",
            occurredAtMillis = 1_700_000_200_000L,
        )

        assertThrows(SavingsGoalOverAllocatedException::class.java) {
            kotlinx.coroutines.runBlocking {
                debtRepository.deleteDebtPayment(paymentId)
            }
        }
        assertThrows(SavingsGoalOverAllocatedException::class.java) {
            kotlinx.coroutines.runBlocking {
                debtRepository.deleteDebt(debtId)
            }
        }

        savingsRepository.allocateWithinSavings(
            goalId = goalId,
            amountCentavos = 50_000L,
            direction = GoalAllocationDirection.RELEASE,
            note = "Release",
            occurredAtMillis = 1_700_000_300_000L,
        )
        debtRepository.deleteDebtPayment(paymentId)
        val reopened = debtRepository.observeDebtsWithBalances().first().first()
        assertEquals(DebtStatus.OPEN, reopened.debt.status)
        assertEquals(50_000L, reopened.remainingCentavos)
    }
}
