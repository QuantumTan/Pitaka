package com.pitaka.app.data.backup

import androidx.room.withTransaction
import com.pitaka.app.data.local.PitakaDatabase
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
import com.pitaka.app.domain.model.BillOccurrenceStatus
import com.pitaka.app.domain.model.BillRecurrence
import com.pitaka.app.domain.model.BudgetPeriod
import com.pitaka.app.domain.model.CategoryDirection
import com.pitaka.app.domain.model.ChallengeDepositStatus
import com.pitaka.app.domain.model.ChallengeProofSyncState
import com.pitaka.app.domain.model.ChallengeSyncState
import com.pitaka.app.domain.model.DebtDirection
import com.pitaka.app.domain.model.DebtStatus
import com.pitaka.app.domain.model.GoalAllocationDirection
import com.pitaka.app.domain.model.PlannedFlowDirection
import com.pitaka.app.domain.model.RoutineOccurrenceStatus
import com.pitaka.app.domain.model.TransactionType
import com.pitaka.app.domain.model.WalletKind
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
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
    val labels: List<LabelBackupDto> = emptyList(),
    val transactionLabels: List<TransactionLabelBackupDto> = emptyList(),
    val challenges: List<ChallengeBackupDto> = emptyList(),
    val challengeRules: List<ChallengeRuleBackupDto> = emptyList(),
    val challengeSlips: List<ChallengeSlipBackupDto> = emptyList(),
)

@Serializable
data class ChallengeBackupDto(
    val id: String,
    val title: String,
    val purposeNote: String = "",
    val targetCentavos: Long? = null,
    val selfDisplayName: String = "You",
    val partnerDisplayName: String = "Best Friend",
    val localUserIsCreator: Boolean = true,
    val creatorUid: String? = null,
    val partnerUid: String? = null,
    val inviteCode: String? = null,
    val isShared: Boolean = false,
    val linkedSavingsWalletId: String? = null,
    val linkedSavingsGoalId: String? = null,
    val isArchived: Boolean = false,
    val syncState: String = ChallengeSyncState.LOCAL_ONLY.name,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
)

@Serializable
data class ChallengeRuleBackupDto(
    val id: String,
    val challengeId: String,
    val title: String,
    val penaltyCentavos: Long,
    val sortOrder: Int = 0,
    val isDeleted: Boolean = false,
    val updatedAtMillis: Long,
)

@Serializable
data class ChallengeSlipBackupDto(
    val id: String,
    val challengeId: String,
    val ruleId: String? = null,
    val ruleTitle: String,
    val amountCentavos: Long,
    val note: String,
    val offenderIsCreator: Boolean,
    val loggedByCreator: Boolean,
    val depositStatus: String = ChallengeDepositStatus.PENDING.name,
    val depositedAtMillis: Long? = null,
    val linkedTransferGroupId: String? = null,
    val proofFileName: String? = null,
    val proofSha256: String,
    val proofSyncState: String = ChallengeProofSyncState.SYNCED.name,
    val syncState: String = ChallengeSyncState.LOCAL_ONLY.name,
    val isDeleted: Boolean = false,
    val occurredAtMillis: Long,
    val updatedAtMillis: Long,
)

@Serializable
data class LabelBackupDto(
    val id: String,
    val name: String,
    val toneIndex: Int = 0,
    val createdAtMillis: Long,
)

@Serializable
data class TransactionLabelBackupDto(
    val transactionId: String,
    val labelId: String,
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
    val periodType: String = BudgetPeriod.MONTHLY.name,
    val rolloverEnabled: Boolean = false,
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
    val excludeFromTotal: Boolean = false,
    val creditLimitCentavos: Long? = null,
    val statementDayOfMonth: Int? = null,
    val dueDayOfMonth: Int? = null,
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
    val isArchived: Boolean = false,
)

