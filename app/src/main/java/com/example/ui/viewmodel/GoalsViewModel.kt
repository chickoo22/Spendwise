package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.SavingGoalEntity
import com.example.data.local.UserSettingDao
import com.example.data.repository.SavingGoalRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import javax.inject.Inject

@HiltViewModel
class GoalsViewModel @Inject constructor(
    private val repository: SavingGoalRepository,
    private val userSettingDao: UserSettingDao
) : ViewModel() {

    val goals = repository.getActiveGoals()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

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

    fun getCurrencySymbol(): String = runBlocking(Dispatchers.IO) {
        userSettingDao.getSettingDirect("currency_symbol") ?: "₹"
    }
}
