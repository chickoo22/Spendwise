package com.example.util

import android.content.Context
import androidx.core.app.NotificationManagerCompat

object NotificationUtil {
    fun isNotificationListenerEnabled(context: Context): Boolean {
        val enabledListeners = NotificationManagerCompat.getEnabledListenerPackages(context)
        return enabledListeners.contains(context.packageName)
    }
}