data class ValidatedBackupEntities(
    val wallets: List<WalletEntity>,
    val categories: List<CategoryEntity>,
    val savingsGoals: List<SavingsGoalEntity>,
    val allocations: List<SavingsGoalAllocationEntity>,
    val billRules: List<BillRuleEntity>,
    val billOccurrences: List<BillOccurrenceEntity>,
    val people: List<PersonEntity>,
    val debts: List<DebtEntity>,
    val debtPayments: List<DebtPaymentEntity>,
    val transactions: List<TransactionEntity>,
    val entryTemplates: List<EntryTemplateEntity>,
    val categoryBudgets: List<CategoryBudgetEntity>,
    val routineRules: List<RoutineRuleEntity>,
    val routineOccurrences: List<RoutineOccurrenceEntity>,
    val labels: List<LabelEntity> = emptyList(),
    val transactionLabels: List<TransactionLabelCrossRef> = emptyList(),
    val challenges: List<ChallengeEntity> = emptyList(),
    val challengeRules: List<ChallengeRuleEntity> = emptyList(),
    val challengeSlips: List<ChallengeSlipEntity> = emptyList(),
)

class PitakaBackupManager(
    private val database: PitakaDatabase,
    internal val workDispatcher: CoroutineDispatcher = Dispatchers.Default,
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

    suspend fun exportBackupData(): PitakaBackupData {
        return database.withTransaction {
            PitakaBackupData(
                wallets = database.walletDao().getAll().map {
                    WalletBackupDto(
                        id = it.id,
                        name = it.name,
                        kind = it.kind.name,
                        openingBalanceCentavos = it.openingBalanceCentavos,
                        isArchived = it.isArchived,
                        sortOrder = it.sortOrder,
                        excludeFromTotal = it.excludeFromTotal,
                        creditLimitCentavos = it.creditLimitCentavos,
                        statementDayOfMonth = it.statementDayOfMonth,
                        dueDayOfMonth = it.dueDayOfMonth,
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
                        isArchived = it.isArchived,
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
                        periodType = it.periodType.name,
                        rolloverEnabled = it.rolloverEnabled,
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
                labels = database.labelDao().getAllLabels().map {
                    LabelBackupDto(
                        id = it.id,
                        name = it.name,
                        toneIndex = it.toneIndex,
                        createdAtMillis = it.createdAtMillis,
                    )
                },
                transactionLabels = database.labelDao().getAllCrossRefs().map {
                    TransactionLabelBackupDto(
                        transactionId = it.transactionId,
                        labelId = it.labelId,
                    )
                },
                challenges = database.challengeDao().getAllChallenges().map {
                    ChallengeBackupDto(
                        id = it.id,
                        title = it.title,
                        purposeNote = it.purposeNote,
                        targetCentavos = it.targetCentavos,
                        selfDisplayName = it.selfDisplayName,
                        partnerDisplayName = it.partnerDisplayName,
                        localUserIsCreator = it.localUserIsCreator,
                        creatorUid = it.creatorUid,
                        partnerUid = it.partnerUid,
                        inviteCode = it.inviteCode,
                        isShared = it.isShared,
                        linkedSavingsWalletId = it.linkedSavingsWalletId,
                        linkedSavingsGoalId = it.linkedSavingsGoalId,
                        isArchived = it.isArchived,
                        syncState = it.syncState.name,
                        createdAtMillis = it.createdAtMillis,
                        updatedAtMillis = it.updatedAtMillis,
                    )
                },
                challengeRules = database.challengeDao().getAllRules().map {
                    ChallengeRuleBackupDto(
                        id = it.id,
                        challengeId = it.challengeId,
                        title = it.title,
                        penaltyCentavos = it.penaltyCentavos,
                        sortOrder = it.sortOrder,
                        isDeleted = it.isDeleted,
                        updatedAtMillis = it.updatedAtMillis,
                    )
                },
                challengeSlips = database.challengeDao().getAllSlips().map {
                    ChallengeSlipBackupDto(
                        id = it.id,
                        challengeId = it.challengeId,
                        ruleId = it.ruleId,
                        ruleTitle = it.ruleTitle,
                        amountCentavos = it.amountCentavos,
                        note = it.note,
                        offenderIsCreator = it.offenderIsCreator,
                        loggedByCreator = it.loggedByCreator,
                        depositStatus = it.depositStatus.name,
                        depositedAtMillis = it.depositedAtMillis,
                        linkedTransferGroupId = it.linkedTransferGroupId,
                        proofFileName = it.proofFileName,
                        proofSha256 = it.proofSha256,
                        proofSyncState = it.proofSyncState.name,
                        syncState = it.syncState.name,
                        isDeleted = it.isDeleted,
                        occurredAtMillis = it.occurredAtMillis,
                        updatedAtMillis = it.updatedAtMillis,
                    )
                },
            )
        }
    }

    suspend fun exportJson(exportedAtMillis: Long = System.currentTimeMillis()): String = withContext(workDispatcher) {
        val data = exportBackupData()
        val digest = sha256Hex(compactJson.encodeToString(data))
        val envelope = PitakaBackupEnvelope(
            schemaVersion = CURRENT_SCHEMA_VERSION,
            exportedAtMillis = exportedAtMillis,
            sha256 = digest,
            data = data,
        )
        prettyJson.encodeToString(envelope)
    }

    /**
     * Validates the entire JSON backup in memory (schema version, SHA-256 checksum, enum values,
     * and referential integrity) BEFORE touching the live database. If anything is invalid,
     * throws [BackupValidationException] and leaves existing data completely untouched.
     */
    suspend fun restoreFromJson(rawJson: String) = withContext(workDispatcher) {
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
        val hashValid = envelope.sha256.equals(expectedHash, ignoreCase = true) ||
            matchesRawDataElementHash(rawJson = rawJson, expectedSha256 = envelope.sha256)
        if (!hashValid) {
            throw BackupValidationException("Backup file is corrupted or was modified")
        }

        restoreFromBackupData(envelope.data)
    }

    /**
     * Validates all 14 tables (enums, non-empty wallets/categories, and referential integrity)
     * in memory and atomically replaces the Room database inside a single transaction.
     */
    suspend fun restoreFromBackupData(data: PitakaBackupData) = withContext(workDispatcher) {
        val validated = validateBackupData(data)
        applyValidatedEntities(validated)
    }

    fun validateBackupData(data: PitakaBackupData): ValidatedBackupEntities {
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
                    excludeFromTotal = it.excludeFromTotal,
                    creditLimitCentavos = it.creditLimitCentavos,
                    statementDayOfMonth = it.statementDayOfMonth,
                    dueDayOfMonth = it.dueDayOfMonth,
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
                    isArchived = it.isArchived,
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
                    periodType = runCatching { BudgetPeriod.valueOf(it.periodType) }.getOrDefault(BudgetPeriod.MONTHLY),
                    rolloverEnabled = it.rolloverEnabled,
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

        val labels = data.labels.map {
            LabelEntity(
                id = it.id,
                name = it.name,
                toneIndex = it.toneIndex,
                createdAtMillis = it.createdAtMillis,
            )
        }
        val labelIds = labels.map { it.id }.toSet()
        val transactionLabels = data.transactionLabels.map {
            if (it.transactionId !in transactionIds) {
                throw BackupValidationException("Backup label link references missing transaction")
            }
            if (it.labelId !in labelIds) {
                throw BackupValidationException("Backup label link references missing label")
            }
            TransactionLabelCrossRef(
                transactionId = it.transactionId,
                labelId = it.labelId,
            )
        }

        val challenges = data.challenges.map {
            val validWalletId = it.linkedSavingsWalletId?.takeIf { wid -> wid in walletIds }
            val validGoalId = it.linkedSavingsGoalId?.takeIf { gid -> gid in goalIds }
            ChallengeEntity(
                id = it.id,
                title = it.title,
                purposeNote = it.purposeNote,
                targetCentavos = it.targetCentavos,
                selfDisplayName = it.selfDisplayName,
                partnerDisplayName = it.partnerDisplayName,
                localUserIsCreator = it.localUserIsCreator,
                creatorUid = it.creatorUid,
                partnerUid = it.partnerUid,
                inviteCode = it.inviteCode,
                isShared = it.isShared,
                linkedSavingsWalletId = validWalletId,
                linkedSavingsGoalId = validGoalId,
                isArchived = it.isArchived,
                syncState = runCatching { ChallengeSyncState.valueOf(it.syncState) }
                    .getOrDefault(ChallengeSyncState.LOCAL_ONLY),
                createdAtMillis = it.createdAtMillis,
                updatedAtMillis = it.updatedAtMillis,
            )
        }
        val challengeIds = challenges.map { it.id }.toSet()
        val challengeRules = data.challengeRules.map {
            if (it.challengeId !in challengeIds) {
                throw BackupValidationException("Backup challenge rule references missing challenge")
            }
            ChallengeRuleEntity(
                id = it.id,
                challengeId = it.challengeId,
                title = it.title,
                penaltyCentavos = it.penaltyCentavos,
                sortOrder = it.sortOrder,
                isDeleted = it.isDeleted,
                updatedAtMillis = it.updatedAtMillis,
            )
        }
        val challengeSlips = data.challengeSlips.map {
            if (it.challengeId !in challengeIds) {
                throw BackupValidationException("Backup challenge slip references missing challenge")
            }
            ChallengeSlipEntity(
                id = it.id,
                challengeId = it.challengeId,
                ruleId = it.ruleId,
                ruleTitle = it.ruleTitle,
                amountCentavos = it.amountCentavos,
                note = it.note,
                offenderIsCreator = it.offenderIsCreator,
                loggedByCreator = it.loggedByCreator,
                depositStatus = runCatching { ChallengeDepositStatus.valueOf(it.depositStatus) }
                    .getOrDefault(ChallengeDepositStatus.PENDING),
                depositedAtMillis = it.depositedAtMillis,
                linkedTransferGroupId = it.linkedTransferGroupId,
                proofFileName = it.proofFileName,
                proofSha256 = it.proofSha256,
                proofSyncState = runCatching { ChallengeProofSyncState.valueOf(it.proofSyncState) }
                    .getOrDefault(ChallengeProofSyncState.PENDING_DOWNLOAD),
                syncState = runCatching { ChallengeSyncState.valueOf(it.syncState) }
                    .getOrDefault(ChallengeSyncState.LOCAL_ONLY),
                isDeleted = it.isDeleted,
                occurredAtMillis = it.occurredAtMillis,
                updatedAtMillis = it.updatedAtMillis,
            )
        }

        return ValidatedBackupEntities(
            wallets = wallets,
            categories = categories,
            savingsGoals = savingsGoals,
            allocations = allocations,
            billRules = billRules,
            billOccurrences = billOccurrences,
            people = people,
            debts = debts,
            debtPayments = debtPayments,
            transactions = transactions,
            entryTemplates = entryTemplates,
            categoryBudgets = categoryBudgets,
            routineRules = routineRules,
            routineOccurrences = routineOccurrences,
            labels = labels,
            transactionLabels = transactionLabels,
            challenges = challenges,
            challengeRules = challengeRules,
            challengeSlips = challengeSlips,
        )
    }

    private suspend fun applyValidatedEntities(validated: ValidatedBackupEntities) {
        val nonDebtPaymentTxns = validated.transactions.filter { it.debtPaymentId == null }
        val debtPaymentTxns = validated.transactions.filter { it.debtPaymentId != null }

        database.withTransaction {
            // Clear children before parents
            database.challengeDao().deleteAllSlips()
            database.challengeDao().deleteAllRules()
            database.challengeDao().deleteAllChallenges()
            database.labelDao().deleteAllCrossRefs()
            database.labelDao().deleteAllLabels()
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
            database.walletDao().insertAll(validated.wallets)
            database.categoryDao().insertAll(validated.categories)
            database.billDao().insertRules(validated.billRules)
            database.billDao().insertOccurrences(validated.billOccurrences)
            database.savingsGoalDao().insertGoals(validated.savingsGoals)
            database.debtDao().insertPeople(validated.people)
            database.transactionDao().insertAll(nonDebtPaymentTxns)
            database.debtDao().insertDebts(validated.debts)
            database.debtDao().insertPayments(validated.debtPayments)
            database.transactionDao().insertAll(debtPaymentTxns)
            database.savingsGoalDao().insertAllocations(validated.allocations)
            if (validated.entryTemplates.isNotEmpty()) {
                database.entryTemplateDao().insertAll(validated.entryTemplates)
            }
            if (validated.categoryBudgets.isNotEmpty()) {
                database.categoryBudgetDao().insertAll(validated.categoryBudgets)
            }
            if (validated.routineRules.isNotEmpty()) {
                database.routineDao().insertRules(validated.routineRules)
            }
            if (validated.routineOccurrences.isNotEmpty()) {
                database.routineDao().insertOccurrences(validated.routineOccurrences)
            }
            if (validated.labels.isNotEmpty()) {
                database.labelDao().insertAllLabels(validated.labels)
            }
            if (validated.transactionLabels.isNotEmpty()) {
                database.labelDao().insertCrossRefs(validated.transactionLabels)
            }
            if (validated.challenges.isNotEmpty()) {
                database.challengeDao().insertChallenges(validated.challenges)
            }
            if (validated.challengeRules.isNotEmpty()) {
                database.challengeDao().insertRules(validated.challengeRules)
            }
            if (validated.challengeSlips.isNotEmpty()) {
                database.challengeDao().insertSlips(validated.challengeSlips)
            }
        }
    }

    suspend fun exportTransactionsCsv(zoneId: ZoneId = ZoneId.systemDefault()): String = withContext(workDispatcher) {
        val rows = database.transactionDao().getAllForCsv()
        val labelNameById = database.labelDao().getAllLabels().associate { it.id to it.name }
        val labelsByTxnId = database.labelDao().getAllCrossRefs()
            .groupBy { it.transactionId }
            .mapValues { (_, refs) ->
                refs.mapNotNull { labelNameById[it.labelId] }
                    .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it })
                    .joinToString("; ")
            }
        val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.US)
        val sb = StringBuilder()
        sb.append('\uFEFF')
        sb.appendLine("Date,Type,Category,Wallet,Amount (PHP),Note,Transfer Group,Labels")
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
            val labelsCell = labelsByTxnId[row.id].orEmpty()
            sb.append(csvCell(dateStr)).append(',')
            sb.append(csvCell(row.type.name)).append(',')
            sb.append(csvTextCell(row.categoryName.orEmpty())).append(',')
            sb.append(csvTextCell(row.walletName)).append(',')
            sb.append(csvCell(amountDecimal)).append(',')
            sb.append(csvTextCell(row.note)).append(',')
            sb.append(csvTextCell(row.transferGroupId.orEmpty())).append(',')
            sb.appendLine(csvTextCell(labelsCell))
        }
        sb.toString()
    }

    internal fun formatPlainDecimal(centavos: Long): String {
        val negative = centavos < 0L
        val sign = if (negative) "-" else ""
        val absCentavos: ULong = if (negative) 0UL - centavos.toULong() else centavos.toULong()
        val pesos = (absCentavos / 100UL).toLong()
        val cents = (absCentavos % 100UL).toLong()
        return String.format(Locale.US, "%s%d.%02d", sign, pesos, cents)
    }

    private fun csvTextCell(value: String): String {
        val sanitized = if (isFormulaInjectionRisk(value)) "'$value" else value
        return csvCell(sanitized)
    }

    private fun isFormulaInjectionRisk(value: String): Boolean {
        if (value.isEmpty()) return false
        if (value[0] in FORMULA_TRIGGER_CHARS) return true
        val trimmed = value.trimStart()
        return trimmed.isNotEmpty() && trimmed[0] in FORMULA_TRIGGER_CHARS
    }

    private fun csvCell(value: String): String {
        val needsQuoting = value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        return if (needsQuoting) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else {
            value
        }
    }

    private fun matchesRawDataElementHash(
        rawJson: String,
        expectedSha256: String,
    ): Boolean {
        val root = runCatching { compactJson.parseToJsonElement(rawJson) as? JsonObject }.getOrNull()
            ?: return false
        val rawData = root["data"] ?: return false
        val rawCompact = compactJson.encodeToString(rawData)
        return expectedSha256.equals(sha256Hex(rawCompact), ignoreCase = true)
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString(separator = "") { b -> "%02x".format(b) }
    }

    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
        private val FORMULA_TRIGGER_CHARS = charArrayOf('=', '+', '-', '@', '\t', '\r')
    }
}
