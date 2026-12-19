package com.pitaka.app.data.sync

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.tasks.await

class FirestoreSyncRemoteDataSource(
    context: Context,
) : SyncRemoteDataSource {
    private val appContext = context.applicationContext

    private val firestore: FirebaseFirestore? = runCatching {
        val hasApp = FirebaseApp.getApps(appContext).isNotEmpty() ||
            FirebaseApp.initializeApp(appContext) != null
        if (hasApp) FirebaseFirestore.getInstance() else null
    }.getOrNull()

    override val isAvailable: Boolean
        get() = firestore != null

    override suspend fun fetchMetadata(uid: String): RemoteSyncMetadata? {
        val db = firestore ?: throw unavailableError()
        return try {
            val snap = ledgerDoc(db, uid).get(Source.SERVER).await()
            if (!snap.exists()) null else snap.toMetadata()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            throw mapFirestoreError(e)
        }
    }

    override suspend fun downloadSnapshot(uid: String): RemoteSyncSnapshot? {
        val db = firestore ?: throw unavailableError()
        return try {
            val metaSnap = ledgerDoc(db, uid).get(Source.SERVER).await()
            if (!metaSnap.exists()) return null
            val meta = metaSnap.toMetadata()

            val chunksSnap = chunksCollection(db, uid).get(Source.SERVER).await()
            val chunkMap = HashMap<Int, Pair<Long, String>>()
            for (doc in chunksSnap.documents) {
                val idx = (doc.getLong(FIELD_INDEX) ?: doc.id.toLongOrNull())?.toInt() ?: continue
                val rev = doc.getLong(FIELD_REVISION) ?: -1L
                val data = doc.getString(FIELD_DATA) ?: continue
                chunkMap[idx] = rev to data
            }

            if (meta.chunkCount <= 0 || meta.chunkCount > SyncPayloadCodec.MAX_CHUNKS) {
                throw SyncRemoteException("Cloud snapshot metadata is invalid.", isRetryable = false)
            }

            val orderedChunks = ArrayList<String>(meta.chunkCount)
            for (index in 0 until meta.chunkCount) {
                val entry = chunkMap[index]
                    ?: throw SyncRemoteException(
                        "Cloud snapshot is incomplete (missing chunk $index). Retrying shortly.",
                        isRetryable = true,
                    )
                if (entry.first != meta.revision) {
                    // Concurrent writer updated revision between metadata and chunks read; retry cleanly.
                    throw SyncRevisionConflictException(
                        expectedRevision = meta.revision,
                        actualRevision = entry.first,
                    )
                }
                orderedChunks.add(entry.second)
            }

            val payload = SyncPayloadCodec.reassembleAndDecode(
                chunks = orderedChunks,
                expectedContentHash = meta.contentHash,
            )
            RemoteSyncSnapshot(metadata = meta, payload = payload)
        } catch (e: CancellationException) {
            throw e
        } catch (e: SyncRemoteException) {
            throw e
        } catch (e: SyncPayloadException) {
            throw SyncRemoteException(e.message ?: "Cloud snapshot could not be verified.", isRetryable = false, cause = e)
        } catch (e: Throwable) {
            throw mapFirestoreError(e)
        }
    }

    override suspend fun uploadSnapshotCas(
        uid: String,
        expectedBaseRevision: Long,
        snapshot: UploadSyncSnapshot,
    ): Long {
        val db = firestore ?: throw unavailableError()
        val metaRef = ledgerDoc(db, uid)
        val chunksRef = chunksCollection(db, uid)
        val newChunks = snapshot.encoded.chunks
        val nextRevision = expectedBaseRevision + 1L

        return try {
            db.runTransaction { tx ->
                val existingSnap = tx.get(metaRef)
                val currentRevision = if (existingSnap.exists()) {
                    existingSnap.getLong(FIELD_REVISION) ?: 0L
                } else {
                    0L
                }
                if (currentRevision != expectedBaseRevision) {
                    throw SyncRevisionConflictException(
                        expectedRevision = expectedBaseRevision,
                        actualRevision = currentRevision,
                    )
                }
                val oldChunkCount = if (existingSnap.exists()) {
                    (existingSnap.getLong(FIELD_CHUNK_COUNT) ?: 0L).toInt()
                } else {
                    0
                }

                for (index in newChunks.indices) {
                    val chunkDoc = chunksRef.document(index.toString())
                    tx.set(
                        chunkDoc,
                        mapOf(
                            FIELD_INDEX to index,
                            FIELD_REVISION to nextRevision,
                            FIELD_DATA to newChunks[index],
                        ),
                    )
                }

                if (oldChunkCount > newChunks.size) {
                    for (staleIndex in newChunks.size until oldChunkCount) {
                        tx.delete(chunksRef.document(staleIndex.toString()))
                    }
                }

                val metaMap = hashMapOf<String, Any>(
                    FIELD_FORMAT_VERSION to snapshot.payload.formatVersion,
                    FIELD_SCHEMA_VERSION to snapshot.payload.ledgerSchemaVersion,
                    FIELD_REVISION to nextRevision,
                    FIELD_UPDATED_AT_MILLIS to snapshot.payload.exportedAtMillis,
                    FIELD_SERVER_UPDATED_AT to FieldValue.serverTimestamp(),
                    FIELD_DEVICE_ID to snapshot.deviceId,
                    FIELD_CONTENT_HASH to snapshot.encoded.contentHash,
                    FIELD_CHUNK_COUNT to newChunks.size,
                    FIELD_TOTAL_BYTE_LENGTH to snapshot.encoded.totalByteLength,
                    FIELD_WALLET_COUNT to snapshot.payload.ledgerData.wallets.size,
                    FIELD_TRANSACTION_COUNT to snapshot.payload.ledgerData.transactions.size,
                    FIELD_APP_VERSION to snapshot.appVersion.take(64).ifBlank { "0.0.0" },
                )
                tx.set(metaRef, metaMap)
                nextRevision
            }.await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: SyncRemoteException) {
            throw e
        } catch (e: Throwable) {
            val causeConflict = findCause<SyncRevisionConflictException>(e)
            if (causeConflict != null) throw causeConflict
            throw mapFirestoreError(e)
        }
    }

    override fun observeMetadata(uid: String): Flow<RemoteSyncMetadata?> {
        val db = firestore ?: return emptyFlow()
        return callbackFlow {
            val registration = ledgerDoc(db, uid).addSnapshotListener { snap, error ->
                if (error != null) {
                    // Transient listener errors are handled by reconnect / manual / worker sync.
                    return@addSnapshotListener
                }
                if (snap == null || !snap.exists()) {
                    trySend(null)
                    return@addSnapshotListener
                }
                if (snap.metadata.hasPendingWrites()) {
                    return@addSnapshotListener
                }
                runCatching { snap.toMetadata() }
                    .onSuccess { trySend(it) }
            }
            awaitClose { registration.remove() }
        }
    }

    private fun ledgerDoc(db: FirebaseFirestore, uid: String): DocumentReference =
        db.collection(COLLECTION_USERS)
            .document(uid)
            .collection(COLLECTION_SYNC)
            .document(DOC_LEDGER)

    private fun chunksCollection(db: FirebaseFirestore, uid: String) =
        ledgerDoc(db, uid).collection(COLLECTION_CHUNKS)

    private fun DocumentSnapshot.toMetadata(): RemoteSyncMetadata {
        val revision = getLong(FIELD_REVISION)
            ?: throw SyncRemoteException("Cloud metadata missing revision.", isRetryable = false)
        val contentHash = getString(FIELD_CONTENT_HASH)
            ?: throw SyncRemoteException("Cloud metadata missing contentHash.", isRetryable = false)
        return RemoteSyncMetadata(
            formatVersion = (getLong(FIELD_FORMAT_VERSION) ?: 1L).toInt(),
            schemaVersion = (getLong(FIELD_SCHEMA_VERSION) ?: 1L).toInt(),
            revision = revision,
            updatedAtMillis = getLong(FIELD_UPDATED_AT_MILLIS) ?: 0L,
            deviceId = getString(FIELD_DEVICE_ID).orEmpty(),
            contentHash = contentHash,
            chunkCount = (getLong(FIELD_CHUNK_COUNT) ?: 1L).toInt(),
            totalByteLength = (getLong(FIELD_TOTAL_BYTE_LENGTH) ?: 0L).toInt(),
            walletCount = (getLong(FIELD_WALLET_COUNT) ?: 0L).toInt(),
            transactionCount = (getLong(FIELD_TRANSACTION_COUNT) ?: 0L).toInt(),
            appVersion = getString(FIELD_APP_VERSION).orEmpty(),
        )
    }

    private fun unavailableError(): SyncRemoteException = SyncRemoteException(
        message = "Cloud sync is not configured in this build.",
        isRetryable = false,
    )

    private fun mapFirestoreError(error: Throwable): SyncRemoteException {
        if (error is SyncRemoteException) return error
        val fsError = findCause<FirebaseFirestoreException>(error)
        return when (fsError?.code) {
            FirebaseFirestoreException.Code.UNAVAILABLE,
            FirebaseFirestoreException.Code.DEADLINE_EXCEEDED,
            FirebaseFirestoreException.Code.ABORTED,
            FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED,
            FirebaseFirestoreException.Code.INTERNAL,
            FirebaseFirestoreException.Code.UNKNOWN -> SyncRemoteException(
                message = "Could not reach cloud sync right now. Will retry automatically when online.",
                isRetryable = true,
                cause = error,
            )

            FirebaseFirestoreException.Code.UNAUTHENTICATED -> SyncRemoteException(
                message = "Your session expired. Sign in again to resume cloud sync.",
                isRetryable = false,
                cause = error,
            )

            FirebaseFirestoreException.Code.PERMISSION_DENIED -> SyncRemoteException(
                message = "Cloud sync permission denied. Make sure you're signed into your account.",
                isRetryable = false,
                cause = error,
            )

            else -> SyncRemoteException(
                message = "Cloud sync paused. Will retry automatically.",
                isRetryable = true,
                cause = error,
            )
        }
    }

    private inline fun <reified T : Throwable> findCause(error: Throwable): T? {
        var current: Throwable? = error
        while (current != null) {
            if (current is T) return current
            current = current.cause
        }
        return null
    }

    companion object {
        private const val COLLECTION_USERS = "users"
        private const val COLLECTION_SYNC = "sync"
        private const val DOC_LEDGER = "ledger"
        private const val COLLECTION_CHUNKS = "chunks"

        private const val FIELD_FORMAT_VERSION = "formatVersion"
        private const val FIELD_SCHEMA_VERSION = "schemaVersion"
        private const val FIELD_REVISION = "revision"
        private const val FIELD_UPDATED_AT_MILLIS = "updatedAtMillis"
        private const val FIELD_SERVER_UPDATED_AT = "serverUpdatedAt"
        private const val FIELD_DEVICE_ID = "deviceId"
        private const val FIELD_CONTENT_HASH = "contentHash"
        private const val FIELD_CHUNK_COUNT = "chunkCount"
        private const val FIELD_TOTAL_BYTE_LENGTH = "totalByteLength"
        private const val FIELD_WALLET_COUNT = "walletCount"
        private const val FIELD_TRANSACTION_COUNT = "transactionCount"
        private const val FIELD_APP_VERSION = "appVersion"

        private const val FIELD_INDEX = "index"
        private const val FIELD_DATA = "data"
    }
}
