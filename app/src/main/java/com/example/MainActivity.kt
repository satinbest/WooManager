package com.example

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.example.core.localization.AppStrings
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalCalendarType
import com.example.core.localization.ThemeMode
import com.example.core.security.BiometricLockHelper
import com.example.feature.authentication.BiometricLockScreen
import com.example.feature.authentication.StoreConnectScreen
import com.example.feature.coupons.CouponsScreen
import com.example.feature.customers.CustomersScreen
import com.example.feature.dashboard.DashboardScreen
import com.example.feature.inventory.InventoryScreen
import com.example.feature.orders.OrderDetailScreen
import com.example.feature.orders.OrdersScreen
import com.example.feature.products.ProductEditorScreen
import com.example.feature.products.ProductsScreen
import com.example.feature.reports.ReportsScreen
import com.example.feature.settings.*
import com.example.ui.WooAppViewModel
import com.example.ui.theme.WooManagerTheme

object WooRoutes {
    const val CONNECT = "connect"
    const val DASHBOARD = "dashboard"
    const val ORDERS = "orders"
    const val ORDER_DETAIL = "orders/{orderId}"
    const val PRODUCTS = "products"
    const val PRODUCT_EDITOR = "products/edit/{productId}"
    const val CUSTOMERS = "customers"
    const val MORE = "more"
    const val INVENTORY = "inventory"
    const val COUPONS = "coupons"
    const val REPORTS = "reports"
    const val CATEGORIES = "categories"
    const val REVIEWS = "reviews"
    const val STORES = "stores"
    const val SETTINGS = "settings"
    const val ABOUT = "about"
}

private data class BottomNavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as WooManagerApp

        setContent {
            val viewModel: WooAppViewModel = viewModel(
                factory = object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(modelClass: Class<T>): T =
                        WooAppViewModel(app.container) as T
                },
            )
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val stores by viewModel.stores.collectAsStateWithLifecycle()
            val isUnlocked by viewModel.isUnlocked.collectAsStateWithLifecycle()

            val darkTheme = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            // Ensure status bar & navigation bar icons (clock, battery, wifi) always contrast clearly
            // with the app's active Light/Dark theme, even when it overrides the device system theme.
            val view = androidx.compose.ui.platform.LocalView.current
            if (!view.isInEditMode) {
                SideEffect {
                    val transparent = android.graphics.Color.TRANSPARENT
                    enableEdgeToEdge(
                        statusBarStyle = if (darkTheme) {
                            androidx.activity.SystemBarStyle.dark(transparent)
                        } else {
                            androidx.activity.SystemBarStyle.light(transparent, transparent)
                        },
                        navigationBarStyle = if (darkTheme) {
                            androidx.activity.SystemBarStyle.dark(transparent)
                        } else {
                            androidx.activity.SystemBarStyle.light(transparent, transparent)
                        },
                    )
                    val controller = androidx.core.view.WindowCompat.getInsetsController(window, view)
                    controller.isAppearanceLightStatusBars = !darkTheme
                    controller.isAppearanceLightNavigationBars = !darkTheme
                }
            }

            val appStrings = remember(settings.language) { AppStrings.forLanguage(settings.language) }
            val layoutDirection = if (settings.language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

            CompositionLocalProvider(
                LocalAppStrings provides appStrings,
                LocalCalendarType provides settings.calendarType,
                LocalLayoutDirection provides layoutDirection,
            ) {
                WooManagerTheme(darkTheme = darkTheme) {
                    val snackbarHostState = remember { SnackbarHostState() }
                    LaunchedEffect(Unit) {
                        viewModel.toastMessage.collect { msg ->
                            snackbarHostState.showSnackbar(msg)
                        }
                    }

                    if (settings.biometricLockEnabled && !isUnlocked && stores.isNotEmpty()) {
                        LaunchedEffect(Unit) {
                            if (BiometricLockHelper.canAuthenticate(this@MainActivity)) {
                                BiometricLockHelper.authenticate(
                                    activity = this@MainActivity,
                                    onSuccess = { viewModel.unlockApp() },
                                    onError = {},
                                )
                            } else {
                                viewModel.unlockApp()
                            }
                        }
                        BiometricLockScreen(
                            isFa = settings.language.isRtl,
                            onUnlockClick = {
                                BiometricLockHelper.authenticate(
                                    activity = this@MainActivity,
                                    onSuccess = { viewModel.unlockApp() },
                                    onError = { err -> viewModel.emitMessage(err) },
                                )
                            },
                        )
                    } else if (stores.isEmpty()) {
                        StoreConnectScreen(
                            viewModel = viewModel,
                            onConnected = {},
                        )
                    } else {
                        WooMainShell(viewModel = viewModel, snackbarHostState = snackbarHostState)
                    }
                }
            }
        }
    }
}

