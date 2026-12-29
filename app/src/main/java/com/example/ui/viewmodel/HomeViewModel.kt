package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.data.local.ExpenseEntity
import com.example.data.local.RecurringExpenseEntity
import com.example.data.model.Category
import com.example.data.model.Currency
import com.example.data.model.MonthlyAnalytics
import com.example.data.repository.ExpenseRepository
import java.util.Calendar
import com.example.util.ParsedExpense
import com.example.util.SmartExpenseParser
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class HomeUiState(
    val isLoading: Boolean = false,
    val analytics: MonthlyAnalytics,
    val expenses: List<ExpenseEntity>,
    val currentCurrency: Currency,
    val availableCategories: List<Category>,
    val selectedYear: Int,
    val selectedMonth: Int,
    val sharedParsedExpense: ParsedExpense?,
    val recurringExpenses: List<RecurringExpenseEntity>,
    val totalExpenseCount: Int = 0,
    val monthlyIncome: Double = 0.0,
    val dailyAlertPercentage: Int = 80
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    application: Application,
    repository: ExpenseRepository,
    appSettingsManager: com.example.data.local.AppSettingsManager
) : ExpenseViewModel(application, repository, appSettingsManager) {

    private val _sharedParsedExpense = MutableStateFlow<ParsedExpense?>(null)

    val uiState: StateFlow<HomeUiState> = combine(
        monthlyAnalytics,
        allExpenses,
        currentCurrency,
        customCategories,
        selectedYear,
        selectedMonth,
        allRecurringExpenses,
        _sharedParsedExpense,
        monthlyIncome,
        dailyAlertPercentage
    ) { arr ->
        val analytics = arr[0] as MonthlyAnalytics
        @Suppress("UNCHECKED_CAST")
        val allExpensesList = arr[1] as List<ExpenseEntity>
        val currency = arr[2] as Currency
        @Suppress("UNCHECKED_CAST")
        val customCats = arr[3] as List<Category>
        val year = arr[4] as Int
        val month = arr[5] as Int
        @Suppress("UNCHECKED_CAST")
        val recurring = arr[6] as List<RecurringExpenseEntity>
        val sharedParsed = arr[7] as ParsedExpense?
        val income = arr[8] as Double
        val alertPct = arr[9] as Int

        val cal = Calendar.getInstance()
        val monthExpenses = allExpensesList.filter { expense ->
            cal.timeInMillis = expense.timestamp
            cal.get(Calendar.YEAR) == year && cal.get(Calendar.MONTH) == month
        }

        HomeUiState(
            isLoading = false,
            analytics = analytics,
            expenses = monthExpenses,
            currentCurrency = currency,
            availableCategories = Category.defaultCategories + customCats,
            selectedYear = year,
            selectedMonth = month,
            recurringExpenses = recurring,
            sharedParsedExpense = sharedParsed,
            totalExpenseCount = monthExpenses.size,
            monthlyIncome = income,
            dailyAlertPercentage = alertPct
        )
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HomeUiState(
            isLoading = false,
            analytics = monthlyAnalytics.value,
            expenses = allExpenses.value,
            currentCurrency = currentCurrency.value,
            availableCategories = Category.defaultCategories + customCategories.value,
            selectedYear = selectedYear.value,
            selectedMonth = selectedMonth.value,
            sharedParsedExpense = _sharedParsedExpense.value,
            recurringExpenses = allRecurringExpenses.value
        )
    )

    fun onWhatsAppTextShared(text: String) {
        val categories = Category.defaultCategories + customCategories.value
        val parsed = SmartExpenseParser.parse(text, categories)
        _sharedParsedExpense.value = parsed
    }

    fun dismissSharedExpense() {
        _sharedParsedExpense.value = null
    }
}
