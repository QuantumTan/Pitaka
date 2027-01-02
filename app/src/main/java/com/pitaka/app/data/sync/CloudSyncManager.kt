package com.pitaka.app.data.sync

import androidx.room.InvalidationTracker
import androidx.room.withTransaction
import com.pitaka.app.BuildConfig
import com.pitaka.app.data.backup.PitakaBackupManager
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.StarterDataSeeder
import com.pitaka.app.data.preferences.PitakaPreferences
import com.pitaka.app.data.repository.AuthRepository
import com.pitaka.app.domain.model.AuthSessionState
import com.pitaka.app.domain.model.AuthUser
import com.pitaka.app.domain.model.SyncConflictResolution
import com.pitaka.app.domain.model.SyncConflictSummary
import com.pitaka.app.domain.model.SyncStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean

enum class SyncTrigger {
    APP_START,
    SIGN_IN,
    LOCAL_CHANGE,
    NETWORK_RECONNECTED,
    FOREGROUND_RESUME,
    REMOTE_UPDATE,
    MANUAL,
    BACKGROUND_WORKER,
    SIGN_OUT_FLUSH,
}

enum class SyncRunOutcome {
    SYNCED,
    NO_OP,
    SIGNED_OUT,
    UNAVAILABLE,
    OFFLINE,
    CONFLICT_AWAITING_USER,
    RETRYABLE_ERROR,
    PERMANENT_ERROR,
}

