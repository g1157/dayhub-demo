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

class GuardrailWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as HubApplication).container
        return runCatching {
            container.guardrailEngine.runOnce(GuardrailTriggerSource.WORKER)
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

class GuardrailScheduler(
    private val context: Context,
) {
    fun schedule() {
        val request = PeriodicWorkRequestBuilder<GuardrailWorker>(INTERVAL_MINUTES, TimeUnit.MINUTES)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.NOT_REQUIRED)
                    .build(),
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    private companion object {
        const val WORK_NAME = "mobile-hub-guardrail-scan"
        const val INTERVAL_MINUTES = 15L
    }
}
