package com.vukos.trening.notion

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.vukos.trening.platform.AndroidPlatform
import java.util.concurrent.TimeUnit

/** Pozadinsko slanje izmena u Notion (radi samo kad ima interneta). */
class SyncWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result = when (run { com.vukos.trening.AndroidStart.ensureStarted(applicationContext); runNotionSync() }) {
        SyncOutcome.OK -> Result.success()
        SyncOutcome.RETRY -> Result.retry()
        SyncOutcome.FAILED -> Result.failure()
    }

    companion object {
        private val network = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        /** Zakazuje slanje (sa malim kasnjenjem da se vise izmena posalje odjednom). */
        fun request(context: Context = AndroidPlatform.context, delaySeconds: Long = 20) {
            val req = OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(network)
                .setInitialDelay(delaySeconds, TimeUnit.SECONDS)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork("notion-sync", ExistingWorkPolicy.APPEND_OR_REPLACE, req)
        }

        fun schedulePeriodic(context: Context = AndroidPlatform.context) {
            val req = PeriodicWorkRequestBuilder<SyncWorker>(6, TimeUnit.HOURS).setConstraints(network).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork("notion-sync-periodic", ExistingPeriodicWorkPolicy.KEEP, req)
        }
    }
}
