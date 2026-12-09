package com.arkhins.nihonjo.core.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import com.arkhins.nihonjo.core.app_data.DictionaryUpdater
import com.arkhins.nihonjo.core.logger.Logger
import java.util.concurrent.TimeUnit

/**
 * Once a day, while the phone is online, syncs a signed-in account and checks for a newer
 * dictionary, even when Nihonjo hasn't been opened. A conflict is left for the user: the app
 * asks about it the next time it opens.
 */
class DailySyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params), KoinComponent {

    private val syncManager: SyncManager by inject()
    private val dictionaryUpdater: DictionaryUpdater by inject()

    override suspend fun doWork(): Result {
        Logger.d("daily sync")
        val result = withTimeoutOrNull(SyncTimeoutMillis) {
            val feature = syncManager.state.first { it !is SyncFeatureState.Loading }
            if (feature is SyncFeatureState.Enabled) feature.sync().await() else null
        }
        Logger.d("daily sync result[$result]")
        runCatching { dictionaryUpdater.check(force = false) }
        return Result.success()
    }

    companion object {

        private const val WorkName = "daily_sync"
        private const val SyncTimeoutMillis = 5L * 60 * 1000

        /** Kept once scheduled: starting the app again doesn't move the next run. */
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<DailySyncWorker>(1, TimeUnit.DAYS)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .setRequiresBatteryNotLow(true)
                        .build()
                )
                .setInitialDelay(6, TimeUnit.HOURS)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(WorkName, ExistingPeriodicWorkPolicy.KEEP, request)
        }

    }

}
