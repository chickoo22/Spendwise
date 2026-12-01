package com.example.util

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import java.util.Locale

object BudgetNotificationManager {
    private const val CHANNEL_ID_ALERTS = "budget_alerts_channel"
    private const val CHANNEL_ID_SUMMARY = "nightly_summary_channel"
    private const val CHANNEL_ID_QUICK_ADD = "quick_add_channel"
    private const val CHANNEL_ID_REMINDER = "daily_reminder_channel"
    private const val NOTIFICATION_ID_ALERT = 1001
    private const val NOTIFICATION_ID_SUMMARY = 1002
    private const val NOTIFICATION_ID_QUICK_ADD = 1003
    private const val NOTIFICATION_ID_REMINDER = 1004
    const val ACTION_QUICK_ADD = "com.example.ACTION_QUICK_ADD"
    const val EXTRA_NOTIFICATION_TEXT = "notification_text"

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

            val quickAddChannel = NotificationChannel(
                CHANNEL_ID_QUICK_ADD,
                "Smart Expense Detection",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Quick-add prompts when a payment notification is detected"
            }

            val reminderChannel = NotificationChannel(
                CHANNEL_ID_REMINDER,
                "Daily Reminder",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Daily nudge to log your expenses"
            }

            notificationManager.createNotificationChannel(alertChannel)
            notificationManager.createNotificationChannel(summaryChannel)
            notificationManager.createNotificationChannel(quickAddChannel)
            notificationManager.createNotificationChannel(reminderChannel)
        }
    }

    @SuppressLint("MissingPermission")
    fun showDailyReminderNotification(context: Context) {
        if (!hasNotificationPermission(context)) return
        createNotificationChannels(context)

        val tapIntent = Intent(context, com.example.MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val tapPendingIntent = PendingIntent.getActivity(
            context, 0, tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID_REMINDER)
            .setSmallIcon(android.R.drawable.ic_menu_recent_history)
            .setContentTitle("Don't forget your expenses!")
            .setContentText("Tap to log what you spent today.")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(tapPendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_REMINDER, notification)
        } catch (_: SecurityException) {}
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

    @SuppressLint("MissingPermission")
    fun showQuickAddNotification(
        context: Context,
        notificationText: String,
        parsedTitle: String,
        parsedAmount: Double,
        currencySymbol: String = "₹"
    ) {
        if (!hasNotificationPermission(context)) return
        createNotificationChannels(context)

        val addIntent = Intent(context, com.example.MainActivity::class.java).apply {
            action = ACTION_QUICK_ADD
            putExtra(EXTRA_NOTIFICATION_TEXT, notificationText)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val addPendingIntent = PendingIntent.getActivity(
            context,
            System.currentTimeMillis().toInt(),
            addIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissIntent = Intent(context, com.example.receiver.QuickAddDismissReceiver::class.java).apply {
            putExtra("notification_id", NOTIFICATION_ID_QUICK_ADD)
        }
        val dismissPendingIntent = PendingIntent.getBroadcast(
            context,
            0,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val amountText = "$currencySymbol${String.format(Locale.getDefault(), "%.2f", parsedAmount)}"
        val notification = NotificationCompat.Builder(context, CHANNEL_ID_QUICK_ADD)
            .setSmallIcon(android.R.drawable.ic_input_add)
            .setContentTitle("Add $amountText to SpendWise?")
            .setContentText(parsedTitle)
            .addAction(0, "Add Expense", addPendingIntent)
            .addAction(0, "Dismiss", dismissPendingIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(addPendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_QUICK_ADD, notification)
        } catch (_: SecurityException) {}
    }
}
