package com.example.data.repository

import com.example.data.local.SavingGoalDao
import com.example.data.local.SavingGoalEntity
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SavingGoalRepository @Inject constructor(private val dao: SavingGoalDao) {

    fun getActiveGoals() = dao.getActiveGoals()

    suspend fun insertGoal(goal: SavingGoalEntity) = dao.insertGoal(goal)

    suspend fun updateGoal(goal: SavingGoalEntity) = dao.updateGoal(goal)

    suspend fun deleteGoal(goal: SavingGoalEntity) = dao.deleteGoal(goal)

    suspend fun addContribution(goalId: String, amount: Double) {
        dao.addContribution(goalId, amount)
        val goal = dao.getGoalById(goalId) ?: return
        if (goal.savedAmount >= goal.targetAmount) {
            dao.updateGoal(goal.copy(isCompleted = true))
        }
    }
}
