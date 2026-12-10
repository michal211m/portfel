package pl.portfel.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import pl.portfel.R
import pl.portfel.ui.budgets.BudgetsRoute
import pl.portfel.ui.categories.CategoriesRoute
import pl.portfel.ui.dashboard.DashboardRoute
import pl.portfel.ui.edit.TransactionEditRoute
import pl.portfel.ui.rates.RatesRoute
import pl.portfel.ui.reports.ReportsRoute
import pl.portfel.ui.settings.SettingsRoute
import pl.portfel.ui.transactions.TransactionsRoute
import kotlin.reflect.KClass

private enum class TopLevel(val route: Any, val routeClass: KClass<*>, @StringRes val label: Int, val icon: ImageVector) {
    DASHBOARD(DashboardDestination, DashboardDestination::class, R.string.nav_dashboard, Icons.Filled.Home),
    TRANSACTIONS(TransactionsDestination, TransactionsDestination::class, R.string.nav_transactions, Icons.AutoMirrored.Filled.ReceiptLong),
    BUDGETS(BudgetsDestination, BudgetsDestination::class, R.string.nav_budgets, Icons.Filled.Savings),
    REPORTS(ReportsDestination, ReportsDestination::class, R.string.nav_reports, Icons.Filled.BarChart),
    SETTINGS(SettingsDestination, SettingsDestination::class, R.string.nav_settings, Icons.Filled.Settings),
}

/**
 * Główny szkielet nawigacji. NavigationSuiteScaffold automatycznie dobiera rodzaj nawigacji
 * do rozmiaru okna: dolny pasek na telefonie, NavigationRail na tablecie / w poziomie.
 */
@Composable
fun PortfelApp(navController: NavHostController = rememberNavController()) {
    val backStack by navController.currentBackStackEntryAsState()
    val destination = backStack?.destination
    val isTopLevel = TopLevel.entries.any { top -> destination?.hasRoute(top.routeClass) == true }
    val layoutType = if (isTopLevel || destination == null) {
        NavigationSuiteScaffoldDefaults.calculateFromAdaptiveInfo(currentWindowAdaptiveInfo())
    } else {
        NavigationSuiteType.None
    }

    NavigationSuiteScaffold(
        layoutType = layoutType,
        navigationSuiteItems = {
            TopLevel.entries.forEach { top ->
                val selected = destination?.hierarchy?.any { it.hasRoute(top.routeClass) } == true
                item(
                    selected = selected,
                    onClick = { navController.navigateTopLevel(top.route) },
                    icon = { Icon(top.icon, contentDescription = null) },
                    label = { Text(stringResource(top.label)) },
                )
            }
        },
    ) {
        NavHost(navController = navController, startDestination = DashboardDestination) {
            composable<DashboardDestination> {
                DashboardRoute(
                    onAddTransaction = { navController.navigate(TransactionEditDestination()) },
                    onOpenTransaction = { navController.navigate(TransactionEditDestination(id = it)) },
                    onShowAll = { navController.navigateTopLevel(TransactionsDestination) },
                    onOpenRates = { navController.navigate(RatesDestination) },
                    onOpenBudgets = { navController.navigateTopLevel(BudgetsDestination) },
                )
            }
            composable<TransactionsDestination> {
                TransactionsRoute(
                    onAdd = { navController.navigate(TransactionEditDestination()) },
                    onOpen = { navController.navigate(TransactionEditDestination(id = it)) },
                )
            }
            composable<TransactionEditDestination> {
                TransactionEditRoute(onBack = { navController.popBackStack() })
            }
            composable<BudgetsDestination> { BudgetsRoute() }
            composable<ReportsDestination> { ReportsRoute() }
            composable<SettingsDestination> {
                SettingsRoute(
                    onOpenCategories = { navController.navigate(CategoriesDestination) },
                    onOpenRates = { navController.navigate(RatesDestination) },
                )
            }
            composable<CategoriesDestination> { CategoriesRoute(onBack = { navController.popBackStack() }) }
            composable<RatesDestination> { RatesRoute(onBack = { navController.popBackStack() }) }
        }
    }
}

/** Nawigacja między zakładkami z zachowaniem stanu każdej z nich. */
private fun NavHostController.navigateTopLevel(route: Any) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
