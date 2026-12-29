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

    // Strict income patterns (only actual bank/UPI credit confirmations)
    private val incomePatterns = listOf(
        Regex("""(?i)\bcredited to your\b"""),
        Regex("""(?i)\bhas been credited\b"""),
        Regex("""(?i)\bsuccessfully credited\b"""),
        Regex("""(?i)\bamount credited\b"""),
        Regex("""(?i)\bmoney received\b"""),
        Regex("""(?i)\breceived from\b"""),
        Regex("""(?i)\badded to your\b"""),
        Regex("""(?i)\breversal\b"""),
    )

    private val expenseActionPatterns = listOf(
        Regex("""(?i)\bdebited\b"""),
        Regex("""(?i)\bpaid\b"""),
        Regex("""(?i)\bspent\b"""),
        Regex("""(?i)\bsent to\b"""),
        Regex("""(?i)\btransferred\b"""),
        Regex("""(?i)\bdeducted\b"""),
        Regex("""(?i)\bcharged\b"""),
        Regex("""(?i)\bwithdrawn\b""")
    )

    // Strict promotional / marketing blocker
    private val promotionalPatterns = listOf(
        Regex("""(?i)\bsale\b"""),
        Regex("""(?i)\boff\b"""),
        Regex("""(?i)\bdiscount\b"""),
        Regex("""(?i)\bdeal\b"""),
        Regex("""(?i)\bsave\b"""),
        Regex("""(?i)\bshop\b"""),
        Regex("""(?i)\bstore\b"""),
        Regex("""(?i)\bflat\b"""),
        Regex("""(?i)\bgrab\b"""),
        Regex("""(?i)\bcode\b"""),
        Regex("""(?i)\breward\b"""),
        Regex("""(?i)\bcashback\b"""),
        Regex("""(?i)\bscratch\b"""),
        Regex("""(?i)\bunlocked\b"""),
        Regex("""(?i)\bwin\b"""),
        Regex("""(?i)\bvoucher\b"""),
        Regex("""(?i)\bearn\b"""),
        Regex("""(?i)\bclaim\b""")
    )

    // Cumulative monthly summary / bill statement blocker patterns
    private val cumulativeSummaryPatterns = listOf(
        Regex("""(?i)\bspent this month\b"""),
        Regex("""(?i)\bspends? this month\b"""),
        Regex("""(?i)\btotal spends?\b"""),
        Regex("""(?i)\btotal spend so far\b"""),
        Regex("""(?i)\bspends? so far\b"""),
        Regex("""(?i)\bmonthly spends?\b"""),
        Regex("""(?i)\bstatement summary\b"""),
        Regex("""(?i)\bstatement for\b"""),
        Regex("""(?i)\bcard statement\b"""),
        Regex("""(?i)\bbilling cycle\b"""),
        Regex("""(?i)\btotal due\b"""),
        Regex("""(?i)\bminimum due\b"""),
        Regex("""(?i)\bdue date\b""")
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

        // Reject promotional notifications, cashbacks, and cumulative monthly summaries immediately
        if (promotionalPatterns.any { it.containsMatchIn(fullText) }) return
        if (cumulativeSummaryPatterns.any { it.containsMatchIn(fullText) }) return

        val isExpense = expenseActionPatterns.any { it.containsMatchIn(fullText) }
        val isIncome = incomePatterns.any { it.containsMatchIn(fullText) }

        if (!isExpense && !isIncome) return

        val key = "${sbn.packageName}:${fullText.hashCode()}"
        if (key in recentlyProcessed) return
        recentlyProcessed.add(key)
        if (recentlyProcessed.size > 50) recentlyProcessed.clear()

        val parsed = SmartExpenseParser.parse(fullText, Category.defaultCategories + Category.incomeCategories)
        if (parsed.amount <= 0) return

        serviceScope.launch {
            val currencySymbol = userSettingDao.getSettingDirect("currency_symbol") ?: "₹"
            BudgetNotificationManager.showQuickAddNotification(
                context = applicationContext,
                notificationText = fullText,
                parsedTitle = parsed.title,
                parsedAmount = parsed.amount,
                currencySymbol = currencySymbol,
                isIncome = parsed.isIncome
            )
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceJob.cancel()
    }
}
