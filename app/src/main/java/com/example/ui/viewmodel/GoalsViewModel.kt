package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.SavingGoalEntity
import com.example.data.local.UserSettingDao
import com.example.data.repository.SavingGoalRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class GoalsViewModel @Inject constructor(
    private val repository: SavingGoalRepository,
    private val userSettingDao: UserSettingDao
) : ViewModel() {

    val goals = repository.getActiveGoals()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val currencySymbol: kotlinx.coroutines.flow.StateFlow<String> =
        userSettingDao.getSetting("currency_symbol")
            .map { it ?: "₹" }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "₹")

    fun addGoal(name: String, target: Double, deadline: Long?, colorHex: Long, iconKey: String) {
        viewModelScope.launch {
            repository.insertGoal(
                SavingGoalEntity(
                    name = name,
                    targetAmount = target,
                    deadline = deadline,
                    colorHex = colorHex,
                    iconKey = iconKey
                )
            )
        }
    }

    fun updateGoal(goal: SavingGoalEntity) {
        viewModelScope.launch { repository.updateGoal(goal) }
    }

    fun addContribution(goalId: String, amount: Double) {
        viewModelScope.launch { repository.addContribution(goalId, amount) }
    }

    fun deleteGoal(goal: SavingGoalEntity) {
        viewModelScope.launch { repository.deleteGoal(goal) }
    }

    fun getCurrencySymbol(): String = currencySymbol.value
}
