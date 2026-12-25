package io.github.c2k27.dms.core.monitor

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.c2k27.dms.DmsApplication
import java.util.concurrent.TimeUnit

class SecurityMonitorWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? DmsApplication ?: return Result.success()
        app.monitoringCoordinator.evaluateTimersOffline()
        return Result.success()
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "dms_offline_security_watchdog"

        fun schedulePeriodic(context: Context) {
            val request = PeriodicWorkRequestBuilder<SecurityMonitorWorker>(
                15L, TimeUnit.MINUTES
            ).build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
