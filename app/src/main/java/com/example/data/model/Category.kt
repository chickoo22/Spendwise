package com.example.data.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Work
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

data class Category(
    val id: String,
    val name: String,
    val iconKey: String,
    val colorHex: Long,
    val isCustom: Boolean = false
) {
    val color: Color get() = Color(colorHex)

    fun getIcon(): ImageVector = getIconForKey(iconKey)

    companion object {
        fun getIconForKey(key: String): ImageVector {
            return when (key) {
                "restaurant" -> Icons.Default.Restaurant
                "groceries" -> Icons.Default.ShoppingCart
                "salary" -> Icons.Default.Work
                "investment" -> Icons.Default.TrendingUp
                "bonus" -> Icons.Default.Star
                "interest" -> Icons.Default.Percent
                "transport" -> Icons.Default.DirectionsCar
                "housing" -> Icons.Default.Home
                "utilities" -> Icons.Default.Bolt
                "entertainment" -> Icons.Default.Movie
                "shopping" -> Icons.Default.ShoppingBag
                "health" -> Icons.Default.LocalHospital
                "education" -> Icons.Default.School
                "travel" -> Icons.Default.Flight
                "subscriptions" -> Icons.Default.Smartphone
                "wellness" -> Icons.Default.Spa
                "finance" -> Icons.Default.AccountBalance
                "savings" -> Icons.Default.Savings
                else -> Icons.Default.MoreHoriz
            }
        }

        val defaultCategories = listOf(
            Category("food", "Food & Dining", "restaurant", 0xFFE53935L),       // red
            Category("groceries", "Groceries", "groceries", 0xFF43A047L),       // green
            Category("transport", "Transportation", "transport", 0xFF1E88E5L),  // blue
            Category("housing", "Housing & Rent", "housing", 0xFF8E24AAL),      // purple
            Category("utilities", "Bills & Utilities", "utilities", 0xFFF4511EL), // deep orange
            Category("entertainment", "Entertainment", "entertainment", 0xFFD81B60L), // pink
            Category("shopping", "Shopping", "shopping", 0xFF039BE5L),          // light blue
            Category("health", "Health & Medical", "health", 0xFF00897BL),      // teal
            Category("education", "Education", "education", 0xFF3949ABL),       // indigo
            Category("travel", "Travel & Vacation", "travel", 0xFF00ACC1L),     // cyan
            Category("subscriptions", "Subscriptions", "subscriptions", 0xFF7CB342L) // light green
        )

        val incomeCategories = listOf(
            Category("salary", "Salary", "salary", 0xFF43A047L),
            Category("investment", "Investment", "investment", 0xFF1E88E5L),
            Category("bonus", "Bonus", "bonus", 0xFFE53935L),
            Category("interest_income", "Interest Income", "interest", 0xFF8E24AAL),
            Category("rental_income", "Rental Income", "housing", 0xFF00897BL)
        )

        fun findById(id: String, customCategories: List<Category> = emptyList()): Category {
            return (defaultCategories + incomeCategories + customCategories).firstOrNull { it.id == id }
                ?: defaultCategories.first()
        }
    }
}
