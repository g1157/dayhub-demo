package com.a1157.mobilehub.core

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.a1157.mobilehub.HubApplication
import java.util.concurrent.TimeUnit

class WebDavBackupWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as HubApplication).container
        val settings = container.settingsStore.current()
        if (!settings.canScheduleWebDavAutoBackup()) {
            return Result.success()
        }

        return runCatching {
            container.webDavBackupManager.backupNow(settings)
        }.fold(
            onSuccess = { Result.success() },
            onFailure = { error ->
                when {
                    error is java.net.UnknownHostException -> Result.retry()
                    error is java.net.SocketTimeoutException -> Result.retry()
                    error is java.io.IOException -> Result.retry()
                    runAttemptCount >= MAX_RETRIES -> Result.failure()
                    else -> Result.failure()
                }
            },
        )
    }

    private companion object {
        const val MAX_RETRIES = 3
    }
}

class WebDavBackupScheduler(
    private val context: Context,
) {
    fun schedule(settings: AppSettings) {
        val workManager = WorkManager.getInstance(context)
        if (!settings.canScheduleWebDavAutoBackup()) {
            workManager.cancelUniqueWork(WORK_NAME)
            return
        }

        val intervalHours = settings.syncIntervalHours.coerceAtLeast(1)
        val request = PeriodicWorkRequestBuilder<WebDavBackupWorker>(intervalHours.toLong(), TimeUnit.HOURS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build(),
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
            .build()

        workManager.enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    private companion object {
        const val WORK_NAME = "mobile-hub-webdav-backup"
    }
}
