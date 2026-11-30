package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.data.local.ExpenseEntity
import com.example.data.model.Category
import com.example.data.model.Currency
import com.example.data.model.AvailableCurrencies
import com.example.data.repository.ExpenseRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class TransactionsUiState(
    val isLoading: Boolean = true,
    val allExpenses: List<ExpenseEntity> = emptyList(),
    val currentCurrency: Currency = AvailableCurrencies.default,
    val availableCategories: List<Category> = emptyList(),
    val selectedYear: Int = 0,
    val selectedMonth: Int = 0,
    val monthTitle: String = ""
)

@HiltViewModel
class TransactionsViewModel @Inject constructor(
    application: Application,
    repository: ExpenseRepository,
    appSettingsManager: com.example.data.local.AppSettingsManager
) : ExpenseViewModel(application, repository, appSettingsManager) {

    val uiState: StateFlow<TransactionsUiState> = combine(
        allExpenses,
        currentCurrency,
        customCategories,
        combine(selectedYear, selectedMonth, monthlyAnalytics) { y, m, a -> 
            Triple(y, m, a.monthTitle) 
        }
    ) { expenses, currency, customCats, dateInfo ->
        TransactionsUiState(
            isLoading = false,
            allExpenses = expenses,
            currentCurrency = currency,
            availableCategories = Category.defaultCategories + customCats,
            selectedYear = dateInfo.first,
            selectedMonth = dateInfo.second,
            monthTitle = dateInfo.third
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = TransactionsUiState(isLoading = true)
    )
}
