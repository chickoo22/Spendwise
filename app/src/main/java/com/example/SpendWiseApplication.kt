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
import java.util.Calendar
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

        val now = Calendar.getInstance()

        // Calculate delay to next 9 PM — this anchors all workers to fire at night
        fun delayToNextHour(hour: Int): Long {
            val target = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (!target.after(now)) target.add(Calendar.DAY_OF_MONTH, 1)
            return target.timeInMillis - now.timeInMillis
        }

        val dailyReminderRequest = PeriodicWorkRequestBuilder<DailyReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(delayToNextHour(9), TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "SpendWiseDailyReminder",
            ExistingPeriodicWorkPolicy.REPLACE,
            dailyReminderRequest
        )

        val nightlySummaryRequest = PeriodicWorkRequestBuilder<NightlySummaryWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(delayToNextHour(21), TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "SpendWiseNightlySummary",
            ExistingPeriodicWorkPolicy.REPLACE,
            nightlySummaryRequest
        )

        val smartRemindersRequest = PeriodicWorkRequestBuilder<SmartRemindersWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(delayToNextHour(21), TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "SpendWiseSmartReminders",
            ExistingPeriodicWorkPolicy.REPLACE,
            smartRemindersRequest
        )
    }
}
