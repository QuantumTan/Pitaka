package com.pitaka.app.data.sync

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.data.backup.CategoryBackupDto
import com.pitaka.app.data.backup.DebtBackupDto
import com.pitaka.app.data.backup.DebtPaymentBackupDto
import com.pitaka.app.data.backup.LabelBackupDto
import com.pitaka.app.data.backup.PersonBackupDto
import com.pitaka.app.data.backup.PitakaBackupData
import com.pitaka.app.data.backup.PitakaBackupManager
import com.pitaka.app.data.backup.RoutineOccurrenceBackupDto
import com.pitaka.app.data.backup.RoutineRuleBackupDto
import com.pitaka.app.data.backup.SavingsGoalAllocationBackupDto
import com.pitaka.app.data.backup.SavingsGoalBackupDto
import com.pitaka.app.data.backup.TransactionBackupDto
import com.pitaka.app.data.backup.TransactionLabelBackupDto
import com.pitaka.app.data.backup.WalletBackupDto
import com.pitaka.app.data.local.PitakaDatabase
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class LedgerSnapshotMergerTest {

    private lateinit var database: PitakaDatabase
    private lateinit var backupManager: PitakaBackupManager

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        database = Room.inMemoryDatabaseBuilder(context, PitakaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        backupManager = PitakaBackupManager(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun mergeThreeWayCombinesOfflineAdditionsDeletionsAndPreferencesCleanly() = runTest {
        val base = SyncPayload(
            exportedAtMillis = 1_000L,
            ledgerData = baseLedger(
                transactions = listOf(
                    tx("tx_keep", "wallet_cash", 10_000L),
                    tx("tx_del_local", "wallet_cash", 20_000L),
                    tx("tx_del_remote", "wallet_cash", 30_000L),
                ),
            ),
            preferences = defaultPrefs(
                themeMode = "SYSTEM",
                noSpendEpochDays = listOf(100L, 101L),
            ),
        )

        val local = base.copy(
            exportedAtMillis = 2_000L,
            ledgerData = base.ledgerData.copy(
                transactions = listOf(
                    tx("tx_keep", "wallet_cash", 10_000L),
                    tx("tx_del_remote", "wallet_cash", 30_000L),
                    tx("tx_local_new", "wallet_cash", 5_500L),
                ),
            ),
            preferences = base.preferences.copy(
                themeMode = "DARK",
                noSpendEpochDays = listOf(100L, 102L), // removed 101, added 102
            ),
        )

        val remote = base.copy(
            exportedAtMillis = 3_000L,
            ledgerData = base.ledgerData.copy(
                transactions = listOf(
                    tx("tx_keep", "wallet_cash", 10_000L),
                    tx("tx_del_local", "wallet_cash", 20_000L),
                    tx("tx_remote_new", "wallet_cash", 8_000L),
                ),
            ),
            preferences = base.preferences.copy(
                profileDisplayName = "Maria",
                noSpendEpochDays = listOf(100L, 101L, 103L), // added 103
            ),
        )

        val merged = LedgerSnapshotMerger.mergeThreeWay(base = base, local = local, remote = remote)
        val mergedTxIds = merged.ledgerData.transactions.map { it.id }.toSet()

        assertEquals(setOf("tx_keep", "tx_local_new", "tx_remote_new"), mergedTxIds)
        assertEquals("DARK", merged.preferences.themeMode)
        assertEquals("Maria", merged.preferences.profileDisplayName)
        assertEquals(listOf(100L, 102L, 103L), merged.preferences.noSpendEpochDays)

        // Must restore into real Room database with all FKs enforced
        backupManager.restoreFromBackupData(merged.ledgerData)
        assertEquals(3, database.transactionDao().getAll().size)
    }

    @Test
    fun mergeDeduplicatesPeopleNormalizedNameAndRemapsDebts() = runTest {
        val local = SyncPayload(
            exportedAtMillis = 2_000L,
            ledgerData = baseLedger(
                people = listOf(PersonBackupDto("person_local", "Juan", "juan", "coworker")),
                debts = listOf(
                    DebtBackupDto(
                        id = "debt_local",
                        personId = "person_local",
                        direction = "OWED_TO_ME",
                        principalCentavos = 50_000L,
                        dueEpochDay = null,
                        originTransactionId = null,
                        note = "Lunch",
                        status = "OPEN",
                        createdAtMillis = 2_000L,
                    ),
                ),
            ),
            preferences = defaultPrefs(),
        )
        val remote = SyncPayload(
            exportedAtMillis = 3_000L,
            ledgerData = baseLedger(
                people = listOf(PersonBackupDto("person_remote", "Juan", "juan", "")),
                debts = listOf(
                    DebtBackupDto(
                        id = "debt_remote",
                        personId = "person_remote",
                        direction = "I_OWE",
                        principalCentavos = 25_000L,
                        dueEpochDay = null,
                        originTransactionId = null,
                        note = "Coffee",
                        status = "OPEN",
                        createdAtMillis = 3_000L,
                    ),
                ),
            ),
            preferences = defaultPrefs(),
        )

        val merged = LedgerSnapshotMerger.mergeTwoWay(local = local, remote = remote)
        assertEquals(1, merged.ledgerData.people.size)
        val canonicalPersonId = merged.ledgerData.people.single().id
        assertEquals(2, merged.ledgerData.debts.size)
        assertTrue(merged.ledgerData.debts.all { it.personId == canonicalPersonId })

        backupManager.restoreFromBackupData(merged.ledgerData)
        assertEquals(1, database.debtDao().getAllPeople().size)
        assertEquals(2, database.debtDao().getAllDebts().size)
    }

    @Test
    fun mergeDeduplicatesRoutineOccurrencesAndRevivesDeletedParentWallet() = runTest {
        val customWallet = WalletBackupDto("wallet_bpi", "BPI", "BANK", 100_000L, false, 2)
        val rule = RoutineRuleBackupDto(
            id = "r1",
            title = "Jeep fare",
            direction = "EXPENSE",
            defaultAmountCentavos = 1_500L,
            categoryId = "cat_food",
            defaultWalletId = "wallet_cash",
            note = "",
            daysOfWeekMask = 31,
            triggerMinuteOfDay = 480,
            isActive = true,
            startEpochDay = 20_000L,
            createdAtMillis = 1_000L,
        )

        val base = SyncPayload(
            exportedAtMillis = 1_000L,
            ledgerData = baseLedger(
                extraWallets = listOf(customWallet),
                routineRules = listOf(rule),
            ),
            preferences = defaultPrefs(),
        )

        // Local adds transaction on wallet_bpi and confirms routine occurrence
        val local = base.copy(
            exportedAtMillis = 2_000L,
            ledgerData = base.ledgerData.copy(
                transactions = listOf(tx("tx_bpi", "wallet_bpi", 4_500L)),
                routineOccurrences = listOf(
                    RoutineOccurrenceBackupDto(
                        id = "occ_local",
                        routineRuleId = "r1",
                        scheduledEpochDay = 20_001L,
                        triggerMinuteOfDay = 480,
                        expectedAmountCentavos = 1_500L,
                        status = "CONFIRMED",
                        confirmedAmountCentavos = 1_500L,
                        confirmedAtMillis = 2_000L,
                        transactionId = "tx_bpi",
                    ),
                ),
            ),
        )

        // Remote deleted wallet_bpi and materialized PENDING routine occurrence with different ID
        val remote = base.copy(
            exportedAtMillis = 3_000L,
            ledgerData = base.ledgerData.copy(
                wallets = base.ledgerData.wallets.filterNot { it.id == "wallet_bpi" },
                routineOccurrences = listOf(
                    RoutineOccurrenceBackupDto(
                        id = "occ_remote",
                        routineRuleId = "r1",
                        scheduledEpochDay = 20_001L,
                        triggerMinuteOfDay = 480,
                        expectedAmountCentavos = 1_500L,
                        status = "PENDING",
                        confirmedAmountCentavos = null,
                        confirmedAtMillis = null,
                        transactionId = null,
                    ),
                ),
            ),
        )

        val merged = LedgerSnapshotMerger.mergeThreeWay(base = base, local = local, remote = remote)
        // Parent wallet revived so tx_bpi stays valid
        assertTrue(merged.ledgerData.wallets.any { it.id == "wallet_bpi" })
        // Duplicate (r1, 20001) collapsed to CONFIRMED occurrence
        assertEquals(1, merged.ledgerData.routineOccurrences.size)
        assertEquals("CONFIRMED", merged.ledgerData.routineOccurrences.single().status)

        backupManager.restoreFromBackupData(merged.ledgerData)
        assertEquals(1, database.routineDao().getAllOccurrences().size)
        assertEquals(1, database.transactionDao().getAll().size)
    }

    @Test
    fun mergeThreeWayPreservesDeduplicatesLabelsAndPrunesOrphanedCrossRefs() = runTest {
        val baseLabel = LabelBackupDto("lbl_work", "Work", 1, 1_000L)
        val base = SyncPayload(
            exportedAtMillis = 1_000L,
            ledgerData = baseLedger(
                transactions = listOf(
                    tx("tx_keep", "wallet_cash", 10_000L),
                    tx("tx_del_remote", "wallet_cash", 5_000L),
                ),
                labels = listOf(baseLabel),
                transactionLabels = listOf(
                    TransactionLabelBackupDto("tx_keep", "lbl_work"),
                    TransactionLabelBackupDto("tx_del_remote", "lbl_work"),
                ),
            ),
            preferences = defaultPrefs(),
        )

        // Local adds lowercase "urgent", tags new tx_local with both "urgent" and "Work",
        // and also tags tx_del_remote (which remote deletes) with "urgent".
        val local = base.copy(
            exportedAtMillis = 2_000L,
            ledgerData = base.ledgerData.copy(
                transactions = base.ledgerData.transactions + tx("tx_local", "wallet_cash", 7_000L),
                labels = listOf(
                    baseLabel,
                    LabelBackupDto("lbl_local_urgent", "urgent", 2, 2_000L),
                ),
                transactionLabels = base.ledgerData.transactionLabels + listOf(
                    TransactionLabelBackupDto("tx_local", "lbl_local_urgent"),
                    TransactionLabelBackupDto("tx_local", "lbl_work"),
                    TransactionLabelBackupDto("tx_del_remote", "lbl_local_urgent"),
                ),
            ),
        )

        // Remote adds title-case "Urgent", deletes tx_del_remote, and deletes lbl_work
        val remote = base.copy(
            exportedAtMillis = 3_000L,
            ledgerData = base.ledgerData.copy(
                transactions = listOf(
                    tx("tx_keep", "wallet_cash", 10_000L),
                    tx("tx_remote", "wallet_cash", 8_000L),
                ),
                labels = listOf(
                    LabelBackupDto("lbl_remote_urgent", "Urgent", 3, 2_500L),
                ),
                transactionLabels = listOf(
                    TransactionLabelBackupDto("tx_remote", "lbl_remote_urgent"),
                ),
            ),
        )

        val merged = LedgerSnapshotMerger.mergeThreeWay(base = base, local = local, remote = remote)
        val labelById = merged.ledgerData.labels.associateBy { it.id }

        // "Urgent" and "urgent" collapsed to single canonical remote label; "Work" revived because tx_local uses it
        assertEquals(2, merged.ledgerData.labels.size)
        assertTrue("lbl_remote_urgent" in labelById)
        assertTrue("lbl_work" in labelById)

        val refs = merged.ledgerData.transactionLabels.map { it.transactionId to it.labelId }.toSet()
        // tx_del_remote was deleted -> its label links must be pruned
        assertTrue(refs.none { it.first == "tx_del_remote" })
        // tx_local's local urgent link was remapped to lbl_remote_urgent; lbl_work link preserved
        assertTrue(("tx_local" to "lbl_remote_urgent") in refs)
        assertTrue(("tx_local" to "lbl_work") in refs)
        assertTrue(("tx_remote" to "lbl_remote_urgent") in refs)

        backupManager.restoreFromBackupData(merged.ledgerData)
        assertEquals(2, database.labelDao().getAllLabels().size)
        assertEquals(refs.size, database.labelDao().getAllCrossRefs().size)
    }

    @Test
    fun mergeThreeWayPreventsOneSidedTransferByRevivingMissingLeg() = runTest {
        val gcash = WalletBackupDto("wallet_gcash", "GCash", "EWALLET", 0L, false, 1)
        val txOut = TransactionBackupDto(
            id = "tx_out",
            type = "TRANSFER_OUT",
            amountCentavos = 25_000L,
            walletId = "wallet_cash",
            categoryId = null,
            transferGroupId = "tr_1",
            billOccurrenceId = null,
            debtPaymentId = null,
            note = "Move to GCash",
            occurredAtMillis = 1_700_000_000_000L,
            createdAtMillis = 1_700_000_000_000L,
        )
        val txIn = TransactionBackupDto(
            id = "tx_in",
            type = "TRANSFER_IN",
            amountCentavos = 25_000L,
            walletId = "wallet_gcash",
            categoryId = null,
            transferGroupId = "tr_1",
            billOccurrenceId = null,
            debtPaymentId = null,
            note = "Move to GCash",
            occurredAtMillis = 1_700_000_000_000L,
            createdAtMillis = 1_700_000_000_000L,
        )
        val base = SyncPayload(
            exportedAtMillis = 1_000L,
            ledgerData = baseLedger(
                extraWallets = listOf(gcash),
                transactions = listOf(txOut, txIn),
            ),
            preferences = defaultPrefs(),
        )
        // Local attaches a receipt to txOut only; txIn is unchanged
        val local = base.copy(
            exportedAtMillis = 2_000L,
            ledgerData = base.ledgerData.copy(
                transactions = listOf(txOut.copy(receiptFileName = "receipt_1.jpg"), txIn),
            ),
        )
        // Remote deletes the entire transfer group
        val remote = base.copy(
            exportedAtMillis = 3_000L,
            ledgerData = base.ledgerData.copy(transactions = emptyList()),
        )

        val merged = LedgerSnapshotMerger.mergeThreeWay(base = base, local = local, remote = remote)
        val tr1 = merged.ledgerData.transactions.filter { it.transferGroupId == "tr_1" }
        assertTrue(
            "Transfer group must be balanced (both legs) or dropped, never one-sided: $tr1",
            tr1.isEmpty() || (tr1.any { it.type == "TRANSFER_OUT" } && tr1.any { it.type == "TRANSFER_IN" }),
        )
        assertEquals(2, tr1.size)
        backupManager.restoreFromBackupData(merged.ledgerData)
    }

    @Test
    fun mergeTwoWayDropsOrphanedTransferWhenMissingLegCannotBeRevived() = runTest {
        val orphanOut = TransactionBackupDto(
            id = "tx_orphan_out",
            type = "TRANSFER_OUT",
            amountCentavos = 10_000L,
            walletId = "wallet_cash",
            categoryId = null,
            transferGroupId = "tr_orphan",
            billOccurrenceId = null,
            debtPaymentId = null,
            note = "Broken transfer",
            occurredAtMillis = 1_700_000_000_000L,
            createdAtMillis = 1_700_000_000_000L,
        )
        val local = SyncPayload(
            exportedAtMillis = 2_000L,
            ledgerData = baseLedger(transactions = listOf(orphanOut)),
            preferences = defaultPrefs(),
        )
        val remote = SyncPayload(
            exportedAtMillis = 3_000L,
            ledgerData = baseLedger(transactions = emptyList()),
            preferences = defaultPrefs(),
        )

        val merged = LedgerSnapshotMerger.mergeTwoWay(local = local, remote = remote)
        assertTrue(merged.ledgerData.transactions.none { it.transferGroupId == "tr_orphan" })
        backupManager.restoreFromBackupData(merged.ledgerData)
    }

    @Test
    fun mergeThreeWay_preservesArchivedFlagAndNormalizesMixedTransferGroupArchiveState() = runTest {
        val gcash = WalletBackupDto("wallet_gcash", "GCash", "EWALLET", 0L, false, 1)
        val txOut = TransactionBackupDto(
            id = "tx_out",
            type = "TRANSFER_OUT",
            amountCentavos = 25_000L,
            walletId = "wallet_cash",
            categoryId = null,
            transferGroupId = "tr_mix",
            billOccurrenceId = null,
            debtPaymentId = null,
            note = "Move to GCash",
            occurredAtMillis = 1_700_000_000_000L,
            createdAtMillis = 1_700_000_000_000L,
            isArchived = false,
        )
        val txIn = TransactionBackupDto(
            id = "tx_in",
            type = "TRANSFER_IN",
            amountCentavos = 25_000L,
            walletId = "wallet_gcash",
            categoryId = null,
            transferGroupId = "tr_mix",
            billOccurrenceId = null,
            debtPaymentId = null,
            note = "Move to GCash",
            occurredAtMillis = 1_700_000_000_000L,
            createdAtMillis = 1_700_000_000_000L,
            isArchived = false,
        )
        val base = SyncPayload(
            exportedAtMillis = 1_000L,
            ledgerData = baseLedger(
                extraWallets = listOf(gcash),
                transactions = listOf(txOut, txIn),
            ),
            preferences = defaultPrefs(),
        )
        // Local (newer) attaches a receipt to txOut while keeping it active
        val local = base.copy(
            exportedAtMillis = 3_000L,
            ledgerData = base.ledgerData.copy(
                transactions = listOf(txOut.copy(receiptFileName = "r1.jpg", isArchived = false), txIn),
            ),
        )
        // Remote (older) archives both legs
        val remote = base.copy(
            exportedAtMillis = 2_000L,
            ledgerData = base.ledgerData.copy(
                transactions = listOf(txOut.copy(isArchived = true), txIn.copy(isArchived = true)),
            ),
        )

        val merged = LedgerSnapshotMerger.mergeThreeWay(base = base, local = local, remote = remote)
        val mergedGroup = merged.ledgerData.transactions.filter { it.transferGroupId == "tr_mix" }
        assertEquals(2, mergedGroup.size)
        assertEquals(1, mergedGroup.map { it.isArchived }.distinct().size)
        assertEquals(false, mergedGroup.first { it.id == "tx_out" }.isArchived)
        assertEquals(false, mergedGroup.first { it.id == "tx_in" }.isArchived)
        backupManager.restoreFromBackupData(merged.ledgerData)
    }

    @Test
    fun mergeSavingsAllocationConflictPicksLaterOccurredAtEvenWhenRemoteExportIsNewer() = runTest {
        val goal = SavingsGoalBackupDto("goal_1", "wallet_cash", "Emergency", 100_000L, null, false, 0)
        val baseAlloc = SavingsGoalAllocationBackupDto(
            id = "alloc_1",
            goalId = "goal_1",
            amountCentavos = 5_000L,
            direction = "ALLOCATE",
            linkedTransferGroupId = null,
            note = "base",
            occurredAtMillis = 1_000L,
        )
        val base = SyncPayload(
            exportedAtMillis = 1_000L,
            ledgerData = baseLedger(savingsGoals = listOf(goal), savingsGoalAllocations = listOf(baseAlloc)),
            preferences = defaultPrefs(),
        )
        // Local has newer occurredAtMillis (5_000L) even though remote exported later (9_000L)
        val local = base.copy(
            exportedAtMillis = 2_000L,
            ledgerData = base.ledgerData.copy(
                savingsGoalAllocations = listOf(
                    baseAlloc.copy(amountCentavos = 20_000L, note = "local_newer_alloc", occurredAtMillis = 5_000L),
                ),
            ),
        )
        val remote = base.copy(
            exportedAtMillis = 9_000L,
            ledgerData = base.ledgerData.copy(
                savingsGoalAllocations = listOf(
                    baseAlloc.copy(amountCentavos = 10_000L, note = "remote_older_alloc", occurredAtMillis = 3_000L),
                ),
            ),
        )

        val merged = LedgerSnapshotMerger.mergeThreeWay(base = base, local = local, remote = remote)
        val chosen = merged.ledgerData.savingsGoalAllocations.single()
        assertEquals(20_000L, chosen.amountCentavos)
        assertEquals("local_newer_alloc", chosen.note)
    }

    @Test
    fun mergeDropsDebtPaymentsWhenParentDebtIsDroppedForUnresolvablePerson() = runTest {
        val orphanDebt = DebtBackupDto(
            id = "debt_orphan",
            personId = "person_missing",
            direction = "OWED_TO_ME",
            principalCentavos = 50_000L,
            dueEpochDay = null,
            originTransactionId = null,
            note = "Orphan",
            status = "OPEN",
            createdAtMillis = 1_000L,
        )
        val orphanPayment = DebtPaymentBackupDto(
            id = "dp_orphan",
            debtId = "debt_orphan",
            amountCentavos = 10_000L,
            paidAtMillis = 2_000L,
            note = "Partial",
        )
        val local = SyncPayload(
            exportedAtMillis = 2_000L,
            ledgerData = baseLedger(debts = listOf(orphanDebt), debtPayments = listOf(orphanPayment)),
            preferences = defaultPrefs(),
        )
        val remote = SyncPayload(
            exportedAtMillis = 3_000L,
            ledgerData = baseLedger(),
            preferences = defaultPrefs(),
        )

        val merged = LedgerSnapshotMerger.mergeTwoWay(local = local, remote = remote)
        assertTrue(merged.ledgerData.debts.isEmpty())
        assertTrue(merged.ledgerData.debtPayments.isEmpty())
        // Must validate and restore cleanly without BackupValidationException
        backupManager.restoreFromBackupData(merged.ledgerData)
    }

    private fun baseLedger(
        extraWallets: List<WalletBackupDto> = emptyList(),
        transactions: List<TransactionBackupDto> = emptyList(),
        people: List<PersonBackupDto> = emptyList(),
        debts: List<DebtBackupDto> = emptyList(),
        debtPayments: List<DebtPaymentBackupDto> = emptyList(),
        savingsGoals: List<SavingsGoalBackupDto> = emptyList(),
        savingsGoalAllocations: List<SavingsGoalAllocationBackupDto> = emptyList(),
        routineRules: List<RoutineRuleBackupDto> = emptyList(),
        labels: List<LabelBackupDto> = emptyList(),
        transactionLabels: List<TransactionLabelBackupDto> = emptyList(),
    ): PitakaBackupData = PitakaBackupData(
        wallets = listOf(
            WalletBackupDto("wallet_cash", "Cash", "CASH", 0L, false, 0),
        ) + extraWallets,
        categories = listOf(
            CategoryBackupDto("cat_food", "Food", "EXPENSE", "restaurant", false, 0),
        ),
        savingsGoals = savingsGoals,
        savingsGoalAllocations = savingsGoalAllocations,
        billRules = emptyList(),
        billOccurrences = emptyList(),
        people = people,
        debts = debts,
        debtPayments = debtPayments,
        transactions = transactions,
        routineRules = routineRules,
        labels = labels,
        transactionLabels = transactionLabels,
    )

    private fun tx(id: String, walletId: String, amount: Long) = TransactionBackupDto(
        id = id,
        type = "EXPENSE",
        amountCentavos = amount,
        walletId = walletId,
        categoryId = "cat_food",
        transferGroupId = null,
        billOccurrenceId = null,
        debtPaymentId = null,
        note = id,
        occurredAtMillis = 1_700_000_000_000L,
        createdAtMillis = 1_700_000_000_000L,
    )

    private fun defaultPrefs(
        themeMode: String = "SYSTEM",
        noSpendEpochDays: List<Long> = emptyList(),
    ) = SyncedPreferencesDto(
        themeMode = themeMode,
        themePalette = "COBALT",
        showLoggingStreak = true,
        noSpendEpochDays = noSpendEpochDays,
    )
}