class CloudSyncManager(
    private val database: PitakaDatabase,
    private val backupManager: PitakaBackupManager,
    private val preferences: PitakaPreferences,
    private val authRepository: AuthRepository,
    private val remoteDataSource: SyncRemoteDataSource,
    private val baseSnapshotStore: SyncBaseSnapshotStore,
    private val connectivityMonitor: ConnectivityMonitor,
    private val workScheduler: CloudSyncWorkScheduler,
    private val hasExistingUserData: suspend () -> Boolean,
    private val onRemoteSnapshotApplied: () -> Unit = {},
    private val appVersion: String = BuildConfig.VERSION_NAME,
    private val debounceMillis: Long = DEFAULT_DEBOUNCE_MILLIS,
    private val foregroundThrottleMillis: Long = DEFAULT_FOREGROUND_THROTTLE_MILLIS,
    private val nowProvider: () -> Long = { System.currentTimeMillis() },
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {
    private val syncMutex = Mutex()
    private val started = AtomicBoolean(false)
    private val isApplyingRemoteSnapshot = AtomicBoolean(false)
    private val isForeground = AtomicBoolean(false)

    @Volatile
    private var lastAttemptedAtMillis: Long = 0L

    @Volatile
    private var pendingConflictUid: String? = null

    @Volatile
    private var pendingConflictRemote: RemoteSyncSnapshot? = null

    @Volatile
    private var pendingConflictAllowsEmptyRemote: Boolean = false

    private var debounceJob: Job? = null
    private var remoteObserverJob: Job? = null
    private var observedUid: String? = null
    private var authCollectorJob: Job? = null
    private var connectivityCollectorJob: Job? = null
    private var prefCollectorJob: Job? = null

    private val _status = MutableStateFlow(computeInitialStatus())
    val status: StateFlow<SyncStatus> = _status.asStateFlow()

    private val invalidationObserver = object : InvalidationTracker.Observer(SYNCED_TABLES) {
        override fun onInvalidated(tables: Set<String>) {
            if (isApplyingRemoteSnapshot.get()) return
            onLocalMutationDetected()
        }
    }

    fun start() {
        if (!started.compareAndSet(false, true)) return

        runCatching {
            database.invalidationTracker.addObserver(invalidationObserver)
        }

        prefCollectorJob = scope.launch {
            preferences.syncedPreferencesVersion
                .drop(1)
                .collect {
                    if (!isApplyingRemoteSnapshot.get()) {
                        onLocalMutationDetected()
                    }
                }
        }

        authCollectorJob = scope.launch {
            var previousUid: String? = null
            authRepository.sessionState.collect { session ->
                when (session) {
                    is AuthSessionState.SignedIn -> {
                        val isNewSession = previousUid != session.user.uid
                        previousUid = session.user.uid
                        if (!remoteDataSource.isAvailable) {
                            _status.value = SyncStatus.Unavailable
                            return@collect
                        }
                        workScheduler.ensurePeriodicSync()
                        if (isForeground.get() && connectivityMonitor.isOnline.value) {
                            attachRemoteObserver(session.user.uid)
                        }
                        if (isNewSession) {
                            val trigger = if (preferences.getSyncAccountUid() == session.user.uid) {
                                SyncTrigger.APP_START
                            } else {
                                SyncTrigger.SIGN_IN
                            }
                            syncNow(trigger)
                        }
                    }

                    AuthSessionState.SignedOut -> {
                        previousUid = null
                        debounceJob?.cancel()
                        debounceJob = null
                        detachRemoteObserver()
                        workScheduler.cancelAll()
                        baseSnapshotStore.clear()
                        clearPendingConflict()
                        _status.value = SyncStatus.SignedOut
                    }
                }
            }
        }

        connectivityCollectorJob = scope.launch {
            var wasOnline = connectivityMonitor.isOnline.value
            connectivityMonitor.isOnline.collect { online ->
                val user = currentSignedInUser()
                if (online && !wasOnline) {
                    if (user != null && remoteDataSource.isAvailable) {
                        if (isForeground.get()) {
                            attachRemoteObserver(user.uid)
                        }
                        syncNow(SyncTrigger.NETWORK_RECONNECTED)
                    }
                } else if (!online && wasOnline) {
                    detachRemoteObserver()
                    if (user != null && remoteDataSource.isAvailable) {
                        if (_status.value !is SyncStatus.NeedsConflictResolution) {
                            _status.value = if (preferences.hasPendingLocalChanges.value) {
                                SyncStatus.Pending(
                                    isOnline = false,
                                    lastSyncedAtMillis = preferences.lastSyncedAtMillis.value,
                                )
                            } else {
                                SyncStatus.Idle(
                                    lastSyncedAtMillis = preferences.lastSyncedAtMillis.value,
                                    isOnline = false,
                                )
                            }
                        }
                    }
                }
                wasOnline = online
            }
        }
    }

    fun stop() {
        if (!started.compareAndSet(true, false)) return
        debounceJob?.cancel()
        detachRemoteObserver()
        authCollectorJob?.cancel()
        connectivityCollectorJob?.cancel()
        prefCollectorJob?.cancel()
        runCatching {
            database.invalidationTracker.removeObserver(invalidationObserver)
        }
    }

    fun onAppForegrounded() {
        isForeground.set(true)
        val user = currentSignedInUser() ?: return
        if (!remoteDataSource.isAvailable) return
        if (connectivityMonitor.isOnline.value) {
            attachRemoteObserver(user.uid)
            val now = nowProvider()
            val shouldSync = preferences.hasPendingLocalChanges.value ||
                _status.value is SyncStatus.Error ||
                (now - lastAttemptedAtMillis) >= foregroundThrottleMillis
            if (shouldSync && _status.value !is SyncStatus.NeedsConflictResolution) {
                scope.launch {
                    syncNow(SyncTrigger.FOREGROUND_RESUME)
                }
            }
        }
    }

    fun onAppBackgrounded() {
        isForeground.set(false)
        detachRemoteObserver()
        val user = currentSignedInUser()
        if (user != null && remoteDataSource.isAvailable && preferences.hasPendingLocalChanges.value) {
            workScheduler.enqueuePendingSync()
        }
    }

    suspend fun flushBeforeSignOut(timeoutMillis: Long = SIGN_OUT_FLUSH_TIMEOUT_MILLIS) {
        val user = currentSignedInUser() ?: return
        if (!remoteDataSource.isAvailable || !connectivityMonitor.isOnline.value) return
        if (!preferences.hasPendingLocalChanges.value) return
        if (_status.value is SyncStatus.NeedsConflictResolution) return
        withTimeoutOrNull(timeoutMillis) {
            syncNow(SyncTrigger.SIGN_OUT_FLUSH)
        }
    }

    suspend fun syncNow(trigger: SyncTrigger = SyncTrigger.MANUAL): SyncRunOutcome {
        val user = currentSignedInUser() ?: run {
            _status.value = SyncStatus.SignedOut
            return SyncRunOutcome.SIGNED_OUT
        }
        if (!remoteDataSource.isAvailable) {
            _status.value = SyncStatus.Unavailable
            return SyncRunOutcome.UNAVAILABLE
        }
        if (!connectivityMonitor.isOnline.value) {
            if (_status.value !is SyncStatus.NeedsConflictResolution) {
                _status.value = if (preferences.hasPendingLocalChanges.value) {
                    SyncStatus.Pending(
                        isOnline = false,
                        lastSyncedAtMillis = preferences.lastSyncedAtMillis.value,
                    )
                } else {
                    SyncStatus.Idle(
                        lastSyncedAtMillis = preferences.lastSyncedAtMillis.value,
                        isOnline = false,
                    )
                }
            }
            if (preferences.hasPendingLocalChanges.value) {
                workScheduler.enqueuePendingSync()
            }
            return SyncRunOutcome.OFFLINE
        }

        return syncMutex.withLock {
            // Re-check auth after acquiring lock
            val lockedUser = currentSignedInUser() ?: run {
                _status.value = SyncStatus.SignedOut
                return@withLock SyncRunOutcome.SIGNED_OUT
            }
            if (pendingConflictUid == lockedUser.uid && _status.value is SyncStatus.NeedsConflictResolution) {
                if (trigger != SyncTrigger.MANUAL) {
                    return@withLock SyncRunOutcome.CONFLICT_AWAITING_USER
                }
            }

            debounceJob?.cancel()
            debounceJob = null
            lastAttemptedAtMillis = nowProvider()
            _status.value = SyncStatus.Syncing

            try {
                reconcileLocked(lockedUser)
            } catch (e: CancellationException) {
                throw e
            } catch (e: SyncRemoteException) {
                val onlineNow = connectivityMonitor.isOnline.value
                if (e.isRetryable && preferences.hasPendingLocalChanges.value) {
                    workScheduler.enqueuePendingSync()
                }
                _status.value = if (!onlineNow && preferences.hasPendingLocalChanges.value) {
                    SyncStatus.Pending(
                        isOnline = false,
                        lastSyncedAtMillis = preferences.lastSyncedAtMillis.value,
                    )
                } else {
                    SyncStatus.Error(
                        message = e.message ?: "Cloud sync paused. Will retry automatically.",
                        lastSyncedAtMillis = preferences.lastSyncedAtMillis.value,
                        isOnline = onlineNow,
                        isRetryable = e.isRetryable,
                    )
                }
                if (e.isRetryable) SyncRunOutcome.RETRYABLE_ERROR else SyncRunOutcome.PERMANENT_ERROR
            } catch (e: Throwable) {
                val onlineNow = connectivityMonitor.isOnline.value
                if (preferences.hasPendingLocalChanges.value) {
                    workScheduler.enqueuePendingSync()
                }
                _status.value = SyncStatus.Error(
                    message = e.message?.takeIf { it.isNotBlank() }
                        ?: "Could not sync right now. Will retry automatically.",
                    lastSyncedAtMillis = preferences.lastSyncedAtMillis.value,
                    isOnline = onlineNow,
                    isRetryable = true,
                )
                SyncRunOutcome.RETRYABLE_ERROR
            }
        }
    }

    suspend fun resolveConflict(resolution: SyncConflictResolution): Result<Unit> {
        val user = currentSignedInUser()
            ?: return Result.failure(IllegalStateException("Sign in to resolve sync conflict."))
        if (!remoteDataSource.isAvailable) {
            return Result.failure(IllegalStateException("Cloud sync is not available in this build."))
        }
        if (!connectivityMonitor.isOnline.value) {
            return Result.failure(IllegalStateException("Connect to the internet to resolve sync conflict."))
        }

        return syncMutex.withLock {
            runCatching {
                _status.value = SyncStatus.Syncing
                val allowEmptyRemote = pendingConflictUid == user.uid && pendingConflictAllowsEmptyRemote
                val remote = pendingConflictRemote?.takeIf { pendingConflictUid == user.uid }
                    ?: downloadSnapshotWithConflictRetry(user.uid)
                if (remote == null && !allowEmptyRemote) {
                    throw IllegalStateException("Cloud snapshot is no longer available. Please retry sync.")
                }
                val localPayload = exportCurrentLocalPayload()

                when (resolution) {
                    SyncConflictResolution.USE_CLOUD -> {
                        if (remote != null) {
                            applyRemotePayloadLocked(
                                uid = user.uid,
                                remote = remote,
                            )
                        } else {
                            resetLocalToFreshStarterDataWithoutEcho()
                            val freshPayload = exportCurrentLocalPayload()
                            val committed = pushSnapshotWithCasRetryLocked(
                                uid = user.uid,
                                expectedBaseRevision = 0L,
                                payload = freshPayload,
                                baseForRetry = null,
                                preferReplaceOnRetry = false,
                            )
                            if (committed.second != freshPayload) {
                                applyLocalOnlyWithoutEcho(committed.second)
                            }
                            onRemoteSnapshotApplied()
                        }
                    }

                    SyncConflictResolution.KEEP_LOCAL -> {
                        pushSnapshotWithCasRetryLocked(
                            uid = user.uid,
                            expectedBaseRevision = remote?.metadata?.revision ?: 0L,
                            payload = localPayload,
                            baseForRetry = null,
                            preferReplaceOnRetry = true,
                        )
                    }

                    SyncConflictResolution.MERGE_BOTH -> {
                        if (remote == null) {
                            pushSnapshotWithCasRetryLocked(
                                uid = user.uid,
                                expectedBaseRevision = 0L,
                                payload = localPayload,
                                baseForRetry = null,
                                preferReplaceOnRetry = false,
                            )
                        } else {
                            val merged = LedgerSnapshotMerger.mergeTwoWay(
                                local = localPayload,
                                remote = remote.payload,
                                mergedAtMillis = nowProvider(),
                            )
                            // Validate before touching local DB or cloud
                            backupManager.validateBackupData(merged.ledgerData)
                            applyMergedAndPushLocked(
                                uid = user.uid,
                                expectedBaseRevision = remote.metadata.revision,
                                mergedPayload = merged,
                                baseForRetry = remote.payload,
                            )
                        }
                    }
                }
                clearPendingConflict()
                workScheduler.cancelPendingSync()
                val syncedAt = preferences.lastSyncedAtMillis.value ?: nowProvider()
                _status.value = SyncStatus.Synced(syncedAt)
            }.onFailure { error ->
                if (error is CancellationException) throw error
                _status.value = SyncStatus.Error(
                    message = error.message?.takeIf { it.isNotBlank() }
                        ?: "Could not resolve sync conflict. Please try again.",
                    lastSyncedAtMillis = preferences.lastSyncedAtMillis.value,
                    isOnline = connectivityMonitor.isOnline.value,
                    isRetryable = true,
                )
            }
        }
    }

    private suspend fun reconcileLocked(user: AuthUser): SyncRunOutcome {
        val uid = user.uid
        for (attempt in 1..MAX_CAS_ATTEMPTS) {
            val localPayload = exportCurrentLocalPayload()
            val localHash = SyncPayloadCodec.computeContentHash(localPayload)
            val remoteMeta = remoteDataSource.fetchMetadata(uid)

            // Case 1: Remote has no snapshot yet -> guard cross-account switch, else push local as revision 1
            if (remoteMeta == null) {
                val lastSyncedUid = preferences.getSyncAccountUid()
                if (lastSyncedUid != null && lastSyncedUid != uid && hasExistingUserData()) {
                    pendingConflictUid = uid
                    pendingConflictRemote = null
                    pendingConflictAllowsEmptyRemote = true
                    _status.value = SyncStatus.NeedsConflictResolution(
                        SyncConflictSummary(
                            accountEmail = user.email.ifBlank { user.displayName ?: "your account" },
                            localWalletCount = localPayload.ledgerData.wallets.size,
                            localTransactionCount = localPayload.ledgerData.transactions.size,
                            remoteWalletCount = 0,
                            remoteTransactionCount = 0,
                            remoteUpdatedAtMillis = 0L,
                        ),
                    )
                    return SyncRunOutcome.CONFLICT_AWAITING_USER
                }
                val uploaded = tryUploadCas(
                    uid = uid,
                    expectedBaseRevision = 0L,
                    payload = localPayload,
                )
                if (uploaded != null) {
                    finishSyncSuccess(uid = uid, revision = uploaded, payload = localPayload, contentHash = localHash)
                    return SyncRunOutcome.SYNCED
                }
                // CAS conflict (another device just uploaded rev 1) -> retry loop
                continue
            }

            val lastSyncedUid = preferences.getSyncAccountUid()
            val lastSyncedRev = preferences.getLastSyncedRevision()
            val lastSyncedHash = preferences.getLastSyncedContentHash()
            val isSameAccount = lastSyncedUid == uid && lastSyncedRev > 0L

            if (!isSameAccount) {
                // First time this install syncs with this UID
                if (localHash.equals(remoteMeta.contentHash, ignoreCase = true)) {
                    // Content is already identical -> adopt remote silently
                    finishSyncSuccess(
                        uid = uid,
                        revision = remoteMeta.revision,
                        payload = localPayload,
                        contentHash = localHash,
                    )
                    return SyncRunOutcome.SYNCED
                }

                val localHasData = hasExistingUserData()
                val remoteSnapshot = try {
                    remoteDataSource.downloadSnapshot(uid)
                } catch (_: SyncRevisionConflictException) {
                    continue
                } ?: continue // Remote disappeared; retry loop

                if (!localHasData) {
                    // Case 2: Fresh install / untouched starter data -> auto-restore silently
                    applyRemotePayloadLocked(uid = uid, remote = remoteSnapshot)
                    workScheduler.cancelPendingSync()
                    val syncedAt = preferences.lastSyncedAtMillis.value ?: nowProvider()
                    _status.value = SyncStatus.Synced(syncedAt)
                    return SyncRunOutcome.SYNCED
                }

                // Case 3: Both local phone and cloud have unrelated data -> ask user
                pendingConflictUid = uid
                pendingConflictRemote = remoteSnapshot
                pendingConflictAllowsEmptyRemote = false
                _status.value = SyncStatus.NeedsConflictResolution(
                    SyncConflictSummary(
                        accountEmail = user.email.ifBlank { user.displayName ?: "your account" },
                        localWalletCount = localPayload.ledgerData.wallets.size,
                        localTransactionCount = localPayload.ledgerData.transactions.size,
                        remoteWalletCount = remoteSnapshot.payload.ledgerData.wallets.size,
                        remoteTransactionCount = remoteSnapshot.payload.ledgerData.transactions.size,
                        remoteUpdatedAtMillis = remoteSnapshot.metadata.updatedAtMillis,
                    ),
                )
                return SyncRunOutcome.CONFLICT_AWAITING_USER
            }

            // Same account with shared sync history
            val localChanged = lastSyncedHash == null || !localHash.equals(lastSyncedHash, ignoreCase = true)

            if (remoteMeta.revision <= lastSyncedRev) {
                // Case 4: Remote has NOT moved ahead
                if (!localChanged) {
                    preferences.setHasPendingLocalChanges(false)
                    workScheduler.cancelPendingSync()
                    val syncedAt = preferences.lastSyncedAtMillis.value ?: nowProvider()
                    _status.value = SyncStatus.Synced(syncedAt)
                    return SyncRunOutcome.NO_OP
                }

                val uploaded = tryUploadCas(
                    uid = uid,
                    expectedBaseRevision = remoteMeta.revision,
                    payload = localPayload,
                )
                if (uploaded != null) {
                    finishSyncSuccess(uid = uid, revision = uploaded, payload = localPayload, contentHash = localHash)
                    return SyncRunOutcome.SYNCED
                }
                continue
            }

            // Remote revision is newer than lastSyncedRev
            if (localHash.equals(remoteMeta.contentHash, ignoreCase = true)) {
                finishSyncSuccess(
                    uid = uid,
                    revision = remoteMeta.revision,
                    payload = localPayload,
                    contentHash = localHash,
                )
                return SyncRunOutcome.SYNCED
            }

            val remoteSnapshot = try {
                remoteDataSource.downloadSnapshot(uid)
            } catch (_: SyncRevisionConflictException) {
                continue
            } ?: continue

            if (!localChanged) {
                // Case 5: Only remote changed -> pull & apply silently
                applyRemotePayloadLocked(uid = uid, remote = remoteSnapshot)
                workScheduler.cancelPendingSync()
                val syncedAt = preferences.lastSyncedAtMillis.value ?: nowProvider()
                _status.value = SyncStatus.Synced(syncedAt)
                return SyncRunOutcome.SYNCED
            }

            // Case 6: Both local and remote changed concurrently -> 3-way merge!
            val baseSnapshot = baseSnapshotStore.load()
            val merged = if (baseSnapshot != null) {
                LedgerSnapshotMerger.mergeThreeWay(
                    base = baseSnapshot,
                    local = localPayload,
                    remote = remoteSnapshot.payload,
                    mergedAtMillis = nowProvider(),
                )
            } else {
                LedgerSnapshotMerger.mergeTwoWay(
                    local = localPayload,
                    remote = remoteSnapshot.payload,
                    mergedAtMillis = nowProvider(),
                )
            }

            val validationResult = runCatching { backupManager.validateBackupData(merged.ledgerData) }
            if (validationResult.isFailure) {
                // Defensive fallback: never corrupt local DB; let user decide
                pendingConflictUid = uid
                pendingConflictRemote = remoteSnapshot
                pendingConflictAllowsEmptyRemote = false
                _status.value = SyncStatus.NeedsConflictResolution(
                    SyncConflictSummary(
                        accountEmail = user.email.ifBlank { user.displayName ?: "your account" },
                        localWalletCount = localPayload.ledgerData.wallets.size,
                        localTransactionCount = localPayload.ledgerData.transactions.size,
                        remoteWalletCount = remoteSnapshot.payload.ledgerData.wallets.size,
                        remoteTransactionCount = remoteSnapshot.payload.ledgerData.transactions.size,
                        remoteUpdatedAtMillis = remoteSnapshot.metadata.updatedAtMillis,
                    ),
                )
                return SyncRunOutcome.CONFLICT_AWAITING_USER
            }

            val mergedHash = SyncPayloadCodec.computeContentHash(merged)
            val uploaded = tryUploadCas(
                uid = uid,
                expectedBaseRevision = remoteSnapshot.metadata.revision,
                payload = merged,
            )
            if (uploaded != null) {
                applyLocalOnlyWithoutEcho(merged)
                finishSyncSuccess(uid = uid, revision = uploaded, payload = merged, contentHash = mergedHash)
                onRemoteSnapshotApplied()
                return SyncRunOutcome.SYNCED
            }
            // Another device raced during our CAS; retry loop with fresh remote
        }

        throw SyncRemoteException(
            message = "Cloud data changed repeatedly on another device. Will retry shortly.",
            isRetryable = true,
        )
    }

    private suspend fun applyMergedAndPushLocked(
        uid: String,
        expectedBaseRevision: Long,
        mergedPayload: SyncPayload,
        baseForRetry: SyncPayload?,
    ) {
        val committedRev = pushSnapshotWithCasRetryLocked(
            uid = uid,
            expectedBaseRevision = expectedBaseRevision,
            payload = mergedPayload,
            baseForRetry = baseForRetry,
            preferReplaceOnRetry = false,
        )
        applyLocalOnlyWithoutEcho(committedRev.second)
        val hash = SyncPayloadCodec.computeContentHash(committedRev.second)
        finishSyncSuccess(uid = uid, revision = committedRev.first, payload = committedRev.second, contentHash = hash)
        onRemoteSnapshotApplied()
    }

    private suspend fun pushSnapshotWithCasRetryLocked(
        uid: String,
        expectedBaseRevision: Long,
        payload: SyncPayload,
        baseForRetry: SyncPayload?,
        preferReplaceOnRetry: Boolean,
    ): Pair<Long, SyncPayload> {
        var currentExpected = expectedBaseRevision
        var currentPayload = payload
        for (attempt in 1..MAX_CAS_ATTEMPTS) {
            val committed = tryUploadCas(uid, currentExpected, currentPayload)
            if (committed != null) {
                val hash = SyncPayloadCodec.computeContentHash(currentPayload)
                finishSyncSuccess(uid = uid, revision = committed, payload = currentPayload, contentHash = hash)
                return committed to currentPayload
            }
            val latestRemote = try {
                downloadSnapshotWithConflictRetry(uid)
            } catch (_: SyncRevisionConflictException) {
                continue
            }
            if (latestRemote == null) {
                currentExpected = 0L
            } else {
                currentExpected = latestRemote.metadata.revision
                if (!preferReplaceOnRetry) {
                    currentPayload = if (baseForRetry != null) {
                        LedgerSnapshotMerger.mergeThreeWay(
                            base = baseForRetry,
                            local = currentPayload,
                            remote = latestRemote.payload,
                            mergedAtMillis = nowProvider(),
                        )
                    } else {
                        LedgerSnapshotMerger.mergeTwoWay(
                            local = currentPayload,
                            remote = latestRemote.payload,
                            mergedAtMillis = nowProvider(),
                        )
                    }
                    backupManager.validateBackupData(currentPayload.ledgerData)
                }
            }
        }
        throw SyncRemoteException(
            message = "Could not complete cloud update due to concurrent changes. Please retry.",
            isRetryable = true,
        )
    }

    private suspend fun downloadSnapshotWithConflictRetry(uid: String): RemoteSyncSnapshot? {
        var lastConflict: SyncRevisionConflictException? = null
        for (attempt in 1..MAX_CAS_ATTEMPTS) {
            try {
                return remoteDataSource.downloadSnapshot(uid)
            } catch (e: SyncRevisionConflictException) {
                lastConflict = e
            }
        }
        throw lastConflict ?: SyncRemoteException(
            message = "Cloud data changed repeatedly on another device. Please retry.",
            isRetryable = true,
        )
    }

    private suspend fun tryUploadCas(
        uid: String,
        expectedBaseRevision: Long,
        payload: SyncPayload,
    ): Long? {
        val encoded = SyncPayloadCodec.encodeAndChunk(payload)
        return try {
            remoteDataSource.uploadSnapshotCas(
                uid = uid,
                expectedBaseRevision = expectedBaseRevision,
                snapshot = UploadSyncSnapshot(
                    payload = payload,
                    encoded = encoded,
                    deviceId = preferences.syncDeviceId,
                    appVersion = appVersion,
                ),
            )
        } catch (_: SyncRevisionConflictException) {
            null
        }
    }

    private suspend fun applyRemotePayloadLocked(
        uid: String,
        remote: RemoteSyncSnapshot,
    ) {
        applyLocalOnlyWithoutEcho(remote.payload)
        val hash = SyncPayloadCodec.computeContentHash(remote.payload)
        baseSnapshotStore.save(remote.payload)
        preferences.markStarterDataSeeded()
        preferences.recordSyncCompleted(
            accountUid = uid,
            revision = remote.metadata.revision,
            contentHash = hash,
            syncedAtMillis = nowProvider(),
        )
        onRemoteSnapshotApplied()
    }

    private suspend fun applyLocalOnlyWithoutEcho(payload: SyncPayload) {
        isApplyingRemoteSnapshot.set(true)
        try {
            backupManager.restoreFromBackupData(payload.ledgerData)
            preferences.applySyncedPreferences(payload.preferences)
            runCatching { database.invalidationTracker.refreshVersionsSync() }
        } finally {
            isApplyingRemoteSnapshot.set(false)
        }
    }

    private suspend fun resetLocalToFreshStarterDataWithoutEcho() {
        isApplyingRemoteSnapshot.set(true)
        try {
            database.withTransaction {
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
            }
            StarterDataSeeder.seedIfNeeded(database, preferences = null)
            preferences.markStarterDataSeeded()
            preferences.applySyncedPreferences(
                SyncedPreferencesDto(
                    themeMode = preferences.themeMode.value.name,
                    themePalette = preferences.themePalette.value.name,
                    showLoggingStreak = true,
                    overallMonthlyBudgetCapCentavos = null,
                    homeLayoutPreferences = SyncedHomeLayoutDto(),
                ),
            )
            runCatching { database.invalidationTracker.refreshVersionsSync() }
        } finally {
            isApplyingRemoteSnapshot.set(false)
        }
    }

    private suspend fun finishSyncSuccess(
        uid: String,
        revision: Long,
        payload: SyncPayload,
        contentHash: String,
    ) {
        val syncedAt = nowProvider()
        baseSnapshotStore.save(payload)
        preferences.recordSyncCompleted(
            accountUid = uid,
            revision = revision,
            contentHash = contentHash,
            syncedAtMillis = syncedAt,
        )
        workScheduler.cancelPendingSync()
        _status.value = SyncStatus.Synced(syncedAt)
    }

    private suspend fun exportCurrentLocalPayload(): SyncPayload {
        val ledgerData = backupManager.exportBackupData()
        val prefs = preferences.exportSyncedPreferences()
        return SyncPayload(
            formatVersion = SyncPayload.CURRENT_FORMAT_VERSION,
            ledgerSchemaVersion = PitakaBackupManager.CURRENT_SCHEMA_VERSION,
            exportedAtMillis = nowProvider(),
            ledgerData = SyncPayloadCodec.canonicalizeLedgerData(ledgerData),
            preferences = SyncPayloadCodec.canonicalizePreferences(prefs),
        )
    }

    private fun onLocalMutationDetected() {
        val user = currentSignedInUser() ?: return
        if (!remoteDataSource.isAvailable) return

        preferences.setHasPendingLocalChanges(true)
        workScheduler.enqueuePendingSync()

        if (_status.value is SyncStatus.NeedsConflictResolution) return

        val online = connectivityMonitor.isOnline.value
        _status.value = SyncStatus.Pending(
            isOnline = online,
            lastSyncedAtMillis = preferences.lastSyncedAtMillis.value,
        )

        if (!online) return

        debounceJob?.cancel()
        debounceJob = scope.launch {
            if (debounceMillis > 0L) {
                delay(debounceMillis)
            }
            if (currentSignedInUser()?.uid == user.uid && connectivityMonitor.isOnline.value) {
                syncNow(SyncTrigger.LOCAL_CHANGE)
            }
        }
    }

    private fun attachRemoteObserver(uid: String) {
        if (remoteObserverJob?.isActive == true && observedUid == uid) return
        detachRemoteObserver()
        observedUid = uid
        remoteObserverJob = scope.launch {
            remoteDataSource.observeMetadata(uid).collect { meta ->
                if (meta == null) return@collect
                if (meta.deviceId == preferences.syncDeviceId) return@collect
                val localRev = preferences.getLastSyncedRevision()
                val sameAccount = preferences.getSyncAccountUid() == uid
                if (!sameAccount || meta.revision > localRev) {
                    syncNow(SyncTrigger.REMOTE_UPDATE)
                }
            }
        }
    }

    private fun detachRemoteObserver() {
        remoteObserverJob?.cancel()
        remoteObserverJob = null
        observedUid = null
    }

    private fun clearPendingConflict() {
        pendingConflictUid = null
        pendingConflictRemote = null
        pendingConflictAllowsEmptyRemote = false
    }

    private fun currentSignedInUser(): AuthUser? =
        (authRepository.sessionState.value as? AuthSessionState.SignedIn)?.user

    private fun computeInitialStatus(): SyncStatus {
        val user = currentSignedInUser() ?: return SyncStatus.SignedOut
        if (!remoteDataSource.isAvailable) return SyncStatus.Unavailable
        val online = connectivityMonitor.isOnline.value
        val lastSynced = preferences.lastSyncedAtMillis.value
        return when {
            preferences.hasPendingLocalChanges.value -> SyncStatus.Pending(
                isOnline = online,
                lastSyncedAtMillis = lastSynced,
            )
            lastSynced != null && preferences.getSyncAccountUid() == user.uid -> SyncStatus.Synced(lastSynced)
            else -> SyncStatus.Idle(lastSyncedAtMillis = lastSynced, isOnline = online)
        }
    }

    companion object {
        private const val MAX_CAS_ATTEMPTS = 3
        private const val DEFAULT_DEBOUNCE_MILLIS = 2_500L
        private const val DEFAULT_FOREGROUND_THROTTLE_MILLIS = 15_000L
        private const val SIGN_OUT_FLUSH_TIMEOUT_MILLIS = 4_000L

        val SYNCED_TABLES: Array<String> = arrayOf(
            "wallets",
            "categories",
            "savings_goals",
            "savings_goal_allocations",
            "bill_rules",
            "bill_occurrences",
            "people",
            "debts",
            "debt_payments",
            "transactions",
            "entry_templates",
            "category_budgets",
            "routine_rules",
            "routine_occurrences",
            "labels",
            "transaction_labels",
            "challenges",
            "challenge_rules",
            "challenge_slips",
        )
    }
}
