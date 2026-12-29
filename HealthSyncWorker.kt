package com.sehatsaathi.app.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.sehatsaathi.app.SehatSaathiApp
import com.sehatsaathi.app.data.remote.BackendClient
import com.sehatsaathi.app.data.remote.HealthSyncRequest
import com.sehatsaathi.app.health.HealthConnectManager

class HealthSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val app = applicationContext as SehatSaathiApp
        val dao = app.database.dao()
        val hcManager = HealthConnectManager(applicationContext)

        return try {
            // 1. Pull real authorized records from Health Connect (Samsung Health / others)
            if (hcManager.isAvailable() && hcManager.hasAllPermissions()) {
                val records = hcManager.syncLastNDays(days = 14)
                if (records.isNotEmpty()) {
                    dao.upsertHealthRecords(records)
                    // Optional cloud backup when backend is reachable
                    runCatching {
                        BackendClient.api.syncHealthRecords(HealthSyncRequest(records = records))
                    }
                }
            }

            // 2. Flush pending offline queue if online
            val pending = dao.getPendingSync()
            if (pending.isNotEmpty()) {
                val flushedIds = mutableListOf<String>()
                for (item in pending) {
                    val ok = runCatching {
                        BackendClient.api.pushPendingChange(item.actionType, item.payloadJson).isSuccessful
                    }.getOrDefault(false)
                    if (ok) flushedIds.add(item.id)
                }
                if (flushedIds.isNotEmpty()) dao.removeSynced(flushedIds)
            }

            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }
}
