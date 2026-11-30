package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.data.local.ExpenseEntity
import com.example.data.model.AvailableCurrencies
import com.example.data.model.Category
import com.example.data.model.CategoryBudgetProgress
import com.example.data.model.Currency
import com.example.data.model.OverallBudgetSummary
import com.example.data.repository.ExpenseRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar
import javax.inject.Inject

data class BudgetUiState(
    val isLoading: Boolean = true,
    val budgetProgressList: List<CategoryBudgetProgress> = emptyList(),
    val overallSummary: OverallBudgetSummary = OverallBudgetSummary(0.0, 0.0, 0.0, 0f, 0, 0, 0, 0, 0, 0.0),
    val availableCategories: List<Category> = emptyList(),
    val currentCurrency: Currency = AvailableCurrencies.default,
    val selectedYear: Int = 0,
    val selectedMonth: Int = 0,
    val monthTitle: String = ""
)

@HiltViewModel
class BudgetViewModel @Inject constructor(
    application: Application,
    repository: ExpenseRepository,
    appSettingsManager: com.example.data.local.AppSettingsManager
) : ExpenseViewModel(application, repository, appSettingsManager) {

    private val categoryBudgetProgressList: StateFlow<List<CategoryBudgetProgress>> = combine(
        allExpenses,
        allBudgets,
        customCategories,
        selectedYear,
        selectedMonth
    ) { expenses, budgets, customCats, year, month ->
        calculateBudgetProgress(expenses,  budgets, customCats, year, month)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val overallBudgetSummary: StateFlow<OverallBudgetSummary> = combine(
        categoryBudgetProgressList,
        selectedYear,
        selectedMonth
    ) { budgetList, year, month ->
        calculateOverallBudgetSummary(budgetList, year, month)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        calculateOverallBudgetSummary(emptyList(), calendarInstance.get(Calendar.YEAR), calendarInstance.get(Calendar.MONTH))
    )

    val uiState: StateFlow<BudgetUiState> = combine(
        categoryBudgetProgressList,
        overallBudgetSummary,
        customCategories,
        combine(currentCurrency, selectedYear, selectedMonth, monthlyAnalytics) { currency, year, month, analytics ->
            listOf(currency, year, month, analytics.monthTitle)
        }
    ) { progressList, summary, customCats, otherParams ->
        val currency = otherParams[0] as Currency
        val year = otherParams[1] as Int
        val month = otherParams[2] as Int
        val monthTitle = otherParams[3] as String

        BudgetUiState(
            isLoading = false,
            budgetProgressList = progressList,
            overallSummary = summary,
            availableCategories = Category.defaultCategories + customCats,
            currentCurrency = currency,
            selectedYear = year,
            selectedMonth = month,
            monthTitle = monthTitle
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        BudgetUiState(isLoading = true)
    )

    fun setCategoryBudget(categoryId: String, monthlyLimit: Double) {
        viewModelScope.launch {
            repository.setCategoryBudget(categoryId, monthlyLimit)
        }
    }

    fun removeCategoryBudget(categoryId: String) {
        viewModelScope.launch {
            repository.deleteCategoryBudget(categoryId)
        }
    }

    internal fun calculateBudgetProgress(
        allExpenses: List<ExpenseEntity>,
        budgets: List<com.example.data.local.CategoryBudgetEntity>,
        customCategories: List<Category>,
        year: Int,
        month: Int
    ): List<CategoryBudgetProgress> {
        val cal = Calendar.getInstance()
        val allAvailableCategories = (Category.defaultCategories + customCategories).distinctBy { it.id }

        val currentMonthExpenses = allExpenses.filter { item ->
            cal.timeInMillis = item.timestamp
            cal.get(Calendar.YEAR) == year && cal.get(Calendar.MONTH) == month && !item.isIncome
        }

        val spentByCategory = currentMonthExpenses.groupBy { it.categoryId }
            .mapValues { (_, items) -> items.sumOf { it.amount } }

        val budgetMap = budgets.associateBy { it.categoryId }

        return allAvailableCategories.map { cat ->
            val budget = budgetMap[cat.id]
            val hasBudget = budget != null
            val limit = budget?.monthlyLimit ?: 0.0
            val spent = spentByCategory[cat.id] ?: 0.0
            val remaining = if (hasBudget) limit - spent else 0.0
            val pct = if (hasBudget && limit > 0) (spent / limit).toFloat() else 0f
            val isExceeded = hasBudget && spent > limit
            val isNearLimit = hasBudget && !isExceeded && pct >= 0.80f

            CategoryBudgetProgress(
                categoryId = cat.id,
                categoryName = cat.name,
                categoryIconKey = cat.iconKey,
                colorHex = cat.colorHex,
                monthlyLimit = limit,
                spentAmount = spent,
                remainingAmount = remaining,
                progressPercentage = pct,
                isExceeded = isExceeded,
                isNearLimit = isNearLimit,
                hasBudget = hasBudget
            )
        }.sortedWith(
            compareByDescending<CategoryBudgetProgress> { it.hasBudget }
                .thenByDescending { it.isExceeded }
                .thenByDescending { it.progressPercentage }
        )
    }

    internal fun calculateOverallBudgetSummary(
        budgetList: List<CategoryBudgetProgress>,
        year: Int,
        month: Int
    ): OverallBudgetSummary {
        val budgeted = budgetList.filter { it.hasBudget }
        val totalBudget = budgeted.sumOf { it.monthlyLimit }
        val totalSpent = budgeted.sumOf { it.spentAmount }
        val totalRemaining = totalBudget - totalSpent
        val overallPct = if (totalBudget > 0) (totalSpent / totalBudget).toFloat() else 0f

        val exceededCount = budgeted.count { it.isExceeded }
        val warningCount = budgeted.count { it.isNearLimit }
        val onTrackCount = budgeted.count { !it.isExceeded && !it.isNearLimit }

        val cal = Calendar.getInstance()
        val nowYear = cal.get(Calendar.YEAR)
        val nowMonth = cal.get(Calendar.MONTH)
        val nowDay = cal.get(Calendar.DAY_OF_MONTH)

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
            budgetedCategoryCount = budgeted.size,
            exceededCount = exceededCount,
            warningCount = warningCount,
            onTrackCount = onTrackCount,
            daysRemainingInMonth = daysRemaining,
            dailyBudgetRemaining = dailyBudgetRemaining
        )
    }
}
