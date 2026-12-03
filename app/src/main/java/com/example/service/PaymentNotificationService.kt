package com.example.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.data.local.UserSettingDao
import com.example.data.model.Category
import com.example.util.BudgetNotificationManager
import com.example.util.SmartExpenseParser
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class PaymentNotificationService : NotificationListenerService() {

    @Inject lateinit var userSettingDao: UserSettingDao

    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(serviceJob + Dispatchers.IO)
    private val recentlyProcessed = mutableSetOf<String>()

    private val incomePatterns = listOf(
        Regex("""(?i)\bcredited to your\b"""),
        Regex("""(?i)\bhas been credited\b"""),
        Regex("""(?i)\bsuccessfully credited\b"""),
        Regex("""(?i)\bamount credited\b"""),
        Regex("""(?i)\bmoney received\b"""),
        Regex("""(?i)\breceived from\b"""),
        Regex("""(?i)\brefund\b"""),
        Regex("""(?i)\bcashback\b"""),
        Regex("""(?i)\badded to your\b"""),
        Regex("""(?i)\breversal\b"""),
    )

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val extras = sbn.notification.extras
        val title = extras.getString(Notification.EXTRA_TITLE).orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()

        val fullText = listOf(title, bigText.ifBlank { text })
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .trim()

        if (fullText.isBlank()) return

        if (incomePatterns.any { it.containsMatchIn(fullText) }) return

        val key = "${sbn.packageName}:${fullText.hashCode()}"
        if (key in recentlyProcessed) return
        recentlyProcessed.add(key)
        if (recentlyProcessed.size > 50) recentlyProcessed.clear()

        val parsed = SmartExpenseParser.parse(fullText, Category.defaultCategories)
        if (parsed.amount <= 0) return

        serviceScope.launch {
            val currencySymbol = userSettingDao.getSettingDirect("currency_symbol") ?: "₹"
            BudgetNotificationManager.showQuickAddNotification(
                context = applicationContext,
                notificationText = fullText,
                parsedTitle = parsed.title,
                parsedAmount = parsed.amount,
                currencySymbol = currencySymbol
            )
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceJob.cancel()
    }
}
