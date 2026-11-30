package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.data.local.CategoryBudgetEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.RecurringExpenseEntity
import com.example.data.model.Category
import com.example.data.model.Currency
import com.example.data.model.MonthlyAnalytics
import com.example.data.model.OverallBudgetSummary
import com.example.data.repository.ExpenseRepository
import java.util.Calendar
import com.example.util.ParsedExpense
import com.example.util.SmartExpenseParser
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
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
    val searchQuery: String = "",
    val selectedCategoryFilter: String? = null,
    val totalExpenseCount: Int = 0,
    val overallBudgetSummary: OverallBudgetSummary? = null
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    application: Application,
    repository: ExpenseRepository,
    appSettingsManager: com.example.data.local.AppSettingsManager
) : ExpenseViewModel(application, repository, appSettingsManager) {

    private val _sharedParsedExpense = MutableStateFlow<ParsedExpense?>(null)
    private val _searchQuery = MutableStateFlow("")
    private val _selectedCategoryFilter = MutableStateFlow<String?>(null)

    val uiState: StateFlow<HomeUiState> = combine(
        combine(monthlyAnalytics, allExpenses, currentCurrency, customCategories) { a, e, c, cc ->
            arrayOf(a, e, c, cc)
        },
        combine(selectedYear, selectedMonth, allRecurringExpenses, _sharedParsedExpense) { y, m, r, s ->
            arrayOf(y, m, r, s)
        },
        combine(_searchQuery, _selectedCategoryFilter) { q, f -> Pair(q, f) },
        allBudgets
    ) { arr1, arr2, filters, budgets ->
        val allExpensesList = arr1[1] as List<ExpenseEntity>
        val customCats = arr1[3] as List<Category>
        val year = arr2[0] as Int
        val month = arr2[1] as Int
        val query = filters.first
        val categoryFilter = filters.second

        val filteredExpenses = allExpensesList.filter { expense ->
            val matchesQuery = query.isBlank() ||
                expense.title.contains(query, ignoreCase = true) ||
                expense.notes.contains(query, ignoreCase = true)
            val matchesCategory = categoryFilter == null || expense.categoryId == categoryFilter
            matchesQuery && matchesCategory
        }

        val budgetSummary = computeBudgetSummary(allExpensesList, budgets, customCats, year, month)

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
            totalExpenseCount = allExpensesList.size,
            overallBudgetSummary = budgetSummary
        )
    }.stateIn(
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

    private fun computeBudgetSummary(
        expenses: List<ExpenseEntity>,
        budgets: List<CategoryBudgetEntity>,
        customCats: List<Category>,
        year: Int,
        month: Int
    ): OverallBudgetSummary? {
        val budgetMap = budgets.associateBy { it.categoryId }
        if (budgetMap.isEmpty()) return null

        val cal = Calendar.getInstance()
        val monthExpenses = expenses.filter { item ->
            cal.timeInMillis = item.timestamp
            cal.get(Calendar.YEAR) == year && cal.get(Calendar.MONTH) == month && !item.isIncome
        }
        val spentByCategory = monthExpenses.groupBy { it.categoryId }
            .mapValues { (_, items) -> items.sumOf { it.amount } }

        val allCats = (Category.defaultCategories + customCats).distinctBy { it.id }
        var totalBudget = 0.0
        var totalSpent = 0.0
        var exceededCount = 0
        var warningCount = 0
        var onTrackCount = 0
        var budgetedCount = 0

        for (cat in allCats) {
            val budget = budgetMap[cat.id] ?: continue
            budgetedCount++
            val limit = budget.monthlyLimit
            val spent = spentByCategory[cat.id] ?: 0.0
            totalBudget += limit
            totalSpent += spent
            val pct = if (limit > 0) (spent / limit).toFloat() else 0f
            when {
                spent > limit -> exceededCount++
                pct >= 0.80f -> warningCount++
                else -> onTrackCount++
            }
        }

        if (budgetedCount == 0) return null

        val totalRemaining = totalBudget - totalSpent
        val overallPct = if (totalBudget > 0) (totalSpent / totalBudget).toFloat() else 0f

        val nowCal = Calendar.getInstance()
        val nowYear = nowCal.get(Calendar.YEAR)
        val nowMonth = nowCal.get(Calendar.MONTH)
        val nowDay = nowCal.get(Calendar.DAY_OF_MONTH)
        cal.set(Calendar.YEAR, year)
        cal.set(Calendar.MONTH, month)
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val daysRemaining = when {
            year < nowYear || (year == nowYear && month < nowMonth) -> 0
            year == nowYear && month == nowMonth -> (daysInMonth - nowDay + 1).coerceAtLeast(1)
            else -> daysInMonth
        }
        val dailyBudgetRemaining = if (daysRemaining > 0 && totalRemaining > 0) {
            totalRemaining / daysRemaining
        } else 0.0

        return OverallBudgetSummary(
            totalBudget = totalBudget,
            totalSpentInBudgetedCategories = totalSpent,
            totalRemaining = totalRemaining,
            overallPercentage = overallPct,
            budgetedCategoryCount = budgetedCount,
            exceededCount = exceededCount,
            warningCount = warningCount,
            onTrackCount = onTrackCount,
            daysRemainingInMonth = daysRemaining,
            dailyBudgetRemaining = dailyBudgetRemaining
        )
    }
}
