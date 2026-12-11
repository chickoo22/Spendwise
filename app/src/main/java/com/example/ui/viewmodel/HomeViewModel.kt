package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.data.local.ExpenseEntity
import com.example.data.local.RecurringExpenseEntity
import com.example.data.local.SavingGoalEntity
import com.example.data.model.Category
import com.example.data.model.Currency
import com.example.data.model.MonthlyAnalytics
import com.example.data.repository.ExpenseRepository
import com.example.data.repository.SavingGoalRepository
import java.util.Calendar
import com.example.util.ParsedExpense
import com.example.util.SmartExpenseParser
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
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
    val searchQuery: String = "",
    val selectedCategoryFilter: String? = null,
    val totalExpenseCount: Int = 0,
    val monthlyIncome: Double = 0.0,
    val dailyAlertPercentage: Int = 80,
    val topGoal: SavingGoalEntity? = null
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    application: Application,
    repository: ExpenseRepository,
    appSettingsManager: com.example.data.local.AppSettingsManager,
    savingGoalRepository: SavingGoalRepository
) : ExpenseViewModel(application, repository, appSettingsManager) {

    private val _sharedParsedExpense = MutableStateFlow<ParsedExpense?>(null)
    private val _searchQuery = MutableStateFlow("")
    private val _selectedCategoryFilter = MutableStateFlow<String?>(null)
    private val _topGoal = MutableStateFlow<SavingGoalEntity?>(null)

    init {
        viewModelScope.launch(Dispatchers.IO) {
            savingGoalRepository.getActiveGoals().collect { goals ->
                _topGoal.value = goals.minByOrNull { it.deadline ?: Long.MAX_VALUE }
            }
        }
    }

    val uiState: StateFlow<HomeUiState> = combine(
        combine(monthlyAnalytics, allExpenses, currentCurrency, customCategories) { a, e, c, cc ->
            arrayOf(a, e, c, cc)
        },
        combine(selectedYear, selectedMonth, allRecurringExpenses, _sharedParsedExpense) { y, m, r, s ->
            arrayOf(y, m, r, s)
        },
        combine(_searchQuery, _selectedCategoryFilter, _topGoal) { q, f, goal -> Triple(q, f, goal) },
        combine(monthlyIncome, dailyAlertPercentage) { inc, pct -> Pair(inc, pct) }
    ) { arr1, arr2, filters, budget ->

        val allExpensesList = arr1[1] as List<ExpenseEntity>
        val customCats = arr1[3] as List<Category>
        val year = arr2[0] as Int
        val month = arr2[1] as Int
        val query = filters.first
        val categoryFilter = filters.second
        val topGoal = filters.third

        val cal = Calendar.getInstance()
        val monthExpenses = allExpensesList.filter { expense ->
            cal.timeInMillis = expense.timestamp
            cal.get(Calendar.YEAR) == year && cal.get(Calendar.MONTH) == month
        }
        val filteredExpenses = monthExpenses.filter { expense ->
            val matchesQuery = query.isBlank() ||
                expense.title.contains(query, ignoreCase = true) ||
                expense.notes.contains(query, ignoreCase = true)
            val matchesCategory = categoryFilter == null || expense.categoryId == categoryFilter
            matchesQuery && matchesCategory
        }

        HomeUiState(
            isLoading = false,
            analytics = arr1[0] as MonthlyAnalytics,
            expenses = filteredExpenses,
            currentCurrency = arr1[2] as Currency,
            availableCategories = Category.defaultCategories + customCats,
            selectedYear = year,
            selectedMonth = month,
            recurringExpenses = arr2[2] as List<RecurringExpenseEntity>,
            sharedParsedExpense = arr2[3] as ParsedExpense?,
            searchQuery = query,
            selectedCategoryFilter = categoryFilter,
            totalExpenseCount = monthExpenses.size,
            monthlyIncome = budget.first,
            dailyAlertPercentage = budget.second,
            topGoal = topGoal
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

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setCategoryFilter(categoryId: String?) {
        _selectedCategoryFilter.value = categoryId
    }

    fun onWhatsAppTextShared(text: String) {
        val categories = Category.defaultCategories + customCategories.value
        val parsed = SmartExpenseParser.parse(text, categories)
        _sharedParsedExpense.value = parsed
    }

    fun dismissSharedExpense() {
        _sharedParsedExpense.value = null
    }
}
