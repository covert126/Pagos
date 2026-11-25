package com.pagos.gastos.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.pagos.gastos.MainViewModel
import com.pagos.gastos.R
import com.pagos.gastos.ui.budgets.BudgetsScreen
import com.pagos.gastos.ui.categories.CategoriesScreen
import com.pagos.gastos.ui.charts.ChartsScreen
import com.pagos.gastos.ui.expenses.ExpenseEditScreen
import com.pagos.gastos.ui.expenses.ExpenseListScreen
import com.pagos.gastos.ui.home.HomeScreen
import com.pagos.gastos.ui.savings.GoalEditScreen
import com.pagos.gastos.ui.savings.SavingsScreen
import com.pagos.gastos.ui.settings.ListenedAppsScreen
import com.pagos.gastos.ui.settings.SecurityScreen
import com.pagos.gastos.ui.settings.SettingsScreen

object Routes {
    const val HOME = "home"
    const val EXPENSES = "expenses"
    const val CHARTS = "charts"
    const val SAVINGS = "savings"
    const val SETTINGS = "settings"
    const val CATEGORIES = "categories"
    const val BUDGETS = "budgets"
    const val APPS = "apps"
    const val SECURITY = "security"
    const val EXPENSE = "expense/{id}"
    const val GOAL = "goal/{id}"

    fun expense(id: Long = 0) = "expense/$id"

    fun goal(id: Long = 0) = "goal/$id"
}

private enum class TopLevel(val route: String, @param:StringRes val label: Int, val icon: ImageVector) {
    HOME(Routes.HOME, R.string.nav_home, Icons.Default.Home),
    EXPENSES(Routes.EXPENSES, R.string.nav_expenses, Icons.AutoMirrored.Filled.List),
    CHARTS(Routes.CHARTS, R.string.nav_charts, Icons.Default.DateRange),
    SAVINGS(Routes.SAVINGS, R.string.nav_savings, Icons.Default.Star),
    SETTINGS(Routes.SETTINGS, R.string.nav_settings, Icons.Default.Settings)
}

@Composable
fun AppNavHost(mainViewModel: MainViewModel) {
    val nav = rememberNavController()
    val pending by mainViewModel.pendingExpense.collectAsStateWithLifecycle()
    LaunchedEffect(pending) {
        pending?.let {
            nav.navigate(Routes.expense(it))
            mainViewModel.consumePendingExpense()
        }
    }
    val backStack by nav.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val showBar = TopLevel.entries.any { it.route == currentRoute }

    Scaffold(
        bottomBar = {
            if (showBar) {
                NavigationBar {
                    TopLevel.entries.forEach { item ->
                        NavigationBarItem(
                            selected = currentRoute == item.route,
                            onClick = { nav.navigateTopLevel(item.route) },
                            icon = { Icon(item.icon, contentDescription = null) },
                            label = { Text(stringResource(item.label)) }
                        )
                    }
                }
            }
        }
    ) { padding ->
        NavHost(nav, startDestination = Routes.HOME, modifier = Modifier.padding(bottom = padding.calculateBottomPadding())) {
            composable(Routes.HOME) {
                HomeScreen(
                    onAddExpense = { nav.navigate(Routes.expense()) },
                    onOpenExpense = { nav.navigate(Routes.expense(it)) },
                    onOpenListenedApps = { nav.navigate(Routes.APPS) }
                )
            }
            composable(Routes.EXPENSES) {
                ExpenseListScreen(
                    onAddExpense = { nav.navigate(Routes.expense()) },
                    onOpenExpense = { nav.navigate(Routes.expense(it)) }
                )
            }
            composable(Routes.EXPENSE, arguments = listOf(navArgument("id") { type = NavType.LongType })) {
                ExpenseEditScreen(onDone = { nav.popBackStack() })
            }
            composable(Routes.CHARTS) { ChartsScreen() }
            composable(Routes.SAVINGS) {
                SavingsScreen(onAddGoal = { nav.navigate(Routes.goal()) }, onEditGoal = { nav.navigate(Routes.goal(it)) })
            }
            composable(Routes.GOAL, arguments = listOf(navArgument("id") { type = NavType.LongType })) {
                GoalEditScreen(onDone = { nav.popBackStack() })
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    onOpenCategories = { nav.navigate(Routes.CATEGORIES) },
                    onOpenBudgets = { nav.navigate(Routes.BUDGETS) },
                    onOpenApps = { nav.navigate(Routes.APPS) },
                    onOpenSecurity = { nav.navigate(Routes.SECURITY) }
                )
            }
            composable(Routes.CATEGORIES) { CategoriesScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.BUDGETS) { BudgetsScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.APPS) { ListenedAppsScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.SECURITY) { SecurityScreen(onBack = { nav.popBackStack() }) }
        }
    }
}

private fun NavHostController.navigateTopLevel(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}
