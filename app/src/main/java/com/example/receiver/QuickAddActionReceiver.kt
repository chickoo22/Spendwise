package com.example.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import com.example.data.local.ExpenseEntity
import com.example.data.model.Category
import com.example.data.repository.ExpenseRepository
import com.example.util.SmartExpenseParser
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class QuickAddActionReceiver : BroadcastReceiver() {

    @Inject lateinit var expenseRepository: ExpenseRepository

    private val receiverJob = SupervisorJob()
    private val receiverScope = CoroutineScope(receiverJob + Dispatchers.IO)

    override fun onReceive(context: Context, intent: Intent) {
        val notificationText = intent.getStringExtra("notification_text") ?: return
        val notificationId = intent.getIntExtra("notification_id", -1)
        val isIncomeExtra = intent.getBooleanExtra("is_income", false)

        if (notificationId != -1) {
            NotificationManagerCompat.from(context).cancel(notificationId)
        }

        receiverScope.launch {
            val parsed = SmartExpenseParser.parse(notificationText, Category.defaultCategories + Category.incomeCategories)
            if (parsed.amount > 0) {
                val entity = ExpenseEntity(
                    title = parsed.title,
                    amount = parsed.amount,
                    categoryId = parsed.categoryId,
                    categoryName = parsed.categoryName,
                    categoryIcon = parsed.categoryIcon,
                    categoryColor = parsed.categoryColor,
                    timestamp = System.currentTimeMillis(),
                    paymentMethod = parsed.paymentMethod,
                    notes = parsed.notes,
                    isIncome = parsed.isIncome || isIncomeExtra
                )
                expenseRepository.insertExpense(entity)
            }
        }
    }
}
