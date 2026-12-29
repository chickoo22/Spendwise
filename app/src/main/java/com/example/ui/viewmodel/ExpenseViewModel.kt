package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.ExpenseEntity
import com.example.data.local.RecurringExpenseEntity
import com.example.data.model.AvailableCurrencies
import com.example.data.model.Category
import com.example.data.model.Currency
import com.example.data.model.DailySpending
import com.example.data.model.MonthlyAnalytics
import com.example.data.model.MonthlyTrendPoint
import com.example.data.model.CategorySpending
import com.example.data.repository.ExpenseRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

abstract class ExpenseViewModel(
    application: Application,
    protected val repository: ExpenseRepository,
    protected val appSettingsManager: com.example.data.local.AppSettingsManager
) : AndroidViewModel(application) {

    protected val _isOnboarded = MutableStateFlow<Boolean?>(null)
    val isOnboarded: StateFlow<Boolean?> = _isOnboarded.asStateFlow()

    val currentCurrency: StateFlow<Currency> = appSettingsManager.currencyCodeFlow.map { 
        AvailableCurrencies.findByCode(it)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, AvailableCurrencies.default)

    val appLockEnabled: StateFlow<Boolean> = appSettingsManager.appLockEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val monthlyIncome: StateFlow<Double> = repository.monthlyIncomeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val dailyAlertPercentage: StateFlow<Int> = repository.dailyAlertPercentageFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 80)

    val customCategories: StateFlow<List<Category>> = repository.customCategories
        .map { it.data ?: emptyList() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    protected val calendarInstance: Calendar = Calendar.getInstance()
    val selectedYear = MutableStateFlow(calendarInstance.get(Calendar.YEAR))
    val selectedMonth = MutableStateFlow(calendarInstance.get(Calendar.MONTH))

    val allExpenses: StateFlow<List<ExpenseEntity>> = repository.allExpenses
        .map { it.data ?: emptyList() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allBudgets: StateFlow<List<com.example.data.local.CategoryBudgetEntity>> = repository.allBudgets
        .map { it.data ?: emptyList() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allRecurringExpenses: StateFlow<List<RecurringExpenseEntity>> = repository.allRecurringExpenses
        .map { it.data ?: emptyList() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val monthlyAnalytics: StateFlow<MonthlyAnalytics> = combine(
        allExpenses,
        selectedYear,
        selectedMonth
    ) { expenses, year, month ->
        calculateMonthlyAnalytics(expenses, year, month)
    }.flowOn(Dispatchers.Default).stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        calculateMonthlyAnalytics(emptyList(), calendarInstance.get(Calendar.YEAR), calendarInstance.get(Calendar.MONTH))
    )

    init {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                repository.processDueRecurringExpenses()
            } catch (_: Exception) { }

            _isOnboarded.value = repository.isOnboardedDirect()
        }

        viewModelScope.launch {
            repository.currencyCodeFlow.collect { code ->
                if (!code.isNullOrBlank()) {
                    appSettingsManager.setCurrency(code, AvailableCurrencies.findByCode(code).symbol)
                }
            }
        }
    }

    fun nextMonth() {
        if (selectedMonth.value == Calendar.DECEMBER) {
            selectedMonth.value = Calendar.JANUARY
            selectedYear.value += 1
        } else {
            selectedMonth.value += 1
        }
    }

    fun prevMonth() {
        if (selectedMonth.value == Calendar.JANUARY) {
            selectedMonth.value = Calendar.DECEMBER
            selectedYear.value -= 1
        } else {
            selectedMonth.value -= 1
        }
    }

    fun setMonth(year: Int, month: Int) {
        selectedYear.value = year
        selectedMonth.value = month
    }

    fun resetToCurrentMonth() {
        val now = Calendar.getInstance()
        selectedYear.value = now.get(Calendar.YEAR)
        selectedMonth.value = now.get(Calendar.MONTH)
    }

    fun addExpense(
        title: String,
        amount: Double,
        category: Category,
        timestamp: Long = System.currentTimeMillis(),
        paymentMethod: String = "UPI",
        notes: String = "",
        isIncome: Boolean = false,
        reimbursableAmount: Double = 0.0
    ) {
        viewModelScope.launch {
            val entity = ExpenseEntity(
                title = title.ifBlank { category.name },
                amount = amount,
                categoryId = category.id,
                categoryName = category.name,
                categoryIcon = category.iconKey,
                categoryColor = category.colorHex,
                timestamp = timestamp,
                paymentMethod = paymentMethod,
                notes = notes.trim(),
                isIncome = isIncome,
                reimbursableAmount = reimbursableAmount
            )
            repository.insertExpense(entity)
            if (!isIncome) {
                try {
                    repository.checkAndTriggerThresholdNotification(getApplication(), timestamp)
                } catch (_: Exception) {}
            }
        }
    }

    fun addExpense(
        amount: Double,
        category: Category,
        timestamp: Long = System.currentTimeMillis(),
        paymentMethod: String = "UPI",
        notes: String = "",
        isIncome: Boolean = false
    ) {
        addExpense(category.name, amount, category, timestamp, paymentMethod, notes, isIncome)
    }

    fun updateExpense(expense: ExpenseEntity) {
        viewModelScope.launch {
            repository.updateExpense(expense)
        }
    }

    fun setMonthlyIncome(income: Double) {
        viewModelScope.launch {
            repository.setMonthlyIncome(income)
        }
    }

    fun setDailyAlertPercentage(percentage: Int) {
        viewModelScope.launch {
            repository.setDailyAlertPercentage(percentage)
        }
    }

    fun deleteExpense(expense: ExpenseEntity) {
        viewModelScope.launch {
            repository.deleteExpense(expense)
        }
    }

    fun reinsertExpense(expense: ExpenseEntity) {
        viewModelScope.launch {
            repository.insertExpense(expense)
        }
    }

    fun deleteExpenseById(id: Long) {
        viewModelScope.launch {
            repository.deleteExpenseById(id)
        }
    }

    fun addRecurringExpense(
        title: String,
        amount: Double,
        category: Category,
        frequency: String,
        paymentMethod: String,
        notes: String,
        isIncome: Boolean
    ) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val entity = RecurringExpenseEntity(
                title = title.ifBlank { category.name },
                amount = amount,
                categoryId = category.id,
                categoryName = category.name,
                categoryIcon = category.iconKey,
                categoryColor = category.colorHex,
                frequency = frequency,
                paymentMethod = paymentMethod,
                notes = notes,
                isIncome = isIncome,
                lastGeneratedTimestamp = now,
                nextDueDate = now,
                isActive = true
            )
            repository.insertRecurring(entity)
            repository.processDueRecurringExpenses()
        }
    }

    fun updateRecurringExpense(recurring: RecurringExpenseEntity) {
        viewModelScope.launch {
            repository.updateRecurring(recurring)
        }
    }

    fun deleteRecurringExpense(recurring: RecurringExpenseEntity) {
        viewModelScope.launch {
            repository.deleteRecurring(recurring)
        }
    }

    fun formatCurrency(amount: Double): String {
        val currency = currentCurrency.value
        val formatter = DecimalFormat("#,##0.00")
        val formattedNumber = formatter.format(amount)
        return when (currency.code) {
            "USD", "CAD", "AUD", "SGD", "NZD", "MXN", "CLP", "COP", "ARS" -> "${currency.symbol}$formattedNumber"
            "EUR" -> "$formattedNumber ${currency.symbol}"
            "GBP", "INR", "JPY", "CNY", "KRW", "ILS", "RUB", "BRL", "TRY" -> "${currency.symbol}$formattedNumber"
            else -> "${currency.symbol} $formattedNumber"
        }
    }

    internal fun calculateMonthlyAnalytics(
        allExpenses: List<ExpenseEntity>,
        year: Int,
        month: Int
    ): MonthlyAnalytics {
        val cal = Calendar.getInstance()
        cal.set(Calendar.YEAR, year)
        cal.set(Calendar.MONTH, month)
        cal.set(Calendar.DAY_OF_MONTH, 1)

        val monthFormat = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
        val monthTitle = monthFormat.format(cal.time)

        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)

        val currentMonthExpenses = allExpenses.filter { item ->
            cal.timeInMillis = item.timestamp
            cal.get(Calendar.YEAR) == year && cal.get(Calendar.MONTH) == month && !item.isIncome
        }

        val prevCal = Calendar.getInstance()
        prevCal.clear()
        prevCal.set(Calendar.YEAR, year)
        prevCal.set(Calendar.MONTH, month)
        prevCal.set(Calendar.DAY_OF_MONTH, 1)
        prevCal.add(Calendar.MONTH, -1)
        val prevYear = prevCal.get(Calendar.YEAR)
        val prevMonth = prevCal.get(Calendar.MONTH)

        val prevMonthExpenses = allExpenses.filter { item ->
            cal.timeInMillis = item.timestamp
            cal.get(Calendar.YEAR) == prevYear && cal.get(Calendar.MONTH) == prevMonth && !item.isIncome
        }

        val totalSpent = currentMonthExpenses.sumOf { it.amount - it.reimbursableAmount }
        val currentMonthIncomeItems = allExpenses.filter { item ->
            cal.timeInMillis = item.timestamp
            cal.get(Calendar.YEAR) == year && cal.get(Calendar.MONTH) == month && item.isIncome
        }
        val totalIncome = currentMonthIncomeItems.sumOf { it.amount }
        val prevMonthTotal = prevMonthExpenses.sumOf { it.amount - it.reimbursableAmount }

        val percentChange: Double? = if (prevMonthTotal > 0.0) {
            ((totalSpent - prevMonthTotal) / prevMonthTotal) * 100.0
        } else null

        val transactionCount = currentMonthExpenses.size
        val dailyAverage = if (daysInMonth > 0) totalSpent / daysInMonth else 0.0

        val dailyMap = mutableMapOf<Int, Double>()
        for (d in 1..daysInMonth) {
            dailyMap[d] = 0.0
        }
        for (item in currentMonthExpenses) {
            cal.timeInMillis = item.timestamp
            val d = cal.get(Calendar.DAY_OF_MONTH)
            dailyMap[d] = (dailyMap[d] ?: 0.0) + (item.amount - item.reimbursableAmount)
        }

        var highestDay = 1
        var highestAmount = 0.0
        dailyMap.forEach { (d, amt) ->
            if (amt > highestAmount) {
                highestAmount = amt
                highestDay = d
            }
        }

        cal.set(Calendar.YEAR, year)
        cal.set(Calendar.MONTH, month)
        val dayOfWeekFormat = SimpleDateFormat("EE", Locale.getDefault())
        val dailySpendings = (1..daysInMonth).map { day ->
            cal.set(Calendar.DAY_OF_MONTH, day)
            DailySpending(
                dayOfMonth = day,
                dayOfWeekLabel = dayOfWeekFormat.format(cal.time),
                totalAmount = dailyMap[day] ?: 0.0,
                isHighest = (day == highestDay && highestAmount > 0.0)
            )
        }

        val categoryGroup = currentMonthExpenses.groupBy { it.categoryId }
        val categoryBreakdowns = categoryGroup.map { (catId, items) ->
            val catTotal = items.sumOf { it.amount - it.reimbursableAmount }
            val pct = if (totalSpent > 0.0) ((catTotal / totalSpent) * 100.0).toFloat() else 0f
            val first = items.first()
            CategorySpending(
                categoryId = catId,
                categoryName = first.categoryName,
                categoryIconKey = first.categoryIcon,
                colorHex = first.categoryColor,
                totalAmount = catTotal,
                percentage = pct,
                count = items.size
            )
        }.sortedByDescending { it.totalAmount }

        val trends = mutableListOf<MonthlyTrendPoint>()
        val trendCal = Calendar.getInstance()
        val shortMonthFormat = SimpleDateFormat("MMM", Locale.getDefault())
        for (i in 5 downTo 0) {
            trendCal.clear()
            trendCal.set(Calendar.YEAR, year)
            trendCal.set(Calendar.MONTH, month)
            trendCal.set(Calendar.DAY_OF_MONTH, 1)
            trendCal.add(Calendar.MONTH, -i)

            val tYear = trendCal.get(Calendar.YEAR)
            val tMonth = trendCal.get(Calendar.MONTH)
            val label = shortMonthFormat.format(trendCal.time)

            val mTotal = allExpenses.filter { item ->
                cal.timeInMillis = item.timestamp
                cal.get(Calendar.YEAR) == tYear && cal.get(Calendar.MONTH) == tMonth && !item.isIncome
            }.sumOf { it.amount - it.reimbursableAmount }

            trends.add(
                MonthlyTrendPoint(
                    year = tYear,
                    month = tMonth,
                    label = label,
                    totalSpent = mTotal
                )
            )
        }

        return MonthlyAnalytics(
            year = year,
            month = month,
            monthTitle = monthTitle,
            totalSpent = totalSpent,
            totalIncome = totalIncome,
            transactionCount = transactionCount,
            dailyAverage = dailyAverage,
            highestDay = highestDay,
            highestDayAmount = highestAmount,
            prevMonthTotal = prevMonthTotal,
            percentChangeFromPrev = percentChange,
            categoryBreakdowns = categoryBreakdowns,
            dailySpendings = dailySpendings,
            multiMonthTrends = trends
        )
    }
}
