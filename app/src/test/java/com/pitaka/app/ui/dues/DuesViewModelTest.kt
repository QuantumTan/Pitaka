package com.pitaka.app.ui.dues

import android.app.Application
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.StarterDataSeeder
import com.pitaka.app.data.preferences.PitakaPreferences
import com.pitaka.app.data.repository.BillRepository
import com.pitaka.app.data.repository.DebtRepository
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.data.repository.WalletRepository
import com.pitaka.app.domain.model.BillRecurrence
import com.pitaka.app.domain.model.DebtDirection
import com.pitaka.app.domain.model.PlannedFlowDirection
import com.pitaka.app.ui.app.UiFeedbackBus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import java.time.LocalDate
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class DuesViewModelTest {

    private lateinit var database: PitakaDatabase
    private lateinit var debtRepository: DebtRepository
    private lateinit var viewModelStore: ViewModelStore
    private lateinit var viewModel: DuesViewModel

    @Before
    fun setUp() = runBlocking {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("pitaka_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        database = Room.inMemoryDatabaseBuilder(context, PitakaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        StarterDataSeeder.seedIfNeeded(database)
        debtRepository = DebtRepository(database)
        viewModelStore = ViewModelStore()
        viewModel = ViewModelProvider(
            viewModelStore,
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T = DuesViewModel(
                    billRepository = BillRepository(database),
                    debtRepository = debtRepository,
                    walletRepository = WalletRepository(database),
                    settingsRepository = SettingsRepository(PitakaPreferences(context)),
                    feedbackBus = UiFeedbackBus(),
                ) as T
            },
        )[DuesViewModel::class.java]
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun inspectDebtIds_exposesRecordedPaymentsInUiState() = runBlocking {
        val debtId = debtRepository.recordDebt(
            personName = "Mark",
            direction = DebtDirection.I_OWE,
            principalCentavos = 50_000L,
            dueEpochDay = null,
            note = "Lunch",
            updateWalletBalance = false,
            walletId = null,
            occurredAtMillis = 1_700_000_000_000L,
        )
        assertTrue(
            viewModel.recordDebtPayment(
                debtId = debtId,
                amountCentavos = 20_000L,
                walletId = StarterDataSeeder.WALLET_CASH_ID,
                note = "First partial",
                paidAtMillis = 1_700_000_100_000L,
            ).isSuccess,
        )

        viewModel.inspectDebtIds(listOf(debtId))
        val state = viewModel.uiState.first { it.paymentsByDebtId[debtId]?.isNotEmpty() == true }
        assertEquals(1, state.paymentsByDebtId[debtId]?.size)
        assertEquals(20_000L, state.paymentsByDebtId[debtId]?.single()?.amountCentavos)
    }

    @Test
    fun derivedSnapshot_precomputesOverdueUpcomingTimelineAndTotals() = runBlocking {
        val today = LocalDate.now().toEpochDay()
        assertTrue(
            viewModel.createBill(
                title = "Meralco",
                amountCentavos = 250_000L,
                categoryId = StarterDataSeeder.CAT_EXPENSE_BILLS_ID,
                defaultWalletId = StarterDataSeeder.WALLET_CASH_ID,
                recurrence = BillRecurrence.ONE_TIME,
                dueEpochDay = today - 2L,
                remindDaysBefore = 1,
                direction = PlannedFlowDirection.EXPENSE,
            ).isSuccess,
        )
        assertTrue(
            viewModel.createBill(
                title = "Internet",
                amountCentavos = 169_900L,
                categoryId = StarterDataSeeder.CAT_EXPENSE_BILLS_ID,
                defaultWalletId = StarterDataSeeder.WALLET_CASH_ID,
                recurrence = BillRecurrence.ONE_TIME,
                dueEpochDay = today + 3L,
                remindDaysBefore = 1,
                direction = PlannedFlowDirection.EXPENSE,
            ).isSuccess,
        )
        assertTrue(
            viewModel.recordDebt(
                personName = "Ana",
                direction = DebtDirection.I_OWE,
                principalCentavos = 80_000L,
                dueEpochDay = today + 1L,
                note = "Coffee",
                updateWalletBalance = false,
                walletId = null,
            ).isSuccess,
        )

        val state = viewModel.uiState.first {
            !it.isLoading && it.billOccurrences.size == 2 && it.debts.size == 1
        }
        val derived = state.derived
        assertNotNull("Expected DuesDerivedSnapshot to be precomputed off main thread", derived)
        derived!!
        assertEquals(1, derived.overdueBills.size)
        assertEquals("Meralco", derived.overdueBills.single().rule.title)
        assertEquals(1, derived.upcomingBills.size)
        assertEquals("Internet", derived.upcomingBills.single().rule.title)
        assertEquals(419_900L, derived.unpaidBillsTotal)
        assertEquals(250_000L, derived.overdueBillsTotal)
        assertEquals(80_000L, derived.iOweTotal)
        assertEquals(3, derived.timelineItems.size)
        assertEquals(1, derived.iOweGroups.openWithDate.size)
    }
}
