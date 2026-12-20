package io.cerebrum.lucian

import android.content.Context
import androidx.work.Constraints
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.ExistingWorkPolicy
import androidx.work.WorkManager
import java.time.Duration
import java.time.ZonedDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

object WeeklySyncScheduler {
    private const val LEGACY_WORK_NAME = "lucian-weekly-sync"
    private const val DAILY_WORK_NAME = "lucian-daily-sync"
    private const val TEST_WORK_NAME = "lucian-one-off-sync-test"
    const val DAILY_WORK_TAG = "lucian-daily-sync"

    fun schedule(context: Context) {
        val workManager = WorkManager.getInstance(context)
        workManager.cancelUniqueWork(LEGACY_WORK_NAME)
        enqueueNext(context, ExistingWorkPolicy.KEEP)
        // The one-off run is an explicit test only; remove any legacy test job
        // left by an earlier build so opening Lucian cannot trigger it again.
        workManager.cancelUniqueWork(TEST_WORK_NAME)
    }

    fun scheduleNextDailyRun(context: Context) {
        enqueueNext(context, ExistingWorkPolicy.APPEND_OR_REPLACE)
    }

    private fun enqueueNext(context: Context, policy: ExistingWorkPolicy) {
        val now = ZonedDateTime.now()
        var next = now.with(LocalTime.of(6, 0))
        if (!next.isAfter(now)) next = next.plusDays(1)
        val delay = Duration.between(now, next).toMinutes().coerceAtLeast(1)
        val request = OneTimeWorkRequestBuilder<WeeklySyncWorker>()
            .setInitialDelay(delay, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .addTag(DAILY_WORK_TAG)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(DAILY_WORK_NAME, policy, request)
    }

    fun scheduleOneOffTest(context: Context) {
        val now = ZonedDateTime.now()
        var tomorrow = now.plusDays(1).with(LocalTime.of(6, 0))
        scheduleOneOff(context, Duration.between(now, tomorrow).toMinutes())
    }

    fun scheduleOneOffAt(context: Context, time: LocalTime) {
        val now = ZonedDateTime.now()
        var target = now.with(time)
        if (!target.isAfter(now)) target = target.plusDays(1)
        scheduleOneOff(context, Duration.between(now, target).toMinutes())
    }

    private fun scheduleOneOff(context: Context, delayMinutes: Long) {
        val request = OneTimeWorkRequestBuilder<WeeklySyncWorker>()
            .setInitialDelay(delayMinutes.coerceAtLeast(1), TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .addTag("lucian-one-off-test")
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            TEST_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }
}
