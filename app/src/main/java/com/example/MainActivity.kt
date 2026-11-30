package com.example

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import androidx.lifecycle.lifecycleScope
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.data.local.AppSettingsManager
import com.example.ui.components.SmartParseExpenseDialog
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.BudgetsScreen
import com.example.ui.screens.CurrencyOnboardingScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TransactionsScreen
import com.example.ui.screens.WalkthroughScreen
import com.example.ui.theme.SpendWiseTheme
import androidx.fragment.app.FragmentActivity
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    private companion object {
        const val DEVICE_CREDENTIAL_REQUEST = 741
    }

    @javax.inject.Inject
    lateinit var appSettingsManager: AppSettingsManager

    private var sessionUnlocked = false
    private var authenticationInProgress = false
    private var waitingForDeviceCredential = false

    private val homeViewModel: com.example.ui.viewmodel.HomeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        handleSharedIntent(intent)

        setContent {
            SpendWiseTheme {
                SpendWiseApp()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        lifecycleScope.launch {
            val isEnabled = appSettingsManager.appLockEnabledFlow.first()
            if (isEnabled && !sessionUnlocked) {
                requestAppUnlock()
            }
        }
    }

    override fun onPause() {
        super.onPause()
        if (!isChangingConfigurations && !authenticationInProgress && !waitingForDeviceCredential) {
            sessionUnlocked = false
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == DEVICE_CREDENTIAL_REQUEST) {
            waitingForDeviceCredential = false
            sessionUnlocked = resultCode == RESULT_OK
            if (!sessionUnlocked) moveTaskToBack(true)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleSharedIntent(intent)
    }

    private fun handleSharedIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            intent.getStringExtra(Intent.EXTRA_TEXT)?.let { sharedText ->
                homeViewModel.onWhatsAppTextShared(sharedText)
            }
        }
    }

    private fun requestAppUnlock() {
        if (authenticationInProgress || waitingForDeviceCredential || isFinishing) return

        val biometricManager = BiometricManager.from(this)
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_WEAK or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R &&
            biometricManager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) != BiometricManager.BIOMETRIC_SUCCESS
        ) {
            launchDeviceCredential()
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            biometricManager.canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS
        ) {
            disableUnavailableAppLock()
            return
        }

        authenticationInProgress = true
        val prompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    authenticationInProgress = false
                    sessionUnlocked = true
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    authenticationInProgress = false
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R &&
                        errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON
                    ) {
                        launchDeviceCredential()
                    } else {
                        moveTaskToBack(true)
                    }
                }
            }
        )

        val promptBuilder = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock SpendWise")
            .setSubtitle("Use your phone's biometric or screen lock")

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            promptBuilder.setAllowedAuthenticators(authenticators)
        } else {
            promptBuilder
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
                .setNegativeButtonText("Use screen lock")
        }
        prompt.authenticate(promptBuilder.build())
    }

    private fun launchDeviceCredential() {
        val keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        val intent = keyguardManager.createConfirmDeviceCredentialIntent(
            "Unlock SpendWise",
            "Confirm your screen lock to continue"
        )
        if (intent == null) {
            disableUnavailableAppLock()
            return
        }
        waitingForDeviceCredential = true
        startActivityForResult(intent, DEVICE_CREDENTIAL_REQUEST)
    }

    private fun disableUnavailableAppLock() {
        lifecycleScope.launch {
            appSettingsManager.setAppLockEnabled(false)
        }
        sessionUnlocked = true
    }
}

sealed class Route(val route: String) {
    object Home : Route("home")
    object Budgets : Route("budgets")
    object Analytics : Route("analytics")
    object Transactions : Route("transactions")
    object Settings : Route("settings")
}

