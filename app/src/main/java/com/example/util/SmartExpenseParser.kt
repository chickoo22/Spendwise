package com.example.util

import com.example.data.model.Category
import java.util.Locale

data class ParsedExpense(
    val title: String,
    val amount: Double,
    val categoryId: String,
    val categoryName: String,
    val categoryIcon: String,
    val categoryColor: Long,
    val paymentMethod: String = "UPI",
    val notes: String = "",
    val isIncome: Boolean = false
)

object SmartExpenseParser {
    private val currencyAmountPattern = Regex(
        """(?i)(?:₹|rs\.?|inr|\$|usd|€|eur|£|gbp)\s*([0-9][0-9,]*(?:\.\d{1,2})?)"""
    )
    private val actionAmountPattern = Regex(
        """(?i)\b(?:paid|spent|debited|charged|payment(?:\s+of)?|amount|transferred?|sent|withdrawn|deducted)\b\s*(?:is|:|of|by)?\s*([0-9][0-9,]*(?:\.\d{1,2})?)"""
    )
    private val colonAmountPattern = Regex(
        """(?i)\b(?:amount|total|txn(?:\s+amount)?|transaction(?:\s+amount)?|payment)\s*(?:is\s*|[:=])\s*([0-9][0-9,]*(?:\.\d{1,2})?)"""
    )
    private val merchantPattern = Regex(
        """(?i)\b(?:paid|payment(?:\s+of)?|spent|debited|charged)\b.*?\b(?:to|at|for)\s+([a-z][a-z0-9 .&'_-]{1,60})"""
    )
    private val trailingMerchantDetails = Regex(
        """(?i)\s+(?:via|using|on|ref(?:erence)?|txn(?:\s*id)?|transaction|upi(?:\s*id)?|from|avl\.?\s*bal).*"""
    )

    private val incomePatterns = listOf(
        Regex("""(?i)\bcredited to your\b"""),
        Regex("""(?i)\bhas been credited\b"""),
        Regex("""(?i)\bsuccessfully credited\b"""),
        Regex("""(?i)\bamount credited\b"""),
        Regex("""(?i)\bmoney received\b"""),
        Regex("""(?i)\breceived from\b"""),
        Regex("""(?i)\brefund\b"""),
        Regex("""(?i)\bcashback\b"""),
        Regex("""(?i)\badded to your\b"""),
        Regex("""(?i)\breversal\b"""),
    )

    private val categoryKeywords = mapOf(
        "food" to listOf("food", "dinner", "lunch", "coffee", "restaurant", "cafe", "starbucks", "meal", "swiggy", "zomato", "eatclub", "dominos", "mcdonalds", "kfc", "burger king", "pizza hut", "bakery", "tiffin", "briyani"),
        "groceries" to listOf("grocery", "supermarket", "vegetable", "fruit", "milk", "store", "market", "mart", "blinkit", "instamart", "zepto", "bigbasket", "dunzo", "dmart", "reliance smart", "provision"),
        "transport" to listOf("uber", "ola", "rapido", "taxi", "metro", "train", "bus", "fuel", "petrol", "diesel", "gas", "transit", "cab", "auto", "irctc", "toll", "fastag"),
        "shopping" to listOf("shop", "nike", "clothes", "amazon", "mall", "purchase", "bought", "flipkart", "myntra", "ajio", "nykaa", "zudio", "meesho", "decathlon", "zara", "h&m"),
        "housing" to listOf("rent", "apartment", "housing", "society maintenance"),
        "utilities" to listOf("electric", "water", "bill", "wifi", "internet", "utility", "electricity", "recharge", "jio", "airtel", "vi", "vodafone", "broadband", "dth", "bescom", "tneb"),
        "entertainment" to listOf("movie", "cinema", "game", "concert", "show", "ticket", "bookmyshow", "pvr", "inox", "gaming"),
        "health" to listOf("pharmacy", "doctor", "medical", "hospital", "vitamin", "medicine", "apollo", "1mg", "netmeds", "pharmeasy", "clinic"),
        "education" to listOf("course", "book", "tuition", "class", "school", "college", "udemy", "coursera"),
        "travel" to listOf("hotel", "flight", "booking", "travel", "vacation", "makemytrip", "goibibo", "yatra", "cleartrip", "agoda", "airbnb"),
        "subscriptions" to listOf("netflix", "spotify", "subscription", "prime", "membership", "youtube", "hotstar")
    )

    fun parse(text: String, availableCategories: List<Category>): ParsedExpense {
        val normalized = text.replace('\u00A0', ' ').trim()
        val lower = normalized.lowercase(Locale.ROOT)
        val amount = extractAmount(normalized)
        
        val isIncome = incomePatterns.any { it.containsMatchIn(lower) }
        val category = if (isIncome) {
            availableCategories.find { Category.incomeCategories.any { inc -> inc.id == it.id } }
                ?: Category.incomeCategories.first()
        } else {
            findCategory(lower, availableCategories)
        }
        val title = if (isIncome) {
            "Money Credited"
        } else {
            extractMerchant(normalized).ifBlank { category.name }
        }

        return ParsedExpense(
            title = title,
            amount = amount,
            categoryId = category.id,
            categoryName = category.name,
            categoryIcon = category.iconKey,
            categoryColor = category.colorHex,
            paymentMethod = detectPaymentMethod(lower),
            notes = text,
            isIncome = isIncome
        )
    }

    private fun extractAmount(text: String): Double {
        val match = currencyAmountPattern.find(text)
            ?: actionAmountPattern.find(text)
            ?: colonAmountPattern.find(text)
            ?: return 0.0
        return match.groupValues[1].replace(",", "").toDoubleOrNull() ?: 0.0
    }

    private fun extractMerchant(text: String): String {
        val rawMerchant = merchantPattern.find(text)?.groupValues?.getOrNull(1).orEmpty()
        return rawMerchant
            .replace(trailingMerchantDetails, "")
            .trim(' ', '.', ',', ':', ';', '-')
            .take(60)
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
    }

    private fun detectPaymentMethod(lower: String): String = when {
        "upi" in lower || "gpay" in lower || "google pay" in lower || "phonepe" in lower || "paytm" in lower -> "UPI"
        "card" in lower || "credit card" in lower || "debit card" in lower -> "Card"
        "cash" in lower -> "Cash"
        "transfer" in lower || "neft" in lower || "imps" in lower || "bank" in lower -> "Transfer"
        else -> "UPI"
    }

    private fun findCategory(lower: String, categories: List<Category>): Category {
        val bestMatch = categories.maxByOrNull { category ->
            val builtInMatches = categoryKeywords[category.id].orEmpty().count { keyword -> keyword in lower }
            val customNameMatch = if (category.isCustom && category.name.lowercase(Locale.ROOT) in lower) 1 else 0
            builtInMatches + customNameMatch
        }
        val hasMatch = bestMatch?.let { category ->
            categoryKeywords[category.id].orEmpty().any { it in lower } ||
                (category.isCustom && category.name.lowercase(Locale.ROOT) in lower)
        } == true
        return if (hasMatch) bestMatch!! else categories.firstOrNull() ?: Category.defaultCategories.first()
    }
}
