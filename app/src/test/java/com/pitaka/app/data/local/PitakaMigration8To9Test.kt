package com.pitaka.app.data.local

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class PitakaMigration8To9Test {

    private lateinit var context: Context
    private val testDbName = "pitaka_migration_8_9_test.db"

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
    fun migrate8To9_preservesExistingDataAndDefaultsTransactionsToNotArchived() = runTest {
        val dbFile = context.getDatabasePath(testDbName)
        dbFile.parentFile?.mkdirs()

        val v8Db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        try {
            v8Db.execSQL("CREATE TABLE IF NOT EXISTS `wallets` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `kind` TEXT NOT NULL, `openingBalanceCentavos` INTEGER NOT NULL, `isArchived` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL, `excludeFromTotal` INTEGER NOT NULL DEFAULT 0, `creditLimitCentavos` INTEGER DEFAULT NULL, `statementDayOfMonth` INTEGER DEFAULT NULL, `dueDayOfMonth` INTEGER DEFAULT NULL, PRIMARY KEY(`id`))")
            v8Db.execSQL("CREATE TABLE IF NOT EXISTS `savings_goals` (`id` TEXT NOT NULL, `walletId` TEXT NOT NULL, `name` TEXT NOT NULL, `targetCentavos` INTEGER, `deadlineEpochDay` INTEGER, `isArchived` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`walletId`) REFERENCES `wallets`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT)")
            v8Db.execSQL("CREATE INDEX IF NOT EXISTS `index_savings_goals_walletId` ON `savings_goals` (`walletId`)")
            v8Db.execSQL("CREATE TABLE IF NOT EXISTS `savings_goal_allocations` (`id` TEXT NOT NULL, `goalId` TEXT NOT NULL, `amountCentavos` INTEGER NOT NULL, `direction` TEXT NOT NULL, `linkedTransferGroupId` TEXT, `note` TEXT NOT NULL, `occurredAtMillis` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`goalId`) REFERENCES `savings_goals`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
            v8Db.execSQL("CREATE INDEX IF NOT EXISTS `index_savings_goal_allocations_goalId` ON `savings_goal_allocations` (`goalId`)")
            v8Db.execSQL("CREATE INDEX IF NOT EXISTS `index_savings_goal_allocations_linkedTransferGroupId` ON `savings_goal_allocations` (`linkedTransferGroupId`)")
            v8Db.execSQL("CREATE TABLE IF NOT EXISTS `categories` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `direction` TEXT NOT NULL, `iconKey` TEXT NOT NULL, `isSystem` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            v8Db.execSQL("CREATE TABLE IF NOT EXISTS `transactions` (`id` TEXT NOT NULL, `type` TEXT NOT NULL, `amountCentavos` INTEGER NOT NULL, `walletId` TEXT NOT NULL, `categoryId` TEXT, `transferGroupId` TEXT, `billOccurrenceId` TEXT, `debtPaymentId` TEXT, `note` TEXT NOT NULL, `occurredAtMillis` INTEGER NOT NULL, `createdAtMillis` INTEGER NOT NULL, `receiptFileName` TEXT, PRIMARY KEY(`id`), FOREIGN KEY(`walletId`) REFERENCES `wallets`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT, FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT, FOREIGN KEY(`billOccurrenceId`) REFERENCES `bill_occurrences`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL, FOREIGN KEY(`debtPaymentId`) REFERENCES `debt_payments`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
            v8Db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_walletId_type` ON `transactions` (`walletId`, `type`)")
            v8Db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_categoryId` ON `transactions` (`categoryId`)")
            v8Db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_transferGroupId` ON `transactions` (`transferGroupId`)")
            v8Db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_billOccurrenceId` ON `transactions` (`billOccurrenceId`)")
            v8Db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_debtPaymentId` ON `transactions` (`debtPaymentId`)")
            v8Db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_occurredAtMillis` ON `transactions` (`occurredAtMillis`)")
            v8Db.execSQL("CREATE TABLE IF NOT EXISTS `bill_rules` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `defaultAmountCentavos` INTEGER NOT NULL, `categoryId` TEXT NOT NULL, `defaultWalletId` TEXT, `recurrence` TEXT NOT NULL, `dayOfMonth` INTEGER, `secondDayOfMonth` INTEGER, `remindDaysBefore` INTEGER NOT NULL, `isActive` INTEGER NOT NULL, `direction` TEXT NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT, FOREIGN KEY(`defaultWalletId`) REFERENCES `wallets`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL)")
            v8Db.execSQL("CREATE INDEX IF NOT EXISTS `index_bill_rules_categoryId` ON `bill_rules` (`categoryId`)")
            v8Db.execSQL("CREATE INDEX IF NOT EXISTS `index_bill_rules_defaultWalletId` ON `bill_rules` (`defaultWalletId`)")
            v8Db.execSQL("CREATE TABLE IF NOT EXISTS `bill_occurrences` (`id` TEXT NOT NULL, `billRuleId` TEXT NOT NULL, `dueEpochDay` INTEGER NOT NULL, `expectedAmountCentavos` INTEGER NOT NULL, `status` TEXT NOT NULL, `paidAmountCentavos` INTEGER, `paidAtMillis` INTEGER, PRIMARY KEY(`id`), FOREIGN KEY(`billRuleId`) REFERENCES `bill_rules`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
            v8Db.execSQL("CREATE INDEX IF NOT EXISTS `index_bill_occurrences_billRuleId` ON `bill_occurrences` (`billRuleId`)")
            v8Db.execSQL("CREATE INDEX IF NOT EXISTS `index_bill_occurrences_dueEpochDay_status` ON `bill_occurrences` (`dueEpochDay`, `status`)")
            v8Db.execSQL("CREATE TABLE IF NOT EXISTS `people` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `normalizedName` TEXT NOT NULL, `note` TEXT NOT NULL, PRIMARY KEY(`id`))")
            v8Db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_people_normalizedName` ON `people` (`normalizedName`)")
            v8Db.execSQL("CREATE TABLE IF NOT EXISTS `debts` (`id` TEXT NOT NULL, `personId` TEXT NOT NULL, `direction` TEXT NOT NULL, `principalCentavos` INTEGER NOT NULL, `dueEpochDay` INTEGER, `originTransactionId` TEXT, `note` TEXT NOT NULL, `status` TEXT NOT NULL, `createdAtMillis` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`personId`) REFERENCES `people`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT, FOREIGN KEY(`originTransactionId`) REFERENCES `transactions`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL)")
            v8Db.execSQL("CREATE INDEX IF NOT EXISTS `index_debts_personId` ON `debts` (`personId`)")
            v8Db.execSQL("CREATE INDEX IF NOT EXISTS `index_debts_originTransactionId` ON `debts` (`originTransactionId`)")
            v8Db.execSQL("CREATE INDEX IF NOT EXISTS `index_debts_direction_status` ON `debts` (`direction`, `status`)")
            v8Db.execSQL("CREATE TABLE IF NOT EXISTS `debt_payments` (`id` TEXT NOT NULL, `debtId` TEXT NOT NULL, `amountCentavos` INTEGER NOT NULL, `paidAtMillis` INTEGER NOT NULL, `note` TEXT NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`debtId`) REFERENCES `debts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
            v8Db.execSQL("CREATE INDEX IF NOT EXISTS `index_debt_payments_debtId` ON `debt_payments` (`debtId`)")
            v8Db.execSQL("CREATE TABLE IF NOT EXISTS `entry_templates` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `direction` TEXT NOT NULL, `amountCentavos` INTEGER NOT NULL, `walletId` TEXT, `categoryId` TEXT NOT NULL, `note` TEXT NOT NULL, `sortOrder` INTEGER NOT NULL, `useCount` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`walletId`) REFERENCES `wallets`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL, FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
            v8Db.execSQL("CREATE INDEX IF NOT EXISTS `index_entry_templates_walletId` ON `entry_templates` (`walletId`)")
            v8Db.execSQL("CREATE INDEX IF NOT EXISTS `index_entry_templates_categoryId` ON `entry_templates` (`categoryId`)")
            v8Db.execSQL("CREATE INDEX IF NOT EXISTS `index_entry_templates_direction` ON `entry_templates` (`direction`)")
            v8Db.execSQL("CREATE TABLE IF NOT EXISTS `category_budgets` (`categoryId` TEXT NOT NULL, `monthlyLimitCentavos` INTEGER NOT NULL, `updatedAtMillis` INTEGER NOT NULL, `periodType` TEXT NOT NULL DEFAULT 'MONTHLY', `rolloverEnabled` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`categoryId`), FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
            v8Db.execSQL("CREATE TABLE IF NOT EXISTS `routine_rules` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `direction` TEXT NOT NULL, `defaultAmountCentavos` INTEGER NOT NULL, `categoryId` TEXT NOT NULL, `defaultWalletId` TEXT, `note` TEXT NOT NULL, `daysOfWeekMask` INTEGER NOT NULL, `triggerMinuteOfDay` INTEGER NOT NULL, `isActive` INTEGER NOT NULL, `startEpochDay` INTEGER NOT NULL, `createdAtMillis` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT, FOREIGN KEY(`defaultWalletId`) REFERENCES `wallets`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL)")
            v8Db.execSQL("CREATE INDEX IF NOT EXISTS `index_routine_rules_categoryId` ON `routine_rules` (`categoryId`)")
            v8Db.execSQL("CREATE INDEX IF NOT EXISTS `index_routine_rules_defaultWalletId` ON `routine_rules` (`defaultWalletId`)")
            v8Db.execSQL("CREATE INDEX IF NOT EXISTS `index_routine_rules_isActive` ON `routine_rules` (`isActive`)")
            v8Db.execSQL("CREATE TABLE IF NOT EXISTS `routine_occurrences` (`id` TEXT NOT NULL, `routineRuleId` TEXT NOT NULL, `scheduledEpochDay` INTEGER NOT NULL, `triggerMinuteOfDay` INTEGER NOT NULL, `expectedAmountCentavos` INTEGER NOT NULL, `status` TEXT NOT NULL, `confirmedAmountCentavos` INTEGER, `confirmedAtMillis` INTEGER, `transactionId` TEXT, PRIMARY KEY(`id`), FOREIGN KEY(`routineRuleId`) REFERENCES `routine_rules`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
            v8Db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_routine_occurrences_routineRuleId_scheduledEpochDay` ON `routine_occurrences` (`routineRuleId`, `scheduledEpochDay`)")
            v8Db.execSQL("CREATE INDEX IF NOT EXISTS `index_routine_occurrences_status_scheduledEpochDay` ON `routine_occurrences` (`status`, `scheduledEpochDay`)")
            v8Db.execSQL("CREATE INDEX IF NOT EXISTS `index_routine_occurrences_transactionId` ON `routine_occurrences` (`transactionId`)")
            v8Db.execSQL("CREATE TABLE IF NOT EXISTS `labels` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `toneIndex` INTEGER NOT NULL DEFAULT 0, `createdAtMillis` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            v8Db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_labels_name` ON `labels` (`name`)")
            v8Db.execSQL("CREATE TABLE IF NOT EXISTS `transaction_labels` (`transactionId` TEXT NOT NULL, `labelId` TEXT NOT NULL, PRIMARY KEY(`transactionId`, `labelId`), FOREIGN KEY(`transactionId`) REFERENCES `transactions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(`labelId`) REFERENCES `labels`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
            v8Db.execSQL("CREATE INDEX IF NOT EXISTS `index_transaction_labels_labelId` ON `transaction_labels` (`labelId`)")

            v8Db.execSQL("INSERT INTO wallets VALUES ('w_cash', 'Cash', 'CASH', 50000, 0, 0, 0, NULL, NULL, NULL)")
            v8Db.execSQL("INSERT INTO categories VALUES ('c_food', 'Food', 'EXPENSE', 'restaurant', 0, 1)")
            v8Db.execSQL("INSERT INTO transactions VALUES ('t_1', 'EXPENSE', 15000, 'w_cash', 'c_food', NULL, NULL, NULL, 'Lunch', 1700000000000, 1700000000000, NULL)")
            v8Db.version = 8
        } finally {
            v8Db.close()
        }

        val migratedDb = Room.databaseBuilder(context, PitakaDatabase::class.java, testDbName)
            .setJournalMode(RoomDatabase.JournalMode.TRUNCATE)
            .allowMainThreadQueries()
            .addMigrations(*PitakaMigrations.ALL)
            .build()

        try {
            val migratedTx = migratedDb.transactionDao().getById("t_1")!!
            assertEquals("Lunch", migratedTx.note)
            assertFalse(migratedTx.isArchived)
            assertEquals(35_000L, migratedDb.walletDao().getBalanceCentavos("w_cash"))

            migratedDb.transactionDao().setArchivedById("t_1", true)
            assertTrue(migratedDb.transactionDao().getById("t_1")!!.isArchived)
            assertEquals(50_000L, migratedDb.walletDao().getBalanceCentavos("w_cash"))
            assertEquals(0, migratedDb.transactionDao().observeAll().first().size)
            assertEquals(1, migratedDb.transactionDao().observeArchived().first().size)
        } finally {
            migratedDb.close()
        }
    }
}
