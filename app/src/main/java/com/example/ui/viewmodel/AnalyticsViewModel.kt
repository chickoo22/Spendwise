package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.data.local.ExpenseEntity
import com.example.data.local.RecurringExpenseEntity
import com.example.data.model.MonthlyAnalytics
import com.example.data.repository.ExpenseRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class AnalyticsUiState(
    val isLoading: Boolean = false,
    val analytics: MonthlyAnalytics? = null,
    val expenses: List<ExpenseEntity> = emptyList(),
    val selectedYear: Int = 0,
    val selectedMonth: Int = 0,
    val monthlyBudget: Double = 0.0,
    val recurringExpenses: List<RecurringExpenseEntity> = emptyList()
)

@HiltViewModel
class AnalyticsViewModel @Inject constructor(
    application: Application,
    repository: ExpenseRepository,
    appSettingsManager: com.example.data.local.AppSettingsManager
) : ExpenseViewModel(application, repository, appSettingsManager) {

    val uiState: StateFlow<AnalyticsUiState> = combine(
        monthlyAnalytics,
        allExpenses,
        selectedYear,
        selectedMonth,
        monthlyIncome
    ) { analytics, expenses, year, month, income ->
        AnalyticsUiState(
            isLoading = false,
            analytics = analytics,
            expenses = expenses,
            selectedYear = year,
            selectedMonth = month,
            monthlyBudget = income
        )
    }.combine(allRecurringExpenses) { state, recurring ->
        state.copy(recurringExpenses = recurring)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AnalyticsUiState(isLoading = true)
    )
}
