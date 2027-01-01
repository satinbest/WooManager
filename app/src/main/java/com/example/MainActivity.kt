package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.ui.draw.scale
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ObjectAnimator
import android.provider.Settings
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.example.core.designsystem.SignatureLaunchConfig
import com.example.core.designsystem.SignatureLaunchScreen
import com.example.core.designsystem.SingleLineLabel
import com.example.core.designsystem.shouldShowAllBottomBarLabels
import kotlinx.coroutines.delay
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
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
import com.example.feature.notifications.NotificationRouter
import com.example.feature.notifications.NotificationTarget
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
    const val STORE_HEALTH = "stores/health/{storeId}"
    const val NOTIFICATIONS = "notifications"
    const val SETTINGS = "settings"
    const val INVOICE_SETTINGS = "settings/invoice"
    const val APP_UPDATES = "updates/app"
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
    private var appViewModelRef: WooAppViewModel? = null
    private var initialPendingTarget: NotificationTarget? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        splashScreen.setOnExitAnimationListener { splashViewProvider ->
            val animatorScale = runCatching {
                Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
            }.getOrDefault(1f)
            if (animatorScale == 0f) {
                splashViewProvider.remove()
                return@setOnExitAnimationListener
            }
            ObjectAnimator.ofFloat(splashViewProvider.view, View.ALPHA, 1f, 0f).apply {
                duration = 160L
                interpolator = DecelerateInterpolator()
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        splashViewProvider.remove()
                    }
                    override fun onAnimationCancel(animation: Animator) {
                        splashViewProvider.remove()
                    }
                })
                start()
            }
        }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as WooManagerApp

        // Parse notification intent on cold start / process recreation and clear extras so rotation won't replay it.
        if (savedInstanceState == null) {
            initialPendingTarget = NotificationRouter.parseIntent(intent)
            if (initialPendingTarget != null) {
                NotificationRouter.clearIntentExtras(intent)
            }
        } else {
            // Even on recreation, guard against unconsumed notification extras sticking around.
            val parsed = NotificationRouter.parseIntent(intent)
            if (parsed != null) {
                initialPendingTarget = parsed
                NotificationRouter.clearIntentExtras(intent)
            }
        }

        setContent {
            val viewModel: WooAppViewModel = viewModel(
                factory = object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(
                        modelClass: Class<T>,
                        extras: CreationExtras,
                    ): T = WooAppViewModel(
                        container = app.container,
                        savedStateHandle = extras.createSavedStateHandle(),
                    ) as T
                },
            )
            SideEffect {
                appViewModelRef = viewModel
            }
            LaunchedEffect(Unit) {
                initialPendingTarget?.let { target ->
                    viewModel.enqueueNotificationTarget(target)
                    initialPendingTarget = null
                }
            }
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val isSettingsLoaded by viewModel.isSettingsLoaded.collectAsStateWithLifecycle()
            val stores by viewModel.stores.collectAsStateWithLifecycle()
            val isUnlocked by viewModel.isUnlocked.collectAsStateWithLifecycle()

            val darkTheme = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            val gateState = SignatureLaunchConfig.resolveGateState(
                isSettingsLoaded = isSettingsLoaded,
                biometricLockEnabled = settings.biometricLockEnabled,
                isUnlocked = isUnlocked,
                hasStores = stores.isNotEmpty(),
            )
            val useDarkSystemBars = darkTheme || gateState == SignatureLaunchConfig.GATE_LOADING

            // Ensure status bar & navigation bar icons (clock, battery, wifi) always contrast clearly
            // with the active Light/Dark theme and the deep Royal Plum launch screen.
            val view = androidx.compose.ui.platform.LocalView.current
            if (!view.isInEditMode) {
                SideEffect {
                    val transparent = android.graphics.Color.TRANSPARENT
                    enableEdgeToEdge(
                        statusBarStyle = if (useDarkSystemBars) {
                            androidx.activity.SystemBarStyle.dark(transparent)
                        } else {
                            androidx.activity.SystemBarStyle.light(transparent, transparent)
                        },
                        navigationBarStyle = if (useDarkSystemBars) {
                            androidx.activity.SystemBarStyle.dark(transparent)
                        } else {
                            androidx.activity.SystemBarStyle.light(transparent, transparent)
                        },
                    )
                    val controller = androidx.core.view.WindowCompat.getInsetsController(window, view)
                    controller.isAppearanceLightStatusBars = !useDarkSystemBars
                    controller.isAppearanceLightNavigationBars = !useDarkSystemBars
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

                    AnimatedContent(
                        targetState = gateState,
                        transitionSpec = {
                            (fadeIn(tween(240, easing = FastOutSlowInEasing)) +
                                scaleIn(initialScale = 0.98f, animationSpec = tween(240, easing = FastOutSlowInEasing))) togetherWith
                                fadeOut(tween(160))
                        },
                        label = "root_gate",
                    ) { state ->
                        when (state) {
                            SignatureLaunchConfig.GATE_LOADING -> {
                                SignatureLaunchScreen(
                                    isDarkTheme = darkTheme,
                                    isPersian = settings.language.isRtl,
                                    versionName = BuildConfig.VERSION_NAME,
                                    appName = getString(R.string.app_name),
                                )
                            }
                            SignatureLaunchConfig.GATE_LOCKED -> {
                                var biometricError by remember { mutableStateOf<String?>(null) }
                                val isFa = settings.language.isRtl
                                LaunchedEffect(Unit) {
                                    delay(200) // Ensure window focus before BiometricPrompt on Xiaomi/Samsung
                                    if (BiometricLockHelper.canAuthenticate(this@MainActivity)) {
                                        BiometricLockHelper.authenticate(
                                            activity = this@MainActivity,
                                            isFa = isFa,
                                            onSuccess = {
                                                biometricError = null
                                                viewModel.unlockApp()
                                            },
                                            onError = { err -> biometricError = err },
                                        )
                                    } else {
                                        viewModel.emitMessage(
                                            if (isFa) "قفل بیومتریک روی دستگاه فعال نیست؛ قفل برنامه باز شد."
                                            else "Biometric/device lock unavailable; app unlocked."
                                        )
                                        viewModel.unlockApp()
                                    }
                                }
                                BiometricLockScreen(
                                    isFa = isFa,
                                    errorMessage = biometricError,
                                    onUnlockClick = {
                                        biometricError = null
                                        if (BiometricLockHelper.canAuthenticate(this@MainActivity)) {
                                            BiometricLockHelper.authenticate(
                                                activity = this@MainActivity,
                                                isFa = isFa,
                                                onSuccess = {
                                                    biometricError = null
                                                    viewModel.unlockApp()
                                                },
                                                onError = { err -> biometricError = err },
                                            )
                                        } else {
                                            biometricError = if (isFa) {
                                                "قفل صفحه یا اثر انگشت در تنظیمات گوشی فعال نشده است."
                                            } else {
                                                "No fingerprint or screen lock configured on this device."
                                            }
                                        }
                                    },
                                )
                            }
                            SignatureLaunchConfig.GATE_CONNECT -> {
                                StoreConnectScreen(
                                    viewModel = viewModel,
                                    onConnected = {},
                                )
                            }
                            else -> {
                                WooMainShell(
                                    viewModel = viewModel,
                                    snackbarHostState = snackbarHostState,
                                    isRtl = settings.language.isRtl,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val parsed = NotificationRouter.parseIntent(intent) ?: return
        NotificationRouter.clearIntentExtras(intent)
        val vm = appViewModelRef
        if (vm != null) {
            vm.enqueueNotificationTarget(parsed)
        } else {
            initialPendingTarget = parsed
        }
    }
}

private fun NavController.navigateSingleTopSafe(route: String) {
    if (currentDestination?.route == route) return
    navigate(route) {
        launchSingleTop = true
    }
}

private fun NavController.navigateDetailSafe(routePattern: String, concreteRoute: String, argKey: String, argValue: Long) {
    val entry = currentBackStackEntry
    if (entry?.destination?.route == routePattern && entry.arguments?.getLong(argKey) == argValue) {
        return
    }
    navigate(concreteRoute) {
        launchSingleTop = true
    }
}

private fun NavController.navigateTabSafe(route: String) {
    if (currentDestination?.route == route) return
    navigate(route) {
        popUpTo(WooRoutes.DASHBOARD) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
internal fun WooMainShell(
    viewModel: WooAppViewModel,
    snackbarHostState: SnackbarHostState,
    isRtl: Boolean,
    safeDrawingInsets: WindowInsets = WindowInsets.safeDrawing,
) {
    val strings = LocalAppStrings.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    // Update notifications arrive calmly via the Notification Center, badge, subtle bell motion,
    // and optional OS notification — never by interrupting the user with an automatic modal dialog.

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

    val activeStore by viewModel.activeStore.collectAsStateWithLifecycle()
    val stores by viewModel.stores.collectAsStateWithLifecycle()
    val pendingTarget by viewModel.pendingNotificationTarget.collectAsStateWithLifecycle()
    val calmEase = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }

    // Consume validated notification deep-link destinations strictly AFTER authentication succeeds.
    LaunchedEffect(pendingTarget, stores, activeStore?.id) {
        val target = pendingTarget ?: return@LaunchedEffect

        // App-level update notifications are independent of any WooCommerce store.
        if (target is NotificationTarget.AppUpdate) {
            viewModel.markNotificationReadByEvent(target.storeId, target.eventId)
            navController.navigate(WooRoutes.APP_UPDATES) {
                launchSingleTop = true
            }
            viewModel.consumeNotificationTarget(target.eventId)
            return@LaunchedEffect
        }

        val targetStore = stores.firstOrNull { it.id == target.storeId }
        if (targetStore == null) {
            viewModel.consumeNotificationTarget(target.eventId)
            viewModel.emitMessage(
                if (isRtl) "فروشگاه مربوط به این اعلان حذف شده یا در دسترس نیست."
                else "The store for this notification is no longer available."
            )
            return@LaunchedEffect
        }

        if (activeStore?.id != targetStore.id) {
            viewModel.selectActiveStore(targetStore.id, silent = true)
            // Wait until activeStore updates before navigating into the store-scoped screen.
            return@LaunchedEffect
        }

        // Mark matching in-app notification history record as read when opened from system shade.
        viewModel.markNotificationReadByEvent(target.storeId, target.eventId)

        // Build a logical back stack rooted at Dashboard → section tab → detail screen.
        when (target) {
            is NotificationTarget.OrderDetail -> {
                navController.navigate(WooRoutes.ORDERS) {
                    popUpTo(WooRoutes.DASHBOARD) { saveState = false }
                    launchSingleTop = true
                }
                navController.navigate("orders/${target.orderId}") {
                    launchSingleTop = true
                }
            }
            is NotificationTarget.ProductDetail -> {
                navController.navigate(WooRoutes.PRODUCTS) {
                    popUpTo(WooRoutes.DASHBOARD) { saveState = false }
                    launchSingleTop = true
                }
                navController.navigate("products/edit/${target.productId}") {
                    launchSingleTop = true
                }
            }
            is NotificationTarget.ProductReview -> {
                navController.navigate(WooRoutes.MORE) {
                    popUpTo(WooRoutes.DASHBOARD) { saveState = false }
                    launchSingleTop = true
                }
                navController.navigate(WooRoutes.REVIEWS) {
                    launchSingleTop = true
                }
            }
            is NotificationTarget.StoreHealth -> {
                navController.navigate(WooRoutes.STORES) {
                    popUpTo(WooRoutes.DASHBOARD) { saveState = false }
                    launchSingleTop = true
                }
                navController.navigate("stores/health/${target.storeId}") {
                    launchSingleTop = true
                }
            }
            is NotificationTarget.AppUpdate -> Unit
        }
        viewModel.consumeNotificationTarget(target.eventId)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp
        val fontScale = LocalDensity.current.fontScale
        val showAllBottomLabels = shouldShowAllBottomBarLabels(maxWidth, tabs.size, fontScale)

        WooShellFrame(
            useRail = useRail,
            showChrome = showChrome,
            safeDrawingInsets = safeDrawingInsets,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            rail = { railInsets ->
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                    windowInsets = railInsets,
                    header = {
                        Column(
                            modifier = Modifier.padding(top = 10.dp, bottom = 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            com.example.core.designsystem.StoreFaviconAvatar(
                                faviconUrl = activeStore?.faviconUrl.orEmpty(),
                                contentDescription = activeStore?.name ?: strings.appName,
                                size = 40.dp,
                            )
                        }
                    },
                    modifier = Modifier.testTag("woo_shell_rail"),
                ) {
                    Spacer(Modifier.height(6.dp))
                    tabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        val iconScale by animateFloatAsState(
                            targetValue = if (selected) 1.08f else 0.96f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessLow,
                            ),
                            label = "rail_icon_scale_${tab.route}",
                        )
                        NavigationRailItem(
                            selected = selected,
                            onClick = {
                                if (!selected) {
                                    navController.navigateTabSafe(tab.route)
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label,
                                    modifier = Modifier.scale(iconScale),
                                )
                            },
                            label = {
                                SingleLineLabel(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            },
                            colors = NavigationRailItemDefaults.colors(
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                            modifier = Modifier
                                .padding(vertical = 4.dp)
                                .testTag(tab.testTag),
                        )
                    }
                }
            },
            bottomBar = { bottomBarInsets ->
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                    windowInsets = bottomBarInsets,
                    modifier = Modifier.testTag("woo_shell_bottom_bar"),
                ) {
                    tabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        val iconScale by animateFloatAsState(
                            targetValue = if (selected) 1.08f else 0.96f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessLow,
                            ),
                            label = "bar_icon_scale_${tab.route}",
                        )
                        NavigationBarItem(
                            selected = selected,
                            alwaysShowLabel = showAllBottomLabels,
                            onClick = {
                                if (!selected) {
                                    navController.navigateTabSafe(tab.route)
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label,
                                    modifier = Modifier.scale(iconScale),
                                )
                            },
                            label = {
                                SingleLineLabel(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            },
                            modifier = Modifier.testTag(tab.testTag),
                        )
                    }
                }
            },
        ) { contentModifier ->
            val dir = if (isRtl) -1 else 1
            NavHost(
                navController = navController,
                startDestination = WooRoutes.DASHBOARD,
                modifier = contentModifier,
                    enterTransition = {
                        val isTabSwitch = initialState.destination.route in topLevelRoutes &&
                            targetState.destination.route in topLevelRoutes
                        if (isTabSwitch) {
                            fadeIn(tween(420, easing = calmEase)) +
                                scaleIn(initialScale = 0.985f, animationSpec = tween(420, easing = calmEase))
                        } else {
                            fadeIn(tween(380, easing = calmEase)) +
                                slideInHorizontally(tween(400, easing = calmEase)) { it / 18 * dir }
                        }
                    },
                    exitTransition = {
                        val isTabSwitch = initialState.destination.route in topLevelRoutes &&
                            targetState.destination.route in topLevelRoutes
                        if (isTabSwitch) {
                            fadeOut(tween(260, easing = calmEase)) +
                                scaleOut(targetScale = 0.99f, animationSpec = tween(260, easing = calmEase))
                        } else {
                            fadeOut(tween(280, easing = calmEase)) +
                                slideOutHorizontally(tween(360, easing = calmEase)) { -it / 24 * dir }
                        }
                    },
                    popEnterTransition = {
                        fadeIn(tween(380, easing = calmEase)) +
                            slideInHorizontally(tween(400, easing = calmEase)) { -it / 18 * dir }
                    },
                    popExitTransition = {
                        fadeOut(tween(260, easing = calmEase)) +
                            slideOutHorizontally(tween(360, easing = calmEase)) { it / 20 * dir }
                    },
                ) {
                    composable(WooRoutes.DASHBOARD) {
                        DashboardScreen(
                            viewModel = viewModel,
                            onOpenOrder = { id ->
                                navController.navigateDetailSafe(WooRoutes.ORDER_DETAIL, "orders/$id", "orderId", id)
                            },
                            onNavigateOrders = { navController.navigateTabSafe(WooRoutes.ORDERS) },
                            onNavigateInventory = { navController.navigateSingleTopSafe(WooRoutes.INVENTORY) },
                            onNavigateStores = { navController.navigateSingleTopSafe(WooRoutes.STORES) },
                            onNavigateReports = { navController.navigateSingleTopSafe(WooRoutes.REPORTS) },
                            onOpenNotifications = { navController.navigateSingleTopSafe(WooRoutes.NOTIFICATIONS) },
                        )
                    }
                    composable(WooRoutes.ORDERS) {
                        OrdersScreen(
                            viewModel = viewModel,
                            onOpenOrder = { id ->
                                navController.navigateDetailSafe(WooRoutes.ORDER_DETAIL, "orders/$id", "orderId", id)
                            },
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
                            onBack = {
                                if (!navController.popBackStack()) {
                                    navController.navigateTabSafe(WooRoutes.ORDERS)
                                }
                            },
                        )
                    }
                    composable(WooRoutes.PRODUCTS) {
                        ProductsScreen(
                            viewModel = viewModel,
                            onOpenProduct = { id ->
                                navController.navigateDetailSafe(WooRoutes.PRODUCT_EDITOR, "products/edit/$id", "productId", id)
                            },
                            onCreateProduct = {
                                navController.navigateDetailSafe(WooRoutes.PRODUCT_EDITOR, "products/edit/0", "productId", 0L)
                            },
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
                            onBack = {
                                if (!navController.popBackStack()) {
                                    navController.navigateTabSafe(WooRoutes.PRODUCTS)
                                }
                            },
                        )
                    }
                    composable(WooRoutes.CUSTOMERS) {
                        CustomersScreen(
                            viewModel = viewModel,
                            onOpenOrder = { id ->
                                navController.navigateDetailSafe(WooRoutes.ORDER_DETAIL, "orders/$id", "orderId", id)
                            },
                        )
                    }
                    composable(WooRoutes.MORE) {
                        MoreMenuScreen(
                            viewModel = viewModel,
                            onOpenReports = { navController.navigateSingleTopSafe(WooRoutes.REPORTS) },
                            onOpenInventory = { navController.navigateSingleTopSafe(WooRoutes.INVENTORY) },
                            onOpenCoupons = { navController.navigateSingleTopSafe(WooRoutes.COUPONS) },
                            onOpenCategories = { navController.navigateSingleTopSafe(WooRoutes.CATEGORIES) },
                            onOpenReviews = { navController.navigateSingleTopSafe(WooRoutes.REVIEWS) },
                            onOpenStores = { navController.navigateSingleTopSafe(WooRoutes.STORES) },
                            onOpenSettings = { navController.navigateSingleTopSafe(WooRoutes.SETTINGS) },
                            onOpenAbout = { navController.navigateSingleTopSafe(WooRoutes.ABOUT) },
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
                            onAddStore = { navController.navigateSingleTopSafe(WooRoutes.CONNECT) },
                            onEditStore = { navController.navigateSingleTopSafe(WooRoutes.CONNECT) },
                            onOpenHealth = { id -> navController.navigateSingleTopSafe("stores/health/$id") },
                            onBack = { navController.popBackStack() },
                        )
                    }
                    composable(
                        route = WooRoutes.STORE_HEALTH,
                        arguments = listOf(navArgument("storeId") { type = NavType.StringType }),
                    ) { entry ->
                        val sid = entry.arguments?.getString("storeId")
                        StoreHealthScreen(
                            storeId = sid,
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() },
                        )
                    }
                    composable(WooRoutes.NOTIFICATIONS) {
                        com.example.feature.notifications.NotificationCenterScreen(
                            viewModel = viewModel,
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
                    composable(WooRoutes.SETTINGS) {
                        SettingsScreen(
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() },
                            onOpenInvoiceSettings = { navController.navigateSingleTopSafe(WooRoutes.INVOICE_SETTINGS) },
                            onOpenStoreHealth = { id -> navController.navigateSingleTopSafe("stores/health/$id") },
                            onOpenAppUpdates = { navController.navigateSingleTopSafe(WooRoutes.APP_UPDATES) },
                        )
                    }
                    composable(WooRoutes.INVOICE_SETTINGS) {
                        InvoiceSettingsScreen(
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() },
                        )
                    }
                    composable(WooRoutes.APP_UPDATES) {
                        com.example.feature.updates.AppUpdateScreen(
                            viewModel = viewModel,
                            onBack = {
                                if (!navController.popBackStack()) {
                                    navController.navigateTabSafe(WooRoutes.DASHBOARD)
                                }
                            },
                        )
                    }
                    composable(WooRoutes.ABOUT) {
                        AboutAndSystemScreen(
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() },
                            onOpenAppUpdates = { navController.navigateSingleTopSafe(WooRoutes.APP_UPDATES) },
                        )
                    }
                }
            }
        }
}

/**
 * Single authoritative WindowInsets owner for the authenticated app shell.
 *
 * - When the NavigationRail is shown (`useRail && showChrome`), the rail owns
 *   `safeDrawing` on `Vertical + Start` directly via its `windowInsets` parameter
 *   (painting edge-to-edge without double padding), and the sibling Scaffold owns
 *   `safeDrawing` on `Vertical + End` so start display cutouts are never duplicated.
 * - When using the bottom NavigationBar (`!useRail && showChrome`), the bar owns
 *   `safeDrawing` on `Horizontal + Bottom` (including landscape cutouts).
 * - Destination content applies `padding(innerPadding)` and consumes exactly
 *   `innerPadding` (what Scaffold actually applied) plus `safeDrawing.only(Start)`
 *   when the NavigationRail owns the start edge, so nested Scaffolds, TopAppBars,
 *   dual-mode StoreConnect, and bottom/IME modifiers never re-apply handled insets
 *   without blindly masking any unapplied inset edge.
 */
@Composable
internal fun WooShellFrame(
    useRail: Boolean,
    showChrome: Boolean,
    safeDrawingInsets: WindowInsets = WindowInsets.safeDrawing,
    snackbarHost: @Composable () -> Unit = {},
    rail: @Composable (WindowInsets) -> Unit = {},
    bottomBar: @Composable (WindowInsets) -> Unit = {},
    content: @Composable (Modifier) -> Unit,
) {
    Row(modifier = Modifier.fillMaxSize()) {
        if (useRail && showChrome) {
            rail(safeDrawingInsets.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start))
            VerticalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
            )
        }

        val shellContentInsets = if (useRail && showChrome) {
            safeDrawingInsets.only(WindowInsetsSides.Vertical + WindowInsetsSides.End)
        } else {
            safeDrawingInsets
        }
        val railOwnedInsets = if (useRail && showChrome) {
            safeDrawingInsets.only(WindowInsetsSides.Start)
        } else {
            WindowInsets(0, 0, 0, 0)
        }

        Scaffold(
            modifier = Modifier
                .weight(1f)
                .testTag("woo_shell_scaffold"),
            snackbarHost = snackbarHost,
            contentWindowInsets = shellContentInsets,
            bottomBar = {
                if (!useRail && showChrome) {
                    bottomBar(safeDrawingInsets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                }
            },
        ) { innerPadding ->
            content(
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
                    .consumeWindowInsets(railOwnedInsets)
                    .testTag("woo_shell_content"),
            )
        }
    }
}

