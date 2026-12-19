package com.pitaka.app.domain.model

sealed interface SyncStatus {
    data object SignedOut : SyncStatus

    data object Unavailable : SyncStatus

    data class Idle(
        val lastSyncedAtMillis: Long?,
        val isOnline: Boolean,
    ) : SyncStatus

    data object Syncing : SyncStatus

    data class Pending(
        val isOnline: Boolean,
        val lastSyncedAtMillis: Long?,
    ) : SyncStatus

    data class Synced(
        val lastSyncedAtMillis: Long,
    ) : SyncStatus

    data class NeedsConflictResolution(
        val conflict: SyncConflictSummary,
    ) : SyncStatus

    data class Error(
        val message: String,
        val lastSyncedAtMillis: Long?,
        val isOnline: Boolean,
        val isRetryable: Boolean = true,
    ) : SyncStatus
}

data class SyncConflictSummary(
    val accountEmail: String,
    val localWalletCount: Int,
    val localTransactionCount: Int,
    val remoteWalletCount: Int,
    val remoteTransactionCount: Int,
    val remoteUpdatedAtMillis: Long,
)

enum class SyncConflictResolution {
    MERGE_BOTH,
    USE_CLOUD,
    KEEP_LOCAL,
}
