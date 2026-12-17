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
import com.pitaka.app.R
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.StarterDataSeeder
import com.pitaka.app.data.preferences.PitakaPreferences
import com.pitaka.app.data.repository.DebtRepository
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.domain.model.DebtDirection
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class UtangReminderWorkerTest {

    private lateinit var app: Application
    private lateinit var database: PitakaDatabase
    private lateinit var debtRepository: DebtRepository
    private lateinit var settingsRepository: SettingsRepository

    private val todayEpochDay = LocalDate.of(2026, 12, 14).toEpochDay()
    private val nowMillis = 1_797_206_400_000L

    @Before
    fun setUp() = runTest {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("pitaka_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        database = Room.inMemoryDatabaseBuilder(app, PitakaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        StarterDataSeeder.seedIfNeeded(database)
        debtRepository = DebtRepository(database)
        settingsRepository = SettingsRepository(PitakaPreferences(app))
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun checkAndNotify_dueDebt_postsPrivateNotificationWithUtangDeepLink() = runTest {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        debtRepository.recordDebt(
            personName = "Juan",
            direction = DebtDirection.I_OWE,
            principalCentavos = 50_000L,
            dueEpochDay = todayEpochDay + 1,
            note = "Lunch",
            updateWalletBalance = false,
            walletId = null,
            occurredAtMillis = nowMillis,
        )

        val posted = UtangReminderWorker.checkAndNotify(
            context = app,
            debtRepository = debtRepository,
            settingsRepository = settingsRepository,
            todayEpochDay = todayEpochDay,
        )

        assertTrue(posted)
        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notification = shadowOf(nm).allNotifications.single()
        assertEquals(R.drawable.ic_stat_pitaka, notification.smallIcon.resId)
        assertEquals(NotificationCompat.VISIBILITY_PRIVATE, notification.visibility)
        assertEquals("Utang due: Juan", notification.extras.getString(Notification.EXTRA_TITLE))
        assertTrue(notification.extras.getString(Notification.EXTRA_TEXT).orEmpty().contains("Due tomorrow"))

        val publicVersion = notification.publicVersion
        assertNotNull(publicVersion)
        val publicText = publicVersion.extras.getString(Notification.EXTRA_TEXT).orEmpty()
        assertEquals("Upcoming utang reminder", publicText)
        assertFalse(publicText.contains("Juan"))
        assertFalse(publicText.contains("500"))

        val contentIntent = shadowOf(notification.contentIntent).savedIntent
        assertEquals("BILLS_UTANG", contentIntent.getStringExtra(MainActivity.EXTRA_START_TAB))
        assertEquals("UTANG", contentIntent.getStringExtra(MainActivity.EXTRA_DUES_SECTION))
        assertEquals("I_OWE", contentIntent.getStringExtra(MainActivity.EXTRA_DUES_DEBT_DIRECTION))
    }

    @Test
    fun checkAndNotify_skipsSettledNoDueDateAndFarFutureDebts() = runTest {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        // Settled debt
        val settledId = debtRepository.recordDebt(
            personName = "Maria",
            direction = DebtDirection.OWED_TO_ME,
            principalCentavos = 20_000L,
            dueEpochDay = todayEpochDay,
            note = "",
            updateWalletBalance = false,
            walletId = null,
            occurredAtMillis = nowMillis,
        )
        debtRepository.recordDebtPayment(
            debtId = settledId,
            amountCentavos = 20_000L,
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            note = "Paid",
            paidAtMillis = nowMillis,
        )

        // No due date
        debtRepository.recordDebt(
            personName = "Pedro",
            direction = DebtDirection.I_OWE,
            principalCentavos = 10_000L,
            dueEpochDay = null,
            note = "",
            updateWalletBalance = false,
            walletId = null,
            occurredAtMillis = nowMillis,
        )

        // Due 5 days from now (beyond 2-day window)
        debtRepository.recordDebt(
            personName = "Ana",
            direction = DebtDirection.I_OWE,
            principalCentavos = 30_000L,
            dueEpochDay = todayEpochDay + 5,
            note = "",
            updateWalletBalance = false,
            walletId = null,
            occurredAtMillis = nowMillis,
        )

        val posted = UtangReminderWorker.checkAndNotify(
            context = app,
            debtRepository = debtRepository,
            settingsRepository = settingsRepository,
            todayEpochDay = todayEpochDay,
        )

        assertFalse(posted)
        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        assertTrue(shadowOf(nm).allNotifications.isEmpty())
    }

    @Test
    fun checkAndNotify_disabledOrMissingPermission_doesNotPost() = runTest {
        debtRepository.recordDebt(
            personName = "Carlo",
            direction = DebtDirection.OWED_TO_ME,
            principalCentavos = 100_000L,
            dueEpochDay = todayEpochDay,
            note = "",
            updateWalletBalance = false,
            walletId = null,
            occurredAtMillis = nowMillis,
        )

        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        assertFalse(
            UtangReminderWorker.checkAndNotify(app, debtRepository, settingsRepository, todayEpochDay),
        )

        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        settingsRepository.setUtangRemindersEnabled(false)
        assertFalse(
            UtangReminderWorker.checkAndNotify(app, debtRepository, settingsRepository, todayEpochDay),
        )
    }
}
