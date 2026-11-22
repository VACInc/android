package io.homeassistant.companion.android.unifiedpush

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters

class UnifiedPushWorker(appContext: Context, workerParams: WorkerParameters) :
    CoroutineWorker(appContext, workerParams) {

    companion object {
        const val TAG = "UnifiedPushWorker"

        fun start(context: Context, constraints: Constraints = Constraints.NONE) {
            val request = OneTimeWorkRequestBuilder<UnifiedPushWorker>()
                .setConstraints(constraints)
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
