package com.pitaka.app

import android.app.UiModeManager
import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.os.Looper
import android.provider.Settings
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.StarterDataSeeder
import com.pitaka.app.domain.model.ThemeMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = PitakaApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class MainActivityLaunchTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    private var activityController: ActivityController<MainActivity>? = null

    @After
    fun tearDown() {
        activityController?.let { controller ->
            runCatching { controller.pause().stop().destroy() }
        }
        activityController = null
        val app = ApplicationProvider.getApplicationContext<Context>() as? PitakaApplication
        runCatching { app?.container?.database?.close() }
        app?.deleteDatabase(PitakaDatabase.DATABASE_NAME)
    }

    @Test
    fun coldLaunchOnFreshDatabase_startsMainActivityWithoutCrashing() {
        val app = ApplicationProvider.getApplicationContext<PitakaApplication>()

        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        activityController = controller
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        val activity = controller.get()
        assertFalse("MainActivity must remain open after cold start", activity.isFinishing)
        assertEquals(Lifecycle.State.RESUMED, activity.lifecycle.currentState)

        runBlocking {
            withTimeout(5_000L) {
                while (app.container.database.walletDao().getById(StarterDataSeeder.WALLET_CASH_ID) == null) {
                    delay(25L)
                }
            }
            assertEquals(
                PitakaDatabase.DATABASE_VERSION,
                app.container.database.openHelper.readableDatabase.version,
            )
            assertNotNull(app.container.database.walletDao().getById(StarterDataSeeder.WALLET_CASH_ID))
        }
    }

    @Test
    @Config(
        sdk = [34],
        application = PreseededV6PitakaApplication::class,
        qualifiers = "w411dp-h891dp-xxhdpi",
    )
    fun coldLaunchAfterV6Database_migratesToV7AndStartsCleanly() {
        val app = ApplicationProvider.getApplicationContext<PitakaApplication>()

        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        activityController = controller
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        val activity = controller.get()
        assertFalse("MainActivity must remain open after v6->v7 upgrade", activity.isFinishing)
        assertEquals(Lifecycle.State.RESUMED, activity.lifecycle.currentState)

        runBlocking {
            withTimeout(5_000L) {
                while (app.container.database.categoryDao().getById(StarterDataSeeder.CAT_EXPENSE_TRANSFER_FEES_ID) == null ||
                    !app.container.preferences.isStarterDataSeeded()
                ) {
                    delay(25L)
                }
            }
            assertEquals(
                PitakaDatabase.DATABASE_VERSION,
                app.container.database.openHelper.readableDatabase.version,
            )
            assertNull(app.container.database.walletDao().getById(StarterDataSeeder.WALLET_GCASH_ID))
            val cash = app.container.database.walletDao().getById(StarterDataSeeder.WALLET_CASH_ID)
            assertNotNull(cash)
            assertEquals(123_400L, cash!!.openingBalanceCentavos)

            val txn = app.container.database.transactionDao().getById("t_v6_existing")
            assertNotNull(txn)
            assertEquals("Taho", txn!!.note)
            assertTrue(txn.amountCentavos == 2_500L)
        }
    }

    @Test
    fun consumedNotificationLaunchIntentExtrasAreStrippedSoRotationDoesNotRetrigger() {
        val app = ApplicationProvider.getApplicationContext<PitakaApplication>()
        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        app.container.settingsRepository.markOnboardingCompleted()
        app.container.settingsRepository.setAppLockEnabled(false)

        val launchIntent = Intent(app, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_START_TAB, "BILLS_UTANG")
            putExtra(MainActivity.EXTRA_DUES_SECTION, "UTANG")
            putExtra(MainActivity.EXTRA_PLAN_SECTION, "UTANG")
            putExtra(MainActivity.EXTRA_DUES_DEBT_DIRECTION, "I_OWE")
            putExtra(MainActivity.EXTRA_OPEN_QUICK_ADD, true)
            putExtra(MainActivity.EXTRA_OPEN_INSIGHTS, true)
        }

        val controller = Robolectric.buildActivity(MainActivity::class.java, launchIntent).setup()
        activityController = controller
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        composeRule.waitForIdle()

        val activity = controller.get()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            !activity.intent.hasExtra(MainActivity.EXTRA_OPEN_QUICK_ADD)
        }

        assertFalse(activity.intent.hasExtra(MainActivity.EXTRA_START_TAB))
        assertFalse(activity.intent.hasExtra(MainActivity.EXTRA_DUES_SECTION))
        assertFalse(activity.intent.hasExtra(MainActivity.EXTRA_PLAN_SECTION))
        assertFalse(activity.intent.hasExtra(MainActivity.EXTRA_DUES_DEBT_DIRECTION))
        assertFalse(activity.intent.hasExtra(MainActivity.EXTRA_OPEN_QUICK_ADD))
        assertFalse(activity.intent.hasExtra(MainActivity.EXTRA_OPEN_INSIGHTS))

        // Simulating a rotation/recreation with the same intent must not re-parse any stale nav extras
        // or re-open Quick Add.
        val recreatedIntent = activity.intent
        controller.pause().stop().destroy()
        val rotatedController = Robolectric.buildActivity(MainActivity::class.java, recreatedIntent).setup()
        activityController = rotatedController
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        composeRule.waitForIdle()

        val rotatedActivity = rotatedController.get()
        assertFalse(rotatedActivity.intent.hasExtra(MainActivity.EXTRA_START_TAB))
        assertFalse(rotatedActivity.intent.hasExtra(MainActivity.EXTRA_DUES_SECTION))
        assertFalse(rotatedActivity.intent.hasExtra(MainActivity.EXTRA_PLAN_SECTION))
        assertFalse(rotatedActivity.intent.hasExtra(MainActivity.EXTRA_DUES_DEBT_DIRECTION))
        assertFalse(rotatedActivity.intent.hasExtra(MainActivity.EXTRA_OPEN_QUICK_ADD))
        assertFalse(rotatedActivity.intent.hasExtra(MainActivity.EXTRA_OPEN_INSIGHTS))
        assertTrue(
            "Rotation after consuming notification intent must not re-open Quick Add",
            composeRule.onAllNodesWithText("Expense").fetchSemanticsNodes().isEmpty(),
        )
    }

    @Test
    fun themeModeChange_syncsApplicationNightModeOnApi31Plus() {
        val app = ApplicationProvider.getApplicationContext<PitakaApplication>()
        app.container.settingsRepository.markOnboardingCompleted()
        app.container.settingsRepository.setAppLockEnabled(false)

        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        activityController = controller
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        composeRule.waitForIdle()

        val uiModeManager = controller.get().getSystemService(UiModeManager::class.java)
        val shadowUiMode = Shadows.shadowOf(uiModeManager)

        app.container.settingsRepository.setThemeMode(ThemeMode.DARK)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        composeRule.waitForIdle()
        assertEquals(UiModeManager.MODE_NIGHT_YES, shadowUiMode.applicationNightMode)

        app.container.settingsRepository.setThemeMode(ThemeMode.LIGHT)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        composeRule.waitForIdle()
        assertEquals(UiModeManager.MODE_NIGHT_NO, shadowUiMode.applicationNightMode)

        app.container.settingsRepository.setThemeMode(ThemeMode.SYSTEM)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        composeRule.waitForIdle()
        assertEquals(UiModeManager.MODE_NIGHT_AUTO, shadowUiMode.applicationNightMode)
    }
}

