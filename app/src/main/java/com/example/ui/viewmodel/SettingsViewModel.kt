package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.viewModelScope
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.data.model.AvailableCurrencies
import com.example.data.model.Category
import com.example.data.model.Currency
import com.example.data.repository.ExpenseRepository
import com.example.worker.DailyReminderWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import com.example.data.local.ExpenseEntity
import com.example.data.local.RecurringExpenseEntity
import java.util.Calendar
import java.util.concurrent.TimeUnit

data class SettingsUiState(
    val isLoading: Boolean = true,
    val currentCurrency: Currency = AvailableCurrencies.default,
    val customCategories: List<Category> = emptyList(),
    val allExpenses: List<ExpenseEntity> = emptyList(),
    val selectedYear: Int = 2026,
    val selectedMonth: Int = 0,
    val monthTitle: String = "",
    val recurringList: List<RecurringExpenseEntity> = emptyList(),
    val appLockEnabled: Boolean = false,
    val isOnboarded: Boolean? = null,
    val monthlyIncome: Double = 0.0,
    val dailyAlertPercentage: Int = 80
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    application: Application,
    repository: ExpenseRepository,
    appSettingsManager: com.example.data.local.AppSettingsManager
) : ExpenseViewModel(application, repository, appSettingsManager) {

    val uiState: StateFlow<SettingsUiState> = combine(
        combine(currentCurrency, customCategories, allExpenses) { a, b, c -> Triple(a, b, c) },
        combine(selectedYear, selectedMonth, monthlyAnalytics) { a, b, c -> Triple(a, b, c) },
        combine(allRecurringExpenses, appLockEnabled, isOnboarded) { a, b, c -> Triple(a, b, c) },
        combine(monthlyIncome, dailyAlertPercentage) { income, pct -> Pair(income, pct) }
    ) { t1, t2, t3, t4 ->
        SettingsUiState(
            isLoading = false,
            currentCurrency = t1.first,
            customCategories = t1.second,
            allExpenses = t1.third,
            selectedYear = t2.first,
            selectedMonth = t2.second,
            monthTitle = t2.third.monthTitle,
            recurringList = t3.first,
            appLockEnabled = t3.second,
            isOnboarded = t3.third,
            monthlyIncome = t4.first,
            dailyAlertPercentage = t4.second
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SettingsUiState(isLoading = true)
    )

    fun completeOnboardingWithCurrency(currency: Currency) {
        viewModelScope.launch {
            appSettingsManager.setCurrency(currency.code, currency.symbol)
            repository.saveCurrency(currency)
            _isOnboarded.value = true
        }
    }

    fun updateCurrency(currency: Currency) {
        viewModelScope.launch {
            if (repository.hasExpenses()) return@launch
            appSettingsManager.setCurrency(currency.code, currency.symbol)
            repository.saveCurrency(currency)
        }
    }

    fun setAppLockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            appSettingsManager.setAppLockEnabled(enabled)
        }
    }

    fun addCustomCategory(name: String, iconKey: String, colorHex: Long) {
        viewModelScope.launch {
            val id = "custom_" + System.currentTimeMillis()
            val category = Category(id = id, name = name, iconKey = iconKey, colorHex = colorHex, isCustom = true)
            repository.addCustomCategory(category)
        }
    }

    fun deleteCustomCategory(id: String) {
        viewModelScope.launch {
            repository.deleteCustomCategory(id)
        }
    }



    fun saveReminderSettings(enabled: Boolean, hour: Int, minute: Int) {
        viewModelScope.launch {
            appSettingsManager.setReminderEnabled(enabled)
            if (enabled) {
                appSettingsManager.setReminderTime(hour, minute)
                scheduleDailyReminder(hour, minute)
            } else {
                WorkManager.getInstance(getApplication()).cancelUniqueWork("daily_reminder")
            }
        }
    }

    private fun scheduleDailyReminder(hour: Int, minute: Int) {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (!target.after(now)) target.add(Calendar.DAY_OF_MONTH, 1)
        val delay = target.timeInMillis - now.timeInMillis

        val request = PeriodicWorkRequestBuilder<DailyReminderWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .build()

        WorkManager.getInstance(getApplication()).enqueueUniquePeriodicWork(
            "daily_reminder",
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun clearAllData() {
        viewModelScope.launch {
            repository.clearAllData()
            appSettingsManager.clearAll()
            _isOnboarded.value = false
        }
    }
}
