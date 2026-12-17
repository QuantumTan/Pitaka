package com.pitaka.app.data.backup

import androidx.room.withTransaction
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.entity.BillOccurrenceEntity
import com.pitaka.app.data.local.entity.BillRuleEntity
import com.pitaka.app.data.local.entity.CategoryBudgetEntity
import com.pitaka.app.data.local.entity.CategoryEntity
import com.pitaka.app.data.local.entity.DebtEntity
import com.pitaka.app.data.local.entity.DebtPaymentEntity
import com.pitaka.app.data.local.entity.EntryTemplateEntity
import com.pitaka.app.data.local.entity.PersonEntity
import com.pitaka.app.data.local.entity.RoutineOccurrenceEntity
import com.pitaka.app.data.local.entity.RoutineRuleEntity
import com.pitaka.app.data.local.entity.SavingsGoalAllocationEntity
import com.pitaka.app.data.local.entity.SavingsGoalEntity
import com.pitaka.app.data.local.entity.TransactionEntity
import com.pitaka.app.data.local.entity.WalletEntity
import com.pitaka.app.domain.model.BillOccurrenceStatus
import com.pitaka.app.domain.model.BillRecurrence
import com.pitaka.app.domain.model.CategoryDirection
import com.pitaka.app.domain.model.DebtDirection
import com.pitaka.app.domain.model.DebtStatus
import com.pitaka.app.domain.model.GoalAllocationDirection
import com.pitaka.app.domain.model.PlannedFlowDirection
import com.pitaka.app.domain.model.RoutineOccurrenceStatus
import com.pitaka.app.domain.model.TransactionType
import com.pitaka.app.domain.model.WalletKind
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

class BackupValidationException(message: String) : IllegalArgumentException(message)

@Serializable
data class PitakaBackupEnvelope(
    val schemaVersion: Int,
    val exportedAtMillis: Long,
    val sha256: String,
    val data: PitakaBackupData,
)

@Serializable
data class PitakaBackupData(
    val wallets: List<WalletBackupDto>,
    val categories: List<CategoryBackupDto>,
    val savingsGoals: List<SavingsGoalBackupDto>,
    val savingsGoalAllocations: List<SavingsGoalAllocationBackupDto>,
    val billRules: List<BillRuleBackupDto>,
    val billOccurrences: List<BillOccurrenceBackupDto>,
    val people: List<PersonBackupDto>,
    val debts: List<DebtBackupDto>,
    val debtPayments: List<DebtPaymentBackupDto>,
    val transactions: List<TransactionBackupDto>,
    val entryTemplates: List<EntryTemplateBackupDto> = emptyList(),
    val categoryBudgets: List<CategoryBudgetBackupDto> = emptyList(),
    val routineRules: List<RoutineRuleBackupDto> = emptyList(),
    val routineOccurrences: List<RoutineOccurrenceBackupDto> = emptyList(),
)

@Serializable
data class RoutineRuleBackupDto(
    val id: String,
    val title: String,
    val direction: String,
    val defaultAmountCentavos: Long,
    val categoryId: String,
    val defaultWalletId: String?,
    val note: String,
    val daysOfWeekMask: Int,
    val triggerMinuteOfDay: Int,
    val isActive: Boolean,
    val startEpochDay: Long,
    val createdAtMillis: Long,
)

@Serializable
data class RoutineOccurrenceBackupDto(
    val id: String,
    val routineRuleId: String,
    val scheduledEpochDay: Long,
    val triggerMinuteOfDay: Int,
    val expectedAmountCentavos: Long,
    val status: String,
    val confirmedAmountCentavos: Long?,
    val confirmedAtMillis: Long?,
    val transactionId: String?,
)

@Serializable
data class CategoryBudgetBackupDto(
    val categoryId: String,
    val monthlyLimitCentavos: Long,
    val updatedAtMillis: Long,
)

