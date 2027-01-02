package com.pitaka.app.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Registry of explicit Room schema migrations.
 *
 * Every schema version bump must append a verified Migration here rather than
 * relying on destructive migration so user financial records are never lost.
 */
object PitakaMigrations {
    val MIGRATION_1_2: Migration = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `sync_outbox` (
                    `tableName` TEXT NOT NULL,
                    `recordId` TEXT NOT NULL,
                    `operation` TEXT NOT NULL,
                    `updatedAtMillis` INTEGER NOT NULL,
                    PRIMARY KEY(`tableName`, `recordId`)
                )
                """.trimIndent(),
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `sync_state` (
                    `collectionName` TEXT NOT NULL,
                    `lastPulledAtMillis` INTEGER NOT NULL,
                    PRIMARY KEY(`collectionName`)
                )
                """.trimIndent(),
            )
        }
    }

    val MIGRATION_2_3: Migration = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("DROP TABLE IF EXISTS `sync_outbox`")
            db.execSQL("DROP TABLE IF EXISTS `sync_state`")
        }
    }

    val MIGRATION_3_4: Migration = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `entry_templates` (
                    `id` TEXT NOT NULL,
                    `title` TEXT NOT NULL,
                    `direction` TEXT NOT NULL,
                    `amountCentavos` INTEGER NOT NULL,
                    `walletId` TEXT,
                    `categoryId` TEXT NOT NULL,
                    `note` TEXT NOT NULL,
                    `sortOrder` INTEGER NOT NULL,
                    `useCount` INTEGER NOT NULL,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`walletId`) REFERENCES `wallets`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL,
                    FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_entry_templates_walletId` ON `entry_templates` (`walletId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_entry_templates_categoryId` ON `entry_templates` (`categoryId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_entry_templates_direction` ON `entry_templates` (`direction`)")
        }
    }

    val MIGRATION_4_5: Migration = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `category_budgets` (
                    `categoryId` TEXT NOT NULL,
                    `monthlyLimitCentavos` INTEGER NOT NULL,
                    `updatedAtMillis` INTEGER NOT NULL,
                    PRIMARY KEY(`categoryId`),
                    FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent(),
            )
            db.execSQL(
                "ALTER TABLE `bill_rules` ADD COLUMN `direction` TEXT NOT NULL DEFAULT 'EXPENSE'",
            )
        }
    }

    val MIGRATION_5_6: Migration = object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `transactions` ADD COLUMN `receiptFileName` TEXT DEFAULT NULL")
        }
    }

    val MIGRATION_6_7: Migration = object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `routine_rules` (
                    `id` TEXT NOT NULL,
                    `title` TEXT NOT NULL,
                    `direction` TEXT NOT NULL,
                    `defaultAmountCentavos` INTEGER NOT NULL,
                    `categoryId` TEXT NOT NULL,
                    `defaultWalletId` TEXT,
                    `note` TEXT NOT NULL,
                    `daysOfWeekMask` INTEGER NOT NULL,
                    `triggerMinuteOfDay` INTEGER NOT NULL,
                    `isActive` INTEGER NOT NULL,
                    `startEpochDay` INTEGER NOT NULL,
                    `createdAtMillis` INTEGER NOT NULL,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`defaultWalletId`) REFERENCES `wallets`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_routine_rules_categoryId` ON `routine_rules` (`categoryId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_routine_rules_defaultWalletId` ON `routine_rules` (`defaultWalletId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_routine_rules_isActive` ON `routine_rules` (`isActive`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `routine_occurrences` (
                    `id` TEXT NOT NULL,
                    `routineRuleId` TEXT NOT NULL,
                    `scheduledEpochDay` INTEGER NOT NULL,
                    `triggerMinuteOfDay` INTEGER NOT NULL,
                    `expectedAmountCentavos` INTEGER NOT NULL,
                    `status` TEXT NOT NULL,
                    `confirmedAmountCentavos` INTEGER,
                    `confirmedAtMillis` INTEGER,
                    `transactionId` TEXT,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`routineRuleId`) REFERENCES `routine_rules`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_routine_occurrences_routineRuleId_scheduledEpochDay` ON `routine_occurrences` (`routineRuleId`, `scheduledEpochDay`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_routine_occurrences_status_scheduledEpochDay` ON `routine_occurrences` (`status`, `scheduledEpochDay`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_routine_occurrences_transactionId` ON `routine_occurrences` (`transactionId`)")
        }
    }

    val MIGRATION_7_8: Migration = object : Migration(7, 8) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `wallets` ADD COLUMN `excludeFromTotal` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `wallets` ADD COLUMN `creditLimitCentavos` INTEGER DEFAULT NULL")
            db.execSQL("ALTER TABLE `wallets` ADD COLUMN `statementDayOfMonth` INTEGER DEFAULT NULL")
            db.execSQL("ALTER TABLE `wallets` ADD COLUMN `dueDayOfMonth` INTEGER DEFAULT NULL")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `labels` (
                    `id` TEXT NOT NULL,
                    `name` TEXT NOT NULL,
                    `toneIndex` INTEGER NOT NULL DEFAULT 0,
                    `createdAtMillis` INTEGER NOT NULL,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_labels_name` ON `labels` (`name`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `transaction_labels` (
                    `transactionId` TEXT NOT NULL,
                    `labelId` TEXT NOT NULL,
                    PRIMARY KEY(`transactionId`, `labelId`),
                    FOREIGN KEY(`transactionId`) REFERENCES `transactions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                    FOREIGN KEY(`labelId`) REFERENCES `labels`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transaction_labels_labelId` ON `transaction_labels` (`labelId`)")

            db.execSQL("ALTER TABLE `category_budgets` ADD COLUMN `periodType` TEXT NOT NULL DEFAULT 'MONTHLY'")
            db.execSQL("ALTER TABLE `category_budgets` ADD COLUMN `rolloverEnabled` INTEGER NOT NULL DEFAULT 0")
        }
    }

    val MIGRATION_8_9: Migration = object : Migration(8, 9) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `transactions` ADD COLUMN `isArchived` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_isArchived_occurredAtMillis` ON `transactions` (`isArchived`, `occurredAtMillis`)")
        }
    }

    val MIGRATION_9_10: Migration = object : Migration(9, 10) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `challenges` (
                    `id` TEXT NOT NULL,
                    `title` TEXT NOT NULL,
                    `purposeNote` TEXT NOT NULL,
                    `targetCentavos` INTEGER,
                    `selfDisplayName` TEXT NOT NULL,
                    `partnerDisplayName` TEXT NOT NULL,
                    `localUserIsCreator` INTEGER NOT NULL,
                    `creatorUid` TEXT,
                    `partnerUid` TEXT,
                    `inviteCode` TEXT,
                    `isShared` INTEGER NOT NULL,
                    `linkedSavingsWalletId` TEXT,
                    `linkedSavingsGoalId` TEXT,
                    `isArchived` INTEGER NOT NULL,
                    `syncState` TEXT NOT NULL,
                    `createdAtMillis` INTEGER NOT NULL,
                    `updatedAtMillis` INTEGER NOT NULL,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`linkedSavingsWalletId`) REFERENCES `wallets`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL,
                    FOREIGN KEY(`linkedSavingsGoalId`) REFERENCES `savings_goals`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_challenges_inviteCode` ON `challenges` (`inviteCode`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_challenges_linkedSavingsWalletId` ON `challenges` (`linkedSavingsWalletId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_challenges_linkedSavingsGoalId` ON `challenges` (`linkedSavingsGoalId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_challenges_isArchived` ON `challenges` (`isArchived`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `challenge_rules` (
                    `id` TEXT NOT NULL,
                    `challengeId` TEXT NOT NULL,
                    `title` TEXT NOT NULL,
                    `penaltyCentavos` INTEGER NOT NULL,
                    `sortOrder` INTEGER NOT NULL,
                    `isDeleted` INTEGER NOT NULL,
                    `updatedAtMillis` INTEGER NOT NULL,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`challengeId`) REFERENCES `challenges`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_challenge_rules_challengeId_isDeleted_sortOrder` ON `challenge_rules` (`challengeId`, `isDeleted`, `sortOrder`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `challenge_slips` (
                    `id` TEXT NOT NULL,
                    `challengeId` TEXT NOT NULL,
                    `ruleId` TEXT,
                    `ruleTitle` TEXT NOT NULL,
                    `amountCentavos` INTEGER NOT NULL,
                    `note` TEXT NOT NULL,
                    `offenderIsCreator` INTEGER NOT NULL,
                    `loggedByCreator` INTEGER NOT NULL,
                    `depositStatus` TEXT NOT NULL,
                    `depositedAtMillis` INTEGER,
                    `linkedTransferGroupId` TEXT,
                    `proofFileName` TEXT,
                    `proofSha256` TEXT NOT NULL,
                    `proofSyncState` TEXT NOT NULL,
                    `syncState` TEXT NOT NULL,
                    `isDeleted` INTEGER NOT NULL,
                    `occurredAtMillis` INTEGER NOT NULL,
                    `updatedAtMillis` INTEGER NOT NULL,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`challengeId`) REFERENCES `challenges`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_challenge_slips_challengeId_isDeleted_occurredAtMillis` ON `challenge_slips` (`challengeId`, `isDeleted`, `occurredAtMillis`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_challenge_slips_linkedTransferGroupId` ON `challenge_slips` (`linkedTransferGroupId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_challenge_slips_syncState` ON `challenge_slips` (`syncState`)")
        }
    }

    val ALL: Array<Migration> = arrayOf(
        MIGRATION_1_2,
        MIGRATION_2_3,
        MIGRATION_3_4,
        MIGRATION_4_5,
        MIGRATION_5_6,
        MIGRATION_6_7,
        MIGRATION_7_8,
        MIGRATION_8_9,
        MIGRATION_9_10,
    )
}
