package com.sehatsaathi.app

import android.app.Application
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.sehatsaathi.app.data.local.SehatSaathiDatabase
import com.sehatsaathi.app.sync.HealthSyncWorker
import java.util.concurrent.TimeUnit

class SehatSaathiApp : Application() {

    lateinit var database: SehatSaathiDatabase
        private set

    override fun onCreate() {
        super.onCreate()
        database = SehatSaathiDatabase.getInstance(this)
        schedulePeriodicHealthSync()
    }

    private fun schedulePeriodicHealthSync() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.NOT_REQUIRED) // Local Health Connect sync runs offline too
            .build()

        val request = PeriodicWorkRequestBuilder<HealthSyncWorker>(
            repeatInterval = 1,
            repeatIntervalTimeUnit = TimeUnit.HOURS
        )
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "sehat_saathi_health_sync",
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}
