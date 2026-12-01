package com.example.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppSettingsManager @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    companion object {
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val CURRENCY_CODE = stringPreferencesKey("currency_code")
        val CURRENCY_SYMBOL = stringPreferencesKey("currency_symbol")
        val MONTHLY_INCOME = doublePreferencesKey("monthly_income")
        val DAILY_ALERT_PERCENTAGE = intPreferencesKey("daily_alert_percentage")
        val REMINDER_ENABLED = booleanPreferencesKey("reminder_enabled")
        val REMINDER_HOUR = intPreferencesKey("reminder_hour")
        val REMINDER_MINUTE = intPreferencesKey("reminder_minute")
    }

    val appLockEnabledFlow: Flow<Boolean> = dataStore.data.map { it[APP_LOCK_ENABLED] ?: false }
    val currencyCodeFlow: Flow<String> = dataStore.data.map { it[CURRENCY_CODE] ?: "USD" }
    val currencySymbolFlow: Flow<String> = dataStore.data.map { it[CURRENCY_SYMBOL] ?: "$" }
    val monthlyIncomeFlow: Flow<Double> = dataStore.data.map { it[MONTHLY_INCOME] ?: 0.0 }
    val dailyAlertPercentageFlow: Flow<Int> = dataStore.data.map { it[DAILY_ALERT_PERCENTAGE] ?: 80 }
    val reminderEnabledFlow: Flow<Boolean> = dataStore.data.map { it[REMINDER_ENABLED] ?: false }
    val reminderHourFlow: Flow<Int> = dataStore.data.map { it[REMINDER_HOUR] ?: 21 }
    val reminderMinuteFlow: Flow<Int> = dataStore.data.map { it[REMINDER_MINUTE] ?: 0 }

    suspend fun setAppLockEnabled(enabled: Boolean) {
        dataStore.edit { it[APP_LOCK_ENABLED] = enabled }
    }

    suspend fun setCurrency(code: String, symbol: String) {
        dataStore.edit { prefs ->
            prefs[CURRENCY_CODE] = code
            prefs[CURRENCY_SYMBOL] = symbol
        }
    }

    suspend fun setMonthlyIncome(income: Double) {
        dataStore.edit { it[MONTHLY_INCOME] = income }
    }

    suspend fun setDailyAlertPercentage(percentage: Int) {
        dataStore.edit { it[DAILY_ALERT_PERCENTAGE] = percentage }
    }

    suspend fun setReminderEnabled(enabled: Boolean) {
        dataStore.edit { it[REMINDER_ENABLED] = enabled }
    }

    suspend fun setReminderTime(hour: Int, minute: Int) {
        dataStore.edit { prefs ->
            prefs[REMINDER_HOUR] = hour
            prefs[REMINDER_MINUTE] = minute
        }
    }

    suspend fun clearAll() {
        dataStore.edit { it.clear() }
    }
}
