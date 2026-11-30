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
    }

    val appLockEnabledFlow: Flow<Boolean> = dataStore.data.map { it[APP_LOCK_ENABLED] ?: false }
    val currencyCodeFlow: Flow<String> = dataStore.data.map { it[CURRENCY_CODE] ?: "USD" }
    val currencySymbolFlow: Flow<String> = dataStore.data.map { it[CURRENCY_SYMBOL] ?: "$" }
    val monthlyIncomeFlow: Flow<Double> = dataStore.data.map { it[MONTHLY_INCOME] ?: 0.0 }
    val dailyAlertPercentageFlow: Flow<Int> = dataStore.data.map { it[DAILY_ALERT_PERCENTAGE] ?: 80 }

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

    suspend fun clearAll() {
        dataStore.edit { it.clear() }
    }
}
