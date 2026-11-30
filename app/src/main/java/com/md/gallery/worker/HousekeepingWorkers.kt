package com.md.gallery.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.md.gallery.data.db.VaultDao
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.Flow
import java.io.File
import java.util.concurrent.TimeUnit

/** Deletes stale temp files (editor/trim output) older than a day. */
@HiltWorker
class CacheCleanupWorker @AssistedInject constructor(
    @Assisted private val ctx: Context,
    @Assisted params: WorkerParameters,
) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val cutoff = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(1)
        File(ctx.cacheDir, "tmp").listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.delete() }
        return Result.success()
    }
}

/** Keeps the vault index and the vault folder consistent (drops dangling rows / orphan files). */
@HiltWorker
class VaultSyncWorker @AssistedInject constructor(
    @Assisted private val ctx: Context,
    @Assisted params: WorkerParameters,
    private val dao: VaultDao,
) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val dir = File(ctx.filesDir, "vault")
        val rows = dao.all()
        val names = rows.map { it.fileName }.toSet()
        dao.delete(rows.filter { !File(dir, it.fileName).exists() }.map { it.id })
        dir.listFiles()?.filter { it.name !in names }?.forEach { it.delete() }
        return Result.success()
    }
}

object Workers {
    private const val SCAN = "meta_scan"

    fun schedulePeriodic(ctx: Context) {
        val wm = WorkManager.getInstance(ctx)
        wm.enqueueUniquePeriodicWork("cache_cleanup", ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<CacheCleanupWorker>(1, TimeUnit.DAYS).build())
        wm.enqueueUniquePeriodicWork("vault_sync", ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<VaultSyncWorker>(1, TimeUnit.DAYS).build())
    }

    fun startScan(ctx: Context) {
        WorkManager.getInstance(ctx).enqueueUniqueWork(SCAN, ExistingWorkPolicy.KEEP, OneTimeWorkRequestBuilder<MetaScanWorker>().build())
    }

    fun scanState(ctx: Context): Flow<List<WorkInfo>> = WorkManager.getInstance(ctx).getWorkInfosForUniqueWorkFlow(SCAN)
}
