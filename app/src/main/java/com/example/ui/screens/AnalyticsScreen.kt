package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Warning
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.compose.ui.platform.LocalContext
import java.io.File
import java.io.FileOutputStream
import java.util.Calendar
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ExpenseEntity
import com.example.data.local.RecurringExpenseEntity
import com.example.data.model.Category
import com.example.data.model.MonthlyAnalytics
import com.example.ui.components.InteractiveCategoryDonutChart
import com.example.ui.components.InteractiveDailyBarChart
import com.example.ui.components.InteractiveMultiMonthTrendChart
import com.example.ui.components.MonthSelectorHeader
import com.example.ui.viewmodel.AnalyticsUiState

private data class AffiliateOffer(
    val headline: String,
    val subtext: String,
    val url: String,
    val ctaLabel: String = "Explore →",
    val iconType: String = "card"
)

@Composable
fun AnalyticsScreen(
    uiState: AnalyticsUiState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onResetCurrentMonth: () -> Unit,
    onSelectMonth: (year: Int, month: Int) -> Unit,
    formatCurrency: (Double) -> String
) {
    if (uiState.isLoading || uiState.analytics == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }
    
    val analytics = uiState.analytics
    val expenses = uiState.expenses
    val selectedYear = uiState.selectedYear
    val selectedMonth = uiState.selectedMonth
    val monthlyBudget = uiState.monthlyBudget
    val recurringExpenses = uiState.recurringExpenses

    val paymentBreakdown = remember(expenses) {
        val total = expenses.sumOf { it.amount }
        expenses.groupBy { it.paymentMethod }
            .map { (method, items) ->
                val sum = items.sumOf { it.amount }
                val pct = if (total > 0) ((sum / total) * 100.0).toFloat() else 0f
                Triple(method, sum, pct)
            }
            .sortedByDescending { it.second }
    }

    val topExpense = remember(expenses) {
        expenses.maxByOrNull { it.amount }
    }

    Scaffold(contentWindowInsets = WindowInsets(0.dp)) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("analytics_screen_content"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 88.dp)
        ) {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(
                            text = "Insights",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Understand your monthly spending patterns",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    val context = LocalContext.current
                    IconButton(
                        onClick = {
                            val width = 1080
                            val height = 1080
                            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                            val canvas = Canvas(bitmap)
                            
                            canvas.drawColor(android.graphics.Color.parseColor("#0A0A0A"))
                            
                            val paint = android.graphics.Paint().apply {
                                color = android.graphics.Color.WHITE
                                isAntiAlias = true
                            }
                            
                            paint.textSize = 36f
                            paint.isFakeBoldText = true
                            canvas.drawText("DHANASETU  •  FINANCIAL INSIGHTS", 80f, 140f, paint)
                            
                            paint.textSize = 72f
                            paint.isFakeBoldText = true
                            canvas.drawText(analytics.monthTitle, 80f, 250f, paint)
                            
                            paint.strokeWidth = 2f
                            paint.color = android.graphics.Color.parseColor("#333333")
                            canvas.drawLine(80f, 320f, width - 80f, 320f, paint)
                            
                            paint.color = android.graphics.Color.parseColor("#AAAAAA")
                            paint.textSize = 36f
                            paint.isFakeBoldText = false
                            canvas.drawText("TOTAL SPENT", 80f, 440f, paint)
                            
                            paint.color = android.graphics.Color.WHITE
                            paint.textSize = 80f
                            paint.isFakeBoldText = true
                            canvas.drawText(formatCurrency(analytics.totalSpent), 80f, 550f, paint)
                            
                            paint.color = android.graphics.Color.parseColor("#AAAAAA")
                            paint.textSize = 36f
                            paint.isFakeBoldText = false
                            canvas.drawText("TOTAL INCOME", 80f, 700f, paint)
                            
                            paint.color = android.graphics.Color.WHITE
                            paint.textSize = 72f
                            paint.isFakeBoldText = true
                            canvas.drawText(formatCurrency(analytics.totalIncome), 80f, 810f, paint)
                            
                            paint.color = android.graphics.Color.parseColor("#777777")
                            paint.textSize = 32f
                            paint.isFakeBoldText = false
                            canvas.drawText("Minimalist Financial Discipline", 80f, 980f, paint)
                            
                            val cachePath = File(context.cacheDir, "images")
                            cachePath.mkdirs()
                            val file = File(cachePath, "dhanasetu_insight.png")
                            val stream = FileOutputStream(file)
                            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
                            stream.close()
                            
                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "image/png"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                clipData = android.content.ClipData.newUri(context.contentResolver, "Insight", uri)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share Insight"))
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.IosShare,
                            contentDescription = "Share Insights"
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            item {
                MonthSelectorHeader(
                    currentYear = selectedYear,
                    currentMonth = selectedMonth,
                    monthTitle = analytics.monthTitle,
                    onPrevious = onPreviousMonth,
                    onNext = onNextMonth,
                    onResetCurrentMonth = onResetCurrentMonth,
                    onSelectMonth = onSelectMonth
                )
                Spacer(modifier = Modifier.height(18.dp))
            }

            // ── Smart Insights ──────────────────────────────────────────────
            if (analytics.transactionCount > 0) {
            item {
                val currentMonthExpenses = remember(expenses, selectedYear, selectedMonth) {
                    expenses.filter { !it.isIncome }.filter { exp ->
                        val c = Calendar.getInstance().apply { timeInMillis = exp.timestamp }
                        c.get(Calendar.YEAR) == selectedYear && c.get(Calendar.MONTH) == selectedMonth
                    }
                }
                val prevMonth = if (selectedMonth == 0) 11 else selectedMonth - 1
                val prevYear  = if (selectedMonth == 0) selectedYear - 1 else selectedYear
                val prevMonthExpenses = remember(expenses, selectedYear, selectedMonth) {
                    expenses.filter { !it.isIncome }.filter { exp ->
                        val c = Calendar.getInstance().apply { timeInMillis = exp.timestamp }
                        c.get(Calendar.YEAR) == prevYear && c.get(Calendar.MONTH) == prevMonth
                    }
                }
                val prevMonthCatTotals = remember(prevMonthExpenses) {
                    prevMonthExpenses.groupBy { it.categoryId }.mapValues { (_, v) -> v.sumOf { it.amount } }
                }
                val biggestTrend = remember(analytics.categoryBreakdowns, prevMonthCatTotals) {
                    analytics.categoryBreakdowns.mapNotNull { cat ->
                        val prev = prevMonthCatTotals[cat.categoryId] ?: return@mapNotNull null
                        if (prev == 0.0) return@mapNotNull null
                        val pct = ((cat.totalAmount - prev) / prev) * 100.0
                        Triple(cat.categoryName, pct, cat.totalAmount to prev)
                    }.maxByOrNull { kotlin.math.abs(it.second) }
                }
                val topMerchant = remember(currentMonthExpenses) {
                    currentMonthExpenses.groupBy { it.title }
                        .mapValues { (_, v) -> v.sumOf { it.amount } to v.size }
                        .maxByOrNull { it.value.first }
                }
                val activeRecurring = remember(recurringExpenses) {
                    recurringExpenses.filter { it.isActive }
                }
                val daysInMonth = remember(selectedYear, selectedMonth) {
                    Calendar.getInstance().apply { set(selectedYear, selectedMonth, 1) }
                        .getActualMaximum(Calendar.DAY_OF_MONTH)
                }
                val today = Calendar.getInstance()
                val daysElapsed = remember(selectedYear, selectedMonth) {
                    if (today.get(Calendar.YEAR) == selectedYear && today.get(Calendar.MONTH) == selectedMonth)
                        today.get(Calendar.DAY_OF_MONTH)
                    else daysInMonth
                }
                val daysRemaining = (daysInMonth - daysElapsed).coerceAtLeast(0)
                val dailyBurnRate = if (daysElapsed > 0) analytics.totalSpent / daysElapsed else 0.0
                val daysUntilBudgetGone = if (monthlyBudget > 0 && dailyBurnRate > 0)
                    ((monthlyBudget - analytics.totalSpent) / dailyBurnRate).toInt() else -1

                // Affiliate targeting — all evaluated on-device, no data leaves the device
                val foodCategoryIds = remember(analytics.categoryBreakdowns) {
                    analytics.categoryBreakdowns
                        .filter { it.categoryName.contains("Food", ignoreCase = true) ||
                                  it.categoryName.contains("Dining", ignoreCase = true) }
                        .map { it.categoryId }.toSet()
                }
                val foodTotal = remember(currentMonthExpenses, foodCategoryIds) {
                    currentMonthExpenses.filter { it.categoryId in foodCategoryIds }.sumOf { it.amount }
                }
                val shoppingCategoryIds = remember(analytics.categoryBreakdowns) {
                    analytics.categoryBreakdowns
                        .filter { it.categoryName.contains("Shopping", ignoreCase = true) }
                        .map { it.categoryId }.toSet()
                }
                val shoppingTotal = remember(currentMonthExpenses, shoppingCategoryIds) {
                    currentMonthExpenses.filter { it.categoryId in shoppingCategoryIds }.sumOf { it.amount }
                }
                val travelCategoryIds = remember(analytics.categoryBreakdowns) {
                    analytics.categoryBreakdowns
                        .filter { it.categoryName.contains("Travel", ignoreCase = true) ||
                                  it.categoryName.contains("Transport", ignoreCase = true) }
                        .map { it.categoryId }.toSet()
                }
                val travelTotal = remember(currentMonthExpenses, travelCategoryIds) {
                    currentMonthExpenses.filter { it.categoryId in travelCategoryIds }.sumOf { it.amount }
                }
                val isOverBudget = monthlyBudget > 0 && analytics.totalSpent > monthlyBudget
                // Replace the URLs below with your actual affiliate referral links
                val affiliateOffer = remember(foodTotal, shoppingTotal, travelTotal, activeRecurring.size, isOverBudget, analytics.totalSpent) {
                    when {
                        foodTotal > 3000.0 -> AffiliateOffer(
                            headline = "Earn 5% cashback on Swiggy & dining",
                            subtext = "HDFC Millennia Credit Card  •  No joining fee",
                            url = "https://www.paisabazaar.com/credit-card/hdfc-bank-millennia-credit-card/"
                        )
                        shoppingTotal > 5000.0 -> AffiliateOffer(
                            headline = "5% back on every Amazon purchase",
                            subtext = "Amazon Pay ICICI Card  •  Instant online approval",
                            url = "https://www.amazon.in/b?node=14433473031"
                        )
                        travelTotal > 2000.0 -> AffiliateOffer(
                            headline = "Earn reward points on every trip",
                            subtext = "IRCTC SBI Card  •  Free railway lounge access",
                            url = "https://www.paisabazaar.com/credit-card/irctc-sbi-card/"
                        )
                        activeRecurring.size >= 3 -> AffiliateOffer(
                            headline = "1% cashback on all subscriptions",
                            subtext = "HDFC Millennia  •  Covers Netflix, Hotstar & more",
                            url = "https://www.hdfcbank.com/personal/pay/cards/credit-cards/millennia-credit-card"
                        )
                        isOverBudget -> AffiliateOffer(
                            headline = "Instant credit up to ₹5 lakh",
                            subtext = "MoneyView Personal Loan  •  Approved in 2 minutes",
                            url = "https://moneyview.in/personal-loan",
                            ctaLabel = "Check eligibility →",
                            iconType = "invest"
                        )
                        analytics.totalSpent > 1000.0 -> AffiliateOffer(
                            headline = "Invest 10% of your monthly spend",
                            subtext = "Groww Mutual Funds  •  Start SIP from ₹100/month",
                            url = "https://groww.in/mutual-funds",
                            ctaLabel = "Start investing →",
                            iconType = "invest"
                        )
                        else -> null
                    }
                }
                val affiliateContext = LocalContext.current

                Text(
                    text = "Smart Insights",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {

                    // ── 1. Plain English Summary ──────────────────────────
                    if (analytics.prevMonthTotal > 0) {
                        val prevMonthName = remember(prevMonth, prevYear) {
                            java.text.SimpleDateFormat("MMMM", java.util.Locale.getDefault())
                                .format(Calendar.getInstance().apply { set(prevYear, prevMonth, 1) }.time)
                        }
                        val diff = analytics.totalSpent - analytics.prevMonthTotal
                        val top2 = analytics.categoryBreakdowns.take(2).map { it.categoryName }
                        val categoriesText = when (top2.size) {
                            0 -> ""
                            1 -> ", mostly on ${top2[0]}"
                            else -> ", mostly on ${top2[0]} and ${top2[1]}"
                        }
                        val summary = if (diff > 0)
                            "You spent ${formatCurrency(diff)} more than $prevMonthName$categoriesText."
                        else if (diff < 0)
                            "You spent ${formatCurrency(-diff)} less than $prevMonthName$categoriesText."
                        else
                            "Same spend as $prevMonthName$categoriesText."

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                        ) {
                            Text(
                                text = summary,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }

                    // ── 2. Budget Exhaustion Prediction ───────────────────
                    if (monthlyBudget > 0 && daysElapsed > 3 && daysUntilBudgetGone in 0..30) {
                        val isOver = analytics.totalSpent >= monthlyBudget
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isOver) MaterialTheme.colorScheme.errorContainer
                                else MaterialTheme.colorScheme.surface
                            ),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (isOver) MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
                                else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                            ),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isOver) Icons.Default.Warning else Icons.Default.Timer,
                                    contentDescription = null,
                                    tint = if (isOver) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp)
                                )
                                Column {
                                    Text(
                                        text = if (isOver) "Budget exceeded" else "Budget forecast",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isOver) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = if (isOver)
                                            "Over by ${formatCurrency(analytics.totalSpent - monthlyBudget)} with $daysRemaining days left"
                                        else
                                            "At ${formatCurrency(dailyBurnRate)}/day, budget runs out in ~$daysUntilBudgetGone days",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    // ── 3. Category Trend ─────────────────────────────────
                    if (biggestTrend != null) {
                        val (catName, pctChange, amounts) = biggestTrend
                        val (current, prev) = amounts
                        val isUp = pctChange > 0
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = if (isUp) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown,
                                        contentDescription = null,
                                        tint = if (isUp) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "Biggest category shift",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "$catName ${if (isUp) "up" else "down"} ${String.format("%.0f", kotlin.math.abs(pctChange))}%",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = formatCurrency(prev),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough
                                    )
                                    Text(
                                        text = formatCurrency(current),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isUp) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }

                    // ── 4. Top Merchant ───────────────────────────────────
                    if (topMerchant != null) {
                        val (merchantName, amountAndCount) = topMerchant
                        val (merchantTotal, merchantCount) = amountAndCount
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ShoppingCart,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "Top merchant this month",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = merchantName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "$merchantCount transaction${if (merchantCount > 1) "s" else ""}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Text(
                                    text = formatCurrency(merchantTotal),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    // ── 5. Subscriptions Total ────────────────────────────
                    if (activeRecurring.isNotEmpty()) {
                        val subscriptionTotal = activeRecurring.sumOf { it.amount }
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "Recurring costs",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "${activeRecurring.size} active subscription${if (activeRecurring.size > 1) "s" else ""}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                Text(
                                    text = "${formatCurrency(subscriptionTotal)}/mo",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    // ── 6. Biggest Spike ──────────────────────────────────
                    if (analytics.highestDayAmount > 0 && analytics.dailyAverage > 0 &&
                        analytics.highestDayAmount > analytics.dailyAverage * 1.5) {
                        val multiplier = analytics.highestDayAmount / analytics.dailyAverage
                        val spikeDayLabel = remember(analytics.highestDay, selectedMonth, selectedYear) {
                            java.text.SimpleDateFormat("MMM d", java.util.Locale.getDefault())
                                .format(Calendar.getInstance().apply {
                                    set(selectedYear, selectedMonth, analytics.highestDay)
                                }.time)
                        }
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.BarChart,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(28.dp)
                                )
                                Column {
                                    Text(
                                        text = "Biggest spending day",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "$spikeDayLabel · ${formatCurrency(analytics.highestDayAmount)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${String.format("%.1f", multiplier)}× your daily avg of ${formatCurrency(analytics.dailyAverage)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // ── 7. Affiliate Recommendation ───────────────────
                    if (affiliateOffer != null) {
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 4.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                        )
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(affiliateOffer.url))
                                    affiliateContext.startActivity(intent)
                                },
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)
                            ),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f)
                            ),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.15f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (affiliateOffer.iconType == "invest") Icons.Default.Payments else Icons.Default.CreditCard,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Text(
                                            text = affiliateOffer.headline,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "Ad",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.4f),
                                            modifier = Modifier.padding(start = 4.dp)
                                        )
                                    }
                                    Text(
                                        text = affiliateOffer.subtext,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.65f)
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = affiliateOffer.ctaLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                        }
                    }

                } // end Column
                Spacer(modifier = Modifier.height(18.dp))
            }
            } // end smart insights guard
            // ── End Smart Insights ──────────────────────────────────────────

            if (analytics.transactionCount == 0) {
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                    ) {
                        Column(
                            modifier = Modifier.padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.BarChart,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "No data for ${analytics.monthTitle}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Start adding expenses to see spending insights and charts",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                }
            } else {
            item {
                InteractiveCategoryDonutChart(
                    categoryBreakdowns = analytics.categoryBreakdowns,
                    totalSpent = analytics.totalSpent,
                    formattedTotal = formatCurrency(analytics.totalSpent),
                    onCategorySelected = {},
                    formatCurrency = formatCurrency
                )
                Spacer(modifier = Modifier.height(18.dp))
            }

            item {
                InteractiveDailyBarChart(
                    dailySpendings = analytics.dailySpendings,
                    dailyAverage = analytics.dailyAverage,
                    formatCurrency = formatCurrency
                )
                Spacer(modifier = Modifier.height(18.dp))
            }

            item {
                InteractiveMultiMonthTrendChart(
                    trends = analytics.multiMonthTrends,
                    currentMonthIndex = selectedMonth,
                    onSelectMonth = onSelectMonth,
                    formatCurrency = formatCurrency
                )
                Spacer(modifier = Modifier.height(18.dp))
            }

            if (topExpense != null) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val catColor = Color(topExpense.categoryColor)
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(catColor.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Category.getIconForKey(topExpense.categoryIcon),
                                    contentDescription = null,
                                    tint = catColor,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Highest Expense This Month",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = topExpense.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${topExpense.categoryName} • ${topExpense.paymentMethod}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = formatCurrency(topExpense.amount),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(18.dp))
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        Text(
                            text = "Category Ranking",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Distribution across expense categories",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        if (analytics.categoryBreakdowns.isEmpty()) {
                            Text(
                                text = "No category data available for this month",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            analytics.categoryBreakdowns.forEachIndexed { index, cat ->
                                val catColor = Color(cat.colorHex)
                                Column(modifier = Modifier.padding(vertical = 8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = "#${index + 1}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.outline
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(catColor)
                                            )
                                            Text(
                                                text = cat.categoryName,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }

                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = formatCurrency(cat.totalAmount),
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = String.format("(%.1f%%)", cat.percentage),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(6.dp))

                                    LinearProgressIndicator(
                                        progress = { (cat.percentage / 100f).coerceIn(0f, 1f) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(8.dp)
                                            .clip(RoundedCornerShape(4.dp)),
                                        color = catColor,
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))
            }

            item {
                val context = LocalContext.current
                val currentCalendar = remember { Calendar.getInstance() }
                val currentCalendarMonth = currentCalendar.get(Calendar.MONTH)
                val currentCalendarYear = currentCalendar.get(Calendar.YEAR)
                val currentFyStart = remember { if (currentCalendarMonth >= Calendar.APRIL) currentCalendarYear else currentCalendarYear - 1 }

                fun getFyExpenses(fyStartYear: Int): List<com.example.data.local.ExpenseEntity> {
                    val start = Calendar.getInstance().apply {
                        set(fyStartYear, Calendar.APRIL, 1, 0, 0, 0); set(Calendar.MILLISECOND, 0)
                    }.timeInMillis
                    val end = Calendar.getInstance().apply {
                        set(fyStartYear + 1, Calendar.MARCH, 31, 23, 59, 59); set(Calendar.MILLISECOND, 999)
                    }.timeInMillis
                    return expenses.filter { it.timestamp in start..end }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(20.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Description,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Annual FY Report",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Export your full financial year as PDF",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        Spacer(modifier = Modifier.height(12.dp))

                        listOf(currentFyStart - 1, currentFyStart).forEach { fyYear ->
                            val isCurrent = fyYear == currentFyStart
                            val label = "FY ${fyYear}–${(fyYear + 1).toString().takeLast(2)}"
                            val subtitle = if (isCurrent) "Current year (Apr–Mar)" else "Previous year"
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        val fyExpenses = getFyExpenses(fyYear)
                                        if (fyExpenses.isNotEmpty()) {
                                            val file = com.example.util.PdfExporter.generatePdfReport(
                                                context, fyExpenses,
                                                formatCurrency(1.0).first().toString(),
                                                "FY $fyYear–${fyYear + 1}"
                                            )
                                            file?.let {
                                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", it)
                                                val intent = Intent(Intent.ACTION_SEND).apply {
                                                    type = "application/pdf"
                                                    putExtra(Intent.EXTRA_STREAM, uri)
                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                }
                                                context.startActivity(Intent.createChooser(intent, "Share FY Report"))
                                            }
                                        }
                                    }
                                    .padding(vertical = 10.dp, horizontal = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Text(
                                        text = "${getFyExpenses(fyYear).size} txns",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            if (fyYear == currentFyStart - 1) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        Text(
                            text = "Payment Methods",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Where money was spent from",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        if (paymentBreakdown.isEmpty()) {
                            Text(
                                text = "No payments recorded",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            paymentBreakdown.forEach { (method, amount, pct) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (method.contains("Cash", ignoreCase = true)) Icons.Default.Payments else Icons.Default.CreditCard,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = method,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = formatCurrency(amount),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant
                                        ) {
                                            Text(
                                                text = String.format("%.0f%%", pct),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            }
        }
    }
}
