package com.pitaka.app.data.reminders

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.MainActivity
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.StarterDataSeeder
import com.pitaka.app.data.preferences.PitakaPreferences
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.data.repository.TransactionRepository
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
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class WeeklyRecapWorkerTest {

    private lateinit var app: Application
    private lateinit var database: PitakaDatabase
    private lateinit var transactionRepository: TransactionRepository
    private lateinit var settingsRepository: SettingsRepository

    private val sunday = LocalDate.of(2026, 12, 20)

    @Before
    fun setUp() = runTest {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("pitaka_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        database = Room.inMemoryDatabaseBuilder(app, PitakaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        StarterDataSeeder.seedIfNeeded(database)
        transactionRepository = TransactionRepository(database)
        settingsRepository = SettingsRepository(PitakaPreferences(app))
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun checkAndNotify_withWeeklyExpenses_postsSummaryWithInsightsDeepLinkAndRedactedLockScreen() = runTest {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val tuesdayMillis = sunday.minusDays(5).atTime(10, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        val fridayMillis = sunday.minusDays(2).atTime(18, 0).toInstant(ZoneOffset.UTC).toEpochMilli()

        transactionRepository.recordExpense(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 120_000L,
            note = "Groceries",
            occurredAtMillis = tuesdayMillis,
        )
        transactionRepository.recordExpense(
            walletId = StarterDataSeeder.WALLET_GCASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FARE_ID,
            amountCentavos = 35_000L,
            note = "Grab",
            occurredAtMillis = fridayMillis,
        )

        val posted = WeeklyRecapWorker.checkAndNotify(
            context = app,
            transactionRepository = transactionRepository,
            settingsRepository = settingsRepository,
            today = sunday,
            zoneId = ZoneOffset.UTC,
        )

        assertTrue(posted)
        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notification = shadowOf(nm).allNotifications.single()
        assertEquals(NotificationCompat.VISIBILITY_PRIVATE, notification.visibility)
        assertEquals("Weekly spending recap", notification.extras.getString(Notification.EXTRA_TITLE))
        val body = notification.extras.getString(Notification.EXTRA_TEXT).orEmpty()
        assertTrue(body.contains("1,550"))
        assertTrue(body.contains("2 entries"))
        assertTrue(body.contains("Food"))

        val publicVersion = notification.publicVersion
        assertNotNull(publicVersion)
        val publicText = publicVersion.extras.getString(Notification.EXTRA_TEXT).orEmpty()
        assertEquals("Your weekly spending recap is ready", publicText)
        assertFalse(publicText.contains("1,550"))

        val contentIntent = shadowOf(notification.contentIntent).savedIntent
        assertTrue(contentIntent.getBooleanExtra(MainActivity.EXTRA_OPEN_INSIGHTS, false))
    }

    @Test
    fun checkAndNotify_whenNoActivityInWindow_skipsPosting() = runTest {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        // Entry older than 7 days should be ignored
        val tenDaysAgo = sunday.minusDays(10).atTime(10, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        transactionRepository.recordExpense(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 50_000L,
            note = "Old",
            occurredAtMillis = tenDaysAgo,
        )

        val posted = WeeklyRecapWorker.checkAndNotify(
            context = app,
            transactionRepository = transactionRepository,
            settingsRepository = settingsRepository,
            today = sunday,
            zoneId = ZoneOffset.UTC,
        )

        assertFalse(posted)
        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        assertTrue(shadowOf(nm).allNotifications.isEmpty())
    }
}
