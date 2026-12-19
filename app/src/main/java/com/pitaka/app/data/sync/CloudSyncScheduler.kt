package com.pitaka.app.data.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

interface CloudSyncWorkScheduler {
    fun enqueuePendingSync()
    fun ensurePeriodicSync()
    fun cancelPendingSync()
    fun cancelAll()
}

object NoOpCloudSyncWorkScheduler : CloudSyncWorkScheduler {
    override fun enqueuePendingSync() = Unit
    override fun ensurePeriodicSync() = Unit
    override fun cancelPendingSync() = Unit
    override fun cancelAll() = Unit
}

class WorkManagerCloudSyncScheduler(
    context: Context,
) : CloudSyncWorkScheduler {
    private val appContext = context.applicationContext

    override fun enqueuePendingSync() {
        runCatching {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = OneTimeWorkRequestBuilder<CloudSyncWorker>()
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(appContext).enqueueUniqueWork(
                WORK_PENDING_SYNC,
                ExistingWorkPolicy.REPLACE,
                request,
            )
        }
    }

    override fun ensurePeriodicSync() {
        runCatching {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<CloudSyncWorker>(6, TimeUnit.HOURS)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 5, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(appContext).enqueueUniquePeriodicWork(
                WORK_PERIODIC_SYNC,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }
    }

    override fun cancelPendingSync() {
        runCatching {
            WorkManager.getInstance(appContext).cancelUniqueWork(WORK_PENDING_SYNC)
        }
    }

    override fun cancelAll() {
        runCatching {
            val wm = WorkManager.getInstance(appContext)
            wm.cancelUniqueWork(WORK_PENDING_SYNC)
            wm.cancelUniqueWork(WORK_PERIODIC_SYNC)
        }
    }

    companion object {
        const val WORK_PENDING_SYNC = "pitaka_cloud_sync_pending"
        const val WORK_PERIODIC_SYNC = "pitaka_cloud_sync_periodic"
    }
}
