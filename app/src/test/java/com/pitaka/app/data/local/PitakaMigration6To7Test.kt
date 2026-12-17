package com.pitaka.app.data.local

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.data.local.entity.RoutineOccurrenceEntity
import com.pitaka.app.data.local.entity.RoutineRuleEntity
import com.pitaka.app.domain.calculator.RoutineScheduleCalculator
import com.pitaka.app.domain.model.PlannedFlowDirection
import com.pitaka.app.domain.model.RoutineOccurrenceStatus
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class PitakaMigration6To7Test {

    private lateinit var context: Context
    private val testDbName = "pitaka_migration_6_7_test.db"

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(testDbName)
    }

    @After
    fun tearDown() {
        context.deleteDatabase(testDbName)
    }

    @Test
    fun migrate6To7_preservesExistingDataAndSupportsRoutines() = runTest {
        val dbFile = context.getDatabasePath(testDbName)
        dbFile.parentFile?.mkdirs()

        // Create a real v6 SQLite database matching exported schema 6.json
        val v6Db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        try {
            v6Db.execSQL("CREATE TABLE IF NOT EXISTS `wallets` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `kind` TEXT NOT NULL, `openingBalanceCentavos` INTEGER NOT NULL, `isArchived` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            v6Db.execSQL("CREATE TABLE IF NOT EXISTS `categories` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `direction` TEXT NOT NULL, `iconKey` TEXT NOT NULL, `isSystem` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            v6Db.execSQL("CREATE TABLE IF NOT EXISTS `savings_goals` (`id` TEXT NOT NULL, `walletId` TEXT NOT NULL, `name` TEXT NOT NULL, `targetCentavos` INTEGER, `deadlineEpochDay` INTEGER, `isArchived` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`walletId`) REFERENCES `wallets`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT)")
            v6Db.execSQL("CREATE INDEX IF NOT EXISTS `index_savings_goals_walletId` ON `savings_goals` (`walletId`)")
            v6Db.execSQL("CREATE TABLE IF NOT EXISTS `savings_goal_allocations` (`id` TEXT NOT NULL, `goalId` TEXT NOT NULL, `amountCentavos` INTEGER NOT NULL, `direction` TEXT NOT NULL, `linkedTransferGroupId` TEXT, `note` TEXT NOT NULL, `occurredAtMillis` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`goalId`) REFERENCES `savings_goals`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
            v6Db.execSQL("CREATE INDEX IF NOT EXISTS `index_savings_goal_allocations_goalId` ON `savings_goal_allocations` (`goalId`)")
            v6Db.execSQL("CREATE INDEX IF NOT EXISTS `index_savings_goal_allocations_linkedTransferGroupId` ON `savings_goal_allocations` (`linkedTransferGroupId`)")
            v6Db.execSQL("CREATE TABLE IF NOT EXISTS `bill_rules` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `defaultAmountCentavos` INTEGER NOT NULL, `categoryId` TEXT NOT NULL, `defaultWalletId` TEXT, `recurrence` TEXT NOT NULL, `dayOfMonth` INTEGER, `secondDayOfMonth` INTEGER, `remindDaysBefore` INTEGER NOT NULL, `isActive` INTEGER NOT NULL, `direction` TEXT NOT NULL DEFAULT 'EXPENSE', PRIMARY KEY(`id`), FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT, FOREIGN KEY(`defaultWalletId`) REFERENCES `wallets`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL)")
            v6Db.execSQL("CREATE INDEX IF NOT EXISTS `index_bill_rules_categoryId` ON `bill_rules` (`categoryId`)")
            v6Db.execSQL("CREATE INDEX IF NOT EXISTS `index_bill_rules_defaultWalletId` ON `bill_rules` (`defaultWalletId`)")
            v6Db.execSQL("CREATE TABLE IF NOT EXISTS `bill_occurrences` (`id` TEXT NOT NULL, `billRuleId` TEXT NOT NULL, `dueEpochDay` INTEGER NOT NULL, `expectedAmountCentavos` INTEGER NOT NULL, `status` TEXT NOT NULL, `paidAmountCentavos` INTEGER, `paidAtMillis` INTEGER, PRIMARY KEY(`id`), FOREIGN KEY(`billRuleId`) REFERENCES `bill_rules`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
            v6Db.execSQL("CREATE INDEX IF NOT EXISTS `index_bill_occurrences_billRuleId` ON `bill_occurrences` (`billRuleId`)")
            v6Db.execSQL("CREATE INDEX IF NOT EXISTS `index_bill_occurrences_dueEpochDay_status` ON `bill_occurrences` (`dueEpochDay`, `status`)")
            v6Db.execSQL("CREATE TABLE IF NOT EXISTS `people` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `normalizedName` TEXT NOT NULL, `note` TEXT NOT NULL, PRIMARY KEY(`id`))")
            v6Db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_people_normalizedName` ON `people` (`normalizedName`)")
            v6Db.execSQL("CREATE TABLE IF NOT EXISTS `debts` (`id` TEXT NOT NULL, `personId` TEXT NOT NULL, `direction` TEXT NOT NULL, `principalCentavos` INTEGER NOT NULL, `dueEpochDay` INTEGER, `originTransactionId` TEXT, `note` TEXT NOT NULL, `status` TEXT NOT NULL, `createdAtMillis` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`personId`) REFERENCES `people`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT, FOREIGN KEY(`originTransactionId`) REFERENCES `transactions`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL)")
            v6Db.execSQL("CREATE INDEX IF NOT EXISTS `index_debts_personId` ON `debts` (`personId`)")
            v6Db.execSQL("CREATE INDEX IF NOT EXISTS `index_debts_originTransactionId` ON `debts` (`originTransactionId`)")
            v6Db.execSQL("CREATE INDEX IF NOT EXISTS `index_debts_direction_status` ON `debts` (`direction`, `status`)")
            v6Db.execSQL("CREATE TABLE IF NOT EXISTS `debt_payments` (`id` TEXT NOT NULL, `debtId` TEXT NOT NULL, `amountCentavos` INTEGER NOT NULL, `paidAtMillis` INTEGER NOT NULL, `note` TEXT NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`debtId`) REFERENCES `debts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
            v6Db.execSQL("CREATE INDEX IF NOT EXISTS `index_debt_payments_debtId` ON `debt_payments` (`debtId`)")
            v6Db.execSQL("CREATE TABLE IF NOT EXISTS `transactions` (`id` TEXT NOT NULL, `type` TEXT NOT NULL, `amountCentavos` INTEGER NOT NULL, `walletId` TEXT NOT NULL, `categoryId` TEXT, `transferGroupId` TEXT, `billOccurrenceId` TEXT, `debtPaymentId` TEXT, `note` TEXT NOT NULL, `occurredAtMillis` INTEGER NOT NULL, `createdAtMillis` INTEGER NOT NULL, `receiptFileName` TEXT DEFAULT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`walletId`) REFERENCES `wallets`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT, FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT, FOREIGN KEY(`billOccurrenceId`) REFERENCES `bill_occurrences`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL, FOREIGN KEY(`debtPaymentId`) REFERENCES `debt_payments`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
            v6Db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_walletId_type` ON `transactions` (`walletId`, `type`)")
            v6Db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_categoryId` ON `transactions` (`categoryId`)")
            v6Db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_transferGroupId` ON `transactions` (`transferGroupId`)")
            v6Db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_billOccurrenceId` ON `transactions` (`billOccurrenceId`)")
            v6Db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_debtPaymentId` ON `transactions` (`debtPaymentId`)")
            v6Db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_occurredAtMillis` ON `transactions` (`occurredAtMillis`)")
            v6Db.execSQL("CREATE TABLE IF NOT EXISTS `entry_templates` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `direction` TEXT NOT NULL, `amountCentavos` INTEGER NOT NULL, `walletId` TEXT, `categoryId` TEXT NOT NULL, `note` TEXT NOT NULL, `sortOrder` INTEGER NOT NULL, `useCount` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`walletId`) REFERENCES `wallets`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL, FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
            v6Db.execSQL("CREATE INDEX IF NOT EXISTS `index_entry_templates_walletId` ON `entry_templates` (`walletId`)")
            v6Db.execSQL("CREATE INDEX IF NOT EXISTS `index_entry_templates_categoryId` ON `entry_templates` (`categoryId`)")
            v6Db.execSQL("CREATE INDEX IF NOT EXISTS `index_entry_templates_direction` ON `entry_templates` (`direction`)")
            v6Db.execSQL("CREATE TABLE IF NOT EXISTS `category_budgets` (`categoryId` TEXT NOT NULL, `monthlyLimitCentavos` INTEGER NOT NULL, `updatedAtMillis` INTEGER NOT NULL, PRIMARY KEY(`categoryId`), FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")

            v6Db.execSQL("INSERT INTO wallets VALUES ('w_cash', 'Cash', 'CASH', 50000, 0, 0)")
            v6Db.execSQL("INSERT INTO categories VALUES ('c_fare', 'Fare & transport', 'EXPENSE', 'directions_bus', 0, 1)")
            v6Db.execSQL("INSERT INTO transactions VALUES ('t_1', 'EXPENSE', 1500, 'w_cash', 'c_fare', NULL, NULL, NULL, 'Jeepney', 1700000000000, 1700000000000, NULL)")
            v6Db.version = 6
        } finally {
            v6Db.close()
        }

        val migratedDb = Room.databaseBuilder(context, PitakaDatabase::class.java, testDbName)
            .setJournalMode(RoomDatabase.JournalMode.TRUNCATE)
            .allowMainThreadQueries()
            .addMigrations(*PitakaMigrations.ALL)
            .build()

        try {
            assertEquals(50_000L, migratedDb.walletDao().getById("w_cash")!!.openingBalanceCentavos)
            assertEquals("Jeepney", migratedDb.transactionDao().getById("t_1")!!.note)

            migratedDb.routineDao().insertRule(
                RoutineRuleEntity(
                    id = "r_1",
                    title = "Morning fare",
                    direction = PlannedFlowDirection.EXPENSE,
                    defaultAmountCentavos = 15_00L,
                    categoryId = "c_fare",
                    defaultWalletId = "w_cash",
                    note = "Jeepney",
                    daysOfWeekMask = RoutineScheduleCalculator.DAYS_WEEKDAYS,
                    triggerMinuteOfDay = 420,
                    isActive = true,
                    startEpochDay = 20_800L,
                    createdAtMillis = 1_700_000_000_000L,
                ),
            )
            migratedDb.routineDao().insertOccurrenceIgnore(
                RoutineOccurrenceEntity(
                    id = "ro_1",
                    routineRuleId = "r_1",
                    scheduledEpochDay = 20_800L,
                    triggerMinuteOfDay = 420,
                    expectedAmountCentavos = 15_00L,
                    status = RoutineOccurrenceStatus.PENDING,
                    confirmedAmountCentavos = null,
                    confirmedAtMillis = null,
                    transactionId = null,
                ),
            )

            assertNotNull(migratedDb.routineDao().getRuleById("r_1"))
            assertEquals(RoutineOccurrenceStatus.PENDING, migratedDb.routineDao().getOccurrenceById("ro_1")!!.status)
        } finally {
            migratedDb.close()
        }
    }
}
