package com.example.data.repository

import com.example.data.local.CategoryBudgetDao
import com.example.data.local.CategoryBudgetEntity
import com.example.data.local.CategoryDao
import com.example.data.local.CategoryEntity
import com.example.data.local.ExpenseDao
import com.example.data.local.ExpenseEntity
import com.example.data.local.RecurringExpenseDao
import com.example.data.local.RecurringExpenseEntity
import com.example.data.local.UserSettingDao
import com.example.data.local.UserSettingEntity
import com.example.data.model.Category
import com.example.data.model.Currency
import com.example.util.Resource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.Calendar

class ExpenseRepository(
    private val expenseDao: ExpenseDao,
    private val userSettingDao: UserSettingDao,
    private val categoryDao: CategoryDao,
    private val categoryBudgetDao: CategoryBudgetDao,
    private val recurringExpenseDao: RecurringExpenseDao
) {
    companion object {
        const val KEY_CURRENCY_CODE = "currency_code"
        const val KEY_CURRENCY_SYMBOL = "currency_symbol"
        const val KEY_ONBOARDING_DONE = "onboarding_completed"
        const val KEY_MONTHLY_INCOME = "monthly_income"
        const val KEY_DAILY_ALERT_PERCENTAGE = "daily_alert_percentage"
    }

    suspend fun setMonthlyIncome(income: Double) {
        userSettingDao.setSetting(UserSettingEntity(KEY_MONTHLY_INCOME, income.toString()))
    }

    suspend fun getMonthlyIncomeDirect(): Double {
        return userSettingDao.getSettingDirect(KEY_MONTHLY_INCOME)?.toDoubleOrNull() ?: 0.0
    }

    suspend fun setDailyAlertPercentage(percentage: Int) {
        userSettingDao.setSetting(UserSettingEntity(KEY_DAILY_ALERT_PERCENTAGE, percentage.toString()))
    }

    suspend fun getDailyAlertPercentageDirect(): Int {
        return userSettingDao.getSettingDirect(KEY_DAILY_ALERT_PERCENTAGE)?.toIntOrNull() ?: 80
    }

    suspend fun checkAndTriggerThresholdNotification(context: android.content.Context, timestamp: Long) = withContext(Dispatchers.IO) {
        val monthlyIncome = getMonthlyIncomeDirect()
        if (monthlyIncome <= 0.0) return@withContext

        val thresholdPct = getDailyAlertPercentageDirect()

        val cal = Calendar.getInstance().apply { timeInMillis = timestamp }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH)
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)

        cal.set(year, month, day, 0, 0, 0)
        val startOfDay = cal.timeInMillis
        cal.set(year, month, day, 23, 59, 59)
        val endOfDay = cal.timeInMillis

        val todayExpenses = expenseDao.getExpensesInRangeDirect(startOfDay, endOfDay)
        val spentToday = todayExpenses.filter { !it.isIncome }.sumOf { it.amount }

        val dailyAllowance = if (daysInMonth > 0) monthlyIncome / daysInMonth else 0.0
        val thresholdAmount = dailyAllowance * (thresholdPct / 100.0)

        if (spentToday >= thresholdAmount && dailyAllowance > 0.0) {
            val currencySymbol = getCurrencyDirect()?.second ?: "$"
            com.example.util.BudgetNotificationManager.showThresholdBreachNotification(
                context = context,
                spentToday = spentToday,
                dailyAllowance = dailyAllowance,
                thresholdPct = thresholdPct,
                currencySymbol = currencySymbol
            )
        }
    }

    val currencyCodeFlow: Flow<String?> = userSettingDao.getSetting(KEY_CURRENCY_CODE)
    val currencySymbolFlow: Flow<String?> = userSettingDao.getSetting(KEY_CURRENCY_SYMBOL)
    val isOnboardedFlow: Flow<Boolean> = userSettingDao.getSetting(KEY_ONBOARDING_DONE).map {
        it == "true"
    }
    val monthlyIncomeFlow: Flow<Double> = userSettingDao.getSetting(KEY_MONTHLY_INCOME).map { it?.toDoubleOrNull() ?: 0.0 }
    val dailyAlertPercentageFlow: Flow<Int> = userSettingDao.getSetting(KEY_DAILY_ALERT_PERCENTAGE).map { it?.toIntOrNull() ?: 80 }

    suspend fun saveCurrency(currency: Currency) {
        userSettingDao.setSetting(UserSettingEntity(KEY_CURRENCY_CODE, currency.code))
        userSettingDao.setSetting(UserSettingEntity(KEY_CURRENCY_SYMBOL, currency.symbol))
        userSettingDao.setSetting(UserSettingEntity(KEY_ONBOARDING_DONE, "true"))
    }

    suspend fun getCurrencyDirect(): Pair<String, String>? {
        val code = userSettingDao.getSettingDirect(KEY_CURRENCY_CODE)
        val symbol = userSettingDao.getSettingDirect(KEY_CURRENCY_SYMBOL)
        return if (code != null && symbol != null) Pair(code, symbol) else null
    }

    suspend fun isOnboardedDirect(): Boolean {
        return userSettingDao.getSettingDirect(KEY_ONBOARDING_DONE) == "true"
    }

    val allExpenses: Flow<Resource<List<ExpenseEntity>>> = expenseDao.getAllExpenses()
        .map { Resource.Success(it) as Resource<List<ExpenseEntity>> }
        .catch { emit(Resource.Error(it.message ?: "An error occurred")) }

    fun getExpensesInRange(startTime: Long, endTime: Long): Flow<List<ExpenseEntity>> {
        return expenseDao.getExpensesInRange(startTime, endTime)
    }

    fun searchExpenses(query: String): Flow<List<ExpenseEntity>> {
        return expenseDao.searchExpenses(query)
    }

    suspend fun getExpenseById(id: Long): ExpenseEntity? {
        return expenseDao.getExpenseById(id)
    }

    suspend fun hasExpenses(): Boolean = expenseDao.hasExpenses()

    suspend fun insertExpense(expense: ExpenseEntity): Long {
        return expenseDao.insertExpense(expense)
    }

    suspend fun updateExpense(expense: ExpenseEntity) {
        expenseDao.updateExpense(expense)
    }

    suspend fun deleteExpense(expense: ExpenseEntity) {
        expenseDao.deleteExpense(expense)
    }

    suspend fun deleteExpenseById(id: Long) {
        expenseDao.deleteExpenseById(id)
    }

    suspend fun clearAllExpenses() {
        expenseDao.deleteAllExpenses()
    }

    val allRecurringExpenses: Flow<Resource<List<RecurringExpenseEntity>>> = recurringExpenseDao.getAllRecurring()
        .map { Resource.Success(it) as Resource<List<RecurringExpenseEntity>> }
        .catch { emit(Resource.Error(it.message ?: "An error occurred")) }

    suspend fun insertRecurring(recurring: RecurringExpenseEntity): Long {
        return recurringExpenseDao.insert(recurring)
    }

    suspend fun updateRecurring(recurring: RecurringExpenseEntity) {
        recurringExpenseDao.update(recurring)
    }

    suspend fun deleteRecurring(recurring: RecurringExpenseEntity) {
        recurringExpenseDao.delete(recurring)
    }

    suspend fun processDueRecurringExpenses() {
        val now = System.currentTimeMillis()
        val activeList = recurringExpenseDao.getActiveRecurring()
        for (item in activeList) {
            var dueTime = item.nextDueDate
            if (dueTime > now) continue

            while (dueTime <= now) {
                val expense = ExpenseEntity(
                    title = item.title,
                    amount = item.amount,
                    categoryId = item.categoryId,
                    categoryName = item.categoryName,
                    categoryIcon = item.categoryIcon,
                    categoryColor = item.categoryColor,
                    timestamp = dueTime,
                    paymentMethod = item.paymentMethod,
                    notes = if (item.notes.isNotBlank()) "[Recurring] ${item.notes}" else "[Recurring]",
                    isIncome = item.isIncome
                )
                expenseDao.insertRecurringOccurrence(expense.copy(recurringSourceId = item.id))

                val cal = Calendar.getInstance().apply { timeInMillis = dueTime }
                when (item.frequency.uppercase()) {
                    "DAILY" -> cal.add(Calendar.DAY_OF_YEAR, 1)
                    "WEEKLY" -> cal.add(Calendar.WEEK_OF_YEAR, 1)
                    "MONTHLY" -> cal.add(Calendar.MONTH, 1)
                    else -> cal.add(Calendar.MONTH, 1)
                }
                dueTime = cal.timeInMillis
            }

            val updated = item.copy(
                lastGeneratedTimestamp = now,
                nextDueDate = dueTime
            )
            recurringExpenseDao.update(updated)
        }
    }

    val customCategories: Flow<Resource<List<Category>>> = categoryDao.getAllCustomCategories().map { list ->
        val categories = list.map {
            Category(
                id = it.id,
                name = it.name,
                iconKey = it.iconKey,
                colorHex = it.colorHex,
                isCustom = it.isCustom
            )
        }
        Resource.Success(categories) as Resource<List<Category>>
    }.catch { emit(Resource.Error(it.message ?: "An error occurred")) }

    suspend fun addCustomCategory(category: Category) {
        categoryDao.insertCategory(
            CategoryEntity(
                id = category.id,
                name = category.name,
                iconKey = category.iconKey,
                colorHex = category.colorHex,
                isCustom = true
            )
        )
    }

    suspend fun deleteCustomCategory(id: String) {
        categoryDao.deleteCategory(id)
    }

    val allBudgets: Flow<Resource<List<CategoryBudgetEntity>>> = categoryBudgetDao.getAllBudgets()
        .map { Resource.Success(it) as Resource<List<CategoryBudgetEntity>> }
        .catch { emit(Resource.Error(it.message ?: "An error occurred")) }

    suspend fun setCategoryBudget(categoryId: String, monthlyLimit: Double) {
        categoryBudgetDao.setBudget(
            CategoryBudgetEntity(
                categoryId = categoryId,
                monthlyLimit = monthlyLimit,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteCategoryBudget(categoryId: String) {
        categoryBudgetDao.deleteBudget(categoryId)
    }

    suspend fun clearAllBudgets() {
        categoryBudgetDao.deleteAllBudgets()
    }

    suspend fun clearAllData() {
        expenseDao.deleteAllExpenses()
        categoryBudgetDao.deleteAllBudgets()
        recurringExpenseDao.deleteAll()
        categoryDao.deleteAllCategories()
        userSettingDao.deleteAllSettings()
    }

    suspend fun seedStarterExpensesIfEmpty() {
        // Disabled completely
    }
}
