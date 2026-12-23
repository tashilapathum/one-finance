package com.tantalum.onefinance.app

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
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
import androidx.navigation.toRoute
import com.tantalum.onefinance.R
import com.tantalum.onefinance.core.designsystem.Motion
import com.tantalum.onefinance.data.prefs.HomeTab
import com.tantalum.onefinance.feature.about.AboutScreen
import com.tantalum.onefinance.feature.about.LicensesScreen
import com.tantalum.onefinance.feature.accounts.AccountDetailScreen
import com.tantalum.onefinance.feature.accounts.AccountsScreen
import com.tantalum.onefinance.feature.activity.ActivityScreen
import com.tantalum.onefinance.feature.categories.CategoriesScreen
import com.tantalum.onefinance.feature.investments.InvestmentDetailScreen
import com.tantalum.onefinance.feature.investments.InvestmentsScreen
import com.tantalum.onefinance.feature.pro.ProScreen
import com.tantalum.onefinance.feature.quicklist.QuickListScreen
import com.tantalum.onefinance.feature.reports.ReportsScreen
import com.tantalum.onefinance.feature.settings.SettingsScreen
import com.tantalum.onefinance.feature.tools.BillsScreen
import com.tantalum.onefinance.feature.tools.CalculatorScreen
import com.tantalum.onefinance.feature.tools.CartScreen
import com.tantalum.onefinance.feature.tools.LoansScreen
import com.tantalum.onefinance.feature.tools.ToolsScreen
import com.tantalum.onefinance.feature.wallet.WalletScreen
import com.tantalum.onefinance.navigation.AboutRoute
import com.tantalum.onefinance.navigation.AccountDetailRoute
import com.tantalum.onefinance.navigation.AccountsRoute
import com.tantalum.onefinance.navigation.ActivityRoute
import com.tantalum.onefinance.navigation.BillsRoute
import com.tantalum.onefinance.navigation.CalculatorRoute
import com.tantalum.onefinance.navigation.CartRoute
import com.tantalum.onefinance.navigation.CategoriesRoute
import com.tantalum.onefinance.navigation.InvestmentDetailRoute
import com.tantalum.onefinance.navigation.InvestmentsRoute
import com.tantalum.onefinance.navigation.LicensesRoute
import com.tantalum.onefinance.navigation.LoansRoute
import com.tantalum.onefinance.navigation.ProRoute
import com.tantalum.onefinance.navigation.QuickListRoute
import com.tantalum.onefinance.navigation.ReportsRoute
import com.tantalum.onefinance.navigation.SettingsRoute
import com.tantalum.onefinance.navigation.ToolsRoute
import com.tantalum.onefinance.navigation.WalletRoute
import kotlin.reflect.KClass

private data class Tab(val route: Any, val type: KClass<*>, @StringRes val label: Int, val icon: ImageVector)

private val tabs = listOf(
    Tab(WalletRoute, WalletRoute::class, R.string.tab_wallet, Icons.Rounded.AccountBalanceWallet),
    Tab(AccountsRoute, AccountsRoute::class, R.string.tab_accounts, Icons.Rounded.AccountBalance),
    Tab(ActivityRoute, ActivityRoute::class, R.string.tab_activity, Icons.AutoMirrored.Rounded.ReceiptLong),
    Tab(InvestmentsRoute, InvestmentsRoute::class, R.string.tab_invest, Icons.Rounded.ShowChart),
    Tab(ToolsRoute, ToolsRoute::class, R.string.tab_tools, Icons.Rounded.Dashboard),
)

/** App-wide snackbar host (undo messages etc.). */
val LocalSnackbar = staticCompositionLocalOf<SnackbarHostState> { error("no snackbar host") }

/** The one snackbar host, shared so [UndoBus] messages can be shown from outside the scaffold. */
object SnackbarHolder { val host = SnackbarHostState() }

fun appSnackbarHost(): SnackbarHostState = SnackbarHolder.host

