package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.data.local.ExpenseEntity
import com.example.data.local.RecurringExpenseEntity
import com.example.data.model.Category
import com.example.data.model.Currency
import com.example.data.model.MonthlyAnalytics
import com.example.data.repository.ExpenseRepository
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
    val selectedCategoryFilter: String? = null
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
        combine(_searchQuery, _selectedCategoryFilter) { q, f -> Pair(q, f) }
    ) { arr1, arr2, filters ->
        val allExpensesList = arr1[1] as List<ExpenseEntity>
        val query = filters.first
        val categoryFilter = filters.second

        val filteredExpenses = allExpensesList.filter { expense ->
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
            availableCategories = Category.defaultCategories + (arr1[3] as List<Category>),
            selectedYear = arr2[0] as Int,
            selectedMonth = arr2[1] as Int,
            recurringExpenses = arr2[2] as List<RecurringExpenseEntity>,
            sharedParsedExpense = arr2[3] as ParsedExpense?,
            searchQuery = query,
            selectedCategoryFilter = categoryFilter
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
}
