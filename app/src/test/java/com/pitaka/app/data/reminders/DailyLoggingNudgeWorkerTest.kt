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
class DailyLoggingNudgeWorkerTest {

    private lateinit var app: Application
    private lateinit var database: PitakaDatabase
    private lateinit var transactionRepository: TransactionRepository
    private lateinit var settingsRepository: SettingsRepository

    private val today = LocalDate.of(2026, 12, 14)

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
    fun checkAndNotify_whenEnabledAndNoActivityToday_postsQuickAddDeepLink() = runTest {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        settingsRepository.setDailyNudgeEnabled(true)

        val posted = DailyLoggingNudgeWorker.checkAndNotify(
            context = app,
            transactionRepository = transactionRepository,
            settingsRepository = settingsRepository,
            today = today,
            zoneId = ZoneOffset.UTC,
        )

        assertTrue(posted)
        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notification = shadowOf(nm).allNotifications.single()
        assertEquals(NotificationCompat.VISIBILITY_PRIVATE, notification.visibility)
        assertEquals("Log today's gastos?", notification.extras.getString(Notification.EXTRA_TITLE))
        assertNotNull(notification.publicVersion)
        assertEquals("Daily check-in reminder", notification.publicVersion.extras.getString(Notification.EXTRA_TEXT))

        val contentIntent = shadowOf(notification.contentIntent).savedIntent
        assertTrue(contentIntent.getBooleanExtra(MainActivity.EXTRA_OPEN_QUICK_ADD, false))
    }

    @Test
    fun checkAndNotify_whenActivityExistsToday_skipsPosting() = runTest {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        settingsRepository.setDailyNudgeEnabled(true)

        val noonTodayMillis = today.atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        transactionRepository.recordExpense(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 15_000L,
            note = "Coffee",
            occurredAtMillis = noonTodayMillis,
        )

        val posted = DailyLoggingNudgeWorker.checkAndNotify(
            context = app,
            transactionRepository = transactionRepository,
            settingsRepository = settingsRepository,
            today = today,
            zoneId = ZoneOffset.UTC,
        )

        assertFalse(posted)
        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        assertTrue(shadowOf(nm).allNotifications.isEmpty())
    }

    @Test
    fun checkAndNotify_whenNoSpendMarkedToday_skipsPosting() = runTest {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        settingsRepository.setDailyNudgeEnabled(true)
        settingsRepository.toggleNoSpendDay(today.toEpochDay())

        val posted = DailyLoggingNudgeWorker.checkAndNotify(
            context = app,
            transactionRepository = transactionRepository,
            settingsRepository = settingsRepository,
            today = today,
            zoneId = ZoneOffset.UTC,
        )

        assertFalse(posted)
        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        assertTrue(shadowOf(nm).allNotifications.isEmpty())
    }

    @Test
    fun checkAndNotify_defaultDisabled_doesNotPost() = runTest {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        assertFalse(settingsRepository.dailyNudgeEnabled.value)

        val posted = DailyLoggingNudgeWorker.checkAndNotify(
            context = app,
            transactionRepository = transactionRepository,
            settingsRepository = settingsRepository,
            today = today,
            zoneId = ZoneOffset.UTC,
        )
        assertFalse(posted)
    }
}
