package io.cerebrum.lucian

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

class WeeklySyncWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {
    companion object {
        private const val TAG = "LucianSyncWorker"
        private const val MAX_RETRIES = 3
    }

    override suspend fun doWork(): Result {
        val runLog = SyncRunLog(applicationContext)
        runLog.started()
        val missingCommunicationPermission = listOf(
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.READ_SMS,
            Manifest.permission.READ_CONTACTS,
        ).any { applicationContext.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missingCommunicationPermission) {
            runLog.failed("Required phone, message, or contact permission is missing", "background")
            return complete(Result.failure())
        }

        return runCatching {
            val local = LocalCaptureReader(applicationContext).readRecent()
            val health = readHealthForSync(applicationContext, background = true)
            val result = SyncClient(applicationContext).postWeeklyCapture(local, health.capture, background = true)
            result to listOfNotNull(health.warning, result.dailyWarning).joinToString("; ").ifBlank { null }
        }.fold(
            onSuccess = { (result, warning) ->
                runLog.succeeded(result, warning, "background")
                complete(Result.success())
            },
            onFailure = { error ->
                runLog.failed(error, "background attempt ${runAttemptCount + 1}")
                Log.e(TAG, "Daily sync failed on attempt ${runAttemptCount + 1}: ${error.javaClass.simpleName}")
                if (runAttemptCount + 1 >= MAX_RETRIES) complete(Result.failure()) else Result.retry()
            },
        )
    }

    private fun complete(result: Result): Result {
        if (WeeklySyncScheduler.DAILY_WORK_TAG in tags) {
            WeeklySyncScheduler.scheduleNextDailyRun(applicationContext)
        }
        return result
    }
}
