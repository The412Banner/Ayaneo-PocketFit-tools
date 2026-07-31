package com.the412banner.pocketfit.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.the412banner.pocketfit.BuildConfig
import com.the412banner.pocketfit.core.PrivilegeRunner
import com.the412banner.pocketfit.core.UpdatePrefs
import com.the412banner.pocketfit.core.Updater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * Daily, network-constrained update check. Caches the latest tag so the UI can show a
 * banner, and — only when the user opted into Auto-update AND root is available —
 * downloads and silently installs a newer release.
 */
class UpdateWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val ctx = applicationContext
        val release = Updater.fetchLatest() ?: return@withContext Result.retry()
        UpdatePrefs.setCachedTag(ctx, release.tag)

        if (!Updater.isNewer(release.tag, BuildConfig.VERSION_NAME)) return@withContext Result.success()

        if (UpdatePrefs.autoUpdate(ctx) && release.apkUrl != null) {
            val backend = PrivilegeRunner.detect()
            if (backend == PrivilegeRunner.Backend.ROOT) {
                val apk = Updater.download(ctx, release.apkUrl) ?: return@withContext Result.retry()
                Updater.installRoot(backend, apk)
            }
        }
        Result.success()
    }

    companion object {
        private const val NAME = "pocketfit-update-check"

        fun schedule(ctx: Context) {
            val req = PeriodicWorkRequestBuilder<UpdateWorker>(1, TimeUnit.DAYS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(ctx)
                .enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, req)
        }
    }
}
