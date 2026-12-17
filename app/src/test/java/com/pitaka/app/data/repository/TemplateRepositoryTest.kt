package com.pitaka.app.data.repository

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.data.backup.PitakaBackupManager
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.StarterDataSeeder
import com.pitaka.app.domain.model.CategoryDirection
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class TemplateRepositoryTest {

    private lateinit var database: PitakaDatabase
    private lateinit var repository: TemplateRepository

    @Before
    fun setUp() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, PitakaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        StarterDataSeeder.seedIfNeeded(database)
        repository = TemplateRepository(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun saveUseOrderDeleteAndBackupRoundTrip() = runTest {
        val id1 = repository.saveTemplate(
            title = "Kape",
            direction = CategoryDirection.EXPENSE,
            amountCentavos = 12_000L,
            walletId = StarterDataSeeder.WALLET_GCASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            note = "Iced coffee",
        )
        val id2 = repository.saveTemplate(
            title = "Pamasahe",
            direction = CategoryDirection.EXPENSE,
            amountCentavos = 3_000L,
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FARE_ID,
            note = "Jeep",
        )

        repository.recordTemplateUsed(id2)
        val ordered = repository.observeTemplates(CategoryDirection.EXPENSE).first()
        assertEquals(listOf("Pamasahe", "Kape"), ordered.map { it.title })

        val backupManager = PitakaBackupManager(database)
        val json = backupManager.exportJson()
        repository.deleteTemplate(id1)
        assertEquals(1, repository.observeTemplates(CategoryDirection.EXPENSE).first().size)

        backupManager.restoreFromJson(json)
        val restored = repository.observeTemplates(CategoryDirection.EXPENSE).first()
        assertEquals(2, restored.size)
        assertEquals("Pamasahe", restored.first().title)
    }
}