class PreseededV6PitakaApplication : PitakaApplication() {
    override fun onCreate() {
        seedV6Database(this)
        super.onCreate()
    }

    private fun seedV6Database(context: Context) {
        context.deleteDatabase(PitakaDatabase.DATABASE_NAME)
        val dbFile = context.getDatabasePath(PitakaDatabase.DATABASE_NAME)
        dbFile.parentFile?.mkdirs()

        val db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        try {
            db.execSQL("CREATE TABLE IF NOT EXISTS `wallets` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `kind` TEXT NOT NULL, `openingBalanceCentavos` INTEGER NOT NULL, `isArchived` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            db.execSQL("CREATE TABLE IF NOT EXISTS `categories` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `direction` TEXT NOT NULL, `iconKey` TEXT NOT NULL, `isSystem` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            db.execSQL("CREATE TABLE IF NOT EXISTS `savings_goals` (`id` TEXT NOT NULL, `walletId` TEXT NOT NULL, `name` TEXT NOT NULL, `targetCentavos` INTEGER, `deadlineEpochDay` INTEGER, `isArchived` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`walletId`) REFERENCES `wallets`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_savings_goals_walletId` ON `savings_goals` (`walletId`)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `savings_goal_allocations` (`id` TEXT NOT NULL, `goalId` TEXT NOT NULL, `amountCentavos` INTEGER NOT NULL, `direction` TEXT NOT NULL, `linkedTransferGroupId` TEXT, `note` TEXT NOT NULL, `occurredAtMillis` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`goalId`) REFERENCES `savings_goals`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_savings_goal_allocations_goalId` ON `savings_goal_allocations` (`goalId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_savings_goal_allocations_linkedTransferGroupId` ON `savings_goal_allocations` (`linkedTransferGroupId`)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `bill_rules` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `defaultAmountCentavos` INTEGER NOT NULL, `categoryId` TEXT NOT NULL, `defaultWalletId` TEXT, `recurrence` TEXT NOT NULL, `dayOfMonth` INTEGER, `secondDayOfMonth` INTEGER, `remindDaysBefore` INTEGER NOT NULL, `isActive` INTEGER NOT NULL, `direction` TEXT NOT NULL DEFAULT 'EXPENSE', PRIMARY KEY(`id`), FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT, FOREIGN KEY(`defaultWalletId`) REFERENCES `wallets`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_bill_rules_categoryId` ON `bill_rules` (`categoryId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_bill_rules_defaultWalletId` ON `bill_rules` (`defaultWalletId`)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `bill_occurrences` (`id` TEXT NOT NULL, `billRuleId` TEXT NOT NULL, `dueEpochDay` INTEGER NOT NULL, `expectedAmountCentavos` INTEGER NOT NULL, `status` TEXT NOT NULL, `paidAmountCentavos` INTEGER, `paidAtMillis` INTEGER, PRIMARY KEY(`id`), FOREIGN KEY(`billRuleId`) REFERENCES `bill_rules`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_bill_occurrences_billRuleId` ON `bill_occurrences` (`billRuleId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_bill_occurrences_dueEpochDay_status` ON `bill_occurrences` (`dueEpochDay`, `status`)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `people` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `normalizedName` TEXT NOT NULL, `note` TEXT NOT NULL, PRIMARY KEY(`id`))")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_people_normalizedName` ON `people` (`normalizedName`)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `debts` (`id` TEXT NOT NULL, `personId` TEXT NOT NULL, `direction` TEXT NOT NULL, `principalCentavos` INTEGER NOT NULL, `dueEpochDay` INTEGER, `originTransactionId` TEXT, `note` TEXT NOT NULL, `status` TEXT NOT NULL, `createdAtMillis` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`personId`) REFERENCES `people`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT, FOREIGN KEY(`originTransactionId`) REFERENCES `transactions`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_debts_personId` ON `debts` (`personId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_debts_originTransactionId` ON `debts` (`originTransactionId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_debts_direction_status` ON `debts` (`direction`, `status`)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `debt_payments` (`id` TEXT NOT NULL, `debtId` TEXT NOT NULL, `amountCentavos` INTEGER NOT NULL, `paidAtMillis` INTEGER NOT NULL, `note` TEXT NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`debtId`) REFERENCES `debts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_debt_payments_debtId` ON `debt_payments` (`debtId`)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `transactions` (`id` TEXT NOT NULL, `type` TEXT NOT NULL, `amountCentavos` INTEGER NOT NULL, `walletId` TEXT NOT NULL, `categoryId` TEXT, `transferGroupId` TEXT, `billOccurrenceId` TEXT, `debtPaymentId` TEXT, `note` TEXT NOT NULL, `occurredAtMillis` INTEGER NOT NULL, `createdAtMillis` INTEGER NOT NULL, `receiptFileName` TEXT DEFAULT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`walletId`) REFERENCES `wallets`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT, FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT, FOREIGN KEY(`billOccurrenceId`) REFERENCES `bill_occurrences`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL, FOREIGN KEY(`debtPaymentId`) REFERENCES `debt_payments`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_walletId_type` ON `transactions` (`walletId`, `type`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_categoryId` ON `transactions` (`categoryId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_transferGroupId` ON `transactions` (`transferGroupId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_billOccurrenceId` ON `transactions` (`billOccurrenceId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_debtPaymentId` ON `transactions` (`debtPaymentId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_occurredAtMillis` ON `transactions` (`occurredAtMillis`)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `entry_templates` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `direction` TEXT NOT NULL, `amountCentavos` INTEGER NOT NULL, `walletId` TEXT, `categoryId` TEXT NOT NULL, `note` TEXT NOT NULL, `sortOrder` INTEGER NOT NULL, `useCount` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`walletId`) REFERENCES `wallets`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL, FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_entry_templates_walletId` ON `entry_templates` (`walletId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_entry_templates_categoryId` ON `entry_templates` (`categoryId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_entry_templates_direction` ON `entry_templates` (`direction`)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `category_budgets` (`categoryId` TEXT NOT NULL, `monthlyLimitCentavos` INTEGER NOT NULL, `updatedAtMillis` INTEGER NOT NULL, PRIMARY KEY(`categoryId`), FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")

            db.execSQL(
                "INSERT INTO wallets VALUES ('${StarterDataSeeder.WALLET_CASH_ID}', 'Cash', 'CASH', 123400, 0, 0)",
            )
            db.execSQL(
                "INSERT INTO categories VALUES ('${StarterDataSeeder.CAT_EXPENSE_FOOD_ID}', 'Food', 'EXPENSE', 'restaurant', 0, 0)",
            )
            db.execSQL(
                "INSERT INTO transactions VALUES ('t_v6_existing', 'EXPENSE', 2500, '${StarterDataSeeder.WALLET_CASH_ID}', '${StarterDataSeeder.CAT_EXPENSE_FOOD_ID}', NULL, NULL, NULL, 'Taho', 1700000000000, 1700000000000, NULL)",
            )
            db.version = 6
        } finally {
            db.close()
        }
    }
}