@Serializable
data class EntryTemplateBackupDto(
    val id: String,
    val title: String,
    val direction: String,
    val amountCentavos: Long,
    val walletId: String?,
    val categoryId: String,
    val note: String,
    val sortOrder: Int = 0,
    val useCount: Int = 0,
)

@Serializable
data class WalletBackupDto(
    val id: String,
    val name: String,
    val kind: String,
    val openingBalanceCentavos: Long,
    val isArchived: Boolean,
    val sortOrder: Int,
)

@Serializable
data class CategoryBackupDto(
    val id: String,
    val name: String,
    val direction: String,
    val iconKey: String,
    val isSystem: Boolean,
    val sortOrder: Int,
)

@Serializable
data class SavingsGoalBackupDto(
    val id: String,
    val walletId: String,
    val name: String,
    val targetCentavos: Long?,
    val deadlineEpochDay: Long?,
    val isArchived: Boolean,
    val sortOrder: Int,
)

@Serializable
data class SavingsGoalAllocationBackupDto(
    val id: String,
    val goalId: String,
    val amountCentavos: Long,
    val direction: String,
    val linkedTransferGroupId: String?,
    val note: String,
    val occurredAtMillis: Long,
)

@Serializable
data class BillRuleBackupDto(
    val id: String,
    val title: String,
    val defaultAmountCentavos: Long,
    val categoryId: String,
    val defaultWalletId: String?,
    val recurrence: String,
    val dayOfMonth: Int?,
    val secondDayOfMonth: Int?,
    val remindDaysBefore: Int,
    val isActive: Boolean,
    val direction: String = PlannedFlowDirection.EXPENSE.name,
)

@Serializable
data class BillOccurrenceBackupDto(
    val id: String,
    val billRuleId: String,
    val dueEpochDay: Long,
    val expectedAmountCentavos: Long,
    val status: String,
    val paidAmountCentavos: Long?,
    val paidAtMillis: Long?,
)

@Serializable
data class PersonBackupDto(
    val id: String,
    val name: String,
    val normalizedName: String,
    val note: String,
)

@Serializable
data class DebtBackupDto(
    val id: String,
    val personId: String,
    val direction: String,
    val principalCentavos: Long,
    val dueEpochDay: Long?,
    val originTransactionId: String?,
    val note: String,
    val status: String,
    val createdAtMillis: Long,
)

@Serializable
data class DebtPaymentBackupDto(
    val id: String,
    val debtId: String,
    val amountCentavos: Long,
    val paidAtMillis: Long,
    val note: String,
)

@Serializable
data class TransactionBackupDto(
    val id: String,
    val type: String,
    val amountCentavos: Long,
    val walletId: String,
    val categoryId: String?,
    val transferGroupId: String?,
    val billOccurrenceId: String?,
    val debtPaymentId: String?,
    val note: String,
    val occurredAtMillis: Long,
    val createdAtMillis: Long,
    val receiptFileName: String? = null,
)

