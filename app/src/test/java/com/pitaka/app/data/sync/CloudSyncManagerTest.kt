package com.pitaka.app.data.sync

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.PitakaApplication
import com.pitaka.app.data.auth.AuthDataSource
import com.pitaka.app.data.backup.PitakaBackupManager
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.StarterDataSeeder
import com.pitaka.app.data.local.entity.CategoryBudgetEntity
import com.pitaka.app.data.local.entity.CategoryEntity
import com.pitaka.app.data.local.entity.EntryTemplateEntity
import com.pitaka.app.data.local.entity.LabelEntity
import com.pitaka.app.data.local.entity.RoutineRuleEntity
import com.pitaka.app.data.local.entity.WalletEntity
import com.pitaka.app.data.preferences.PitakaPreferences
import com.pitaka.app.data.repository.AuthRepository
import com.pitaka.app.data.repository.LabelRepository
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.data.repository.TransactionRepository
import com.pitaka.app.data.repository.WalletRepository
import com.pitaka.app.di.AppContainer
import com.pitaka.app.domain.model.AuthUser
import com.pitaka.app.domain.model.CategoryDirection
import com.pitaka.app.domain.model.HomeLayoutPreferences
import com.pitaka.app.domain.model.PlannedFlowDirection
import com.pitaka.app.domain.model.SyncConflictResolution
import com.pitaka.app.domain.model.SyncStatus
import com.pitaka.app.domain.model.ThemeMode
import com.pitaka.app.domain.model.WalletKind
import org.junit.Assert.assertNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class CloudSyncManagerTest {

    private lateinit var context: Application
    private lateinit var database: PitakaDatabase
    private lateinit var preferences: PitakaPreferences
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var backupManager: PitakaBackupManager
    private lateinit var walletRepository: WalletRepository
    private lateinit var transactionRepository: TransactionRepository
    private lateinit var authDataSource: FakeAuthDataSource
    private lateinit var authRepository: AuthRepository
    private lateinit var remoteDataSource: InMemorySyncRemoteDataSource
    private lateinit var connectivity: StaticConnectivityMonitor
    private lateinit var scheduler: RecordingWorkScheduler
    private lateinit var baseStore: InMemoryBaseSnapshotStore
    private lateinit var managerScope: CoroutineScope
    private lateinit var syncManager: CloudSyncManager

    private var clockMillis: Long = 1_750_000_000_000L

    @Before
    fun setUp() = runTest {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("pitaka_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        File(context.filesDir, "sync").deleteRecursively()

        database = Room.inMemoryDatabaseBuilder(context, PitakaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        preferences = PitakaPreferences(context)
        StarterDataSeeder.seedIfNeeded(database, preferences)

        settingsRepository = SettingsRepository(preferences)
        backupManager = PitakaBackupManager(database)
        walletRepository = WalletRepository(database)
        transactionRepository = TransactionRepository(database)
        authDataSource = FakeAuthDataSource()
        managerScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        authRepository = AuthRepository(
            dataSource = authDataSource,
            settingsRepository = settingsRepository,
            scope = managerScope,
        )
        remoteDataSource = InMemorySyncRemoteDataSource()
        connectivity = StaticConnectivityMonitor(initialOnline = true)
        scheduler = RecordingWorkScheduler()
        baseStore = InMemoryBaseSnapshotStore()

        syncManager = CloudSyncManager(
            database = database,
            backupManager = backupManager,
            preferences = preferences,
            authRepository = authRepository,
            remoteDataSource = remoteDataSource,
            baseSnapshotStore = baseStore,
            connectivityMonitor = connectivity,
            workScheduler = scheduler,
            hasExistingUserData = ::hasUserData,
            appVersion = "0.2.2",
            debounceMillis = 0L,
            foregroundThrottleMillis = 0L,
            nowProvider = { clockMillis },
            scope = managerScope,
        )
    }

    @After
    fun tearDown() {
        syncManager.stop()
        managerScope.cancel()
        database.close()
    }

    @Test
    fun firstSignInToEmptyCloudUploadsRevisionOneAndMarksSynced() = runTest {
        transactionRepository.recordExpense(
            amountCentavos = 15_000L,
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            note = "Jollibee",
            occurredAtMillis = clockMillis,
        )

        authDataSource.setUser(AuthUser("uid_1", "juan@pitaka.ph", "Juan"))
        val outcome = syncManager.syncNow(SyncTrigger.SIGN_IN)

        assertEquals(SyncRunOutcome.SYNCED, outcome)
        assertTrue(syncManager.status.value is SyncStatus.Synced)
        val cloud = remoteDataSource.getStored("uid_1")
        assertNotNull(cloud)
        assertEquals(1L, cloud!!.metadata.revision)
        assertEquals(1, cloud.payload.ledgerData.transactions.size)
        assertEquals("Jollibee", cloud.payload.ledgerData.transactions.single().note)
        assertNotNull(baseStore.saved)
    }

    @Test
    fun freshInstallSilentlyRestoresExistingCloudLedgerAndPreferences() = runTest {
        // Seed remote cloud snapshot from another phone
        val cloudPayload = buildRemotePayloadWithTransaction(
            txId = "remote_tx_1",
            note = "Cloud Rent",
            amount = 500_000L,
            themeMode = ThemeMode.DARK.name,
            displayName = "Maria",
        )
        remoteDataSource.seed("uid_2", revision = 4L, deviceId = "other-phone", payload = cloudPayload)

        // Fresh install has no user data yet
        assertFalse(hasUserData())
        authDataSource.setUser(AuthUser("uid_2", "maria@pitaka.ph", "Maria"))

        val outcome = syncManager.syncNow(SyncTrigger.SIGN_IN)

        assertEquals(SyncRunOutcome.SYNCED, outcome)
        assertTrue(syncManager.status.value is SyncStatus.Synced)
        val txns = database.transactionDao().getAll()
        assertEquals(1, txns.size)
        assertEquals("Cloud Rent", txns.single().note)
        assertEquals(ThemeMode.DARK, preferences.themeMode.value)
        assertEquals("Maria", preferences.profileDisplayName.value)
        assertEquals(4L, preferences.getLastSyncedRevision())
    }

    @Test
    fun unrelatedLocalAndCloudDataPromptsConflictAndSupportsMergeBoth() = runTest {
        // Local user recorded an offline expense before ever signing in
        transactionRepository.recordExpense(
            amountCentavos = 12_000L,
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            note = "Local Merienda",
            occurredAtMillis = clockMillis,
        )
        // Remote account already has its own transaction
        val cloudPayload = buildRemotePayloadWithTransaction(
            txId = "remote_tx_99",
            note = "Cloud Grocery",
            amount = 80_000L,
        )
        remoteDataSource.seed("uid_3", revision = 2L, deviceId = "phone-a", payload = cloudPayload)

        authDataSource.setUser(AuthUser("uid_3", "ana@pitaka.ph", "Ana"))
        val outcome = syncManager.syncNow(SyncTrigger.SIGN_IN)

        assertEquals(SyncRunOutcome.CONFLICT_AWAITING_USER, outcome)
        val status = syncManager.status.value
        assertTrue(status is SyncStatus.NeedsConflictResolution)
        val conflict = (status as SyncStatus.NeedsConflictResolution).conflict
        assertEquals(1, conflict.localTransactionCount)
        assertEquals(1, conflict.remoteTransactionCount)

        // Resolve via MERGE_BOTH
        clockMillis += 5_000L
        val resolveResult = syncManager.resolveConflict(SyncConflictResolution.MERGE_BOTH)
        assertTrue(resolveResult.isSuccess)
        assertTrue(syncManager.status.value is SyncStatus.Synced)

        val localNotes = database.transactionDao().getAll().map { it.note }.toSet()
        assertEquals(setOf("Local Merienda", "Cloud Grocery"), localNotes)
        val updatedCloud = remoteDataSource.getStored("uid_3")!!
        assertEquals(3L, updatedCloud.metadata.revision)
        assertEquals(2, updatedCloud.payload.ledgerData.transactions.size)
    }

    @Test
    fun offlineChangesQueueWorkManagerAndAutoSyncImmediatelyOnReconnect() = runTest {
        authDataSource.setUser(AuthUser("uid_4", "carlo@pitaka.ph", "Carlo"))
        syncManager.start()
        awaitStatus { it is SyncStatus.Synced }
        assertEquals(1L, remoteDataSource.getStored("uid_4")?.metadata?.revision)

        // Go offline and make a local transaction + preference edit
        connectivity.setOnline(false)
        clockMillis += 10_000L
        transactionRepository.recordExpense(
            amountCentavos = 7_500L,
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            note = "Offline Jeepney",
            occurredAtMillis = clockMillis,
        )
        preferences.setProfile("Carlo", "Saving up", 3)

        // Trigger sync attempt while offline -> must remain pending and schedule WorkManager
        val offlineOutcome = syncManager.syncNow(SyncTrigger.LOCAL_CHANGE)
        assertEquals(SyncRunOutcome.OFFLINE, offlineOutcome)
        assertTrue(preferences.hasPendingLocalChanges.value)
        assertTrue(scheduler.pendingEnqueueCount > 0)
        assertEquals(1L, remoteDataSource.getStored("uid_4")?.metadata?.revision)

        // Internet comes back -> ConnectivityMonitor triggers automatic sync!
        clockMillis += 10_000L
        connectivity.setOnline(true)
        awaitStatus {
            it is SyncStatus.Synced && remoteDataSource.getStored("uid_4")?.metadata?.revision == 2L
        }

        val syncedCloud = remoteDataSource.getStored("uid_4")!!
        assertEquals(2L, syncedCloud.metadata.revision)
        assertEquals(1, syncedCloud.payload.ledgerData.transactions.size)
        assertEquals("Offline Jeepney", syncedCloud.payload.ledgerData.transactions.single().note)
        assertEquals("Carlo", syncedCloud.payload.preferences.profileDisplayName)
        assertFalse(preferences.hasPendingLocalChanges.value)
        assertTrue(syncManager.status.value is SyncStatus.Synced)
    }

    @Test
    fun foregroundMetadataListenerAutomaticallyPullsRemoteUpdatesFromOtherDevices() = runTest {
        authDataSource.setUser(AuthUser("uid_7", "sofia@pitaka.ph", "Sofia"))
        syncManager.start()
        syncManager.onAppForegrounded()
        awaitStatus { it is SyncStatus.Synced }
        assertEquals(1L, preferences.getLastSyncedRevision())

        // Another device uploads revision 2 while app is foregrounded
        clockMillis += 5_000L
        val remotePayload = buildRemotePayloadWithTransaction(
            txId = "realtime_tx_1",
            note = "Realtime Grab",
            amount = 18_500L,
        )
        remoteDataSource.seed("uid_7", revision = 2L, deviceId = "other-device", payload = remotePayload)

        awaitStatus {
            it is SyncStatus.Synced && preferences.getLastSyncedRevision() == 2L
        }
        val txns = database.transactionDao().getAll()
        assertEquals(1, txns.size)
        assertEquals("Realtime Grab", txns.single().note)
    }

    private suspend fun awaitStatus(predicate: (SyncStatus) -> Boolean) {
        withContext(Dispatchers.Default) {
            withTimeout(5_000L) {
                syncManager.status.first(predicate)
            }
        }
    }

    @Test
    fun concurrentRemoteAndLocalOfflineEditsAutoThreeWayMergeWithoutPrompt() = runTest {
        authDataSource.setUser(AuthUser("uid_5", "luis@pitaka.ph", "Luis"))
        assertEquals(SyncRunOutcome.SYNCED, syncManager.syncNow(SyncTrigger.SIGN_IN))
        assertEquals(1L, preferences.getLastSyncedRevision())

        // Go offline and add a local wallet + transaction
        connectivity.setOnline(false)
        clockMillis += 10_000L
        walletRepository.createWallet("Maya", WalletKind.EWALLET, openingBalanceCentavos = 10_000L)
        transactionRepository.recordExpense(
            amountCentavos = 5_000L,
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            note = "Phone A Offline",
            occurredAtMillis = clockMillis,
        )

        // Meanwhile Phone B pushed revision 2 to the cloud
        val phoneBPayload = buildRemotePayloadWithTransaction(
            txId = "phone_b_tx",
            note = "Phone B Online",
            amount = 9_000L,
        )
        remoteDataSource.seed("uid_5", revision = 2L, deviceId = "phone-b", payload = phoneBPayload)

        // Phone A reconnects -> 3-way merge runs automatically & pushes revision 3!
        clockMillis += 10_000L
        connectivity.setOnline(true)
        val outcome = syncManager.syncNow(SyncTrigger.NETWORK_RECONNECTED)

        assertEquals(SyncRunOutcome.SYNCED, outcome)
        val notes = database.transactionDao().getAll().map { it.note }.toSet()
        assertEquals(setOf("Phone A Offline", "Phone B Online"), notes)
        assertTrue(database.walletDao().getAll().any { it.name == "Maya" })
        assertEquals(3L, remoteDataSource.getStored("uid_5")!!.metadata.revision)
    }

    @Test
    fun signOutCancelsWorkersAndPreservesLocalLedger() = runTest {
        authDataSource.setUser(AuthUser("uid_6", "paolo@pitaka.ph", "Paolo"))
        syncManager.start()
        transactionRepository.recordExpense(
            amountCentavos = 4_000L,
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            note = "Keep Local",
            occurredAtMillis = clockMillis,
        )
        syncManager.syncNow(SyncTrigger.MANUAL)

        authDataSource.setUser(null)

        assertEquals(SyncStatus.SignedOut, syncManager.status.value)
        assertTrue(scheduler.cancelAllCount > 0)
        assertEquals(1, database.transactionDao().getAll().size)
    }

    @Test
    fun syncedTablesAndCloudUploadPreserveLabelsAndTransactionLabels() = runTest {
        val tables = CloudSyncManager.SYNCED_TABLES.toSet()
        assertTrue("labels" in tables)
        assertTrue("transaction_labels" in tables)

        val labelRepo = LabelRepository(database)
        val label = labelRepo.createLabel("Work", toneIndex = 2, nowMillis = clockMillis)
        val txId = transactionRepository.recordExpense(
            amountCentavos = 12_500L,
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            note = "Team lunch",
            occurredAtMillis = clockMillis,
        )
        labelRepo.setLabelsForTransaction(txId, listOf(label.id))

        authDataSource.setUser(AuthUser("uid_lbl", "labels@pitaka.ph", "Labels"))
        assertEquals(SyncRunOutcome.SYNCED, syncManager.syncNow(SyncTrigger.SIGN_IN))

        val stored = remoteDataSource.getStored("uid_lbl")!!
        assertEquals(1, stored.payload.ledgerData.labels.size)
        assertEquals("Work", stored.payload.ledgerData.labels.single().name)
        assertEquals(1, stored.payload.ledgerData.transactionLabels.size)
        assertEquals(txId, stored.payload.ledgerData.transactionLabels.single().transactionId)
    }

    @Test
    fun signOutClearsBaseSnapshotAndNewEmptyAccountPromptsConflictAndUseCloudStartsFresh() = runTest {
        authDataSource.setUser(AuthUser("uid_a", "account_a@pitaka.ph", "Account A"))
        syncManager.start()
        transactionRepository.recordExpense(
            amountCentavos = 50_000L,
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            note = "Account A Secret Expense",
            occurredAtMillis = clockMillis,
        )
        assertEquals(SyncRunOutcome.SYNCED, syncManager.syncNow(SyncTrigger.MANUAL))
        assertNotNull(baseStore.saved)
        assertEquals("uid_a", preferences.getSyncAccountUid())

        // Account A signs out -> baseSnapshotStore must be cleared
        authDataSource.setUser(null)
        assertEquals(SyncStatus.SignedOut, syncManager.status.value)
        assertNull(baseStore.saved)
        assertEquals(1, database.transactionDao().getAll().size)

        // Brand-new Account B (empty cloud) signs in -> MUST NOT silently upload Account A's ledger!
        authDataSource.setUser(AuthUser("uid_b", "account_b@pitaka.ph", "Account B"))
        awaitStatus { it !is SyncStatus.Syncing && it !is SyncStatus.SignedOut }
        val status = syncManager.status.value
        assertTrue("Expected NeedsConflictResolution, got $status", status is SyncStatus.NeedsConflictResolution)
        val summary = (status as SyncStatus.NeedsConflictResolution).conflict
        assertEquals(1, summary.localTransactionCount)
        assertEquals(0, summary.remoteWalletCount)
        assertEquals(0, summary.remoteTransactionCount)
        assertNull("Account A data must NOT be uploaded into Account B", remoteDataSource.getStored("uid_b"))

        // Choose USE_CLOUD ("Start fresh for this account") -> clears Account A data & seeds starter data
        val result = syncManager.resolveConflict(SyncConflictResolution.USE_CLOUD)
        assertTrue(result.isSuccess)
        assertTrue(syncManager.status.value is SyncStatus.Synced)
        assertEquals(0, database.transactionDao().getAll().size)
        assertEquals(3, database.walletDao().getAll().size)
        assertEquals("uid_b", preferences.getSyncAccountUid())
        val storedB = remoteDataSource.getStored("uid_b")
        assertNotNull(storedB)
        assertEquals(1L, storedB!!.metadata.revision)
        assertEquals(0, storedB.payload.ledgerData.transactions.size)
    }

    @Test
    fun crossAccountEmptyCloudConflictKeepLocalExplicitlyUploadsRevisionOne() = runTest {
        authDataSource.setUser(AuthUser("uid_a2", "a2@pitaka.ph", "A2"))
        transactionRepository.recordExpense(
            amountCentavos = 25_000L,
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            note = "Keep Me For B",
            occurredAtMillis = clockMillis,
        )
        assertEquals(SyncRunOutcome.SYNCED, syncManager.syncNow(SyncTrigger.SIGN_IN))

        authDataSource.setUser(AuthUser("uid_b2", "b2@pitaka.ph", "B2"))
        assertEquals(SyncRunOutcome.CONFLICT_AWAITING_USER, syncManager.syncNow(SyncTrigger.SIGN_IN))
        assertNull(remoteDataSource.getStored("uid_b2"))

        val result = syncManager.resolveConflict(SyncConflictResolution.KEEP_LOCAL)
        assertTrue(result.isSuccess)
        assertTrue(syncManager.status.value is SyncStatus.Synced)
        val storedB2 = remoteDataSource.getStored("uid_b2")!!
        assertEquals(1L, storedB2.metadata.revision)
        assertEquals(listOf("Keep Me For B"), storedB2.payload.ledgerData.transactions.map { it.note })
    }

    @Test
    fun downloadSnapshotRevisionConflictRetriesCleanlyInReconcileAndResolveConflict() = runTest {
        // 1. Reconcile Case 2 (fresh install download) retries SyncRevisionConflictException
        val cloudPayload = buildRemotePayloadWithTransaction(
            txId = "retry_tx_1",
            note = "After Retry",
            amount = 9_900L,
        )
        remoteDataSource.seed("uid_retry", revision = 2L, deviceId = "other", payload = cloudPayload)
        remoteDataSource.remainingDownloadConflicts = 1

        authDataSource.setUser(AuthUser("uid_retry", "retry@pitaka.ph", "Retry"))
        val outcome = syncManager.syncNow(SyncTrigger.SIGN_IN)
        assertEquals(SyncRunOutcome.SYNCED, outcome)
        assertEquals(listOf("After Retry"), database.transactionDao().getAll().map { it.note })

        // 2. resolveConflict retries SyncRevisionConflictException during downloadSnapshot
        transactionRepository.recordExpense(
            amountCentavos = 3_000L,
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            note = "Local Conflict",
            occurredAtMillis = clockMillis,
        )
        val cloudPayloadB = buildRemotePayloadWithTransaction(
            txId = "retry_tx_2",
            note = "Cloud B",
            amount = 4_000L,
        )
        remoteDataSource.seed("uid_retry_b", revision = 3L, deviceId = "other", payload = cloudPayloadB)
        authDataSource.setUser(AuthUser("uid_retry_b", "retryb@pitaka.ph", "Retry B"))
        assertEquals(SyncRunOutcome.CONFLICT_AWAITING_USER, syncManager.syncNow(SyncTrigger.SIGN_IN))

        // Simulate concurrent remote write advancing revision to 4 AND throwing a transient
        // SyncRevisionConflictException during pushSnapshotWithCasRetryLocked's downloadSnapshot
        remoteDataSource.seed("uid_retry_b", revision = 4L, deviceId = "other-2", payload = cloudPayloadB)
        remoteDataSource.remainingDownloadConflicts = 1

        val resolveResult = syncManager.resolveConflict(SyncConflictResolution.MERGE_BOTH)
        assertTrue("Expected conflict resolution retry to succeed, got $resolveResult", resolveResult.isSuccess)
        assertEquals(5L, remoteDataSource.getStored("uid_retry_b")!!.metadata.revision)
    }

    @Test
    fun pullingRemoteSnapshotDoesNotTriggerEchoPendingSync() = runTest {
        authDataSource.setUser(AuthUser("uid_echo", "echo@pitaka.ph", "Echo"))
        syncManager.start()
        awaitStatus { it is SyncStatus.Synced }

        scheduler.pendingEnqueueCount = 0
        clockMillis += 5_000L
        val remotePayload = buildRemotePayloadWithTransaction(
            txId = "echo_tx_1",
            note = "From Other Phone",
            amount = 11_000L,
        )
        remoteDataSource.seed("uid_echo", revision = 2L, deviceId = "other-device", payload = remotePayload)

        val outcome = syncManager.syncNow(SyncTrigger.REMOTE_UPDATE)
        assertEquals(SyncRunOutcome.SYNCED, outcome)

        // Flush any unconsumed Room invalidation triggers right after syncNow returns
        database.invalidationTracker.refreshVersionsSync()

        assertTrue("Status should stay Synced without echo Pending, got ${syncManager.status.value}", syncManager.status.value is SyncStatus.Synced)
        assertFalse("hasPendingLocalChanges should stay false after remote pull", preferences.hasPendingLocalChanges.value)
        assertEquals("No echo sync work should be enqueued", 0, scheduler.pendingEnqueueCount)
    }

    @Test
    fun appContainerHasExistingUserDataDetectsAllUserTablesAndCustomizations() = runTest {
        suspend fun checkWithMutation(mutate: suspend (PitakaDatabase) -> Unit): Boolean {
            context.deleteDatabase(PitakaDatabase.DATABASE_NAME)
            val container = AppContainer(context)
            return try {
                StarterDataSeeder.seedIfNeeded(container.database, preferences = null)
                mutate(container.database)
                container.hasExistingUserData()
            } finally {
                container.database.close()
                context.deleteDatabase(PitakaDatabase.DATABASE_NAME)
            }
        }

        // Fresh starter-seeded DB has no user data
        assertFalse(checkWithMutation { })

        // Routine rule
        assertTrue(
            checkWithMutation { db ->
                db.routineDao().insertRule(
                    RoutineRuleEntity(
                        id = "r1",
                        title = "Fare",
                        direction = PlannedFlowDirection.EXPENSE,
                        defaultAmountCentavos = 1_500L,
                        categoryId = StarterDataSeeder.CAT_EXPENSE_FARE_ID,
                        defaultWalletId = StarterDataSeeder.WALLET_CASH_ID,
                        note = "",
                        daysOfWeekMask = 31,
                        triggerMinuteOfDay = 480,
                        isActive = true,
                        startEpochDay = 20_000L,
                        createdAtMillis = clockMillis,
                    ),
                )
            },
        )

        // Entry template
        assertTrue(
            checkWithMutation { db ->
                db.entryTemplateDao().upsert(
                    EntryTemplateEntity(
                        id = "tpl_1",
                        title = "Coffee",
                        direction = CategoryDirection.EXPENSE,
                        amountCentavos = 15_000L,
                        walletId = StarterDataSeeder.WALLET_CASH_ID,
                        categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
                        note = "",
                        sortOrder = 0,
                        useCount = 0,
                    ),
                )
            },
        )

        // Category budget
        assertTrue(
            checkWithMutation { db ->
                db.categoryBudgetDao().upsert(
                    CategoryBudgetEntity(
                        categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
                        monthlyLimitCentavos = 500_000L,
                        updatedAtMillis = clockMillis,
                    ),
                )
            },
        )

        // Label
        assertTrue(
            checkWithMutation { db ->
                db.labelDao().upsert(
                    LabelEntity(id = "lbl_1", name = "Work", toneIndex = 0, createdAtMillis = clockMillis),
                )
            },
        )

        // Non-system custom category
        assertTrue(
            checkWithMutation { db ->
                db.categoryDao().upsert(
                    CategoryEntity(
                        id = "cat_custom_pets",
                        name = "Pets",
                        direction = CategoryDirection.EXPENSE,
                        iconKey = "pets",
                        isSystem = false,
                        sortOrder = 10,
                    ),
                )
            },
        )

        // Non-starter wallet
        assertTrue(
            checkWithMutation { db ->
                db.walletDao().insert(
                    WalletEntity(
                        id = "wallet_bpi",
                        name = "BPI",
                        kind = WalletKind.BANK,
                        openingBalanceCentavos = 0L,
                        isArchived = false,
                        sortOrder = 3,
                    ),
                )
            },
        )

        // Modified credit-card config on starter wallet
        assertTrue(
            checkWithMutation { db ->
                db.walletDao().updateDetails(
                    walletId = StarterDataSeeder.WALLET_CASH_ID,
                    name = "Cash",
                    kind = WalletKind.CREDIT_CARD,
                    excludeFromTotal = false,
                    creditLimitCentavos = 1_000_000L,
                    statementDayOfMonth = 15,
                    dueDayOfMonth = 5,
                )
            },
        )
    }

    @Test
    fun switchingSignedInUserWhileForegroundedReattachesRemoteObserverToNewUid() = runTest {
        authDataSource.setUser(AuthUser("uid_obs_1", "one@pitaka.ph", "One"))
        syncManager.start()
        syncManager.onAppForegrounded()
        awaitStatus { it is SyncStatus.Synced }
        assertEquals("uid_obs_1", preferences.getSyncAccountUid())

        // Switch directly to a different user without an intermediate SignedOut emission
        authDataSource.setUser(AuthUser("uid_obs_2", "two@pitaka.ph", "Two"))
        awaitStatus { it is SyncStatus.Synced && preferences.getSyncAccountUid() == "uid_obs_2" }

        // Another device pushes revision 2 for uid_obs_2 -> reattached observer must pull it automatically
        clockMillis += 5_000L
        val remotePayload = buildRemotePayloadWithTransaction(
            txId = "obs2_tx",
            note = "User Two Remote Update",
            amount = 22_000L,
        )
        remoteDataSource.seed("uid_obs_2", revision = 2L, deviceId = "other-device-2", payload = remotePayload)

        awaitStatus {
            it is SyncStatus.Synced && preferences.getLastSyncedRevision() == 2L
        }
        assertEquals(listOf("User Two Remote Update"), database.transactionDao().getAll().map { it.note })
    }

    @Test
    fun overallBudgetCapAndHomeLayoutPreferencesSyncAcrossDevicesAndPreserveLegacyNullLayout() = runTest {
        val initialVersion = preferences.syncedPreferencesVersion.value
        val customLayout = HomeLayoutPreferences(
            showUpcomingCard = false,
            showBudgetsCard = true,
            showAlkansyaCard = true,
            showRoutineSuggestions = false,
        )
        preferences.setOverallMonthlyBudgetCapCentavos(1_250_000L)
        preferences.setHomeLayoutPreferences(customLayout)
        assertTrue(preferences.syncedPreferencesVersion.value >= initialVersion + 2L)

        authDataSource.setUser(AuthUser("uid_prefs", "prefs@pitaka.ph", "Prefs"))
        assertEquals(SyncRunOutcome.SYNCED, syncManager.syncNow(SyncTrigger.SIGN_IN))

        val stored = remoteDataSource.getStored("uid_prefs")!!
        assertEquals(1_250_000L, stored.payload.preferences.overallMonthlyBudgetCapCentavos)
        assertEquals(
            SyncedHomeLayoutDto(
                showUpcomingCard = false,
                showBudgetsCard = true,
                showAlkansyaCard = true,
                showRoutineSuggestions = false,
            ),
            stored.payload.preferences.homeLayoutPreferences,
        )

        // Applying a legacy DTO with homeLayoutPreferences = null preserves local layout
        val legacyDto = stored.payload.preferences.copy(
            overallMonthlyBudgetCapCentavos = 900_000L,
            homeLayoutPreferences = null,
        )
        preferences.applySyncedPreferences(legacyDto)
        assertEquals(900_000L, preferences.overallMonthlyBudgetCapCentavos.value)
        assertEquals(customLayout, preferences.homeLayoutPreferences.value)
    }

    @Test
    fun pitakaApplicationAwaitInitializedCompletesAfterStartupSeeding() = runTest {
        val pitakaApp = PitakaApplication()
        val attachBase = android.content.ContextWrapper::class.java.getDeclaredMethod(
            "attachBaseContext",
            Context::class.java,
        )
        attachBase.isAccessible = true
        attachBase.invoke(pitakaApp, context)
        pitakaApp.onCreate()
        withContext(Dispatchers.Default) {
            withTimeout(5_000L) {
                pitakaApp.awaitInitialized()
            }
        }
        pitakaApp.container.cloudSyncManager.stop()
        pitakaApp.container.database.close()
    }

    private suspend fun hasUserData(): Boolean {
        if (database.transactionDao().countAll() > 0) return true
        if (database.walletDao().getAll().any { it.openingBalanceCentavos != 0L }) return true
        if (database.billDao().getAllRules().isNotEmpty()) return true
        if (database.debtDao().getAllPeople().isNotEmpty()) return true
        if (database.savingsGoalDao().getAllGoals().isNotEmpty()) return true
        return false
    }

    private suspend fun buildRemotePayloadWithTransaction(
        txId: String,
        note: String,
        amount: Long,
        themeMode: String = ThemeMode.SYSTEM.name,
        displayName: String = "",
    ): SyncPayload {
        val currentData = backupManager.exportBackupData()
        val withTx = currentData.copy(
            transactions = listOf(
                com.pitaka.app.data.backup.TransactionBackupDto(
                    id = txId,
                    type = "EXPENSE",
                    amountCentavos = amount,
                    walletId = StarterDataSeeder.WALLET_CASH_ID,
                    categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
                    transferGroupId = null,
                    billOccurrenceId = null,
                    debtPaymentId = null,
                    note = note,
                    occurredAtMillis = clockMillis,
                    createdAtMillis = clockMillis,
                ),
            ),
        )
        return SyncPayload(
            exportedAtMillis = clockMillis,
            ledgerData = withTx,
            preferences = preferences.exportSyncedPreferences().copy(
                themeMode = themeMode,
                profileDisplayName = displayName,
            ),
        )
    }
}

private class FakeAuthDataSource : AuthDataSource {
    private val _currentUser = MutableStateFlow<AuthUser?>(null)
    override val currentUser: StateFlow<AuthUser?> = _currentUser.asStateFlow()
    override val isAvailable: Boolean = true

    fun setUser(user: AuthUser?) {
        _currentUser.value = user
    }

    override suspend fun signInWithEmail(email: String, password: String) =
        Result.failure<AuthUser>(UnsupportedOperationException())

    override suspend fun signUpWithEmail(email: String, password: String, displayName: String?) =
        Result.failure<AuthUser>(UnsupportedOperationException())

    override suspend fun signInWithGoogleIdToken(idToken: String) =
        Result.failure<AuthUser>(UnsupportedOperationException())

    override suspend fun sendPasswordResetEmail(email: String) =
        Result.failure<Unit>(UnsupportedOperationException())

    override suspend fun signOut(): Result<Unit> {
        _currentUser.value = null
        return Result.success(Unit)
    }
}

private class InMemoryBaseSnapshotStore : SyncBaseSnapshotStore {
    var saved: SyncPayload? = null
    override suspend fun load(): SyncPayload? = saved
    override suspend fun save(payload: SyncPayload) {
        saved = payload
    }
    override suspend fun clear() {
        saved = null
    }
}

private class RecordingWorkScheduler : CloudSyncWorkScheduler {
    var pendingEnqueueCount = 0
    var periodicEnsureCount = 0
    var cancelPendingCount = 0
    var cancelAllCount = 0

    override fun enqueuePendingSync() {
        pendingEnqueueCount++
    }

    override fun ensurePeriodicSync() {
        periodicEnsureCount++
    }

    override fun cancelPendingSync() {
        cancelPendingCount++
    }

    override fun cancelAll() {
        cancelAllCount++
    }
}

private class InMemorySyncRemoteDataSource : SyncRemoteDataSource {
    override val isAvailable: Boolean = true
    private val store = HashMap<String, RemoteSyncSnapshot>()
    private val metadataFlows = HashMap<String, MutableSharedFlow<RemoteSyncMetadata?>>()
    var remainingDownloadConflicts: Int = 0

    fun getStored(uid: String): RemoteSyncSnapshot? = store[uid]

    fun seed(uid: String, revision: Long, deviceId: String, payload: SyncPayload) {
        val encoded = SyncPayloadCodec.encodeAndChunk(payload)
        val meta = RemoteSyncMetadata(
            formatVersion = payload.formatVersion,
            schemaVersion = payload.ledgerSchemaVersion,
            revision = revision,
            updatedAtMillis = payload.exportedAtMillis,
            deviceId = deviceId,
            contentHash = encoded.contentHash,
            chunkCount = encoded.chunks.size,
            totalByteLength = encoded.totalByteLength,
            walletCount = payload.ledgerData.wallets.size,
            transactionCount = payload.ledgerData.transactions.size,
            appVersion = "0.2.2",
        )
        store[uid] = RemoteSyncSnapshot(meta, payload)
        metadataFlows[uid]?.tryEmit(meta)
    }

    override suspend fun fetchMetadata(uid: String): RemoteSyncMetadata? = store[uid]?.metadata

    override suspend fun downloadSnapshot(uid: String): RemoteSyncSnapshot? {
        if (remainingDownloadConflicts > 0) {
            remainingDownloadConflicts--
            val currentRev = store[uid]?.metadata?.revision ?: 0L
            throw SyncRevisionConflictException(currentRev, currentRev + 1L)
        }
        return store[uid]
    }

    override suspend fun uploadSnapshotCas(
        uid: String,
        expectedBaseRevision: Long,
        snapshot: UploadSyncSnapshot,
    ): Long {
        val existingRev = store[uid]?.metadata?.revision ?: 0L
        if (existingRev != expectedBaseRevision) {
            throw SyncRevisionConflictException(expectedBaseRevision, existingRev)
        }
        val nextRev = expectedBaseRevision + 1L
        val meta = RemoteSyncMetadata(
            formatVersion = snapshot.payload.formatVersion,
            schemaVersion = snapshot.payload.ledgerSchemaVersion,
            revision = nextRev,
            updatedAtMillis = snapshot.payload.exportedAtMillis,
            deviceId = snapshot.deviceId,
            contentHash = snapshot.encoded.contentHash,
            chunkCount = snapshot.encoded.chunks.size,
            totalByteLength = snapshot.encoded.totalByteLength,
            walletCount = snapshot.payload.ledgerData.wallets.size,
            transactionCount = snapshot.payload.ledgerData.transactions.size,
            appVersion = snapshot.appVersion,
        )
        val decoded = SyncPayloadCodec.reassembleAndDecode(snapshot.encoded.chunks, snapshot.encoded.contentHash)
        store[uid] = RemoteSyncSnapshot(meta, decoded)
        metadataFlows[uid]?.tryEmit(meta)
        return nextRev
    }

    override fun observeMetadata(uid: String): Flow<RemoteSyncMetadata?> =
        metadataFlows.getOrPut(uid) { MutableSharedFlow(extraBufferCapacity = 8) }
}
