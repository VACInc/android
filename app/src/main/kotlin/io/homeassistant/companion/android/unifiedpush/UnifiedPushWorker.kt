package io.homeassistant.companion.android.unifiedpush

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit
import kotlin.time.Duration

class UnifiedPushWorker(appContext: Context, workerParams: WorkerParameters) :
    CoroutineWorker(appContext, workerParams) {

    companion object {
        const val TAG = "UnifiedPushWorker"

        fun start(context: Context, constraints: Constraints = Constraints.NONE, delay: Duration = Duration.ZERO) {
            val request = OneTimeWorkRequestBuilder<UnifiedPushWorker>()
                .setConstraints(constraints)
                .setInitialDelay(delay.inWholeMilliseconds, TimeUnit.MILLISECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(TAG, ExistingWorkPolicy.REPLACE, request)
        }
    }

    // CoroutineWorker already runs off the main thread, so the connector's disk work is fine here.
    override suspend fun doWork(): Result {
        UnifiedPushManager.register(applicationContext)
        return Result.success()
    }
}
