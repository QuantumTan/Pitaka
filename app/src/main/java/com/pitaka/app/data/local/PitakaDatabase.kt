package com.pitaka.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.pitaka.app.data.local.dao.BillDao
import com.pitaka.app.data.local.dao.CategoryBudgetDao
import com.pitaka.app.data.local.dao.CategoryDao
import com.pitaka.app.data.local.dao.ChallengeDao
import com.pitaka.app.data.local.dao.DebtDao
import com.pitaka.app.data.local.dao.EntryTemplateDao
import com.pitaka.app.data.local.dao.LabelDao
import com.pitaka.app.data.local.dao.RoutineDao
import com.pitaka.app.data.local.dao.SavingsGoalDao
import com.pitaka.app.data.local.dao.TransactionDao
import com.pitaka.app.data.local.dao.WalletDao
import com.pitaka.app.data.local.entity.BillOccurrenceEntity
import com.pitaka.app.data.local.entity.BillRuleEntity
import com.pitaka.app.data.local.entity.CategoryBudgetEntity
import com.pitaka.app.data.local.entity.CategoryEntity
import com.pitaka.app.data.local.entity.ChallengeEntity
import com.pitaka.app.data.local.entity.ChallengeRuleEntity
import com.pitaka.app.data.local.entity.ChallengeSlipEntity
import com.pitaka.app.data.local.entity.DebtEntity
import com.pitaka.app.data.local.entity.DebtPaymentEntity
import com.pitaka.app.data.local.entity.EntryTemplateEntity
import com.pitaka.app.data.local.entity.LabelEntity
import com.pitaka.app.data.local.entity.PersonEntity
import com.pitaka.app.data.local.entity.RoutineOccurrenceEntity
import com.pitaka.app.data.local.entity.RoutineRuleEntity
import com.pitaka.app.data.local.entity.SavingsGoalAllocationEntity
import com.pitaka.app.data.local.entity.SavingsGoalEntity
import com.pitaka.app.data.local.entity.TransactionEntity
import com.pitaka.app.data.local.entity.TransactionLabelCrossRef
import com.pitaka.app.data.local.entity.WalletEntity
import com.pitaka.app.data.local.model.LedgerTypeConverters

@Database(
    entities = [
        WalletEntity::class,
        SavingsGoalEntity::class,
        SavingsGoalAllocationEntity::class,
        CategoryEntity::class,
        TransactionEntity::class,
        BillRuleEntity::class,
        BillOccurrenceEntity::class,
        PersonEntity::class,
        DebtEntity::class,
        DebtPaymentEntity::class,
        EntryTemplateEntity::class,
        CategoryBudgetEntity::class,
        RoutineRuleEntity::class,
        RoutineOccurrenceEntity::class,
        LabelEntity::class,
        TransactionLabelCrossRef::class,
        ChallengeEntity::class,
        ChallengeRuleEntity::class,
        ChallengeSlipEntity::class,
    ],
    version = PitakaDatabase.DATABASE_VERSION,
    exportSchema = true,
)
@TypeConverters(LedgerTypeConverters::class)
abstract class PitakaDatabase : RoomDatabase() {
    abstract fun walletDao(): WalletDao
    abstract fun savingsGoalDao(): SavingsGoalDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun billDao(): BillDao
    abstract fun debtDao(): DebtDao
    abstract fun entryTemplateDao(): EntryTemplateDao
    abstract fun categoryBudgetDao(): CategoryBudgetDao
    abstract fun routineDao(): RoutineDao
    abstract fun labelDao(): LabelDao
    abstract fun challengeDao(): ChallengeDao

    companion object {
        const val DATABASE_NAME: String = "pitaka.db"
        const val DATABASE_VERSION: Int = 10
        const val ALLOW_DESTRUCTIVE_MIGRATION: Boolean = false

        fun create(context: Context): PitakaDatabase {
            // Never call fallbackToDestructiveMigration() here; schema changes must
            // ship an explicit Migration in PitakaMigrations.ALL.
            return Room.databaseBuilder(
                context.applicationContext,
                PitakaDatabase::class.java,
                DATABASE_NAME,
            )
                .addMigrations(*PitakaMigrations.ALL)
                .build()
        }
    }
}
