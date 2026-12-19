package com.pitaka.app.data.local

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.data.preferences.PitakaPreferences
import com.pitaka.app.data.repository.WalletRepository
import com.pitaka.app.domain.model.CategoryDirection
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class StarterDataSeederTest {

    private lateinit var context: Application
    private lateinit var database: PitakaDatabase
    private lateinit var preferences: PitakaPreferences
    private lateinit var walletRepository: WalletRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("pitaka_prefs", Application.MODE_PRIVATE).edit().clear().commit()
        database = Room.inMemoryDatabaseBuilder(context, PitakaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        preferences = PitakaPreferences(context)
        walletRepository = WalletRepository(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun freshDatabaseWithUnseededPreferences_seedsStarterWalletsAndCategoriesAndMarksSeeded() = runTest {
        assertFalse(preferences.isStarterDataSeeded())

        StarterDataSeeder.seedIfNeeded(database, preferences)

        assertTrue(preferences.isStarterDataSeeded())
        assertEquals(3, database.walletDao().getAll().size)
        assertNotNull(database.categoryDao().getById(StarterDataSeeder.CAT_EXPENSE_FOOD_ID))
        assertNotNull(database.categoryDao().getById(StarterDataSeeder.CAT_EXPENSE_TRANSFER_FEES_ID))
    }

    @Test
    fun nonEmptyDatabaseWithUnseededPreferences_doesNotResurrectDeletedCategoriesOrReinsertStarterWallets() = runTest {
        // Initial seed without preferences (simulating an existing pre-flag install or cleared prefs)
        StarterDataSeeder.seedIfNeeded(database)
        walletRepository.deleteCategoryIfUnused(StarterDataSeeder.CAT_EXPENSE_SCHOOL_ID)
        // Also simulate a missing system category to confirm system categories are still ensured
        database.categoryDao().deleteById(StarterDataSeeder.CAT_EXPENSE_TRANSFER_FEES_ID)
        // Verify preferences still says not seeded
        assertFalse(preferences.isStarterDataSeeded())

        StarterDataSeeder.seedIfNeeded(database, preferences)

        assertTrue(preferences.isStarterDataSeeded())
        val expenseCategories = walletRepository.observeCategories(CategoryDirection.EXPENSE).first()
        assertTrue(expenseCategories.none { it.id == StarterDataSeeder.CAT_EXPENSE_SCHOOL_ID })
        assertTrue(expenseCategories.any { it.id == StarterDataSeeder.CAT_EXPENSE_TRANSFER_FEES_ID })
    }
}
