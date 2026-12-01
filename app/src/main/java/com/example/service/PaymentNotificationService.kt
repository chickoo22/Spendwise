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

    private val incomeKeywords = listOf(
        "credited", "received", "refund", "cashback", "added to your",
        "money received", "credit", "reversal"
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

        val lower = fullText.lowercase()
        if (incomeKeywords.any { lower.contains(it) }) return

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
