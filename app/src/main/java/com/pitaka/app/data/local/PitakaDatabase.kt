package com.pitaka.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.pitaka.app.data.local.dao.BillDao
import com.pitaka.app.data.local.dao.CategoryDao
import com.pitaka.app.data.local.dao.DebtDao
import com.pitaka.app.data.local.dao.SavingsGoalDao
import com.pitaka.app.data.local.dao.TransactionDao
import com.pitaka.app.data.local.dao.WalletDao
import com.pitaka.app.data.local.entity.BillOccurrenceEntity
import com.pitaka.app.data.local.entity.BillRuleEntity
import com.pitaka.app.data.local.entity.CategoryEntity
import com.pitaka.app.data.local.entity.DebtEntity
import com.pitaka.app.data.local.entity.DebtPaymentEntity
import com.pitaka.app.data.local.entity.PersonEntity
import com.pitaka.app.data.local.entity.SavingsGoalAllocationEntity
import com.pitaka.app.data.local.entity.SavingsGoalEntity
import com.pitaka.app.data.local.entity.TransactionEntity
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
    ],
    version = 1,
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

    companion object {
        const val DATABASE_NAME: String = "pitaka.db"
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
