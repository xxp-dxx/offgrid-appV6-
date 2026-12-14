package com.example.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.AppDatabase
import com.example.data.AppSettings
import com.example.data.DystopiaGame
import com.example.data.EntryExtrasHelper
import com.example.data.ExternalVaultManager
import com.example.data.VaultBackupPayload
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

class VaultSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val db = AppDatabase.getDatabase(applicationContext)
            val account = db.vaultAccountDao().getActiveAccount().first() ?: return Result.success()
            val settings = db.settingsDao().getSettings().first() ?: AppSettings()
            val isManualOneShot = inputData.getBoolean(KEY_MANUAL_SYNC, false)
            if (!settings.backgroundSyncEnabled && !isManualOneShot) {
                return Result.success()
            }

            val keyBytes = ExternalVaultManager.getCachedSessionKey(applicationContext, account.username)
                ?: return Result.success()

            val diaries = db.diaryDao().getAllDiaries().first()
            val entries = db.entryDao().getAllEntries().first()
            val game = db.dystopiaDao().getGameState().first() ?: DystopiaGame()

            val mediaBlobs = buildMap {
                entries
                    .flatMap { EntryExtrasHelper.parseAttachments(it.attachmentsJson) }
                    .map { it.relativePath }
                    .distinct()
                    .forEach { relPath ->
                        EntryExtrasHelper.encodeMediaFileForVault(applicationContext, relPath)?.let { b64 ->
                            put(relPath, b64)
                        }
                    }
            }

            val payload = VaultBackupPayload(
                username = account.username,
                displayName = account.displayName,
                createdAt = account.createdAt,
                diaries = diaries,
                entries = entries,
                settings = settings,
                dystopiaGame = game,
                mediaBlobs = mediaBlobs
            )

            val envelope = ExternalVaultManager.encryptVaultEnvelope(account, keyBytes, payload)
            val outcome = ExternalVaultManager.writeVaultToExternalLocations(applicationContext, account, envelope)
            if (outcome.success) {
                db.vaultAccountDao().upsertAccount(
                    account.copy(
                        mediaStoreUri = outcome.mediaStoreUri ?: account.mediaStoreUri,
                        lastSyncAt = System.currentTimeMillis()
                    )
                )
                Result.success()
            } else {
                Result.retry()
            }
        } catch (_: Throwable) {
            Result.retry()
        }
    }

    companion object {
        const val KEY_MANUAL_SYNC = "manual_sync"
    }
}

object VaultSyncScheduler {
    const val UNIQUE_PERIODIC_NAME = "offgrid_vault_periodic_sync"
    const val UNIQUE_ONESHOT_NAME = "offgrid_vault_oneshot_sync"

    fun schedulePeriodicSync(context: Context) {
        val request = PeriodicWorkRequestBuilder<VaultSyncWorker>(6, TimeUnit.HOURS)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
            .build()
        runCatching {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_PERIODIC_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }
    }

    fun cancelPeriodicSync(context: Context) {
        runCatching {
            WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_PERIODIC_NAME)
        }
    }

    fun triggerImmediateSync(context: Context) {
        val input = androidx.work.workDataOf(VaultSyncWorker.KEY_MANUAL_SYNC to true)
        val request = OneTimeWorkRequestBuilder<VaultSyncWorker>()
            .setInputData(input)
            .build()
        runCatching {
            WorkManager.getInstance(context).enqueueUniqueWork(
                UNIQUE_ONESHOT_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }
}