@Composable
private fun WooMainShell(
    viewModel: WooAppViewModel,
    snackbarHostState: SnackbarHostState,
) {
    val strings = LocalAppStrings.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val tabs = remember(strings) {
        listOf(
            BottomNavTab(WooRoutes.DASHBOARD, strings.navDashboard, Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "nav_dashboard"),
            BottomNavTab(WooRoutes.ORDERS, strings.navOrders, Icons.Filled.ShoppingBag, Icons.Outlined.ShoppingBag, "nav_orders"),
            BottomNavTab(WooRoutes.PRODUCTS, strings.navProducts, Icons.Filled.Inventory2, Icons.Outlined.Inventory2, "nav_products"),
            BottomNavTab(WooRoutes.CUSTOMERS, strings.navCustomers, Icons.Filled.People, Icons.Outlined.People, "nav_customers"),
            BottomNavTab(WooRoutes.MORE, strings.navMore, Icons.Filled.Menu, Icons.Outlined.Menu, "nav_more"),
        )
    }
    val topLevelRoutes = remember(tabs) { tabs.map { it.route }.toSet() }
    val showChrome = currentRoute in topLevelRoutes

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail && showChrome) {
                NavigationRail(
                    modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start)),
                ) {
                    Spacer(Modifier.height(12.dp))
                    tabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationRailItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(WooRoutes.DASHBOARD) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = tab.label) },
                            label = { Text(tab.label, maxLines = 1) },
                            modifier = Modifier.testTag(tab.testTag),
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    if (!useRail && showChrome) {
                        NavigationBar {
                            tabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(tab.route) {
                                            popUpTo(WooRoutes.DASHBOARD) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = { Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = tab.label) },
                                    label = { Text(tab.label, maxLines = 1) },
                                    modifier = Modifier.testTag(tab.testTag),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = WooRoutes.DASHBOARD,
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                ) {
                    composable(WooRoutes.DASHBOARD) {
                        DashboardScreen(
                            viewModel = viewModel,
                            onOpenOrder = { id -> navController.navigate("orders/$id") },
                            onNavigateOrders = { navController.navigate(WooRoutes.ORDERS) },
                            onNavigateInventory = { navController.navigate(WooRoutes.INVENTORY) },
                            onNavigateStores = { navController.navigate(WooRoutes.STORES) },
                            onNavigateReports = { navController.navigate(WooRoutes.REPORTS) },
                        )
                    }
                    composable(WooRoutes.ORDERS) {
                        OrdersScreen(
                            viewModel = viewModel,
                            onOpenOrder = { id -> navController.navigate("orders/$id") },
                        )
                    }
                    composable(
                        route = WooRoutes.ORDER_DETAIL,
                        arguments = listOf(navArgument("orderId") { type = NavType.LongType }),
                    ) { entry ->
                        val id = entry.arguments?.getLong("orderId") ?: 0L
                        OrderDetailScreen(
                            orderId = id,
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() },
                        )
                    }
                    composable(WooRoutes.PRODUCTS) {
                        ProductsScreen(
                            viewModel = viewModel,
                            onOpenProduct = { id -> navController.navigate("products/edit/$id") },
                            onCreateProduct = { navController.navigate("products/edit/0") },
                        )
                    }
                    composable(
                        route = WooRoutes.PRODUCT_EDITOR,
                        arguments = listOf(navArgument("productId") { type = NavType.LongType }),
                    ) { entry ->
                        val id = entry.arguments?.getLong("productId")?.takeIf { it > 0L }
                        ProductEditorScreen(
                            productId = id,
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() },
                        )
                    }
                    composable(WooRoutes.CUSTOMERS) {
                        CustomersScreen(
                            viewModel = viewModel,
                            onOpenOrder = { id -> navController.navigate("orders/$id") },
                        )
                    }
                    composable(WooRoutes.MORE) {
                        MoreMenuScreen(
                            viewModel = viewModel,
                            onOpenReports = { navController.navigate(WooRoutes.REPORTS) },
                            onOpenInventory = { navController.navigate(WooRoutes.INVENTORY) },
                            onOpenCoupons = { navController.navigate(WooRoutes.COUPONS) },
                            onOpenCategories = { navController.navigate(WooRoutes.CATEGORIES) },
                            onOpenReviews = { navController.navigate(WooRoutes.REVIEWS) },
                            onOpenStores = { navController.navigate(WooRoutes.STORES) },
                            onOpenSettings = { navController.navigate(WooRoutes.SETTINGS) },
                            onOpenAbout = { navController.navigate(WooRoutes.ABOUT) },
                        )
                    }
                    composable(WooRoutes.INVENTORY) { InventoryScreen(viewModel, onBack = { navController.popBackStack() }) }
                    composable(WooRoutes.COUPONS) { CouponsScreen(viewModel, onBack = { navController.popBackStack() }) }
                    composable(WooRoutes.REPORTS) { ReportsScreen(viewModel, onBack = { navController.popBackStack() }) }
                    composable(WooRoutes.CATEGORIES) { CategoriesScreen(viewModel, onBack = { navController.popBackStack() }) }
                    composable(WooRoutes.REVIEWS) { ReviewsScreen(viewModel, onBack = { navController.popBackStack() }) }
                    composable(WooRoutes.STORES) {
                        ManageStoresScreen(
                            viewModel = viewModel,
                            onAddStore = { navController.navigate(WooRoutes.CONNECT) },
                            onEditStore = { navController.navigate(WooRoutes.CONNECT) },
                            onBack = { navController.popBackStack() },
                        )
                    }
                    composable(WooRoutes.CONNECT) {
                        StoreConnectScreen(
                            viewModel = viewModel,
                            onConnected = { navController.popBackStack() },
                            onCancel = { navController.popBackStack() },
                        )
                    }
                    composable(WooRoutes.SETTINGS) { SettingsScreen(viewModel, onBack = { navController.popBackStack() }) }
                    composable(WooRoutes.ABOUT) { AboutAndSystemScreen(viewModel, onBack = { navController.popBackStack() }) }
                }
            }
        }
    }
}
