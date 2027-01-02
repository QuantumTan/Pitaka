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
import com.pitaka.app.data.repository.ChallengeRepository
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.data.repository.TransactionRepository
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ChallengeNotificationTest {

    private lateinit var app: Application
    private lateinit var database: PitakaDatabase
    private lateinit var challengeRepository: ChallengeRepository
    private lateinit var settingsRepository: SettingsRepository

    @Before
    fun setUp() = runTest {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("pitaka_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        database = Room.inMemoryDatabaseBuilder(app, PitakaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        StarterDataSeeder.seedIfNeeded(database)
        challengeRepository = ChallengeRepository(database, TransactionRepository(database))
        settingsRepository = SettingsRepository(PitakaPreferences(app))
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun formatActivityCopy_allFourAlertTypes_hideAmountsOnLockScreen() {
        val alerts = listOf(
            ChallengeActivityAlert.PartnerJoined(
                challengeId = "ch_1",
                challengeTitle = "Melchor and Jonathan",
                partnerName = "Melchor",
            ),
            ChallengeActivityAlert.PartnerCalledYouOut(
                challengeId = "ch_1",
                challengeTitle = "Melchor and Jonathan",
                partnerName = "Melchor",
                ruleTitle = "Bad Words",
                amountCentavos = 500L,
                note = "Caught on voice call",
            ),
            ChallengeActivityAlert.PartnerCalledYouOut(
                challengeId = "ch_1",
                challengeTitle = "Melchor and Jonathan",
                partnerName = "Melchor",
                ruleTitle = "Bad Words",
                amountCentavos = 500L,
                note = "",
            ),
            ChallengeActivityAlert.PartnerLoggedSlip(
                challengeId = "ch_1",
                challengeTitle = "Melchor and Jonathan",
                partnerName = "Melchor",
                ruleTitle = "Late sleep",
                amountCentavos = 2_500L,
                isDeposited = false,
            ),
            ChallengeActivityAlert.PartnerLoggedSlip(
                challengeId = "ch_1",
                challengeTitle = "Melchor and Jonathan",
                partnerName = "Melchor",
                ruleTitle = "Late sleep",
                amountCentavos = 2_500L,
                isDeposited = true,
            ),
            ChallengeActivityAlert.PartnerDepositedSlip(
                challengeId = "ch_1",
                challengeTitle = "Melchor and Jonathan",
                partnerName = "Melchor",
                ruleTitle = "Bad Words",
                amountCentavos = 500L,
            ),
        )

        alerts.forEach { alert ->
            val (title, body, publicText) = ChallengeNotificationHelper.formatActivityCopy(alert)
            assertTrue("Title must not be blank", title.isNotBlank())
            assertTrue("Body must not be blank", body.isNotBlank())
            assertTrue("Public lock-screen text must not be blank", publicText.isNotBlank())
            assertFalse("Public text must hide peso sign", publicText.contains("₱"))
            assertFalse("Public text must hide amounts", publicText.any { it.isDigit() })
            assertFalse("No em dashes in title", title.contains("—"))
            assertFalse("No em dashes in body", body.contains("—"))
        }

        val (callOutTitle, callOutBody, _) = ChallengeNotificationHelper.formatActivityCopy(alerts[1])
        assertEquals("Melchor called you out!", callOutTitle)
        assertTrue(callOutBody.contains("Bad Words"))
        assertTrue(callOutBody.contains("5.00"))
        assertTrue(callOutBody.contains("Caught on voice call"))
    }

    @Test
    fun postActivityAlert_postsPrivateNotificationWithChallengeDeepLink() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val posted = ChallengeNotificationHelper.postActivityAlert(
            context = app,
            alert = ChallengeActivityAlert.PartnerCalledYouOut(
                challengeId = "ch_42",
                challengeTitle = "Bestie Jar",
                partnerName = "Melchor",
                ruleTitle = "Milk tea",
                amountCentavos = 12_000L,
                note = "Caught at the mall",
            ),
        )

        assertTrue(posted)
        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notification = shadowOf(nm).allNotifications.single()
        assertEquals(NotificationCompat.VISIBILITY_PRIVATE, notification.visibility)
        assertEquals("Melchor called you out!", notification.extras.getString(Notification.EXTRA_TITLE))
        assertTrue(notification.extras.getString(Notification.EXTRA_TEXT).orEmpty().contains("120.00"))

        val publicVersion = notification.publicVersion
        assertNotNull(publicVersion)
        assertEquals("New Challenge Jar call-out", publicVersion.extras.getString(Notification.EXTRA_TEXT))

        val launchIntent = shadowOf(notification.contentIntent).savedIntent
        assertTrue(launchIntent.getBooleanExtra(MainActivity.EXTRA_OPEN_CHALLENGE_JAR, false))
        assertEquals("ch_42", launchIntent.getStringExtra(MainActivity.EXTRA_CHALLENGE_ID))
    }

    @Test
    fun pendingReminderWorker_singleJarWithPendingOwnSlips_postsPrivateReminderWithDeepLink() = runTest {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val jarId = challengeRepository.createChallenge(
            title = "Melchor and Jonathan",
            purposeNote = "Savings",
            targetCentavos = 200_000L,
            selfDisplayName = "Jonard",
            partnerDisplayName = "Melchor",
            linkedSavingsWalletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            linkedSavingsGoalId = null,
            shareOnline = false,
            creatorUid = null,
        )
        challengeRepository.logSlip(
            challengeId = jarId,
            ruleId = null,
            ruleTitle = "Bad Words",
            amountCentavos = 500L,
            note = "Oops",
            offenderIsMine = true,
            proofFileName = "p1.webp",
            proofSha256 = "a".repeat(64),
            depositNow = false,
        )

        val posted = ChallengePendingReminderWorker.checkAndNotify(
            context = app,
            challengeRepository = challengeRepository,
            settingsRepository = settingsRepository,
        )

        assertTrue(posted)
        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notification = shadowOf(nm).allNotifications.single()
        assertEquals(NotificationCompat.VISIBILITY_PRIVATE, notification.visibility)
        assertEquals("Pending deposit in Melchor and Jonathan", notification.extras.getString(Notification.EXTRA_TITLE))
        val body = notification.extras.getString(Notification.EXTRA_TEXT).orEmpty()
        assertTrue(body.contains("5.00"))
        assertTrue(body.contains("1 slip"))

        val publicText = notification.publicVersion.extras.getString(Notification.EXTRA_TEXT).orEmpty()
        assertEquals("Challenge Jar deposit reminder", publicText)
        assertFalse(publicText.contains("5.00"))

        val launchIntent = shadowOf(notification.contentIntent).savedIntent
        assertTrue(launchIntent.getBooleanExtra(MainActivity.EXTRA_OPEN_CHALLENGE_JAR, false))
        assertEquals(jarId, launchIntent.getStringExtra(MainActivity.EXTRA_CHALLENGE_ID))
    }

    @Test
    fun pendingReminderWorker_multipleJarsWithPending_postsInboxStyleSummary() = runTest {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val jar1 = challengeRepository.createChallenge(
            title = "Jar One",
            purposeNote = "",
            targetCentavos = null,
            selfDisplayName = "Jonard",
            partnerDisplayName = "Melchor",
            linkedSavingsWalletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            linkedSavingsGoalId = null,
            shareOnline = false,
            creatorUid = null,
        )
        val jar2 = challengeRepository.createChallenge(
            title = "Jar Two",
            purposeNote = "",
            targetCentavos = null,
            selfDisplayName = "Jonard",
            partnerDisplayName = "Alex",
            linkedSavingsWalletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            linkedSavingsGoalId = null,
            shareOnline = false,
            creatorUid = null,
        )
        challengeRepository.logSlip(
            challengeId = jar1,
            ruleId = null,
            ruleTitle = "Late",
            amountCentavos = 5_000L,
            note = "Overslept",
            offenderIsMine = true,
            proofFileName = "a.webp",
            proofSha256 = "a".repeat(64),
            depositNow = false,
        )
        challengeRepository.logSlip(
            challengeId = jar2,
            ruleId = null,
            ruleTitle = "Snack",
            amountCentavos = 10_000L,
            note = "Midnight cravings",
            offenderIsMine = true,
            proofFileName = "b.webp",
            proofSha256 = "b".repeat(64),
            depositNow = false,
        )

        val posted = ChallengePendingReminderWorker.checkAndNotify(
            context = app,
            challengeRepository = challengeRepository,
            settingsRepository = settingsRepository,
        )

        assertTrue(posted)
        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notification = shadowOf(nm).allNotifications.single()
        assertEquals("Pending Challenge Jar deposits", notification.extras.getString(Notification.EXTRA_TITLE))
        assertTrue(notification.extras.getString(Notification.EXTRA_TEXT).orEmpty().contains("150.00"))
        val launchIntent = shadowOf(notification.contentIntent).savedIntent
        assertTrue(launchIntent.getBooleanExtra(MainActivity.EXTRA_OPEN_CHALLENGE_JAR, false))
        assertNull(launchIntent.getStringExtra(MainActivity.EXTRA_CHALLENGE_ID))
    }

    @Test
    fun pendingReminderWorker_skipsWhenDisabledOrOnlyPartnerPendingOrAlreadyDeposited() = runTest {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val jarId = challengeRepository.createChallenge(
            title = "Clean Jar",
            purposeNote = "",
            targetCentavos = null,
            selfDisplayName = "Jonard",
            partnerDisplayName = "Melchor",
            linkedSavingsWalletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            linkedSavingsGoalId = null,
            shareOnline = false,
            creatorUid = null,
        )
        // Partner pending slip (not mine) + my already-deposited slip -> should NOT notify
        challengeRepository.logSlip(
            challengeId = jarId,
            ruleId = null,
            ruleTitle = "Partner slip",
            amountCentavos = 2_000L,
            note = "Caught partner",
            offenderIsMine = false,
            proofFileName = "p1.webp",
            proofSha256 = "a".repeat(64),
            depositNow = false,
        )
        challengeRepository.logSlip(
            challengeId = jarId,
            ruleId = null,
            ruleTitle = "Deposited mine",
            amountCentavos = 2_000L,
            note = "Already settled",
            offenderIsMine = true,
            proofFileName = "p2.webp",
            proofSha256 = "b".repeat(64),
            depositNow = true,
            usePhysicalCashJar = true,
        )

        assertFalse(
            ChallengePendingReminderWorker.checkAndNotify(
                context = app,
                challengeRepository = challengeRepository,
                settingsRepository = settingsRepository,
            ),
        )

        // Add own pending slip, then disable challenge reminders -> still false
        challengeRepository.logSlip(
            challengeId = jarId,
            ruleId = null,
            ruleTitle = "Own pending",
            amountCentavos = 2_000L,
            note = "Need to deposit later",
            offenderIsMine = true,
            proofFileName = "p3.webp",
            proofSha256 = "c".repeat(64),
            depositNow = false,
        )
        settingsRepository.setChallengeRemindersEnabled(false)
        assertFalse(
            ChallengePendingReminderWorker.checkAndNotify(
                context = app,
                challengeRepository = challengeRepository,
                settingsRepository = settingsRepository,
            ),
        )
        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        assertTrue(shadowOf(nm).allNotifications.isEmpty())
    }
}
