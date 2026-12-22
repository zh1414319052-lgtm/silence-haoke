package me.lucky.silence.text

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import me.lucky.silence.AppDatabase
import java.util.concurrent.TimeUnit

class CleanupWorker(val ctx: Context, params: WorkerParameters) : Worker(ctx, params) {
    companion object {
        const val UNIQUE_WORK_NAME = "silence_cleanup_allow_numbers"

        fun schedule(ctx: Context, ttlMinutes: Int) {
            val delayMinutes = ttlMinutes.coerceAtLeast(1).toLong() + 5L
            val request = OneTimeWorkRequestBuilder<CleanupWorker>()
                .setInitialDelay(delayMinutes, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(ctx).enqueueUniqueWork(
                UNIQUE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request,
            )
        }
    }

    override fun doWork(): Result {
        AppDatabase.getInstance(ctx).allowNumberDao().deleteExpired()
        return Result.success()
    }
}
