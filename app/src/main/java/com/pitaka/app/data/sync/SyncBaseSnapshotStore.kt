package com.pitaka.app.data.sync

import java.io.File

interface SyncBaseSnapshotStore {
    suspend fun load(): SyncPayload?
    suspend fun save(payload: SyncPayload)
    suspend fun clear()
}

/**
 * Stores the last-synced [SyncPayload] locally as a gzipped file in app-private storage
 * (`filesDir/sync/base_snapshot.json.gz`) for accurate 3-way merging across concurrent offline edits.
 */
class FileSyncBaseSnapshotStore(
    private val syncDir: File,
) : SyncBaseSnapshotStore {
    private val snapshotFile: File
        get() = File(syncDir, FILE_NAME)

    override suspend fun load(): SyncPayload? {
        val file = snapshotFile
        if (!file.exists() || file.length() == 0L) return null
        return runCatching {
            SyncPayloadCodec.deserializeGzipped(file.readBytes())
        }.getOrNull()
    }

    override suspend fun save(payload: SyncPayload) {
        syncDir.mkdirs()
        val bytes = SyncPayloadCodec.serializeGzipped(payload)
        val tempFile = File(syncDir, "$FILE_NAME.tmp")
        tempFile.writeBytes(bytes)
        val target = snapshotFile
        if (target.exists() && !tempFile.renameTo(target)) {
            target.delete()
            if (!tempFile.renameTo(target)) {
                tempFile.copyTo(target, overwrite = true)
                tempFile.delete()
            }
        } else if (!target.exists() && !tempFile.renameTo(target)) {
            tempFile.copyTo(target, overwrite = true)
            tempFile.delete()
        }
    }

    override suspend fun clear() {
        snapshotFile.delete()
        File(syncDir, "$FILE_NAME.tmp").delete()
    }

    companion object {
        private const val FILE_NAME = "base_snapshot.json.gz"
    }
}
