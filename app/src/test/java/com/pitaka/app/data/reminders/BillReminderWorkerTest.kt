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
import com.pitaka.app.data.repository.BillRepository
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.domain.model.BillRecurrence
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
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class BillReminderWorkerTest {

    private lateinit var app: Application
    private lateinit var database: PitakaDatabase
    private lateinit var billRepository: BillRepository
    private lateinit var settingsRepository: SettingsRepository

    private val todayEpochDay = LocalDate.of(2026, 12, 14).toEpochDay()

    @Before
    fun setUp() = runTest {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("pitaka_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        database = Room.inMemoryDatabaseBuilder(app, PitakaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        StarterDataSeeder.seedIfNeeded(database)
        billRepository = BillRepository(database)
        settingsRepository = SettingsRepository(PitakaPreferences(app))

        billRepository.createBill(
            title = "Meralco",
            amountCentavos = 250_000L,
            categoryId = StarterDataSeeder.CAT_EXPENSE_BILLS_ID,
            defaultWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            recurrence = BillRecurrence.MONTHLY,
            dueEpochDay = todayEpochDay,
            remindDaysBefore = 3,
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun checkAndNotify_whenPermissionMissing_doesNotPostNotification() = runTest {
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)

        val posted = BillReminderWorker.checkAndNotify(
            context = app,
            billRepository = billRepository,
            settingsRepository = settingsRepository,
            todayEpochDay = todayEpochDay,
        )

        assertFalse(posted)
        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        assertTrue(shadowOf(nm).allNotifications.isEmpty())
    }

    @Test
    fun checkAndNotify_whenRemindersDisabled_doesNotPostNotification() = runTest {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        settingsRepository.setBillRemindersEnabled(false)

        val posted = BillReminderWorker.checkAndNotify(
            context = app,
            billRepository = billRepository,
            settingsRepository = settingsRepository,
            todayEpochDay = todayEpochDay,
        )

        assertFalse(posted)
        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        assertTrue(shadowOf(nm).allNotifications.isEmpty())
    }

    @Test
    fun checkAndNotify_whenEnabledAndPermitted_postsPrivateNotificationWithDeepLinkAndIcon() = runTest {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        settingsRepository.setBillRemindersEnabled(true)

        val posted = BillReminderWorker.checkAndNotify(
            context = app,
            billRepository = billRepository,
            settingsRepository = settingsRepository,
            todayEpochDay = todayEpochDay,
        )

        assertTrue(posted)
        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notifications = shadowOf(nm).allNotifications
        assertEquals(1, notifications.size)
        val notification = notifications.single()

        assertEquals(R.drawable.ic_stat_pitaka, notification.smallIcon.resId)
        assertEquals(NotificationCompat.VISIBILITY_PRIVATE, notification.visibility)

        val publicVersion = notification.publicVersion
        assertNotNull(publicVersion)
        val publicTitle = publicVersion.extras.getString(Notification.EXTRA_TITLE)
        val publicText = publicVersion.extras.getString(Notification.EXTRA_TEXT)
        assertEquals("Pitaka", publicTitle)
        assertEquals("Upcoming bill reminder", publicText)
        assertFalse(publicText.orEmpty().contains("Meralco"))
        assertFalse(publicText.orEmpty().contains("2,500"))

        val contentIntent = shadowOf(notification.contentIntent).savedIntent
        assertEquals("BILLS_UTANG", contentIntent.getStringExtra(MainActivity.EXTRA_START_TAB))
        assertEquals("BILLS", contentIntent.getStringExtra(MainActivity.EXTRA_DUES_SECTION))
    }

    @Test
    fun checkAndNotify_multipleDueBills_usesInboxStyleAndRedactsPublicVersion() = runTest {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        settingsRepository.setBillRemindersEnabled(true)

        billRepository.createBill(
            title = "PLDT Fiber",
            amountCentavos = 169_900L,
            categoryId = StarterDataSeeder.CAT_EXPENSE_BILLS_ID,
            defaultWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            recurrence = BillRecurrence.MONTHLY,
            dueEpochDay = todayEpochDay + 1,
            remindDaysBefore = 3,
        )

        val posted = BillReminderWorker.checkAndNotify(
            context = app,
            billRepository = billRepository,
            settingsRepository = settingsRepository,
            todayEpochDay = todayEpochDay,
        )

        assertTrue(posted)
        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notification = shadowOf(nm).allNotifications.single()
        assertEquals("2 bills due soon", notification.extras.getString(Notification.EXTRA_TITLE))
        val lines = notification.extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
        assertNotNull(lines)
        assertEquals(2, lines!!.size)
        assertTrue(lines.any { it.toString().contains("Meralco") })
        assertTrue(lines.any { it.toString().contains("PLDT Fiber") })
    }

    @Test
    fun syncAllWithTimezone_replacesOnFirstRunAndZoneChange_andKeepsWhenSameZone() {
        val prefs = PitakaPreferences(app)
        val replaceFlags = mutableListOf<Boolean>()

        // First run with no saved zone -> replaces and saves Asia/Manila
        val firstChanged = PitakaReminderScheduler.syncAllWithTimezone(
            preferences = prefs,
            currentZoneId = ZoneId.of("Asia/Manila"),
        ) { replaceFlags.add(it) }
        assertTrue(firstChanged)
        assertEquals("Asia/Manila", prefs.getLastScheduledReminderZoneId())

        // Second run in same zone -> keeps existing schedule
        val sameChanged = PitakaReminderScheduler.syncAllWithTimezone(
            preferences = prefs,
            currentZoneId = ZoneId.of("Asia/Manila"),
        ) { replaceFlags.add(it) }
        assertFalse(sameChanged)

        // Third run after traveling to America/Los_Angeles -> replaces and saves new zone
        val movedChanged = PitakaReminderScheduler.syncAllWithTimezone(
            preferences = prefs,
            currentZoneId = ZoneId.of("America/Los_Angeles"),
        ) { replaceFlags.add(it) }
        assertTrue(movedChanged)
        assertEquals("America/Los_Angeles", prefs.getLastScheduledReminderZoneId())

        assertEquals(listOf(true, false, true), replaceFlags)
    }
}