/** Navigation callbacks shared by every screen. */
class AppNavigator(private val nav: NavHostController) {
    fun open(route: Any) = nav.navigate(route) { launchSingleTop = true }
    fun back() = nav.popBackStack()
    fun tab(route: Any) = nav.navigate(route) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

val LocalNavigator = staticCompositionLocalOf<AppNavigator> { error("no navigator") }

private fun HomeTab.route(): Any = when (this) {
    HomeTab.WALLET -> WalletRoute
    HomeTab.ACCOUNTS -> AccountsRoute
    HomeTab.ACTIVITY -> ActivityRoute
    HomeTab.INVESTMENTS -> InvestmentsRoute
    HomeTab.TOOLS -> ToolsRoute
}

private val tabTypes = tabs.map { it.type }

@Composable
fun MainScaffold(homeTab: HomeTab) {
    val nav = rememberNavController()
    val navigator = remember(nav) { AppNavigator(nav) }
    val snackbar = SnackbarHolder.host
    val entry by nav.currentBackStackEntryAsState()
    val destination = entry?.destination
    val onTab = destination == null || tabs.any { t -> destination.hierarchy.any { it.hasRoute(t.type) } }

    // Wide windows (landscape, tablets, unfolded) get a side rail instead of the bottom bar.
    val wide = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 600
    CompositionLocalProvider(LocalNavigator provides navigator, LocalSnackbar provides snackbar) {
        androidx.compose.foundation.layout.Row {
        if (wide && onTab) {
            androidx.compose.material3.NavigationRail(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.windowInsetsPadding(androidx.compose.foundation.layout.WindowInsets.systemBars.only(
                    androidx.compose.foundation.layout.WindowInsetsSides.Vertical + androidx.compose.foundation.layout.WindowInsetsSides.Start)),
            ) {
                androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                tabs.forEach { tab ->
                    val selected = destination?.hierarchy?.any { it.hasRoute(tab.type) } == true
                    androidx.compose.material3.NavigationRailItem(
                        selected = selected, onClick = { navigator.tab(tab.route) },
                        icon = { Icon(tab.icon, contentDescription = null) }, label = { Text(stringResource(tab.label), maxLines = 1) },
                        colors = androidx.compose.material3.NavigationRailItemDefaults.colors(indicatorColor = MaterialTheme.colorScheme.primaryContainer),
                    )
                }
                androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
            }
        }
        Scaffold(
            snackbarHost = { SnackbarHost(snackbar) },
            contentWindowInsets = WindowInsets(0),
            bottomBar = {
                if (onTab && !wide) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                        tabs.forEach { tab ->
                            val selected = destination?.hierarchy?.any { it.hasRoute(tab.type) } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigator.tab(tab.route) },
                                icon = { Icon(tab.icon, contentDescription = null) },
                                label = { Text(stringResource(tab.label), maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(indicatorColor = MaterialTheme.colorScheme.primaryContainer),
                            )
                        }
                    }
                }
            },
        ) { padding ->
            NavHost(
                navController = nav,
                startDestination = homeTab.route(),
                modifier = Modifier.padding(padding).consumeWindowInsets(padding),
                enterTransition = { enterFor(this) },
                exitTransition = { exitFor(this) },
                popEnterTransition = { popEnterFor(this) },
                popExitTransition = { popExitFor(this) },
            ) {
                composable<WalletRoute> { WalletScreen() }
                composable<AccountsRoute> { AccountsScreen() }
                composable<ActivityRoute> { ActivityScreen() }
                composable<InvestmentsRoute> { InvestmentsScreen() }
                composable<ToolsRoute> { ToolsScreen() }
                composable<AccountDetailRoute> { AccountDetailScreen(it.toRoute<AccountDetailRoute>().id) }
                composable<InvestmentDetailRoute> { InvestmentDetailScreen(it.toRoute<InvestmentDetailRoute>().id) }
                composable<ReportsRoute> { ReportsScreen() }
                composable<CategoriesRoute> { CategoriesScreen() }
                composable<QuickListRoute> { QuickListScreen() }
                composable<SettingsRoute> { SettingsScreen() }
                composable<ProRoute> { ProScreen() }
                composable<AboutRoute> { AboutScreen() }
                composable<LicensesRoute> { LicensesScreen() }
                composable<BillsRoute> { BillsScreen() }
                composable<CartRoute> { CartScreen() }
                composable<LoansRoute> { LoansScreen() }
                composable<CalculatorRoute> { CalculatorScreen() }
            }
        }
        }
    }
}

/* Tab ↔ tab: fade-through. Push/pop: shared-axis X (24dp slide + fade). */
private fun isTabSwitch(scope: AnimatedContentTransitionScope<androidx.navigation.NavBackStackEntry>): Boolean {
    val from = scope.initialState.destination
    val to = scope.targetState.destination
    return tabTypes.any { from.hasRoute(it) } && tabTypes.any { to.hasRoute(it) }
}

private fun enterFor(s: AnimatedContentTransitionScope<androidx.navigation.NavBackStackEntry>): EnterTransition =
    if (isTabSwitch(s)) fadeIn(Motion.enter(Motion.STANDARD, 60)) + scaleIn(Motion.enter(Motion.STANDARD, 60), initialScale = 0.98f)
    else slideInHorizontally(Motion.enter(Motion.STANDARD)) { (it * 0.08f).toInt() } + fadeIn(Motion.enter(Motion.STANDARD))

private fun exitFor(s: AnimatedContentTransitionScope<androidx.navigation.NavBackStackEntry>): ExitTransition =
    if (isTabSwitch(s)) fadeOut(Motion.exit(90))
    else slideOutHorizontally(Motion.exit(Motion.STANDARD)) { -(it * 0.04f).toInt() } + fadeOut(Motion.exit(Motion.QUICK))

private fun popEnterFor(s: AnimatedContentTransitionScope<androidx.navigation.NavBackStackEntry>): EnterTransition =
    if (isTabSwitch(s)) enterFor(s)
    else slideInHorizontally(Motion.enter(Motion.STANDARD)) { -(it * 0.04f).toInt() } + fadeIn(Motion.enter(Motion.STANDARD))

private fun popExitFor(s: AnimatedContentTransitionScope<androidx.navigation.NavBackStackEntry>): ExitTransition =
    if (isTabSwitch(s)) exitFor(s)
    else slideOutHorizontally(Motion.exit(Motion.STANDARD)) { (it * 0.08f).toInt() } + fadeOut(Motion.exit(Motion.QUICK))