class PitakaBackupManager(
    private val database: PitakaDatabase,
) {
    private val compactJson = Json {
        encodeDefaults = true
        ignoreUnknownKeys = false
    }
    private val prettyJson = Json {
        encodeDefaults = true
        prettyPrint = true
        ignoreUnknownKeys = false
    }

    suspend fun exportJson(exportedAtMillis: Long = System.currentTimeMillis()): String {
        val data = database.withTransaction {
            PitakaBackupData(
                wallets = database.walletDao().getAll().map {
                    WalletBackupDto(
                        id = it.id,
                        name = it.name,
                        kind = it.kind.name,
                        openingBalanceCentavos = it.openingBalanceCentavos,
                        isArchived = it.isArchived,
                        sortOrder = it.sortOrder,
                    )
                },
                categories = database.categoryDao().getAll().map {
                    CategoryBackupDto(
                        id = it.id,
                        name = it.name,
                        direction = it.direction.name,
                        iconKey = it.iconKey,
                        isSystem = it.isSystem,
                        sortOrder = it.sortOrder,
                    )
                },
                savingsGoals = database.savingsGoalDao().getAllGoals().map {
                    SavingsGoalBackupDto(
                        id = it.id,
                        walletId = it.walletId,
                        name = it.name,
                        targetCentavos = it.targetCentavos,
                        deadlineEpochDay = it.deadlineEpochDay,
                        isArchived = it.isArchived,
                        sortOrder = it.sortOrder,
                    )
                },
                savingsGoalAllocations = database.savingsGoalDao().getAllAllocations().map {
                    SavingsGoalAllocationBackupDto(
                        id = it.id,
                        goalId = it.goalId,
                        amountCentavos = it.amountCentavos,
                        direction = it.direction.name,
                        linkedTransferGroupId = it.linkedTransferGroupId,
                        note = it.note,
                        occurredAtMillis = it.occurredAtMillis,
                    )
                },
                billRules = database.billDao().getAllRules().map {
                    BillRuleBackupDto(
                        id = it.id,
                        title = it.title,
                        defaultAmountCentavos = it.defaultAmountCentavos,
                        categoryId = it.categoryId,
                        defaultWalletId = it.defaultWalletId,
                        recurrence = it.recurrence.name,
                        dayOfMonth = it.dayOfMonth,
                        secondDayOfMonth = it.secondDayOfMonth,
                        remindDaysBefore = it.remindDaysBefore,
                        isActive = it.isActive,
                        direction = it.direction.name,
                    )
                },
                billOccurrences = database.billDao().getAllOccurrences().map {
                    BillOccurrenceBackupDto(
                        id = it.id,
                        billRuleId = it.billRuleId,
                        dueEpochDay = it.dueEpochDay,
                        expectedAmountCentavos = it.expectedAmountCentavos,
                        status = it.status.name,
                        paidAmountCentavos = it.paidAmountCentavos,
                        paidAtMillis = it.paidAtMillis,
                    )
                },
                people = database.debtDao().getAllPeople().map {
                    PersonBackupDto(
                        id = it.id,
                        name = it.name,
                        normalizedName = it.normalizedName,
                        note = it.note,
                    )
                },
                debts = database.debtDao().getAllDebts().map {
                    DebtBackupDto(
                        id = it.id,
                        personId = it.personId,
                        direction = it.direction.name,
                        principalCentavos = it.principalCentavos,
                        dueEpochDay = it.dueEpochDay,
                        originTransactionId = it.originTransactionId,
                        note = it.note,
                        status = it.status.name,
                        createdAtMillis = it.createdAtMillis,
                    )
                },
                debtPayments = database.debtDao().getAllPayments().map {
                    DebtPaymentBackupDto(
                        id = it.id,
                        debtId = it.debtId,
                        amountCentavos = it.amountCentavos,
                        paidAtMillis = it.paidAtMillis,
                        note = it.note,
                    )
                },
                transactions = database.transactionDao().getAll().map {
                    TransactionBackupDto(
                        id = it.id,
                        type = it.type.name,
                        amountCentavos = it.amountCentavos,
                        walletId = it.walletId,
                        categoryId = it.categoryId,
                        transferGroupId = it.transferGroupId,
                        billOccurrenceId = it.billOccurrenceId,
                        debtPaymentId = it.debtPaymentId,
                        note = it.note,
                        occurredAtMillis = it.occurredAtMillis,
                        createdAtMillis = it.createdAtMillis,
                        receiptFileName = it.receiptFileName,
                    )
                },
                entryTemplates = database.entryTemplateDao().getAll().map {
                    EntryTemplateBackupDto(
                        id = it.id,
                        title = it.title,
                        direction = it.direction.name,
                        amountCentavos = it.amountCentavos,
                        walletId = it.walletId,
                        categoryId = it.categoryId,
                        note = it.note,
                        sortOrder = it.sortOrder,
                        useCount = it.useCount,
                    )
                },
                categoryBudgets = database.categoryBudgetDao().getAll().map {
                    CategoryBudgetBackupDto(
                        categoryId = it.categoryId,
                        monthlyLimitCentavos = it.monthlyLimitCentavos,
                        updatedAtMillis = it.updatedAtMillis,
                    )
                },
                routineRules = database.routineDao().getAllRules().map {
                    RoutineRuleBackupDto(
                        id = it.id,
                        title = it.title,
                        direction = it.direction.name,
                        defaultAmountCentavos = it.defaultAmountCentavos,
                        categoryId = it.categoryId,
                        defaultWalletId = it.defaultWalletId,
                        note = it.note,
                        daysOfWeekMask = it.daysOfWeekMask,
                        triggerMinuteOfDay = it.triggerMinuteOfDay,
                        isActive = it.isActive,
                        startEpochDay = it.startEpochDay,
                        createdAtMillis = it.createdAtMillis,
                    )
                },
                routineOccurrences = database.routineDao().getAllOccurrences().map {
                    RoutineOccurrenceBackupDto(
                        id = it.id,
                        routineRuleId = it.routineRuleId,
                        scheduledEpochDay = it.scheduledEpochDay,
                        triggerMinuteOfDay = it.triggerMinuteOfDay,
                        expectedAmountCentavos = it.expectedAmountCentavos,
                        status = it.status.name,
                        confirmedAmountCentavos = it.confirmedAmountCentavos,
                        confirmedAtMillis = it.confirmedAtMillis,
                        transactionId = it.transactionId,
                    )
                },
            )
        }

        val digest = sha256Hex(compactJson.encodeToString(data))
        val envelope = PitakaBackupEnvelope(
            schemaVersion = CURRENT_SCHEMA_VERSION,
            exportedAtMillis = exportedAtMillis,
            sha256 = digest,
            data = data,
        )
        return prettyJson.encodeToString(envelope)
    }

    /**
     * Validates the entire JSON backup in memory (schema version, SHA-256 checksum, enum values,
     * and referential integrity) BEFORE touching the live database. If anything is invalid,
     * throws [BackupValidationException] and leaves existing data completely untouched.
     */
    suspend fun restoreFromJson(rawJson: String) {
        val envelope = try {
            compactJson.decodeFromString<PitakaBackupEnvelope>(rawJson)
        } catch (e: Exception) {
            throw BackupValidationException("Invalid backup file format")
        }

        if (envelope.schemaVersion != CURRENT_SCHEMA_VERSION) {
            throw BackupValidationException(
                "Unsupported backup version ${envelope.schemaVersion} (expected $CURRENT_SCHEMA_VERSION)",
            )
        }

        val encodedData = compactJson.encodeToString(envelope.data)
        val expectedHash = sha256Hex(encodedData)
        val preRoutineEncoded = encodedData
            .replace(",\"routineRules\":[]", "")
            .replace(",\"routineOccurrences\":[]", "")
        val legacyEncoded = preRoutineEncoded
            .replace(",\"categoryBudgets\":[]", "")
            .replace(",\"entryTemplates\":[]", "")
            .replace(",\"direction\":\"EXPENSE\"", "")
            .replace(",\"receiptFileName\":null", "")
        val hashValid = envelope.sha256.equals(expectedHash, ignoreCase = true) ||
            (envelope.data.routineRules.isEmpty() &&
                envelope.data.routineOccurrences.isEmpty() &&
                envelope.sha256.equals(sha256Hex(preRoutineEncoded), ignoreCase = true)) ||
            (envelope.data.entryTemplates.isEmpty() &&
                envelope.data.categoryBudgets.isEmpty() &&
                envelope.data.routineRules.isEmpty() &&
                envelope.data.routineOccurrences.isEmpty() &&
                envelope.sha256.equals(sha256Hex(legacyEncoded), ignoreCase = true))
        if (!hashValid) {
            throw BackupValidationException("Backup file is corrupted or was modified")
        }

        val data = envelope.data
        if (data.wallets.isEmpty()) {
            throw BackupValidationException("Backup has no wallets")
        }
        if (data.categories.isEmpty()) {
            throw BackupValidationException("Backup has no categories")
        }

        val wallets = try {
            data.wallets.map {
                WalletEntity(
                    id = it.id,
                    name = it.name,
                    kind = WalletKind.valueOf(it.kind),
                    openingBalanceCentavos = it.openingBalanceCentavos,
                    isArchived = it.isArchived,
                    sortOrder = it.sortOrder,
                )
            }
        } catch (e: Exception) {
            throw BackupValidationException("Backup contains an invalid wallet entry")
        }

        val categories = try {
            data.categories.map {
                CategoryEntity(
                    id = it.id,
                    name = it.name,
                    direction = CategoryDirection.valueOf(it.direction),
                    iconKey = it.iconKey,
                    isSystem = it.isSystem,
                    sortOrder = it.sortOrder,
                )
            }
        } catch (e: Exception) {
            throw BackupValidationException("Backup contains an invalid category entry")
        }

        val walletIds = wallets.map { it.id }.toSet()
        val categoryIds = categories.map { it.id }.toSet()

        val savingsGoals = data.savingsGoals.map {
            if (it.walletId !in walletIds) {
                throw BackupValidationException("Backup references missing wallet for savings goal")
            }
            SavingsGoalEntity(
                id = it.id,
                walletId = it.walletId,
                name = it.name,
                targetCentavos = it.targetCentavos,
                deadlineEpochDay = it.deadlineEpochDay,
                isArchived = it.isArchived,
                sortOrder = it.sortOrder,
            )
        }
        val goalIds = savingsGoals.map { it.id }.toSet()

        val allocations = try {
            data.savingsGoalAllocations.map {
                if (it.goalId !in goalIds) {
                    throw BackupValidationException("Backup references missing savings goal")
                }
                SavingsGoalAllocationEntity(
                    id = it.id,
                    goalId = it.goalId,
                    amountCentavos = it.amountCentavos,
                    direction = GoalAllocationDirection.valueOf(it.direction),
                    linkedTransferGroupId = it.linkedTransferGroupId,
                    note = it.note,
                    occurredAtMillis = it.occurredAtMillis,
                )
            }
        } catch (e: BackupValidationException) {
            throw e
        } catch (e: Exception) {
            throw BackupValidationException("Backup contains an invalid allocation entry")
        }

        val billRules = try {
            data.billRules.map {
                if (it.categoryId !in categoryIds) {
                    throw BackupValidationException("Backup references missing category for bill")
                }
                if (it.defaultWalletId != null && it.defaultWalletId !in walletIds) {
                    throw BackupValidationException("Backup references missing wallet for bill")
                }
                BillRuleEntity(
                    id = it.id,
                    title = it.title,
                    defaultAmountCentavos = it.defaultAmountCentavos,
                    categoryId = it.categoryId,
                    defaultWalletId = it.defaultWalletId,
                    recurrence = BillRecurrence.valueOf(it.recurrence),
                    dayOfMonth = it.dayOfMonth,
                    secondDayOfMonth = it.secondDayOfMonth,
                    remindDaysBefore = it.remindDaysBefore,
                    isActive = it.isActive,
                    direction = PlannedFlowDirection.valueOf(it.direction),
                )
            }
        } catch (e: BackupValidationException) {
            throw e
        } catch (e: Exception) {
            throw BackupValidationException("Backup contains an invalid bill rule")
        }
        val billRuleIds = billRules.map { it.id }.toSet()

        val billOccurrences = try {
            data.billOccurrences.map {
                if (it.billRuleId !in billRuleIds) {
                    throw BackupValidationException("Backup references missing bill rule")
                }
                BillOccurrenceEntity(
                    id = it.id,
                    billRuleId = it.billRuleId,
                    dueEpochDay = it.dueEpochDay,
                    expectedAmountCentavos = it.expectedAmountCentavos,
                    status = BillOccurrenceStatus.valueOf(it.status),
                    paidAmountCentavos = it.paidAmountCentavos,
                    paidAtMillis = it.paidAtMillis,
                )
            }
        } catch (e: BackupValidationException) {
            throw e
        } catch (e: Exception) {
            throw BackupValidationException("Backup contains an invalid bill occurrence")
        }
        val billOccurrenceIds = billOccurrences.map { it.id }.toSet()

        val people = data.people.map {
            PersonEntity(
                id = it.id,
                name = it.name,
                normalizedName = it.normalizedName,
                note = it.note,
            )
        }
        val personIds = people.map { it.id }.toSet()

        val transactions = try {
            data.transactions.map {
                if (it.walletId !in walletIds) {
                    throw BackupValidationException("Backup references missing wallet for transaction")
                }
                if (it.categoryId != null && it.categoryId !in categoryIds) {
                    throw BackupValidationException("Backup references missing category for transaction")
                }
                if (it.billOccurrenceId != null && it.billOccurrenceId !in billOccurrenceIds) {
                    throw BackupValidationException("Backup references missing bill occurrence")
                }
                TransactionEntity(
                    id = it.id,
                    type = TransactionType.valueOf(it.type),
                    amountCentavos = it.amountCentavos,
                    walletId = it.walletId,
                    categoryId = it.categoryId,
                    transferGroupId = it.transferGroupId,
                    billOccurrenceId = it.billOccurrenceId,
                    debtPaymentId = it.debtPaymentId,
                    note = it.note,
                    occurredAtMillis = it.occurredAtMillis,
                    createdAtMillis = it.createdAtMillis,
                    receiptFileName = it.receiptFileName,
                )
            }
        } catch (e: BackupValidationException) {
            throw e
        } catch (e: Exception) {
            throw BackupValidationException("Backup contains an invalid transaction")
        }
        val transactionIds = transactions.map { it.id }.toSet()

        val debts = try {
            data.debts.map {
                if (it.personId !in personIds) {
                    throw BackupValidationException("Backup references missing person for utang")
                }
                if (it.originTransactionId != null && it.originTransactionId !in transactionIds) {
                    throw BackupValidationException("Backup references missing origin transaction for utang")
                }
                DebtEntity(
                    id = it.id,
                    personId = it.personId,
                    direction = DebtDirection.valueOf(it.direction),
                    principalCentavos = it.principalCentavos,
                    dueEpochDay = it.dueEpochDay,
                    originTransactionId = it.originTransactionId,
                    note = it.note,
                    status = DebtStatus.valueOf(it.status),
                    createdAtMillis = it.createdAtMillis,
                )
            }
        } catch (e: BackupValidationException) {
            throw e
        } catch (e: Exception) {
            throw BackupValidationException("Backup contains an invalid utang entry")
        }
        val debtIds = debts.map { it.id }.toSet()

        val debtPayments = data.debtPayments.map {
            if (it.debtId !in debtIds) {
                throw BackupValidationException("Backup references missing utang for payment")
            }
            DebtPaymentEntity(
                id = it.id,
                debtId = it.debtId,
                amountCentavos = it.amountCentavos,
                paidAtMillis = it.paidAtMillis,
                note = it.note,
            )
        }
        val debtPaymentIds = debtPayments.map { it.id }.toSet()
        for (txn in transactions) {
            if (txn.debtPaymentId != null && txn.debtPaymentId !in debtPaymentIds) {
                throw BackupValidationException("Backup references missing utang payment")
            }
        }

        val entryTemplates = try {
            data.entryTemplates.map {
                if (it.categoryId !in categoryIds) {
                    throw BackupValidationException("Backup template references missing category")
                }
                if (it.walletId != null && it.walletId !in walletIds) {
                    throw BackupValidationException("Backup template references missing wallet")
                }
                EntryTemplateEntity(
                    id = it.id,
                    title = it.title,
                    direction = CategoryDirection.valueOf(it.direction),
                    amountCentavos = it.amountCentavos,
                    walletId = it.walletId,
                    categoryId = it.categoryId,
                    note = it.note,
                    sortOrder = it.sortOrder,
                    useCount = it.useCount,
                )
            }
        } catch (e: BackupValidationException) {
            throw e
        } catch (e: Exception) {
            throw BackupValidationException("Backup contains an invalid template entry")
        }

        val categoryBudgets = try {
            data.categoryBudgets.map {
                if (it.categoryId !in categoryIds) {
                    throw BackupValidationException("Backup budget references missing category")
                }
                CategoryBudgetEntity(
                    categoryId = it.categoryId,
                    monthlyLimitCentavos = it.monthlyLimitCentavos,
                    updatedAtMillis = it.updatedAtMillis,
                )
            }
        } catch (e: BackupValidationException) {
            throw e
        } catch (e: Exception) {
            throw BackupValidationException("Backup contains an invalid budget entry")
        }

        val routineRules = try {
            data.routineRules.map {
                if (it.categoryId !in categoryIds) {
                    throw BackupValidationException("Backup routine references missing category")
                }
                if (it.defaultWalletId != null && it.defaultWalletId !in walletIds) {
                    throw BackupValidationException("Backup routine references missing wallet")
                }
                RoutineRuleEntity(
                    id = it.id,
                    title = it.title,
                    direction = PlannedFlowDirection.valueOf(it.direction),
                    defaultAmountCentavos = it.defaultAmountCentavos,
                    categoryId = it.categoryId,
                    defaultWalletId = it.defaultWalletId,
                    note = it.note,
                    daysOfWeekMask = it.daysOfWeekMask,
                    triggerMinuteOfDay = it.triggerMinuteOfDay,
                    isActive = it.isActive,
                    startEpochDay = it.startEpochDay,
                    createdAtMillis = it.createdAtMillis,
                )
            }
        } catch (e: BackupValidationException) {
            throw e
        } catch (e: Exception) {
            throw BackupValidationException("Backup contains an invalid routine rule")
        }
        val routineRuleIds = routineRules.map { it.id }.toSet()

        val routineOccurrences = try {
            data.routineOccurrences.map {
                if (it.routineRuleId !in routineRuleIds) {
                    throw BackupValidationException("Backup routine check-in references missing routine")
                }
                if (it.transactionId != null && it.transactionId !in transactionIds) {
                    throw BackupValidationException("Backup routine check-in references missing transaction")
                }
                RoutineOccurrenceEntity(
                    id = it.id,
                    routineRuleId = it.routineRuleId,
                    scheduledEpochDay = it.scheduledEpochDay,
                    triggerMinuteOfDay = it.triggerMinuteOfDay,
                    expectedAmountCentavos = it.expectedAmountCentavos,
                    status = RoutineOccurrenceStatus.valueOf(it.status),
                    confirmedAmountCentavos = it.confirmedAmountCentavos,
                    confirmedAtMillis = it.confirmedAtMillis,
                    transactionId = it.transactionId,
                )
            }
        } catch (e: BackupValidationException) {
            throw e
        } catch (e: Exception) {
            throw BackupValidationException("Backup contains an invalid routine check-in")
        }

        val nonDebtPaymentTxns = transactions.filter { it.debtPaymentId == null }
        val debtPaymentTxns = transactions.filter { it.debtPaymentId != null }

        database.withTransaction {
            // Clear children before parents
            database.routineDao().deleteAllOccurrences()
            database.routineDao().deleteAllRules()
            database.categoryBudgetDao().deleteAll()
            database.entryTemplateDao().deleteAll()
            database.savingsGoalDao().deleteAllAllocations()
            database.savingsGoalDao().deleteAllGoals()
            database.transactionDao().deleteAll()
            database.debtDao().deleteAllPayments()
            database.debtDao().deleteAllDebts()
            database.debtDao().deleteAllPeople()
            database.billDao().deleteAllOccurrences()
            database.billDao().deleteAllRules()
            database.categoryDao().deleteAll()
            database.walletDao().deleteAll()

            // Insert parents before children (preserving Debt <-> Transaction FKs cleanly)
            database.walletDao().insertAll(wallets)
            database.categoryDao().insertAll(categories)
            database.billDao().insertRules(billRules)
            database.billDao().insertOccurrences(billOccurrences)
            database.savingsGoalDao().insertGoals(savingsGoals)
            database.debtDao().insertPeople(people)
            database.transactionDao().insertAll(nonDebtPaymentTxns)
            database.debtDao().insertDebts(debts)
            database.debtDao().insertPayments(debtPayments)
            database.transactionDao().insertAll(debtPaymentTxns)
            database.savingsGoalDao().insertAllocations(allocations)
            if (entryTemplates.isNotEmpty()) {
                database.entryTemplateDao().insertAll(entryTemplates)
            }
            if (categoryBudgets.isNotEmpty()) {
                database.categoryBudgetDao().insertAll(categoryBudgets)
            }
            if (routineRules.isNotEmpty()) {
                database.routineDao().insertRules(routineRules)
            }
            if (routineOccurrences.isNotEmpty()) {
                database.routineDao().insertOccurrences(routineOccurrences)
            }
        }
    }

    suspend fun exportTransactionsCsv(zoneId: ZoneId = ZoneId.systemDefault()): String {
        val rows = database.transactionDao().getAllForCsv()
        val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.US)
        val sb = StringBuilder()
        sb.appendLine("Date,Type,Category,Wallet,Amount (PHP),Note,Transfer Group")
        for (row in rows) {
            val dateStr = Instant.ofEpochMilli(row.occurredAtMillis).atZone(zoneId).format(formatter)
            val signedCentavos = when (row.type) {
                TransactionType.INCOME,
                TransactionType.TRANSFER_IN,
                TransactionType.DEBT_BORROWED,
                TransactionType.DEBT_REPAYMENT_IN,
                TransactionType.ADJUSTMENT_IN -> row.amountCentavos

                TransactionType.EXPENSE,
                TransactionType.TRANSFER_OUT,
                TransactionType.DEBT_LENT,
                TransactionType.DEBT_REPAYMENT_OUT,
                TransactionType.ADJUSTMENT_OUT -> -row.amountCentavos
            }
            val amountDecimal = formatPlainDecimal(signedCentavos)
            sb.append(csvCell(dateStr)).append(',')
            sb.append(csvCell(row.type.name)).append(',')
            sb.append(csvCell(row.categoryName.orEmpty())).append(',')
            sb.append(csvCell(row.walletName)).append(',')
            sb.append(csvCell(amountDecimal)).append(',')
            sb.append(csvCell(row.note)).append(',')
            sb.appendLine(csvCell(row.transferGroupId.orEmpty()))
        }
        return sb.toString()
    }

    private fun formatPlainDecimal(centavos: Long): String {
        val sign = if (centavos < 0L) "-" else ""
        val abs = kotlin.math.abs(centavos)
        val pesos = abs / 100L
        val cents = abs % 100L
        return String.format(Locale.US, "%s%d.%02d", sign, pesos, cents)
    }

    private fun csvCell(value: String): String {
        val needsQuoting = value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        return if (needsQuoting) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else {
            value
        }
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString(separator = "") { b -> "%02x".format(b) }
    }

    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}
