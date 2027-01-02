package com.pitaka.app.data.local

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.data.local.entity.ChallengeEntity
import com.pitaka.app.data.local.entity.ChallengeRuleEntity
import com.pitaka.app.data.local.entity.ChallengeSlipEntity
import com.pitaka.app.domain.model.ChallengeDepositStatus
import com.pitaka.app.domain.model.ChallengeProofSyncState
import com.pitaka.app.domain.model.ChallengeSyncState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class PitakaMigration9To10Test {

    private lateinit var context: Context
    private val testDbName = "pitaka_migration_9_10_test.db"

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
    fun migrate9To10_preservesExistingDataAndCreatesChallengeTables() = runTest {
        val dbFile = context.getDatabasePath(testDbName)
        dbFile.parentFile?.mkdirs()

        val v9Db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        try {
            v9Db.execSQL("CREATE TABLE IF NOT EXISTS `wallets` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `kind` TEXT NOT NULL, `openingBalanceCentavos` INTEGER NOT NULL, `isArchived` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL, `excludeFromTotal` INTEGER NOT NULL DEFAULT 0, `creditLimitCentavos` INTEGER DEFAULT NULL, `statementDayOfMonth` INTEGER DEFAULT NULL, `dueDayOfMonth` INTEGER DEFAULT NULL, PRIMARY KEY(`id`))")
            v9Db.execSQL("CREATE TABLE IF NOT EXISTS `savings_goals` (`id` TEXT NOT NULL, `walletId` TEXT NOT NULL, `name` TEXT NOT NULL, `targetCentavos` INTEGER, `deadlineEpochDay` INTEGER, `isArchived` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`walletId`) REFERENCES `wallets`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT)")
            v9Db.execSQL("CREATE INDEX IF NOT EXISTS `index_savings_goals_walletId` ON `savings_goals` (`walletId`)")
            v9Db.execSQL("CREATE TABLE IF NOT EXISTS `savings_goal_allocations` (`id` TEXT NOT NULL, `goalId` TEXT NOT NULL, `amountCentavos` INTEGER NOT NULL, `direction` TEXT NOT NULL, `linkedTransferGroupId` TEXT, `note` TEXT NOT NULL, `occurredAtMillis` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`goalId`) REFERENCES `savings_goals`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
            v9Db.execSQL("CREATE INDEX IF NOT EXISTS `index_savings_goal_allocations_goalId` ON `savings_goal_allocations` (`goalId`)")
            v9Db.execSQL("CREATE INDEX IF NOT EXISTS `index_savings_goal_allocations_linkedTransferGroupId` ON `savings_goal_allocations` (`linkedTransferGroupId`)")
            v9Db.execSQL("CREATE TABLE IF NOT EXISTS `categories` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `direction` TEXT NOT NULL, `iconKey` TEXT NOT NULL, `isSystem` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            v9Db.execSQL("CREATE TABLE IF NOT EXISTS `transactions` (`id` TEXT NOT NULL, `type` TEXT NOT NULL, `amountCentavos` INTEGER NOT NULL, `walletId` TEXT NOT NULL, `categoryId` TEXT, `transferGroupId` TEXT, `billOccurrenceId` TEXT, `debtPaymentId` TEXT, `note` TEXT NOT NULL, `occurredAtMillis` INTEGER NOT NULL, `createdAtMillis` INTEGER NOT NULL, `receiptFileName` TEXT, `isArchived` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`id`), FOREIGN KEY(`walletId`) REFERENCES `wallets`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT, FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT, FOREIGN KEY(`billOccurrenceId`) REFERENCES `bill_occurrences`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL, FOREIGN KEY(`debtPaymentId`) REFERENCES `debt_payments`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
            v9Db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_walletId_type` ON `transactions` (`walletId`, `type`)")
            v9Db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_categoryId` ON `transactions` (`categoryId`)")
            v9Db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_transferGroupId` ON `transactions` (`transferGroupId`)")
            v9Db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_billOccurrenceId` ON `transactions` (`billOccurrenceId`)")
            v9Db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_debtPaymentId` ON `transactions` (`debtPaymentId`)")
            v9Db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_occurredAtMillis` ON `transactions` (`occurredAtMillis`)")
            v9Db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_isArchived_occurredAtMillis` ON `transactions` (`isArchived`, `occurredAtMillis`)")
            v9Db.execSQL("CREATE TABLE IF NOT EXISTS `bill_rules` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `defaultAmountCentavos` INTEGER NOT NULL, `categoryId` TEXT NOT NULL, `defaultWalletId` TEXT, `recurrence` TEXT NOT NULL, `dayOfMonth` INTEGER, `secondDayOfMonth` INTEGER, `remindDaysBefore` INTEGER NOT NULL, `isActive` INTEGER NOT NULL, `direction` TEXT NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT, FOREIGN KEY(`defaultWalletId`) REFERENCES `wallets`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL)")
            v9Db.execSQL("CREATE INDEX IF NOT EXISTS `index_bill_rules_categoryId` ON `bill_rules` (`categoryId`)")
            v9Db.execSQL("CREATE INDEX IF NOT EXISTS `index_bill_rules_defaultWalletId` ON `bill_rules` (`defaultWalletId`)")
            v9Db.execSQL("CREATE TABLE IF NOT EXISTS `bill_occurrences` (`id` TEXT NOT NULL, `billRuleId` TEXT NOT NULL, `dueEpochDay` INTEGER NOT NULL, `expectedAmountCentavos` INTEGER NOT NULL, `status` TEXT NOT NULL, `paidAmountCentavos` INTEGER, `paidAtMillis` INTEGER, PRIMARY KEY(`id`), FOREIGN KEY(`billRuleId`) REFERENCES `bill_rules`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
            v9Db.execSQL("CREATE INDEX IF NOT EXISTS `index_bill_occurrences_billRuleId` ON `bill_occurrences` (`billRuleId`)")
            v9Db.execSQL("CREATE INDEX IF NOT EXISTS `index_bill_occurrences_dueEpochDay_status` ON `bill_occurrences` (`dueEpochDay`, `status`)")
            v9Db.execSQL("CREATE TABLE IF NOT EXISTS `people` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `normalizedName` TEXT NOT NULL, `note` TEXT NOT NULL, PRIMARY KEY(`id`))")
            v9Db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_people_normalizedName` ON `people` (`normalizedName`)")
            v9Db.execSQL("CREATE TABLE IF NOT EXISTS `debts` (`id` TEXT NOT NULL, `personId` TEXT NOT NULL, `direction` TEXT NOT NULL, `principalCentavos` INTEGER NOT NULL, `dueEpochDay` INTEGER, `originTransactionId` TEXT, `note` TEXT NOT NULL, `status` TEXT NOT NULL, `createdAtMillis` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`personId`) REFERENCES `people`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT, FOREIGN KEY(`originTransactionId`) REFERENCES `transactions`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL)")
            v9Db.execSQL("CREATE INDEX IF NOT EXISTS `index_debts_personId` ON `debts` (`personId`)")
            v9Db.execSQL("CREATE INDEX IF NOT EXISTS `index_debts_originTransactionId` ON `debts` (`originTransactionId`)")
            v9Db.execSQL("CREATE INDEX IF NOT EXISTS `index_debts_direction_status` ON `debts` (`direction`, `status`)")
            v9Db.execSQL("CREATE TABLE IF NOT EXISTS `debt_payments` (`id` TEXT NOT NULL, `debtId` TEXT NOT NULL, `amountCentavos` INTEGER NOT NULL, `paidAtMillis` INTEGER NOT NULL, `note` TEXT NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`debtId`) REFERENCES `debts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
            v9Db.execSQL("CREATE INDEX IF NOT EXISTS `index_debt_payments_debtId` ON `debt_payments` (`debtId`)")
            v9Db.execSQL("CREATE TABLE IF NOT EXISTS `entry_templates` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `direction` TEXT NOT NULL, `amountCentavos` INTEGER NOT NULL, `walletId` TEXT, `categoryId` TEXT NOT NULL, `note` TEXT NOT NULL, `sortOrder` INTEGER NOT NULL, `useCount` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`walletId`) REFERENCES `wallets`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL, FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
            v9Db.execSQL("CREATE INDEX IF NOT EXISTS `index_entry_templates_walletId` ON `entry_templates` (`walletId`)")
            v9Db.execSQL("CREATE INDEX IF NOT EXISTS `index_entry_templates_categoryId` ON `entry_templates` (`categoryId`)")
            v9Db.execSQL("CREATE INDEX IF NOT EXISTS `index_entry_templates_direction` ON `entry_templates` (`direction`)")
            v9Db.execSQL("CREATE TABLE IF NOT EXISTS `category_budgets` (`categoryId` TEXT NOT NULL, `monthlyLimitCentavos` INTEGER NOT NULL, `updatedAtMillis` INTEGER NOT NULL, `periodType` TEXT NOT NULL DEFAULT 'MONTHLY', `rolloverEnabled` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`categoryId`), FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
            v9Db.execSQL("CREATE TABLE IF NOT EXISTS `routine_rules` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `direction` TEXT NOT NULL, `defaultAmountCentavos` INTEGER NOT NULL, `categoryId` TEXT NOT NULL, `defaultWalletId` TEXT, `note` TEXT NOT NULL, `daysOfWeekMask` INTEGER NOT NULL, `triggerMinuteOfDay` INTEGER NOT NULL, `isActive` INTEGER NOT NULL, `startEpochDay` INTEGER NOT NULL, `createdAtMillis` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT, FOREIGN KEY(`defaultWalletId`) REFERENCES `wallets`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL)")
            v9Db.execSQL("CREATE INDEX IF NOT EXISTS `index_routine_rules_categoryId` ON `routine_rules` (`categoryId`)")
            v9Db.execSQL("CREATE INDEX IF NOT EXISTS `index_routine_rules_defaultWalletId` ON `routine_rules` (`defaultWalletId`)")
            v9Db.execSQL("CREATE INDEX IF NOT EXISTS `index_routine_rules_isActive` ON `routine_rules` (`isActive`)")
            v9Db.execSQL("CREATE TABLE IF NOT EXISTS `routine_occurrences` (`id` TEXT NOT NULL, `routineRuleId` TEXT NOT NULL, `scheduledEpochDay` INTEGER NOT NULL, `triggerMinuteOfDay` INTEGER NOT NULL, `expectedAmountCentavos` INTEGER NOT NULL, `status` TEXT NOT NULL, `confirmedAmountCentavos` INTEGER, `confirmedAtMillis` INTEGER, `transactionId` TEXT, PRIMARY KEY(`id`), FOREIGN KEY(`routineRuleId`) REFERENCES `routine_rules`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
            v9Db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_routine_occurrences_routineRuleId_scheduledEpochDay` ON `routine_occurrences` (`routineRuleId`, `scheduledEpochDay`)")
            v9Db.execSQL("CREATE INDEX IF NOT EXISTS `index_routine_occurrences_status_scheduledEpochDay` ON `routine_occurrences` (`status`, `scheduledEpochDay`)")
            v9Db.execSQL("CREATE INDEX IF NOT EXISTS `index_routine_occurrences_transactionId` ON `routine_occurrences` (`transactionId`)")
            v9Db.execSQL("CREATE TABLE IF NOT EXISTS `labels` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `toneIndex` INTEGER NOT NULL DEFAULT 0, `createdAtMillis` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            v9Db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_labels_name` ON `labels` (`name`)")
            v9Db.execSQL("CREATE TABLE IF NOT EXISTS `transaction_labels` (`transactionId` TEXT NOT NULL, `labelId` TEXT NOT NULL, PRIMARY KEY(`transactionId`, `labelId`), FOREIGN KEY(`transactionId`) REFERENCES `transactions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(`labelId`) REFERENCES `labels`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
            v9Db.execSQL("CREATE INDEX IF NOT EXISTS `index_transaction_labels_labelId` ON `transaction_labels` (`labelId`)")

            v9Db.execSQL("INSERT INTO wallets VALUES ('w_cash', 'Cash', 'CASH', 50000, 0, 0, 0, NULL, NULL, NULL)")
            v9Db.execSQL("INSERT INTO wallets VALUES ('w_save', 'Alkansya', 'SAVINGS', 10000, 0, 1, 0, NULL, NULL, NULL)")
            v9Db.execSQL("INSERT INTO categories VALUES ('c_food', 'Food', 'EXPENSE', 'restaurant', 0, 1)")
            v9Db.execSQL("INSERT INTO transactions VALUES ('t_1', 'EXPENSE', 12000, 'w_cash', 'c_food', NULL, NULL, NULL, 'Merienda', 1700000000000, 1700000000000, NULL, 0)")
            v9Db.version = 9
        } finally {
            v9Db.close()
        }

        val migratedDb = Room.databaseBuilder(context, PitakaDatabase::class.java, testDbName)
            .setJournalMode(RoomDatabase.JournalMode.TRUNCATE)
            .allowMainThreadQueries()
            .addMigrations(*PitakaMigrations.ALL)
            .build()

        try {
            assertEquals(38_000L, migratedDb.walletDao().getBalanceCentavos("w_cash"))
            assertEquals("Merienda", migratedDb.transactionDao().getById("t_1")?.note)

            migratedDb.challengeDao().upsertChallenge(
                ChallengeEntity(
                    id = "ch_1",
                    title = "Bad-for-Good Jar",
                    purposeNote = "Shelter donation",
                    targetCentavos = 100_000L,
                    selfDisplayName = "Me",
                    partnerDisplayName = "Alex",
                    localUserIsCreator = true,
                    creatorUid = null,
                    partnerUid = null,
                    inviteCode = null,
                    isShared = false,
                    linkedSavingsWalletId = "w_save",
                    linkedSavingsGoalId = null,
                    isArchived = false,
                    syncState = ChallengeSyncState.LOCAL_ONLY,
                    createdAtMillis = 1_700_000_100_000L,
                    updatedAtMillis = 1_700_000_100_000L,
                ),
            )
            migratedDb.challengeDao().upsertRule(
                ChallengeRuleEntity(
                    id = "r_1",
                    challengeId = "ch_1",
                    title = "Cursed",
                    penaltyCentavos = 2_000L,
                    sortOrder = 0,
                    isDeleted = false,
                    updatedAtMillis = 1_700_000_100_000L,
                ),
            )
            migratedDb.challengeDao().upsertSlip(
                ChallengeSlipEntity(
                    id = "s_1",
                    challengeId = "ch_1",
                    ruleId = "r_1",
                    ruleTitle = "Cursed",
                    amountCentavos = 2_000L,
                    note = "Stubbed toe",
                    offenderIsCreator = true,
                    loggedByCreator = true,
                    depositStatus = ChallengeDepositStatus.PENDING,
                    depositedAtMillis = null,
                    linkedTransferGroupId = null,
                    proofFileName = "s_1.webp",
                    proofSha256 = "a".repeat(64),
                    proofSyncState = ChallengeProofSyncState.SYNCED,
                    syncState = ChallengeSyncState.LOCAL_ONLY,
                    isDeleted = false,
                    occurredAtMillis = 1_700_000_200_000L,
                    updatedAtMillis = 1_700_000_200_000L,
                ),
            )

            assertEquals(1, migratedDb.challengeDao().observeActiveChallenges().first().size)
            assertEquals(1, migratedDb.challengeDao().observeActiveRulesForChallenge("ch_1").first().size)
            assertEquals(1, migratedDb.challengeDao().observeActiveSlipsForChallenge("ch_1").first().size)
        } finally {
            migratedDb.close()
        }
    }
}
