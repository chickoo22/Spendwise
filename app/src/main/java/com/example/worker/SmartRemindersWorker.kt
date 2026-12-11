package com.example.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.local.CategoryBudgetDao
import com.example.data.local.ExpenseDao
import com.example.data.local.ExpenseEntity
import com.example.data.local.RecurringExpenseDao
import com.example.data.local.UserSettingDao
import com.example.util.BudgetNotificationManager
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.Calendar

@HiltWorker
class SmartRemindersWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val expenseDao: ExpenseDao,
    private val categoryBudgetDao: CategoryBudgetDao,
    private val userSettingDao: UserSettingDao,
    private val recurringExpenseDao: RecurringExpenseDao
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            val cal = Calendar.getInstance()
            val currentDayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
            val currentDayOfMonth = cal.get(Calendar.DAY_OF_MONTH)
            val maxDayOfMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
            val currentTime = System.currentTimeMillis()

            val currencySymbol = userSettingDao.getSettingDirect("currency_symbol") ?: "₹"

            // 1. Unlogged Days Nudge: Check if last expense was > 48 hours ago
            val latestTimestamp = expenseDao.getLatestExpenseTimestamp() ?: 0L
            val twoDaysInMillis = 48L * 60 * 60 * 1000
            if (latestTimestamp > 0 && (currentTime - latestTimestamp) > twoDaysInMillis) {
                BudgetNotificationManager.showInactivityReminderNotification(applicationContext, currencySymbol)
            }

            // 2. Weekly Summary: Trigger on Sundays
            if (currentDayOfWeek == Calendar.SUNDAY) {
                val sevenDaysAgo = currentTime - (7L * 24 * 60 * 60 * 1000)
                val weeklyExpenses = expenseDao.getExpensesInRangeDirect(sevenDaysAgo, currentTime)
                val weeklySpent = weeklyExpenses.filter { !it.isIncome }.sumOf { it.amount }
                BudgetNotificationManager.showWeeklySummaryNotification(applicationContext, weeklySpent, currencySymbol)
            }

            // 3. Month-End Celebration: Trigger on the last day of the month
            if (currentDayOfMonth == maxDayOfMonth) {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                val startOfMonth = cal.timeInMillis

                val monthExpenses = expenseDao.getExpensesInRangeDirect(startOfMonth, currentTime)
                val totalSpent = monthExpenses.filter { !it.isIncome }.sumOf { it.amount }

                val budgets = categoryBudgetDao.getAllBudgetsDirect()
                val totalBudget = budgets.sumOf { it.monthlyLimit }

                if (totalBudget > 0 && totalSpent <= totalBudget) {
                    val remaining = totalBudget - totalSpent
                    BudgetNotificationManager.showMonthEndNotification(applicationContext, remaining, currencySymbol)
                }
            }

            // 4. Auto-log due recurring expenses (subscriptions, rent, etc.)
            val endOfToday = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 23)
                set(Calendar.MINUTE, 59)
                set(Calendar.SECOND, 59)
                set(Calendar.MILLISECOND, 999)
            }.timeInMillis

            val autoLogged = mutableListOf<Pair<String, Double>>()
            for (recurring in recurringExpenseDao.getActiveRecurring()) {
                if (recurring.nextDueDate > endOfToday) continue
                val occurrence = ExpenseEntity(
                    title = recurring.title,
                    amount = recurring.amount,
                    categoryId = recurring.categoryId,
                    categoryName = recurring.categoryName,
                    categoryIcon = recurring.categoryIcon,
                    categoryColor = recurring.categoryColor,
                    timestamp = recurring.nextDueDate,
                    paymentMethod = recurring.paymentMethod,
                    notes = recurring.notes,
                    isIncome = recurring.isIncome,
                    recurringSourceId = recurring.id
                )
                val inserted = expenseDao.insertRecurringOccurrence(occurrence)
                if (inserted > 0) {
                    autoLogged.add(recurring.title to recurring.amount)
                    recurringExpenseDao.update(
                        recurring.copy(
                            lastGeneratedTimestamp = currentTime,
                            nextDueDate = advanceNextDueDate(recurring.nextDueDate, recurring.frequency)
                        )
                    )
                }
            }

            if (autoLogged.isNotEmpty()) {
                BudgetNotificationManager.showAutoLoggedSubscriptionsNotification(
                    applicationContext, autoLogged, currencySymbol
                )
            }

            Result.success()
        } catch (e: Exception) {
            e.printStackTrace()
            Result.failure()
        }
    }

    companion object {
        fun advanceNextDueDate(currentDueDate: Long, frequency: String): Long {
            val cal = Calendar.getInstance()
            cal.timeInMillis = currentDueDate
            when (frequency) {
                "DAILY"  -> cal.add(Calendar.DAY_OF_MONTH, 1)
                "WEEKLY" -> cal.add(Calendar.WEEK_OF_YEAR, 1)
                else     -> cal.add(Calendar.MONTH, 1) // MONTHLY and fallback
            }
            return cal.timeInMillis
        }
    }
}
