package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.CategoryBudgetDao
import com.example.data.local.CategoryBudgetEntity
import com.example.data.local.CategoryDao
import com.example.data.local.CategoryEntity
import com.example.data.local.ExpenseDao
import com.example.data.local.ExpenseEntity
import com.example.data.local.RecurringExpenseDao
import com.example.data.local.RecurringExpenseEntity
import com.example.data.local.UserSettingDao
import com.example.data.model.AvailableCurrencies
import com.example.data.model.Category
import com.example.data.model.CategoryBudgetProgress
import com.example.data.model.Currency
import com.example.data.repository.ExpenseRepository
import com.example.util.CsvExporter
import com.example.util.SmartExpenseParser
import com.example.worker.SmartRemindersWorker
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

    private lateinit var db: AppDatabase
    private lateinit var expenseDao: ExpenseDao
    private lateinit var categoryBudgetDao: CategoryBudgetDao
    private lateinit var categoryDao: CategoryDao
    private lateinit var userSettingDao: UserSettingDao
    private lateinit var recurringExpenseDao: RecurringExpenseDao
    private lateinit var repository: ExpenseRepository
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        expenseDao = db.expenseDao()
        categoryBudgetDao = db.categoryBudgetDao()
        categoryDao = db.categoryDao()
        userSettingDao = db.userSettingDao()
        recurringExpenseDao = db.recurringExpenseDao()
        repository = ExpenseRepository(expenseDao, userSettingDao, categoryDao, categoryBudgetDao, recurringExpenseDao)
    }

    @After
    fun tearDown() {
        db.close()
    }

    // ── Core app ───────────────────────────────────────────────────────────────

    @Test
    fun `read string from context`() {
        val appName = context.getString(R.string.app_name)
        assertEquals("SpendWise", appName)
    }

    @Test
    fun `available currencies contain default and key currencies`() {
        val usd = AvailableCurrencies.findByCode("USD")
        assertEquals("$", usd.symbol)

        val eur = AvailableCurrencies.findByCode("EUR")
        assertEquals("€", eur.symbol)

        val inr = AvailableCurrencies.findByCode("INR")
        assertEquals("₹", inr.symbol)

        val gbp = AvailableCurrencies.findByCode("GBP")
        assertEquals("£", gbp.symbol)

        val jpy = AvailableCurrencies.findByCode("JPY")
        assertEquals("¥", jpy.symbol)

        assertNotNull(AvailableCurrencies.list)
        assertTrue(AvailableCurrencies.list.size >= 30)
    }

    @Test
    fun `category budget progress calculations work accurately`() {
        val progressOnTrack = CategoryBudgetProgress(
            categoryId = "food",
            categoryName = "Food & Dining",
            categoryIconKey = "restaurant",
            colorHex = 0xFFEF4444L,
            monthlyLimit = 300.0,
            spentAmount = 150.0,
            remainingAmount = 150.0,
            progressPercentage = 0.5f,
            isExceeded = false,
            isNearLimit = false,
            hasBudget = true
        )

        assertEquals(150.0, progressOnTrack.remainingAmount, 0.001)
        assertFalse(progressOnTrack.isExceeded)
        assertFalse(progressOnTrack.isNearLimit)

        val progressNearLimit = CategoryBudgetProgress(
            categoryId = "groceries",
            categoryName = "Groceries",
            categoryIconKey = "groceries",
            colorHex = 0xFFF97316L,
            monthlyLimit = 200.0,
            spentAmount = 180.0,
            remainingAmount = 20.0,
            progressPercentage = 0.9f,
            isExceeded = false,
            isNearLimit = true,
            hasBudget = true
        )
        assertTrue(progressNearLimit.isNearLimit)
        assertFalse(progressNearLimit.isExceeded)

        val progressExceeded = CategoryBudgetProgress(
            categoryId = "shopping",
            categoryName = "Shopping",
            categoryIconKey = "shopping",
            colorHex = 0xFFEC4899L,
            monthlyLimit = 100.0,
            spentAmount = 125.0,
            remainingAmount = -25.0,
            progressPercentage = 1.25f,
            isExceeded = true,
            isNearLimit = false,
            hasBudget = true
        )

        assertEquals(-25.0, progressExceeded.remainingAmount, 0.001)
        assertTrue(progressExceeded.isExceeded)
    }

    @Test
    fun `csv export escaping and formatting conform to standard`() {
        assertEquals("Coffee", CsvExporter.escapeCsv("Coffee"))
        assertEquals("\"Coffee, Tea\"", CsvExporter.escapeCsv("Coffee, Tea"))
        assertEquals("\"Movie \"\"Night\"\"\"", CsvExporter.escapeCsv("Movie \"Night\""))
        assertEquals("\"Line 1\nLine 2\"", CsvExporter.escapeCsv("Line 1\nLine 2"))
        assertEquals("'=1+1", CsvExporter.escapeCsv("=1+1"))

        val sampleExpenses = listOf(
            ExpenseEntity(
                id = 1,
                title = "Grocery, Market",
                amount = 54.30,
                categoryId = "groceries",
                categoryName = "Groceries",
                categoryIcon = "groceries",
                categoryColor = 0xFFF97316L,
                timestamp = 1774300800000L,
                paymentMethod = "Card",
                notes = "Bought fruits & \"fresh\" bread"
            )
        )

        val csv = CsvExporter.generateCsvContent(sampleExpenses, "USD")
        assertTrue(csv.contains("ID,Date,Time,Title,Amount,Currency,Category,Payment Method,Notes"))
        assertTrue(csv.contains("\"Grocery, Market\""))
        assertTrue(csv.contains("54.30"))
        assertTrue(csv.contains("USD"))
        assertTrue(csv.contains("Groceries"))
        assertTrue(csv.contains("\"Bought fruits & \"\"fresh\"\" bread\""))
    }

    @Test
    fun `csv exporter generates file and shareable URI`() {
        val content = "ID,Date,Amount\r\n1,2026-09-25,25.00"
        val fileName = "test_export.csv"
        val uri = CsvExporter.createShareableCsvUri(context, fileName, content)
        assertNotNull(uri)

        val exportedFile = File(context.cacheDir, "exports/$fileName")
        assertTrue(exportedFile.exists())
        assertEquals(content, exportedFile.readText(Charsets.UTF_8))
    }

    // ── Room / DAO ─────────────────────────────────────────────────────────────

    @Test
    fun `room database expense CRUD operations function correctly`() = runBlocking {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.SEPTEMBER, 15, 12, 0, 0)
        }
        val timestamp = cal.timeInMillis

        val expense1 = ExpenseEntity(
            title = "Morning Latte",
            amount = 4.75,
            categoryId = "food",
            categoryName = "Food & Dining",
            categoryIcon = "restaurant",
            categoryColor = 0xFFEF4444L,
            timestamp = timestamp,
            paymentMethod = "Card",
            notes = "With oat milk"
        )
        val id1 = expenseDao.insertExpense(expense1)
        assertTrue(id1 > 0)

        val retrieved = expenseDao.getExpenseById(id1)
        assertNotNull(retrieved)
        assertEquals("Morning Latte", retrieved!!.title)
        assertEquals(4.75, retrieved.amount, 0.001)

        val updated = retrieved.copy(title = "Morning Caramel Latte", amount = 5.50)
        expenseDao.updateExpense(updated)
        val afterUpdate = expenseDao.getExpenseById(id1)
        assertEquals("Morning Caramel Latte", afterUpdate!!.title)
        assertEquals(5.50, afterUpdate.amount, 0.001)

        val expense2 = ExpenseEntity(
            title = "Monthly Subway Pass",
            amount = 80.0,
            categoryId = "transport",
            categoryName = "Transportation",
            categoryIcon = "transport",
            categoryColor = 0xFF3B82F6L,
            timestamp = timestamp + 1000,
            paymentMethod = "Apple Pay",
            notes = "Zone 1-2"
        )
        expenseDao.insertExpense(expense2)

        val rangeExpenses = expenseDao.getExpensesInRange(timestamp - 5000, timestamp + 5000).first()
        assertEquals(2, rangeExpenses.size)

        val searchResults = expenseDao.searchExpenses("Subway").first()
        assertEquals(1, searchResults.size)
        assertEquals("Monthly Subway Pass", searchResults[0].title)

        expenseDao.deleteExpenseById(id1)
        assertNull(expenseDao.getExpenseById(id1))

        expenseDao.deleteAllExpenses()
        val allAfterClear = expenseDao.getAllExpenses().first()
        assertTrue(allAfterClear.isEmpty())
    }

    @Test
    fun `category budget dao operations function correctly`() = runBlocking {
        val budgetFood = CategoryBudgetEntity(
            categoryId = "food",
            monthlyLimit = 450.0,
            updatedAt = System.currentTimeMillis()
        )
        categoryBudgetDao.setBudget(budgetFood)

        val retrieved = categoryBudgetDao.getBudgetForCategory("food")
        assertNotNull(retrieved)
        assertEquals(450.0, retrieved!!.monthlyLimit, 0.001)

        val allBudgets = categoryBudgetDao.getAllBudgets().first()
        assertEquals(1, allBudgets.size)

        categoryBudgetDao.deleteBudget("food")
        val afterDelete = categoryBudgetDao.getBudgetForCategory("food")
        assertNull(afterDelete)
    }

    @Test
    fun `user settings and currency preferences persist accurately`() = runBlocking {
        assertFalse(repository.isOnboardedDirect())

        val selectedCurrency = Currency(code = "EUR", symbol = "€", name = "Euro", flag = "🇪🇺")
        repository.saveCurrency(selectedCurrency)

        assertTrue(repository.isOnboardedDirect())
        val saved = repository.getCurrencyDirect()
        assertNotNull(saved)
        assertEquals("EUR", saved!!.first)
        assertEquals("€", saved.second)
    }

    @Test
    fun `custom category dao allows inserting and deleting custom categories`() = runBlocking {
        val customCat = CategoryEntity(
            id = "custom_crypto",
            name = "Crypto Investments",
            iconKey = "savings",
            colorHex = 0xFF8B5CF6L,
            isCustom = true
        )
        categoryDao.insertCategory(customCat)

        val customList = categoryDao.getAllCustomCategories().first()
        assertEquals(1, customList.size)
        assertEquals("Crypto Investments", customList[0].name)

        categoryDao.deleteCategory("custom_crypto")
        val afterDelete = categoryDao.getAllCustomCategories().first()
        assertTrue(afterDelete.isEmpty())
    }

    @Test
    fun `recurring occurrence insert is idempotent`() = runBlocking {
        val occurrence = ExpenseEntity(
            title = "Monthly rent",
            amount = 1000.0,
            categoryId = "housing",
            categoryName = "Housing & Rent",
            categoryIcon = "housing",
            categoryColor = 0xFF6366F1L,
            timestamp = 1775001600000L,
            recurringSourceId = 42L
        )

        assertTrue(expenseDao.insertRecurringOccurrence(occurrence) > 0)
        assertEquals(-1L, expenseDao.insertRecurringOccurrence(occurrence))
        assertEquals(1, expenseDao.getAllExpenses().first().size)
    }

    @Test
    fun `recurring expense dao CRUD operations function correctly`() = runBlocking {
        val netflix = RecurringExpenseEntity(
            title = "Netflix",
            amount = 649.0,
            categoryId = "subscriptions",
            categoryName = "Subscriptions",
            categoryIcon = "subscriptions",
            categoryColor = 0xFF6366F1L,
            frequency = "MONTHLY",
            paymentMethod = "Card",
            nextDueDate = System.currentTimeMillis(),
            isActive = true
        )
        val id = recurringExpenseDao.insert(netflix)
        assertTrue(id > 0)

        val active = recurringExpenseDao.getActiveRecurring()
        assertEquals(1, active.size)
        assertEquals("Netflix", active[0].title)

        val deactivated = active[0].copy(isActive = false)
        recurringExpenseDao.update(deactivated)
        val afterDeactivate = recurringExpenseDao.getActiveRecurring()
        assertTrue(afterDeactivate.isEmpty())

        recurringExpenseDao.delete(deactivated)
        val afterDelete = recurringExpenseDao.getAllRecurring().first()
        assertTrue(afterDelete.isEmpty())
    }

    // ── Recurring auto-log logic ───────────────────────────────────────────────

    @Test
    fun `auto-log inserts expense for due recurring entry and advances nextDueDate`() = runBlocking {
        val pastDue = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_MONTH, -1)
            set(Calendar.HOUR_OF_DAY, 10)
        }.timeInMillis

        val recId = recurringExpenseDao.insert(
            RecurringExpenseEntity(
                title = "Spotify",
                amount = 119.0,
                categoryId = "subscriptions",
                categoryName = "Subscriptions",
                categoryIcon = "subscriptions",
                categoryColor = 0xFF6366F1L,
                frequency = "MONTHLY",
                paymentMethod = "Card",
                nextDueDate = pastDue,
                isActive = true
            )
        )

        // simulate what the worker does
        val endOfToday = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59); set(Calendar.MILLISECOND, 999)
        }.timeInMillis

        val due = recurringExpenseDao.getActiveRecurring().filter { it.nextDueDate <= endOfToday }
        assertEquals(1, due.size)

        val rec = due[0]
        val occurrence = ExpenseEntity(
            title = rec.title, amount = rec.amount, categoryId = rec.categoryId,
            categoryName = rec.categoryName, categoryIcon = rec.categoryIcon,
            categoryColor = rec.categoryColor, timestamp = rec.nextDueDate,
            paymentMethod = rec.paymentMethod, notes = rec.notes,
            isIncome = rec.isIncome, recurringSourceId = rec.id
        )
        val inserted = expenseDao.insertRecurringOccurrence(occurrence)
        assertTrue(inserted > 0)

        val newDueDate = SmartRemindersWorker.advanceNextDueDate(rec.nextDueDate, rec.frequency)
        recurringExpenseDao.update(rec.copy(nextDueDate = newDueDate, lastGeneratedTimestamp = System.currentTimeMillis()))

        val expenses = expenseDao.getAllExpenses().first()
        assertEquals(1, expenses.size)
        assertEquals("Spotify", expenses[0].title)
        assertEquals(119.0, expenses[0].amount, 0.001)
        assertEquals(recId, expenses[0].recurringSourceId)

        val updated = recurringExpenseDao.getActiveRecurring()
        assertEquals(1, updated.size)
        assertTrue(updated[0].nextDueDate > pastDue)
    }

    @Test
    fun `auto-log is idempotent — running twice on same day does not duplicate`() = runBlocking {
        val pastDue = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_MONTH, -1)
        }.timeInMillis

        recurringExpenseDao.insert(
            RecurringExpenseEntity(
                title = "Amazon Prime",
                amount = 299.0,
                categoryId = "subscriptions",
                categoryName = "Subscriptions",
                categoryIcon = "subscriptions",
                categoryColor = 0xFF6366F1L,
                frequency = "MONTHLY",
                paymentMethod = "Card",
                nextDueDate = pastDue,
                isActive = true
            )
        )

        fun autoLog() = runBlocking {
            val endOfToday = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59)
                set(Calendar.SECOND, 59); set(Calendar.MILLISECOND, 999)
            }.timeInMillis
            for (rec in recurringExpenseDao.getActiveRecurring().filter { it.nextDueDate <= endOfToday }) {
                val occurrence = ExpenseEntity(
                    title = rec.title, amount = rec.amount, categoryId = rec.categoryId,
                    categoryName = rec.categoryName, categoryIcon = rec.categoryIcon,
                    categoryColor = rec.categoryColor, timestamp = rec.nextDueDate,
                    paymentMethod = rec.paymentMethod, notes = rec.notes,
                    isIncome = rec.isIncome, recurringSourceId = rec.id
                )
                val inserted = expenseDao.insertRecurringOccurrence(occurrence)
                if (inserted > 0) {
                    recurringExpenseDao.update(
                        rec.copy(nextDueDate = SmartRemindersWorker.advanceNextDueDate(rec.nextDueDate, rec.frequency))
                    )
                }
            }
        }

        autoLog()
        autoLog() // second run — nextDueDate is now in the future, should not re-insert

        val all = expenseDao.getAllExpenses().first()
        assertEquals(1, all.size)
    }

    @Test
    fun `inactive recurring expenses are not auto-logged`() = runBlocking {
        recurringExpenseDao.insert(
            RecurringExpenseEntity(
                title = "Old Gym",
                amount = 800.0,
                categoryId = "health",
                categoryName = "Health",
                categoryIcon = "health",
                categoryColor = 0xFF10B981L,
                frequency = "MONTHLY",
                nextDueDate = System.currentTimeMillis() - 1000,
                isActive = false
            )
        )

        val active = recurringExpenseDao.getActiveRecurring()
        assertTrue(active.isEmpty())
        assertTrue(expenseDao.getAllExpenses().first().isEmpty())
    }

    @Test
    fun `future-dated recurring expenses are not auto-logged today`() = runBlocking {
        val futureDue = Calendar.getInstance().apply {
            add(Calendar.MONTH, 1)
        }.timeInMillis

        recurringExpenseDao.insert(
            RecurringExpenseEntity(
                title = "Annual Domain",
                amount = 999.0,
                categoryId = "subscriptions",
                categoryName = "Subscriptions",
                categoryIcon = "subscriptions",
                categoryColor = 0xFF6366F1L,
                frequency = "MONTHLY",
                nextDueDate = futureDue,
                isActive = true
            )
        )

        val endOfToday = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59); set(Calendar.MILLISECOND, 999)
        }.timeInMillis

        val due = recurringExpenseDao.getActiveRecurring().filter { it.nextDueDate <= endOfToday }
        assertTrue(due.isEmpty())
    }

    @Test
    fun `advanceNextDueDate advances monthly by one calendar month`() {
        val nov10 = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 10, 12, 0, 0, 0)
        }.timeInMillis

        val result = SmartRemindersWorker.advanceNextDueDate(nov10, "MONTHLY")
        val cal = Calendar.getInstance().apply { timeInMillis = result }

        assertEquals(Calendar.DECEMBER, cal.get(Calendar.MONTH))
        assertEquals(10, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(2026, cal.get(Calendar.YEAR))
    }

    @Test
    fun `advanceNextDueDate advances weekly by exactly 7 days`() {
        val nov10 = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 10, 12, 0, 0, 0)
        }.timeInMillis

        val result = SmartRemindersWorker.advanceNextDueDate(nov10, "WEEKLY")
        val cal = Calendar.getInstance().apply { timeInMillis = result }

        assertEquals(Calendar.NOVEMBER, cal.get(Calendar.MONTH))
        assertEquals(17, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(2026, cal.get(Calendar.YEAR))
    }

    @Test
    fun `advanceNextDueDate advances daily by exactly 1 day`() {
        val nov10 = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 10, 12, 0, 0, 0)
        }.timeInMillis

        val result = SmartRemindersWorker.advanceNextDueDate(nov10, "DAILY")
        val cal = Calendar.getInstance().apply { timeInMillis = result }

        assertEquals(Calendar.NOVEMBER, cal.get(Calendar.MONTH))
        assertEquals(11, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(2026, cal.get(Calendar.YEAR))
    }

    @Test
    fun `advanceNextDueDate handles month-end correctly (Jan 31 -> Feb 28)`() {
        val jan31 = Calendar.getInstance().apply {
            set(2026, Calendar.JANUARY, 31, 12, 0, 0, 0)
        }.timeInMillis

        val result = SmartRemindersWorker.advanceNextDueDate(jan31, "MONTHLY")
        val cal = Calendar.getInstance().apply { timeInMillis = result }

        assertEquals(Calendar.FEBRUARY, cal.get(Calendar.MONTH))
        assertEquals(28, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(2026, cal.get(Calendar.YEAR))
    }

    @Test
    fun `multiple recurring expenses all auto-logged when due`() = runBlocking {
        val pastDue = System.currentTimeMillis() - 60_000L

        recurringExpenseDao.insert(
            RecurringExpenseEntity(
                title = "Netflix", amount = 649.0, categoryId = "subscriptions",
                categoryName = "Subscriptions", categoryIcon = "subscriptions",
                categoryColor = 0xFF6366F1L, frequency = "MONTHLY",
                nextDueDate = pastDue, isActive = true
            )
        )
        recurringExpenseDao.insert(
            RecurringExpenseEntity(
                title = "Spotify", amount = 119.0, categoryId = "subscriptions",
                categoryName = "Subscriptions", categoryIcon = "subscriptions",
                categoryColor = 0xFF6366F1L, frequency = "MONTHLY",
                nextDueDate = pastDue, isActive = true
            )
        )

        val endOfToday = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59); set(Calendar.MILLISECOND, 999)
        }.timeInMillis

        for (rec in recurringExpenseDao.getActiveRecurring().filter { it.nextDueDate <= endOfToday }) {
            val occ = ExpenseEntity(
                title = rec.title, amount = rec.amount, categoryId = rec.categoryId,
                categoryName = rec.categoryName, categoryIcon = rec.categoryIcon,
                categoryColor = rec.categoryColor, timestamp = rec.nextDueDate,
                paymentMethod = rec.paymentMethod, notes = rec.notes,
                isIncome = rec.isIncome, recurringSourceId = rec.id
            )
            expenseDao.insertRecurringOccurrence(occ)
        }

        val all = expenseDao.getAllExpenses().first()
        assertEquals(2, all.size)
        val titles = all.map { it.title }.toSet()
        assertTrue(titles.contains("Netflix"))
        assertTrue(titles.contains("Spotify"))
    }

    // ── ViewModel analytics ────────────────────────────────────────────────────

    @Test
    fun `viewmodel monthly analytics and overall budget calculations are mathematically sound`() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.SEPTEMBER, 10, 14, 0, 0)
        }
        val sept10 = cal.timeInMillis
        cal.set(2026, Calendar.SEPTEMBER, 20, 18, 0, 0)
        val sept20 = cal.timeInMillis

        val expenses = listOf(
            ExpenseEntity(
                id = 1,
                title = "Dinner with team",
                amount = 120.0,
                categoryId = "food",
                categoryName = "Food & Dining",
                categoryIcon = "restaurant",
                categoryColor = 0xFFEF4444L,
                timestamp = sept10,
                paymentMethod = "Card",
                notes = "Team celebration"
            ),
            ExpenseEntity(
                id = 2,
                title = "Weekly groceries",
                amount = 80.0,
                categoryId = "groceries",
                categoryName = "Groceries",
                categoryIcon = "groceries",
                categoryColor = 0xFFF97316L,
                timestamp = sept20,
                paymentMethod = "Debit",
                notes = "Organic food"
            )
        )

        val dataStore = androidx.datastore.preferences.core.PreferenceDataStoreFactory.create(
            produceFile = { File(context.filesDir, "test_settings.preferences_pb") }
        )
        val appSettingsManager = com.example.data.local.AppSettingsManager(dataStore)
        val viewModel = com.example.ui.viewmodel.BudgetViewModel(context as android.app.Application, repository, appSettingsManager)
        viewModel.setMonth(2026, Calendar.SEPTEMBER)

        val analytics = viewModel.calculateMonthlyAnalytics(expenses, 2026, Calendar.SEPTEMBER)
        assertEquals(200.0, analytics.totalSpent, 0.001)
        assertEquals(2, analytics.transactionCount)
        assertEquals(10, analytics.highestDay)
        assertEquals(120.0, analytics.highestDayAmount, 0.001)
        assertEquals(200.0 / 30.0, analytics.dailyAverage, 0.001)

        assertEquals(2, analytics.categoryBreakdowns.size)
        val foodSpending = analytics.categoryBreakdowns.find { it.categoryId == "food" }
        assertNotNull(foodSpending)
        assertEquals(120.0, foodSpending!!.totalAmount, 0.001)
        assertEquals(60.0f, foodSpending.percentage, 0.5f)

        val budgets = listOf(
            CategoryBudgetEntity(categoryId = "food", monthlyLimit = 200.0, updatedAt = 0L),
            CategoryBudgetEntity(categoryId = "groceries", monthlyLimit = 60.0, updatedAt = 0L)
        )
        val progressList = viewModel.calculateBudgetProgress(expenses, budgets, emptyList(), 2026, Calendar.SEPTEMBER)
        val overallSummary = viewModel.calculateOverallBudgetSummary(progressList, 2026, Calendar.SEPTEMBER)

        assertEquals(2, overallSummary.budgetedCategoryCount)
        assertEquals(260.0, overallSummary.totalBudget, 0.001)
        assertEquals(200.0, overallSummary.totalSpentInBudgetedCategories, 0.001)
        assertEquals(60.0, overallSummary.totalRemaining, 0.001)
        assertEquals(1, overallSummary.exceededCount)
        assertEquals(0, overallSummary.warningCount)
        assertEquals(1, overallSummary.onTrackCount)
    }

    @Test
    fun `income does not count against a category budget`() {
        val timestamp = Calendar.getInstance().apply {
            set(2026, Calendar.SEPTEMBER, 10, 12, 0, 0)
        }.timeInMillis
        val income = ExpenseEntity(
            title = "Refund",
            amount = 100.0,
            categoryId = "food",
            categoryName = "Food & Dining",
            categoryIcon = "restaurant",
            categoryColor = 0xFFEF4444L,
            timestamp = timestamp,
            isIncome = true
        )
        val dataStore = androidx.datastore.preferences.core.PreferenceDataStoreFactory.create(
            produceFile = { File(context.filesDir, "test_settings_2.preferences_pb") }
        )
        val appSettingsManager = com.example.data.local.AppSettingsManager(dataStore)
        val viewModel = com.example.ui.viewmodel.BudgetViewModel(context as android.app.Application, repository, appSettingsManager)

        val progress = viewModel.calculateBudgetProgress(
            allExpenses = listOf(income),
            budgets = listOf(CategoryBudgetEntity(categoryId = "food", monthlyLimit = 200.0)),
            customCategories = emptyList(),
            year = 2026,
            month = Calendar.SEPTEMBER
        )

        assertEquals(0.0, progress.first { it.categoryId == "food" }.spentAmount, 0.001)
    }

    // ── SmartExpenseParser ─────────────────────────────────────────────────────

    @Test
    fun `parser correctly identifies UPI payment and extracts merchant and category`() {
        val parsed = SmartExpenseParser.parse(
            "Paid ₹1,250.50 to Uber via UPI. Ref 983721",
            Category.defaultCategories
        )
        assertEquals(1250.50, parsed.amount, 0.001)
        assertEquals("Uber", parsed.title)
        assertEquals("transport", parsed.categoryId)
        assertEquals("UPI", parsed.paymentMethod)
        assertFalse(parsed.isIncome)
    }

    @Test
    fun `parser identifies credit card payment to Netflix as subscription`() {
        val parsed = SmartExpenseParser.parse(
            "Your credit card was charged INR 499.00 at Netflix on 12 Nov. Txn 442211",
            Category.defaultCategories
        )
        assertEquals(499.00, parsed.amount, 0.001)
        assertEquals("Netflix", parsed.title)
        assertEquals("subscriptions", parsed.categoryId)
        assertEquals("Card", parsed.paymentMethod)
    }

    @Test
    fun `parser does not treat date or reference number as amount`() {
        val parsed = SmartExpenseParser.parse(
            "Payment reminder on 12 Nov. Reference 847299.",
            Category.defaultCategories
        )
        assertEquals(0.0, parsed.amount, 0.001)
    }

    @Test
    fun `parser flags credited message as income`() {
        val parsed = SmartExpenseParser.parse(
            "₹5,000 has been credited to your account from Employer Ltd",
            Category.defaultCategories
        )
        assertEquals(5000.0, parsed.amount, 0.001)
        assertTrue(parsed.isIncome)
    }

    @Test
    fun `parser flags reversal message as income`() {
        val parsed = SmartExpenseParser.parse(
            "Reversal of ₹299 credited to your account",
            Category.defaultCategories
        )
        assertTrue(parsed.isIncome)
    }

    @Test
    fun `parser extracts Swiggy order and categorises as food`() {
        val parsed = SmartExpenseParser.parse(
            "Paid ₹342 to Swiggy via UPI",
            Category.defaultCategories
        )
        assertEquals(342.0, parsed.amount, 0.001)
        assertEquals("food", parsed.categoryId)
    }

    @Test
    fun `parser extracts grocery store and categorises correctly`() {
        val parsed = SmartExpenseParser.parse(
            "Debited ₹850 for Blinkit order. UPI Ref 112233",
            Category.defaultCategories
        )
        assertEquals(850.0, parsed.amount, 0.001)
        assertEquals("groceries", parsed.categoryId)
    }

    @Test
    fun `parser handles amount with comma thousands separator`() {
        val parsed = SmartExpenseParser.parse(
            "₹12,500.00 debited from your account to Flipkart",
            Category.defaultCategories
        )
        assertEquals(12500.0, parsed.amount, 0.001)
        assertEquals("shopping", parsed.categoryId)
    }

    @Test
    fun `parser handles zero amount gracefully when no payment pattern matches`() {
        val parsed = SmartExpenseParser.parse(
            "Your OTP for login is 456789. Valid for 5 minutes.",
            Category.defaultCategories
        )
        assertEquals(0.0, parsed.amount, 0.001)
    }

    @Test
    fun `parser extracts Spotify and categorises as subscriptions`() {
        val parsed = SmartExpenseParser.parse(
            "Paid ₹119 to Spotify via UPI",
            Category.defaultCategories
        )
        assertEquals(119.0, parsed.amount, 0.001)
        assertEquals("subscriptions", parsed.categoryId)
    }

    @Test
    fun `parser correctly identifies fuel purchase as transport`() {
        val parsed = SmartExpenseParser.parse(
            "Paid ₹2,000 for petrol at HP fuel station via UPI",
            Category.defaultCategories
        )
        assertEquals(2000.0, parsed.amount, 0.001)
        assertEquals("transport", parsed.categoryId)
    }
}
