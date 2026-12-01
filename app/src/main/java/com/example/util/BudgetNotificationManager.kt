package com.example.util

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import java.util.Locale

object BudgetNotificationManager {
    private const val CHANNEL_ID_ALERTS = "budget_alerts_channel"
    private const val CHANNEL_ID_SUMMARY = "nightly_summary_channel"
    private const val NOTIFICATION_ID_ALERT = 1001
    private const val NOTIFICATION_ID_SUMMARY = 1002

    fun createNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val alertChannel = NotificationChannel(
                CHANNEL_ID_ALERTS,
                "Budget Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifications when daily spending exceeds your alert threshold"
            }

            val summaryChannel = NotificationChannel(
                CHANNEL_ID_SUMMARY,
                "Nightly Spending Summary",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "End-of-day summary of spent and remaining budget"
            }

            notificationManager.createNotificationChannel(alertChannel)
            notificationManager.createNotificationChannel(summaryChannel)
        }
    }

    private fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    @SuppressLint("MissingPermission")
    fun showThresholdBreachNotification(
        context: Context,
        spentToday: Double,
        dailyAllowance: Double,
        thresholdPct: Int,
        currencySymbol: String = "$"
    ) {
        if (!hasNotificationPermission(context)) return
        createNotificationChannels(context)

        val title = "⚠️ Daily Budget Alert ($thresholdPct% Reached)"
        val message = "You've spent $currencySymbol${String.format(Locale.getDefault(), "%.2f", spentToday)} today out of your $currencySymbol${String.format(Locale.getDefault(), "%.2f", dailyAllowance)} daily allowance."

        val notification = NotificationCompat.Builder(context, CHANNEL_ID_ALERTS)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_ALERT, notification)
        } catch (_: SecurityException) {
        }
    }

    @SuppressLint("MissingPermission")
    fun showNightlySummaryNotification(
        context: Context,
        spentToday: Double,
        remainingToday: Double,
        currencySymbol: String = "$"
    ) {
        if (!hasNotificationPermission(context)) return
        createNotificationChannels(context)

        val title = "🌙 Nightly Spending Summary"
        val message = "Today you spent $currencySymbol${String.format(Locale.getDefault(), "%.2f", spentToday)}. Remaining today: $currencySymbol${String.format(Locale.getDefault(), "%.2f", remainingToday)}."

        val notification = NotificationCompat.Builder(context, CHANNEL_ID_SUMMARY)
            .setSmallIcon(android.R.drawable.ic_menu_today)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_SUMMARY, notification)
        } catch (_: SecurityException) {
        }
    }
}