@Composable
fun SpendWiseApp() {
    val context = LocalContext.current
    
    val settingsViewModel: com.example.ui.viewmodel.SettingsViewModel = hiltViewModel()
    val uiState by settingsViewModel.uiState.collectAsStateWithLifecycle()
    val isDeviceSecure = (context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager).isDeviceSecure
    
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    
    when (uiState.isOnboarded) {
        null -> {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        }
        false -> {
            var showCurrencyScreen by remember { mutableStateOf(false) }
            if (!showCurrencyScreen) {
                WalkthroughScreen(
                    onFinishWalkthrough = { showCurrencyScreen = true }
                )
            } else {
                CurrencyOnboardingScreen(
                    onCurrencySelected = { currency, seedDemoData ->
                        settingsViewModel.completeOnboardingWithCurrency(currency, seedDemoData)
                    }
                )
            }
        }
        true -> {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                bottomBar = {
                    NavigationBar(
                        modifier = Modifier.testTag("main_bottom_nav"),
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 6.dp
                    ) {
                        NavigationBarItem(
                            selected = currentRoute == Route.Home.route || currentRoute == null,
                            onClick = { 
                                navController.navigate(Route.Home.route) { 
                                    popUpTo(navController.graph.startDestinationId) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true 
                                } 
                            },
                            icon = {
                                Icon(
                                    imageVector = if (currentRoute == Route.Home.route || currentRoute == null) Icons.Filled.Home else Icons.Outlined.Home,
                                    contentDescription = "Home"
                                )
                            },
                            label = { Text("Home") },
                            modifier = Modifier.testTag("nav_item_home")
                        )

                        NavigationBarItem(
                            selected = currentRoute == Route.Budgets.route,
                            onClick = { 
                                navController.navigate(Route.Budgets.route) { 
                                    popUpTo(navController.graph.startDestinationId) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true 
                                } 
                            },
                            icon = {
                                Icon(
                                    imageVector = if (currentRoute == Route.Budgets.route) Icons.Filled.Savings else Icons.Outlined.Savings,
                                    contentDescription = "Budgets"
                                )
                            },
                            label = { Text("Budgets") },
                            modifier = Modifier.testTag("nav_item_budgets")
                        )

                        NavigationBarItem(
                            selected = currentRoute == Route.Analytics.route,
                            onClick = { 
                                navController.navigate(Route.Analytics.route) { 
                                    popUpTo(navController.graph.startDestinationId) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true 
                                } 
                            },
                            icon = {
                                Icon(
                                    imageVector = if (currentRoute == Route.Analytics.route) Icons.Filled.BarChart else Icons.Outlined.BarChart,
                                    contentDescription = "Insights"
                                )
                            },
                            label = { Text("Insights") },
                            modifier = Modifier.testTag("nav_item_analytics")
                        )

                        NavigationBarItem(
                            selected = currentRoute == Route.Transactions.route,
                            onClick = { 
                                navController.navigate(Route.Transactions.route) { 
                                    popUpTo(navController.graph.startDestinationId) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true 
                                } 
                            },
                            icon = {
                                Icon(
                                    imageVector = if (currentRoute == Route.Transactions.route) Icons.Filled.ReceiptLong else Icons.Outlined.ReceiptLong,
                                    contentDescription = "Transactions"
                                )
                            },
                            label = { Text("Activity") },
                            modifier = Modifier.testTag("nav_item_transactions")
                        )

                        NavigationBarItem(
                            selected = currentRoute == Route.Settings.route,
                            onClick = { 
                                navController.navigate(Route.Settings.route) { 
                                    popUpTo(navController.graph.startDestinationId) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true 
                                } 
                            },
                            icon = {
                                Icon(
                                    imageVector = if (currentRoute == Route.Settings.route) Icons.Filled.Settings else Icons.Outlined.Settings,
                                    contentDescription = "Settings"
                                )
                            },
                            label = { Text("Settings") },
                            modifier = Modifier.testTag("nav_item_settings")
                        )
                    }
                }
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = Route.Home.route,
                    modifier = Modifier.padding(innerPadding)
                ) {
                    composable(Route.Home.route) {
                        val homeViewModel: com.example.ui.viewmodel.HomeViewModel = hiltViewModel()
                        val uiState by homeViewModel.uiState.collectAsStateWithLifecycle()
                        
                        HomeScreen(
                            uiState = uiState,
                            searchQuery = uiState.searchQuery,
                            selectedCategoryFilter = uiState.selectedCategoryFilter,
                            onSearchQueryChange = { homeViewModel.setSearchQuery(it) },
                            onCategoryFilterChange = { homeViewModel.setCategoryFilter(it) },
                            onPreviousMonth = { homeViewModel.prevMonth() },
                            onNextMonth = { homeViewModel.nextMonth() },
                            onResetCurrentMonth = { homeViewModel.resetToCurrentMonth() },
                            onAddExpense = { title, amt, cat, time, payMethod, notes, isIncome ->
                                homeViewModel.addExpense(title, amt, cat, time, payMethod, notes, isIncome)
                            },
                            onUpdateExpense = { homeViewModel.updateExpense(it) },
                            onDeleteExpense = { homeViewModel.deleteExpense(it) },
                            onChangeCurrencyRequested = {
                                navController.navigate(Route.Settings.route) {
                                    popUpTo(navController.graph.startDestinationId) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            formatCurrency = { homeViewModel.formatCurrency(it) },
                            overallBudgetSummary = uiState.overallBudgetSummary,
                            onNavigateToBudgets = {
                                navController.navigate(Route.Budgets.route) {
                                    popUpTo(navController.graph.startDestinationId) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onNavigateToRecurring = {
                                navController.navigate(Route.Settings.route) {
                                    popUpTo(navController.graph.startDestinationId) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onAddCustomCategory = { name, icon, color ->
                                settingsViewModel.addCustomCategory(name, icon, color)
                            },
                            onReinsertExpense = { homeViewModel.reinsertExpense(it) },
                            onSelectMonth = { y, m -> homeViewModel.setMonth(y, m) }
                        )

                        if (uiState.sharedParsedExpense != null) {
                            SmartParseExpenseDialog(
                                parsed = uiState.sharedParsedExpense!!,
                                availableCategories = uiState.availableCategories,
                                currency = uiState.currentCurrency,
                                onDismiss = { homeViewModel.dismissSharedExpense() },
                                onConfirm = { title, amount, cat, payMethod, notes ->
                                    homeViewModel.addExpense(title, amount, cat, System.currentTimeMillis(), payMethod, notes, false)
                                    homeViewModel.dismissSharedExpense()
                                },
                                formatCurrency = { homeViewModel.formatCurrency(it) }
                            )
                        }
                    }

                    composable(Route.Budgets.route) {
                        val budgetViewModel: com.example.ui.viewmodel.BudgetViewModel = hiltViewModel()
                        val uiState by budgetViewModel.uiState.collectAsStateWithLifecycle()

                        BudgetsScreen(
                            uiState = uiState,
                            onPreviousMonth = { budgetViewModel.prevMonth() },
                            onNextMonth = { budgetViewModel.nextMonth() },
                            onResetCurrentMonth = { budgetViewModel.resetToCurrentMonth() },
                            onSelectMonth = { y, m -> budgetViewModel.setMonth(y, m) },
                            onSetCategoryBudget = { catId, limit ->
                                budgetViewModel.setCategoryBudget(catId, limit)
                            },
                            onRemoveCategoryBudget = { catId ->
                                budgetViewModel.removeCategoryBudget(catId)
                            },
                            formatCurrency = { budgetViewModel.formatCurrency(it) }
                        )
                    }

                    composable(Route.Analytics.route) {
                        val analyticsViewModel: com.example.ui.viewmodel.AnalyticsViewModel = hiltViewModel()
                        val uiState by analyticsViewModel.uiState.collectAsStateWithLifecycle()

                        AnalyticsScreen(
                            uiState = uiState,
                            onPreviousMonth = { analyticsViewModel.prevMonth() },
                            onNextMonth = { analyticsViewModel.nextMonth() },
                            onResetCurrentMonth = { analyticsViewModel.resetToCurrentMonth() },
                            onSelectMonth = { y, m -> analyticsViewModel.setMonth(y, m) },
                            formatCurrency = { analyticsViewModel.formatCurrency(it) }
                        )
                    }

                    composable(Route.Transactions.route) {
                        val transactionsViewModel: com.example.ui.viewmodel.TransactionsViewModel = hiltViewModel()
                        val uiState by transactionsViewModel.uiState.collectAsStateWithLifecycle()

                        TransactionsScreen(
                            uiState = uiState,
                            onAddExpense = { title, amt, cat, time, payMethod, notes, isIncome ->
                                transactionsViewModel.addExpense(title, amt, cat, time, payMethod, notes, isIncome)
                            },
                            onUpdateExpense = { transactionsViewModel.updateExpense(it) },
                            onDeleteExpense = { transactionsViewModel.deleteExpense(it) },
                            formatCurrency = { transactionsViewModel.formatCurrency(it) },
                            onAddCustomCategory = { name, icon, color ->
                                settingsViewModel.addCustomCategory(name, icon, color)
                            },
                            onReinsertExpense = { transactionsViewModel.reinsertExpense(it) },
                            onPreviousMonth = { transactionsViewModel.prevMonth() },
                            onNextMonth = { transactionsViewModel.nextMonth() },
                            onResetCurrentMonth = { transactionsViewModel.resetToCurrentMonth() },
                            onSelectMonth = { y, m -> transactionsViewModel.setMonth(y, m) }
                        )
                    }

                    composable(Route.Settings.route) {
                        val settingsViewModelNav: com.example.ui.viewmodel.SettingsViewModel = hiltViewModel()
                        val settingsUiState by settingsViewModelNav.uiState.collectAsStateWithLifecycle()

                        SettingsScreen(
                            uiState = settingsUiState,
                            isDeviceSecure = isDeviceSecure,
                            onAppLockEnabledChange = { settingsViewModelNav.setAppLockEnabled(it) },
                            onMonthlyIncomeChange = { settingsViewModelNav.setMonthlyIncome(it) },
                            onDailyAlertPercentageChange = { settingsViewModelNav.setDailyAlertPercentage(it) },
                            onCurrencyChange = { settingsViewModelNav.updateCurrency(it) },
                            onAddCustomCategory = { name, icon, color ->
                                settingsViewModelNav.addCustomCategory(name, icon, color)
                            },
                            onSeedDemoData = { settingsViewModelNav.seedDemoTransactions() },
                            onDeleteCustomCategory = { settingsViewModelNav.deleteCustomCategory(it) },
                            onClearAllData = { settingsViewModelNav.clearAllData() },
                            onAddRecurring = { title, amt, cat, freq, payMethod, notes, isIncome ->
                                settingsViewModelNav.addRecurringExpense(title, amt, cat, freq, payMethod, notes, isIncome)
                            },
                            onUpdateRecurring = { settingsViewModelNav.updateRecurringExpense(it) },
                            onDeleteRecurring = { settingsViewModelNav.deleteRecurringExpense(it) },
                            formatCurrency = { settingsViewModelNav.formatCurrency(it) }
                        )
                    }
                }
            }
        }
    }
}

