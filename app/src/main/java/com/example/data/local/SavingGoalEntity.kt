package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "saving_goals")
data class SavingGoalEntity(
    @PrimaryKey val id: String = java.util.UUID.randomUUID().toString(),
    val name: String,
    val targetAmount: Double,
    val savedAmount: Double = 0.0,
    val deadline: Long? = null,
    val colorHex: Long = 0xFF43A047L,
    val iconKey: String = "savings",
    val createdAt: Long = System.currentTimeMillis(),
    val isCompleted: Boolean = false
)
