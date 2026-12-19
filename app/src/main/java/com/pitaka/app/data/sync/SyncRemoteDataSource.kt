package com.pitaka.app.data.sync

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

data class RemoteSyncMetadata(
    val formatVersion: Int,
    val schemaVersion: Int,
    val revision: Long,
    val updatedAtMillis: Long,
    val deviceId: String,
    val contentHash: String,
    val chunkCount: Int,
    val totalByteLength: Int,
    val walletCount: Int,
    val transactionCount: Int,
    val appVersion: String,
)

data class RemoteSyncSnapshot(
    val metadata: RemoteSyncMetadata,
    val payload: SyncPayload,
)

data class UploadSyncSnapshot(
    val payload: SyncPayload,
    val encoded: EncodedSyncPayload,
    val deviceId: String,
    val appVersion: String,
)

open class SyncRemoteException(
    message: String,
    val isRetryable: Boolean,
    cause: Throwable? = null,
) : Exception(message, cause)

class SyncRevisionConflictException(
    val expectedRevision: Long,
    val actualRevision: Long,
) : SyncRemoteException(
    message = "Cloud data was updated by another device (expected rev $expectedRevision, found $actualRevision)",
    isRetryable = true,
)

interface SyncRemoteDataSource {
    val isAvailable: Boolean

    suspend fun fetchMetadata(uid: String): RemoteSyncMetadata?

    suspend fun downloadSnapshot(uid: String): RemoteSyncSnapshot?

    /**
     * Atomically verifies `remote.revision == expectedBaseRevision` and uploads all chunks +
     * updated metadata as `expectedBaseRevision + 1`. Returns the newly committed revision.
     * Throws [SyncRevisionConflictException] if the remote revision has advanced.
     */
    suspend fun uploadSnapshotCas(
        uid: String,
        expectedBaseRevision: Long,
        snapshot: UploadSyncSnapshot,
    ): Long

    /**
     * Observes lightweight changes to the user's sync metadata document while in the foreground.
     */
    fun observeMetadata(uid: String): Flow<RemoteSyncMetadata?>
}

class NoOpSyncRemoteDataSource(
    override val isAvailable: Boolean = false,
) : SyncRemoteDataSource {
    override suspend fun fetchMetadata(uid: String): RemoteSyncMetadata? = null

    override suspend fun downloadSnapshot(uid: String): RemoteSyncSnapshot? = null

    override suspend fun uploadSnapshotCas(
        uid: String,
        expectedBaseRevision: Long,
        snapshot: UploadSyncSnapshot,
    ): Long {
        throw SyncRemoteException(
            message = "Cloud sync is not configured in this build.",
            isRetryable = false,
        )
    }

    override fun observeMetadata(uid: String): Flow<RemoteSyncMetadata?> = emptyFlow()
}
