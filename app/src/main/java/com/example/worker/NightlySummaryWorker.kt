package com.example.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.local.ExpenseDao
import com.example.data.local.UserSettingDao
import com.example.util.BudgetNotificationManager
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import java.util.Calendar

@HiltWorker
class NightlySummaryWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val expenseDao: ExpenseDao,
    private val userSettingDao: UserSettingDao
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            val cal = Calendar.getInstance()
            val year = cal.get(Calendar.YEAR)
            val month = cal.get(Calendar.MONTH)
            val day = cal.get(Calendar.DAY_OF_MONTH)
            val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)

            cal.set(year, month, day, 0, 0, 0)
            val startOfDay = cal.timeInMillis
            cal.set(year, month, day, 23, 59, 59)
            val endOfDay = cal.timeInMillis

            val todayExpenses = expenseDao.getExpensesInRange(startOfDay, endOfDay).first()
            val spentToday = todayExpenses.filter { !it.isIncome }.sumOf { it.amount }

            val monthlyIncome = userSettingDao.getSettingDirect("monthly_income")?.toDoubleOrNull() ?: 0.0
            val dailyAllowance = if (daysInMonth > 0) monthlyIncome / daysInMonth else 0.0
            val currencySymbol = userSettingDao.getSettingDirect("currency_symbol") ?: "$"

            BudgetNotificationManager.showNightlySummaryNotification(
                context = applicationContext,
                spentToday = spentToday,
                remainingToday = dailyAllowance - spentToday,
                currencySymbol = currencySymbol
            )

            Result.success()
        } catch (_: Exception) {
            Result.failure()
        }
    }
}
