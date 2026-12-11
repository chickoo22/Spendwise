package com.example

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.worker.DailyReminderWorker
import com.example.worker.NightlySummaryWorker
import com.example.worker.SmartRemindersWorker
import dagger.hilt.android.HiltAndroidApp
import java.util.concurrent.TimeUnit
import javax.inject.Inject

@HiltAndroidApp
class SpendWiseApplication : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()

        val dailyReminderRequest = PeriodicWorkRequestBuilder<DailyReminderWorker>(24, TimeUnit.HOURS)
            .build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "SpendWiseDailyReminder",
            ExistingPeriodicWorkPolicy.KEEP,
            dailyReminderRequest
        )

        val nightlySummaryRequest = PeriodicWorkRequestBuilder<NightlySummaryWorker>(24, TimeUnit.HOURS)
            .build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "SpendWiseNightlySummary",
            ExistingPeriodicWorkPolicy.KEEP,
            nightlySummaryRequest
        )

        val smartRemindersRequest = PeriodicWorkRequestBuilder<SmartRemindersWorker>(24, TimeUnit.HOURS)
            .build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "SpendWiseSmartReminders",
            ExistingPeriodicWorkPolicy.KEEP,
            smartRemindersRequest
        )
    }
}
