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
import com.pitaka.app.data.repository.SavingsRepository
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.data.repository.WalletRepository
import com.pitaka.app.domain.model.GoalAllocationDirection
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
class SavingsDeadlineWorkerTest {

    private lateinit var app: Application
    private lateinit var database: PitakaDatabase
    private lateinit var walletRepository: WalletRepository
    private lateinit var savingsRepository: SavingsRepository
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
        walletRepository = WalletRepository(database)
        savingsRepository = SavingsRepository(database)
        settingsRepository = SettingsRepository(PitakaPreferences(app))
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_SAVINGS_ID, 2_000_000L)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun checkAndNotify_incompleteGoalWithin7Days_postsPrivateNotificationToSavingsTab() = runTest {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val goalId = savingsRepository.createSavingsGoal(
            walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            name = "Emergency Fund",
            targetCentavos = 1_000_000L,
            deadlineEpochDay = todayEpochDay + 5,
        )
        savingsRepository.allocateWithinSavings(
            goalId = goalId,
            amountCentavos = 400_000L,
            direction = GoalAllocationDirection.ALLOCATE,
            note = "Initial",
            occurredAtMillis = nowMillis,
        )

        val posted = SavingsDeadlineWorker.checkAndNotify(
            context = app,
            savingsRepository = savingsRepository,
            settingsRepository = settingsRepository,
            todayEpochDay = todayEpochDay,
        )

        assertTrue(posted)
        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notification = shadowOf(nm).allNotifications.single()
        assertEquals(NotificationCompat.VISIBILITY_PRIVATE, notification.visibility)
        assertEquals("Alkansya deadline: Emergency Fund", notification.extras.getString(Notification.EXTRA_TITLE))
        val body = notification.extras.getString(Notification.EXTRA_TEXT).orEmpty()
        assertTrue(body.contains("6,000"))
        assertTrue(body.contains("40%"))
        assertTrue(body.contains("5d left"))

        val publicVersion = notification.publicVersion
        assertNotNull(publicVersion)
        val publicText = publicVersion.extras.getString(Notification.EXTRA_TEXT).orEmpty()
        assertEquals("Alkansya goal deadline reminder", publicText)
        assertFalse(publicText.contains("Emergency Fund"))
        assertFalse(publicText.contains("6,000"))

        val contentIntent = shadowOf(notification.contentIntent).savedIntent
        assertEquals("SAVINGS", contentIntent.getStringExtra(MainActivity.EXTRA_START_TAB))
    }

    @Test
    fun checkAndNotify_skipsCompletedGoalsAndFarDeadlines() = runTest {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        // Completed goal due tomorrow
        val doneGoalId = savingsRepository.createSavingsGoal(
            walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            name = "New Phone",
            targetCentavos = 500_000L,
            deadlineEpochDay = todayEpochDay + 1,
        )
        savingsRepository.allocateWithinSavings(
            goalId = doneGoalId,
            amountCentavos = 500_000L,
            direction = GoalAllocationDirection.ALLOCATE,
            note = "Funded",
            occurredAtMillis = nowMillis,
        )

        // Goal due 14 days away
        savingsRepository.createSavingsGoal(
            walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            name = "Japan Trip",
            targetCentavos = 1_500_000L,
            deadlineEpochDay = todayEpochDay + 14,
        )

        val posted = SavingsDeadlineWorker.checkAndNotify(
            context = app,
            savingsRepository = savingsRepository,
            settingsRepository = settingsRepository,
            todayEpochDay = todayEpochDay,
        )

        assertFalse(posted)
        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        assertTrue(shadowOf(nm).allNotifications.isEmpty())
    }
}
