package com.pitaka.app.data.local

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class PitakaMigration1To2Test {

    private lateinit var context: Context
    private val testDbName = "pitaka_migration_1_2_test.db"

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
    fun migrate1To3_preservesExistingFinancialDataAndDropsSyncTables() = runTest {
        val dbFile = context.getDatabasePath(testDbName)
        dbFile.parentFile?.mkdirs()

        // Create a real v1 SQLite database matching exported schema 1.json
        val v1Db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        try {
            v1Db.execSQL("CREATE TABLE IF NOT EXISTS `wallets` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `kind` TEXT NOT NULL, `openingBalanceCentavos` INTEGER NOT NULL, `isArchived` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            v1Db.execSQL("CREATE TABLE IF NOT EXISTS `categories` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `direction` TEXT NOT NULL, `iconKey` TEXT NOT NULL, `isSystem` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            v1Db.execSQL("CREATE TABLE IF NOT EXISTS `savings_goals` (`id` TEXT NOT NULL, `walletId` TEXT NOT NULL, `name` TEXT NOT NULL, `targetCentavos` INTEGER, `deadlineEpochDay` INTEGER, `isArchived` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`walletId`) REFERENCES `wallets`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT)")
            v1Db.execSQL("CREATE INDEX IF NOT EXISTS `index_savings_goals_walletId` ON `savings_goals` (`walletId`)")
            v1Db.execSQL("CREATE TABLE IF NOT EXISTS `savings_goal_allocations` (`id` TEXT NOT NULL, `goalId` TEXT NOT NULL, `amountCentavos` INTEGER NOT NULL, `direction` TEXT NOT NULL, `linkedTransferGroupId` TEXT, `note` TEXT NOT NULL, `occurredAtMillis` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`goalId`) REFERENCES `savings_goals`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
            v1Db.execSQL("CREATE INDEX IF NOT EXISTS `index_savings_goal_allocations_goalId` ON `savings_goal_allocations` (`goalId`)")
            v1Db.execSQL("CREATE INDEX IF NOT EXISTS `index_savings_goal_allocations_linkedTransferGroupId` ON `savings_goal_allocations` (`linkedTransferGroupId`)")
            v1Db.execSQL("CREATE TABLE IF NOT EXISTS `bill_rules` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `defaultAmountCentavos` INTEGER NOT NULL, `categoryId` TEXT NOT NULL, `defaultWalletId` TEXT, `recurrence` TEXT NOT NULL, `dayOfMonth` INTEGER, `secondDayOfMonth` INTEGER, `remindDaysBefore` INTEGER NOT NULL, `isActive` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT, FOREIGN KEY(`defaultWalletId`) REFERENCES `wallets`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL)")
            v1Db.execSQL("CREATE INDEX IF NOT EXISTS `index_bill_rules_categoryId` ON `bill_rules` (`categoryId`)")
            v1Db.execSQL("CREATE INDEX IF NOT EXISTS `index_bill_rules_defaultWalletId` ON `bill_rules` (`defaultWalletId`)")
            v1Db.execSQL("CREATE TABLE IF NOT EXISTS `bill_occurrences` (`id` TEXT NOT NULL, `billRuleId` TEXT NOT NULL, `dueEpochDay` INTEGER NOT NULL, `expectedAmountCentavos` INTEGER NOT NULL, `status` TEXT NOT NULL, `paidAmountCentavos` INTEGER, `paidAtMillis` INTEGER, PRIMARY KEY(`id`), FOREIGN KEY(`billRuleId`) REFERENCES `bill_rules`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
            v1Db.execSQL("CREATE INDEX IF NOT EXISTS `index_bill_occurrences_billRuleId` ON `bill_occurrences` (`billRuleId`)")
            v1Db.execSQL("CREATE INDEX IF NOT EXISTS `index_bill_occurrences_dueEpochDay_status` ON `bill_occurrences` (`dueEpochDay`, `status`)")
            v1Db.execSQL("CREATE TABLE IF NOT EXISTS `people` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `normalizedName` TEXT NOT NULL, `note` TEXT NOT NULL, PRIMARY KEY(`id`))")
            v1Db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_people_normalizedName` ON `people` (`normalizedName`)")
            v1Db.execSQL("CREATE TABLE IF NOT EXISTS `debts` (`id` TEXT NOT NULL, `personId` TEXT NOT NULL, `direction` TEXT NOT NULL, `principalCentavos` INTEGER NOT NULL, `dueEpochDay` INTEGER, `originTransactionId` TEXT, `note` TEXT NOT NULL, `status` TEXT NOT NULL, `createdAtMillis` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`personId`) REFERENCES `people`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT, FOREIGN KEY(`originTransactionId`) REFERENCES `transactions`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL)")
            v1Db.execSQL("CREATE INDEX IF NOT EXISTS `index_debts_personId` ON `debts` (`personId`)")
            v1Db.execSQL("CREATE INDEX IF NOT EXISTS `index_debts_originTransactionId` ON `debts` (`originTransactionId`)")
            v1Db.execSQL("CREATE INDEX IF NOT EXISTS `index_debts_direction_status` ON `debts` (`direction`, `status`)")
            v1Db.execSQL("CREATE TABLE IF NOT EXISTS `debt_payments` (`id` TEXT NOT NULL, `debtId` TEXT NOT NULL, `amountCentavos` INTEGER NOT NULL, `paidAtMillis` INTEGER NOT NULL, `note` TEXT NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`debtId`) REFERENCES `debts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
            v1Db.execSQL("CREATE INDEX IF NOT EXISTS `index_debt_payments_debtId` ON `debt_payments` (`debtId`)")
            v1Db.execSQL("CREATE TABLE IF NOT EXISTS `transactions` (`id` TEXT NOT NULL, `type` TEXT NOT NULL, `amountCentavos` INTEGER NOT NULL, `walletId` TEXT NOT NULL, `categoryId` TEXT, `transferGroupId` TEXT, `billOccurrenceId` TEXT, `debtPaymentId` TEXT, `note` TEXT NOT NULL, `occurredAtMillis` INTEGER NOT NULL, `createdAtMillis` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`walletId`) REFERENCES `wallets`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT, FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT, FOREIGN KEY(`billOccurrenceId`) REFERENCES `bill_occurrences`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL, FOREIGN KEY(`debtPaymentId`) REFERENCES `debt_payments`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
            v1Db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_walletId_type` ON `transactions` (`walletId`, `type`)")
            v1Db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_categoryId` ON `transactions` (`categoryId`)")
            v1Db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_transferGroupId` ON `transactions` (`transferGroupId`)")
            v1Db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_billOccurrenceId` ON `transactions` (`billOccurrenceId`)")
            v1Db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_debtPaymentId` ON `transactions` (`debtPaymentId`)")
            v1Db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_occurredAtMillis` ON `transactions` (`occurredAtMillis`)")

            // Seed real financial rows in v1
            v1Db.execSQL("INSERT INTO wallets VALUES ('w_cash', 'Cash', 'CASH', 250000, 0, 0)")
            v1Db.execSQL("INSERT INTO categories VALUES ('c_food', 'Food', 'EXPENSE', 'restaurant', 0, 0)")
            v1Db.execSQL("INSERT INTO transactions VALUES ('t_1', 'EXPENSE', 15000, 'w_cash', 'c_food', NULL, NULL, NULL, 'Tapsilog', 1700000000000, 1700000000000)")
            v1Db.version = 1
        } finally {
            v1Db.close()
        }

        // Open with Room v2 + MIGRATION_1_2
        val migratedDb = Room.databaseBuilder(context, PitakaDatabase::class.java, testDbName)
            .setJournalMode(RoomDatabase.JournalMode.TRUNCATE)
            .allowMainThreadQueries()
            .addMigrations(*PitakaMigrations.ALL)
            .build()

        try {
            val wallet = migratedDb.walletDao().getById("w_cash")
            assertNotNull(wallet)
            assertEquals(250_000L, wallet!!.openingBalanceCentavos)

            val txn = migratedDb.transactionDao().getById("t_1")
            assertNotNull(txn)
            assertEquals(15_000L, txn!!.amountCentavos)
            assertEquals("Tapsilog", txn.note)

            // Verify sync tables were dropped in v3
            val cursor = migratedDb.openHelper.readableDatabase.query(
                "SELECT name FROM sqlite_master WHERE type='table' AND name IN ('sync_outbox', 'sync_state')",
            )
            cursor.use {
                assertFalse("Expected sync tables to be removed in v3", it.moveToFirst())
            }
        } finally {
            migratedDb.close()
        }
    }
}
