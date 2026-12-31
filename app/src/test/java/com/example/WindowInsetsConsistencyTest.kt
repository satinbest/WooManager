package com.example

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.onConsumedWindowInsetsChanged
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkManager
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.core.localization.AppLanguage
import com.example.core.localization.AppStrings
import com.example.core.localization.CalendarType
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalCalendarType
import com.example.core.security.UserSettings
import com.example.domain.model.DashboardMetrics
import com.example.domain.model.StoreConnection
import com.example.feature.dashboard.DashboardContent
import com.example.feature.orders.OrdersListContent
import com.example.feature.products.ProductEditorContent
import com.example.feature.products.ProductEditorForm
import com.example.feature.products.ProductFormValidation
import com.example.feature.updates.AppUpdateContent
import com.example.ui.AppUpdateUiState
import com.example.ui.DashboardUiState
import com.example.ui.ListUiState
import com.example.ui.WooAppViewModel
import com.example.ui.theme.WooManagerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.ZoneId

/**
 * Quantitative WindowInsets and vertical-boundary regression tests for UI-07B.
 *
 * Verifies single-owner `safeDrawing` inset application in [WooShellFrame],
 * zero duplicated top/bottom/start/IME offsets across nested Scaffolds,
 * consistent Dashboard vs. Orders content boundaries, NavigationRail/NavigationBar
 * safe-area handling, and RTL/LTR symmetry.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WindowInsetsConsistencyTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testStore = StoreConnection(
        id = "store-1",
        name = "Test Shop",
        baseUrl = "https://shop.example.com",
        consumerKey = "ck_test",
        consumerSecret = "cs_test",
        currencyCode = "IRR",
    )

    @Composable
    private fun TestEnv(
        language: AppLanguage = AppLanguage.FA,
        darkTheme: Boolean = false,
        fontScale: Float = 1f,
        content: @Composable () -> Unit,
    ) {
        CompositionLocalProvider(
            LocalAppStrings provides AppStrings.forLanguage(language),
            LocalCalendarType provides CalendarType.JALALI,
            LocalLayoutDirection provides if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
            LocalDensity provides Density(density = 1f, fontScale = fontScale),
        ) {
            WooManagerTheme(darkTheme = darkTheme, content = content)
        }
    }

    @Test
    @Config(qualifiers = "w393dp-h800dp-mdpi")
    fun ordersAndDashboard_shareExactShellTopAndBottomBoundaries_withoutDuplicateTopInset() {
        val statusBar = 40.dp
        val navBar = 28.dp
        val shellHeight = 800.dp
        val shellWidth = 393.dp
        var showOrders by mutableStateOf(false)

        composeRule.setContent {
            TestEnv(language = AppLanguage.FA) {
                Box(modifier = Modifier.size(width = shellWidth, height = shellHeight)) {
                    WooShellFrame(
                        useRail = false,
                        showChrome = true,
                        safeDrawingInsets = WindowInsets(top = statusBar, bottom = navBar),
                        bottomBar = { barInsets ->
                            NavigationBar(
                                windowInsets = barInsets,
                                modifier = Modifier.testTag("test_bottom_bar"),
                            ) {}
                        },
                    ) { contentModifier ->
                        Box(modifier = contentModifier) {
                            if (!showOrders) {
                                DashboardContent(
                                    settings = UserSettings(language = AppLanguage.FA),
                                    store = testStore,
                                    state = DashboardUiState(metrics = DashboardMetrics()),
                                    statusLabels = emptyMap(),
                                    unreadNotifications = 0,
                                    isOnline = true,
                                    onRefresh = {},
                                    onSelectRange = {},
                                    onOpenOrder = {},
                                    onNavigateOrders = {},
                                    onNavigateInventory = {},
                                    onNavigateStores = {},
                                    onNavigateReports = {},
                                )
                            } else {
                                OrdersListContent(
                                    state = ListUiState(),
                                    orderStatuses = emptyList(),
                                    statusLabels = emptyMap(),
                                    currency = "IRR",
                                    language = AppLanguage.FA,
                                    calendarType = CalendarType.JALALI,
                                    convertIrrToToman = true,
                                    zoneId = ZoneId.of("UTC"),
                                    isOnline = true,
                                    canWrite = true,
                                    isSelectionMode = false,
                                    selectedOrderIds = emptySet(),
                                    isApplyingBulkStatus = false,
                                    onRefresh = {},
                                    onLoadMore = {},
                                    onSearchChange = {},
                                    onStatusFilterChange = {},
                                    onResetFilters = {},
                                    onToggleSort = {},
                                    onEnterSelectionMode = {},
                                    onExitSelectionMode = {},
                                    onToggleSelectOrder = {},
                                    onToggleSelectAll = {},
                                    onCreateOrderClick = {},
                                    onOpenOrder = {},
                                    onOpenInvoice = {},
                                    onBulkStatusClick = {},
                                    onBulkPdfClick = {},
                                )
                            }
                        }
                    }
                }
            }
        }

        val dashContentBounds = composeRule.onNodeWithTag("woo_shell_content").getUnclippedBoundsInRoot()
        val bottomBarBounds = composeRule.onNodeWithTag("test_bottom_bar").getUnclippedBoundsInRoot()
        val dashListBounds = composeRule.onNodeWithTag("dashboard_list").getUnclippedBoundsInRoot()

        assertEquals("Dashboard content top must equal status bar height exactly", statusBar.value, dashContentBounds.top.value, 1f)
        assertEquals("Dashboard list top must match shell content top", dashContentBounds.top.value, dashListBounds.top.value, 1f)
        assertTrue(
            "Dashboard content bottom must not overlap NavigationBar",
            dashContentBounds.bottom.value <= bottomBarBounds.top.value + 1f,
        )
        assertEquals("Bottom NavigationBar height must be 80dp + navBar", (80.dp + navBar).value, (bottomBarBounds.bottom - bottomBarBounds.top).value, 1f)

        composeRule.runOnIdle { showOrders = true }
        composeRule.waitForIdle()

        val ordersContentBounds = composeRule.onNodeWithTag("woo_shell_content").getUnclippedBoundsInRoot()
        val ordersSortBounds = composeRule.onNodeWithTag("orders_sort_button").getUnclippedBoundsInRoot()
        val ordersFabBounds = composeRule.onNodeWithTag("create_order_fab").getUnclippedBoundsInRoot()

        assertEquals("Orders content top must match Dashboard content top", dashContentBounds.top.value, ordersContentBounds.top.value, 1f)
        assertEquals("Orders content bottom must match Dashboard content bottom", dashContentBounds.bottom.value, ordersContentBounds.bottom.value, 1f)
        // Intentional Orders header padding is 12dp (WooSpacing.md) — must NOT include a second 40dp status bar inset!
        assertEquals(
            "Orders header control must start at statusBar + 12dp (no duplicate top inset)",
            (statusBar + 12.dp).value,
            ordersSortBounds.top.value,
            2f,
        )
        assertTrue(
            "Orders FAB must sit completely above the bottom NavigationBar",
            ordersFabBounds.bottom.value <= bottomBarBounds.top.value + 1f,
        )
    }

    @Test
    fun nestedScaffoldAndInsetModifiers_receiveFullyConsumedSafeDrawingInsets() {
        val fakeSafeDrawing = WindowInsets(left = 24.dp, top = 44.dp, right = 18.dp, bottom = 32.dp)
        var remainingTop = -1
        var remainingBottom = -1
        var remainingLeft = -1
        var remainingRight = -1

        composeRule.setContent {
            TestEnv(language = AppLanguage.EN) {
                val density = LocalDensity.current
                Box(modifier = Modifier.size(width = 393.dp, height = 800.dp)) {
                    WooShellFrame(
                        useRail = false,
                        showChrome = false,
                        safeDrawingInsets = fakeSafeDrawing,
                    ) { contentModifier ->
                        Box(
                            modifier = contentModifier
                                .onConsumedWindowInsetsChanged { consumed ->
                                    val unconsumed = fakeSafeDrawing.exclude(consumed)
                                    remainingTop = unconsumed.getTop(density)
                                    remainingBottom = unconsumed.getBottom(density)
                                    remainingLeft = unconsumed.getLeft(density, LayoutDirection.Ltr)
                                    remainingRight = unconsumed.getRight(density, LayoutDirection.Ltr)
                                },
                        ) {
                            Scaffold(
                                contentWindowInsets = fakeSafeDrawing,
                                topBar = {
                                    TopAppBar(
                                        title = { Text("Nested") },
                                        windowInsets = fakeSafeDrawing,
                                        modifier = Modifier.testTag("nested_topbar"),
                                    )
                                },
                            ) { inner ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(inner)
                                        .windowInsetsPadding(fakeSafeDrawing)
                                        .testTag("nested_body"),
                                )
                            }
                        }
                    }
                }
            }
        }

        val shellBounds = composeRule.onNodeWithTag("woo_shell_content").getUnclippedBoundsInRoot()
        val bodyBounds = composeRule.onNodeWithTag("nested_body").getUnclippedBoundsInRoot()
        val topBarBounds = composeRule.onNodeWithTag("nested_topbar").getUnclippedBoundsInRoot()

        assertEquals(0, remainingTop)
        assertEquals(0, remainingBottom)
        assertEquals(0, remainingLeft)
        assertEquals(0, remainingRight)
        assertEquals("Nested TopAppBar must not apply an extra top inset", shellBounds.top.value, topBarBounds.top.value, 1f)
        assertEquals("Nested Scaffold body must not apply an extra bottom inset", shellBounds.bottom.value, bodyBounds.bottom.value, 1f)
    }

    @Test
    @Config(qualifiers = "w393dp-h800dp-mdpi")
    fun productEditor_keepsToolbarAndSaveButtonVisibleAboveKeyboard() {
        val statusBar = 36.dp
        val imeHeight = 280.dp
        val shellHeight = 800.dp

        composeRule.setContent {
            TestEnv(language = AppLanguage.FA) {
                Box(modifier = Modifier.size(width = 393.dp, height = shellHeight)) {
                    WooShellFrame(
                        useRail = false,
                        showChrome = false,
                        safeDrawingInsets = WindowInsets(top = statusBar, bottom = imeHeight),
                    ) { contentModifier ->
                        Box(modifier = contentModifier) {
                            ProductEditorContent(
                                isNew = true,
                                productId = null,
                                form = ProductEditorForm(name = "Sample"),
                                validation = ProductFormValidation(),
                                isDirty = true,
                                isLoading = false,
                                loadedSuccessfully = true,
                                loadError = null,
                                isSaving = false,
                                isUploadingMedia = false,
                                mediaUploadError = null,
                                canUploadWpMedia = false,
                                categories = emptyList(),
                                variations = emptyList(),
                                isLoadingVariations = false,
                                variationsError = null,
                                deletingVariationId = null,
                                currency = "IRR",
                                convertIrrToToman = true,
                                language = AppLanguage.FA,
                                isOnline = true,
                                canWrite = true,
                                onFormChange = {},
                                onBack = {},
                                onRetryLoad = {},
                                onSave = {},
                                onRequestDeleteProduct = {},
                                onOpenAddImageUrl = {},
                                onPickGallery = {},
                                onLaunchCamera = {},
                                onDismissMediaError = {},
                                onOpenAddVariation = {},
                                onRequestDeleteVariation = {},
                                onRetryVariations = {},
                            )
                        }
                    }
                }
            }
        }

        val backButtonBounds = composeRule.onNodeWithTag("editor_back_button").getUnclippedBoundsInRoot()
        val saveButtonBounds = composeRule.onNodeWithTag("save_product_button").getUnclippedBoundsInRoot()
        val keyboardTop = shellHeight - imeHeight

        composeRule.onNodeWithTag("editor_back_button").assertIsDisplayed()
        composeRule.onNodeWithTag("save_product_button").assertIsDisplayed()
        assertTrue(
            "Product editor toolbar must start at or below status bar without extra gap",
            backButtonBounds.top.value >= statusBar.value - 1f && backButtonBounds.top.value <= statusBar.value + 20f,
        )
        assertTrue(
            "Save button must stay completely above the keyboard",
            saveButtonBounds.bottom.value <= keyboardTop.value + 1f,
        )
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-mdpi")
    fun appUpdateScreen_maintainsFullUsableHeightInsideShell() {
        val statusBar = 32.dp
        val navBar = 24.dp
        val shellHeight = 800.dp

        composeRule.setContent {
            TestEnv(language = AppLanguage.EN) {
                Box(modifier = Modifier.size(width = 360.dp, height = shellHeight)) {
                    WooShellFrame(
                        useRail = false,
                        showChrome = false,
                        safeDrawingInsets = WindowInsets(top = statusBar, bottom = navBar),
                    ) { contentModifier ->
                        Box(modifier = contentModifier) {
                            AppUpdateContent(
                                currentVersion = "1.0.33",
                                language = AppLanguage.EN,
                                calendarType = CalendarType.GREGORIAN,
                                isOnline = true,
                                updateState = AppUpdateUiState(upToDateTag = "v1.0.33"),
                                lastCheckAtMs = 1_735_600_000_000L,
                                dismissedTag = "",
                                autoCheckEnabled = true,
                                onBack = {},
                                onCheckNow = {},
                                onDownload = {},
                                onOpenDownloads = {},
                                onOpenGitHub = {},
                                onLater = {},
                                onSkipVersion = {},
                            )
                        }
                    }
                }
            }
        }

        val shellBounds = composeRule.onNodeWithTag("woo_shell_content").getUnclippedBoundsInRoot()
        val listBounds = composeRule.onNodeWithTag("app_update_screen_list").getUnclippedBoundsInRoot()

        val expectedShellHeight = (shellHeight - statusBar - navBar).value
        assertEquals("AppUpdate shell height must equal full usable height", expectedShellHeight, (shellBounds.bottom - shellBounds.top).value, 1f)
        assertEquals("AppUpdate list bottom must reach bottom safe boundary", shellBounds.bottom.value, listBounds.bottom.value, 1f)
        assertTrue(
            "AppUpdate list must occupy full usable height minus TopAppBar (64dp)",
            (listBounds.bottom - listBounds.top).value >= expectedShellHeight - 66f,
        )
    }

    @Test
    @Config(qualifiers = "w840dp-h600dp-mdpi")
    fun navigationRail_respectsSafeAreasOnce_inLtr_840dp() {
        verifyRailSafeAreas(language = AppLanguage.EN, width = 840.dp, fontScale = 1.0f)
    }

    @Test
    @Config(qualifiers = "w640dp-h600dp-mdpi")
    fun navigationRail_respectsSafeAreasOnce_inRtl_640dp_font15() {
        verifyRailSafeAreas(language = AppLanguage.FA, width = 640.dp, fontScale = 1.5f)
    }

    private fun verifyRailSafeAreas(language: AppLanguage, width: Dp, fontScale: Float) {
        val statusBar = 28.dp
        val navBar = 20.dp
        val cutoutLeft = 24.dp
        val cutoutRight = 12.dp
        val direction = if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
        var remainingStartPx = -1
        var remainingEndPx = -1
        var remainingTopPx = -1
        var remainingBottomPx = -1

        composeRule.setContent {
            TestEnv(language = language, fontScale = fontScale) {
                val density = LocalDensity.current
                val safeInsets = WindowInsets(left = cutoutLeft, top = statusBar, right = cutoutRight, bottom = navBar)
                Box(modifier = Modifier.size(width = width, height = 600.dp)) {
                    WooShellFrame(
                        useRail = true,
                        showChrome = true,
                        safeDrawingInsets = safeInsets,
                        rail = { railInsets ->
                            NavigationRail(
                                windowInsets = railInsets,
                                modifier = Modifier.testTag("test_rail"),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .testTag("rail_first_item"),
                                )
                            }
                        },
                    ) { contentModifier ->
                        Box(
                            modifier = contentModifier.onConsumedWindowInsetsChanged { consumed ->
                                val unconsumed = safeInsets.exclude(consumed)
                                remainingTopPx = unconsumed.getTop(density)
                                remainingBottomPx = unconsumed.getBottom(density)
                                remainingStartPx = unconsumed.getLeft(density, direction)
                                remainingEndPx = unconsumed.getRight(density, direction)
                            },
                        )
                    }
                }
            }
        }

        val railBounds = composeRule.onNodeWithTag("test_rail").getUnclippedBoundsInRoot()
        val railItemBounds = composeRule.onNodeWithTag("rail_first_item").getUnclippedBoundsInRoot()
        val contentBounds = composeRule.onNodeWithTag("woo_shell_content").getUnclippedBoundsInRoot()

        assertEquals(0, remainingTopPx)
        assertEquals(0, remainingBottomPx)
        assertEquals(0, remainingStartPx)
        assertEquals(0, remainingEndPx)

        // Rail surface paints edge-to-edge vertically, while its first item respects top status bar exactly once
        assertEquals(0f, railBounds.top.value, 1f)
        assertEquals(600f, railBounds.bottom.value, 1f)
        assertTrue(
            "Rail item must sit below status bar without double vertical padding",
            railItemBounds.top.value >= statusBar.value - 1f && railItemBounds.top.value <= statusBar.value + 16f,
        )

        // Content starts right after the rail (+ 1dp divider), with no duplicate start cutout gap
        if (direction == LayoutDirection.Ltr) {
            assertEquals(railBounds.right.value + 1f, contentBounds.left.value, 1f)
            assertEquals((width - cutoutRight).value, contentBounds.right.value, 1f)
        } else {
            assertEquals(railBounds.left.value - 1f, contentBounds.right.value, 1f)
            assertEquals(cutoutLeft.value, contentBounds.left.value, 1f)
        }
        assertEquals(statusBar.value, contentBounds.top.value, 1f)
        assertEquals((600.dp - navBar).value, contentBounds.bottom.value, 1f)
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-mdpi")
    fun compactWidths_320dp_andRtlLtr_applySafeDrawingSymmetrically() {
        var isRtl by mutableStateOf(false)
        composeRule.setContent {
            TestEnv(language = if (isRtl) AppLanguage.FA else AppLanguage.EN, fontScale = 1.5f) {
                Box(modifier = Modifier.size(width = 320.dp, height = 640.dp)) {
                    WooShellFrame(
                        useRail = false,
                        showChrome = true,
                        safeDrawingInsets = WindowInsets(left = 12.dp, top = 30.dp, right = 16.dp, bottom = 24.dp),
                        bottomBar = { barInsets ->
                            NavigationBar(
                                windowInsets = barInsets,
                                modifier = Modifier.testTag("compact_bottom_bar"),
                            ) {}
                        },
                    ) { contentModifier ->
                        Box(modifier = contentModifier)
                    }
                }
            }
        }

        val ltrBounds = composeRule.onNodeWithTag("woo_shell_content").getUnclippedBoundsInRoot()
        assertEquals(12f, ltrBounds.left.value, 1f)
        assertEquals(304f, ltrBounds.right.value, 1f)
        assertEquals(30f, ltrBounds.top.value, 1f)

        composeRule.runOnIdle { isRtl = true }
        composeRule.waitForIdle()

        val rtlBounds = composeRule.onNodeWithTag("woo_shell_content").getUnclippedBoundsInRoot()
        assertEquals(12f, rtlBounds.left.value, 1f)
        assertEquals(304f, rtlBounds.right.value, 1f)
        assertEquals(30f, rtlBounds.top.value, 1f)
    }

    private fun ensureWorkManagerInitialized(app: Application) {
        if (!WorkManager.isInitialized()) {
            WorkManager.initialize(
                app,
                Configuration.Builder()
                    .setMinimumLoggingLevel(android.util.Log.DEBUG)
                    .build(),
            )
        }
    }

    @Test
    @Config(qualifiers = "w393dp-h800dp-mdpi")
    fun productionWooMainShell_usesWooShellFrame_andAlignsTabsWithoutDuplicateTopInset() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        ensureWorkManagerInitialized(app)
        val vm = WooAppViewModel(AppContainer(app), SavedStateHandle())
        val statusBar = 40.dp
        val navBar = 28.dp

        composeRule.setContent {
            TestEnv(language = AppLanguage.FA) {
                val snackbarHostState = remember { SnackbarHostState() }
                Box(modifier = Modifier.size(width = 393.dp, height = 800.dp)) {
                    WooMainShell(
                        viewModel = vm,
                        snackbarHostState = snackbarHostState,
                        isRtl = true,
                        safeDrawingInsets = WindowInsets(top = statusBar, bottom = navBar),
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Directly fails if WooMainShell stops delegating to WooShellFrame
        composeRule.onNodeWithTag("woo_shell_scaffold").assertIsDisplayed()
        composeRule.onNodeWithTag("woo_shell_content").assertIsDisplayed()
        composeRule.onNodeWithTag("woo_shell_bottom_bar").assertIsDisplayed()

        val barBounds = composeRule.onNodeWithTag("woo_shell_bottom_bar").getUnclippedBoundsInRoot()
        val dashShellBounds = composeRule.onNodeWithTag("woo_shell_content").getUnclippedBoundsInRoot()
        val dashListBounds = composeRule.onNodeWithTag("dashboard_list").getUnclippedBoundsInRoot()

        assertEquals(statusBar.value, dashShellBounds.top.value, 1f)
        assertEquals(dashShellBounds.top.value, dashListBounds.top.value, 1f)
        assertTrue(dashShellBounds.bottom.value <= barBounds.top.value + 1f)
        assertEquals((80.dp + navBar).value, (barBounds.bottom - barBounds.top).value, 1f)

        // Switch to Orders via production NavigationBar
        composeRule.onNodeWithTag("nav_orders").performClick()
        composeRule.waitForIdle()

        val ordersShellBounds = composeRule.onNodeWithTag("woo_shell_content").getUnclippedBoundsInRoot()
        val ordersSortBounds = composeRule.onNodeWithTag("orders_sort_button").getUnclippedBoundsInRoot()
        assertEquals(dashShellBounds.top.value, ordersShellBounds.top.value, 1f)
        assertEquals(dashShellBounds.bottom.value, ordersShellBounds.bottom.value, 1f)
        assertEquals(
            "Production Orders header must start at statusBar + 12dp without duplicate status-bar inset",
            (statusBar + 12.dp).value,
            ordersSortBounds.top.value,
            2f,
        )
        assertTrue(ordersShellBounds.bottom.value <= barBounds.top.value + 1f)

        // Switch to Products via production NavigationBar
        composeRule.onNodeWithTag("nav_products").performClick()
        composeRule.waitForIdle()

        val productsShellBounds = composeRule.onNodeWithTag("woo_shell_content").getUnclippedBoundsInRoot()
        assertEquals(dashShellBounds.top.value, productsShellBounds.top.value, 1f)
        assertEquals(dashShellBounds.bottom.value, productsShellBounds.bottom.value, 1f)

        // Switch to Customers via production NavigationBar
        composeRule.onNodeWithTag("nav_customers").performClick()
        composeRule.waitForIdle()

        val customersShellBounds = composeRule.onNodeWithTag("woo_shell_content").getUnclippedBoundsInRoot()
        assertEquals(dashShellBounds.top.value, customersShellBounds.top.value, 1f)
        assertEquals(dashShellBounds.bottom.value, customersShellBounds.bottom.value, 1f)
    }

    @Test
    @Config(qualifiers = "w840dp-h600dp-mdpi")
    fun productionWooMainShell_usesWooShellFrameRail_onTabletInRtl() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        ensureWorkManagerInitialized(app)
        val vm = WooAppViewModel(AppContainer(app), SavedStateHandle())
        val statusBar = 28.dp
        val navBar = 20.dp
        val cutoutLeft = 24.dp
        val cutoutRight = 12.dp

        composeRule.setContent {
            TestEnv(language = AppLanguage.FA) {
                val snackbarHostState = remember { SnackbarHostState() }
                Box(modifier = Modifier.size(width = 840.dp, height = 600.dp)) {
                    WooMainShell(
                        viewModel = vm,
                        snackbarHostState = snackbarHostState,
                        isRtl = true,
                        safeDrawingInsets = WindowInsets(
                            left = cutoutLeft,
                            top = statusBar,
                            right = cutoutRight,
                            bottom = navBar,
                        ),
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val railBounds = composeRule.onNodeWithTag("woo_shell_rail").getUnclippedBoundsInRoot()
        val contentBounds = composeRule.onNodeWithTag("woo_shell_content").getUnclippedBoundsInRoot()

        assertEquals(0f, railBounds.top.value, 1f)
        assertEquals(600f, railBounds.bottom.value, 1f)
        assertEquals(railBounds.left.value - 1f, contentBounds.right.value, 1f)
        assertEquals(cutoutLeft.value, contentBounds.left.value, 1f)
        assertEquals(statusBar.value, contentBounds.top.value, 1f)
        assertEquals((600.dp - navBar).value, contentBounds.bottom.value, 1f)
    }

    @Test
    fun consumeInnerPadding_matchesExactShellPadding_andDiffersFromBlanketSafeDrawing() {
        val statusBar = 40.dp
        val navBar = 28.dp
        var shellConsumedBottomPx = -1
        var shellRemainingLargerBottomPx = -1
        var partialRemainingTopPx = -1

        composeRule.setContent {
            TestEnv(language = AppLanguage.EN) {
                val density = LocalDensity.current
                val safe = WindowInsets(top = statusBar, bottom = navBar)
                val largerBottom = WindowInsets(bottom = 108.dp)

                Box(modifier = Modifier.size(width = 393.dp, height = 800.dp)) {
                    WooShellFrame(
                        useRail = false,
                        showChrome = true,
                        safeDrawingInsets = safe,
                        bottomBar = { barInsets ->
                            NavigationBar(windowInsets = barInsets) {}
                        },
                    ) { contentModifier ->
                        Box(
                            modifier = contentModifier.onConsumedWindowInsetsChanged { consumed ->
                                // innerPadding.bottom is 80 + 28 = 108dp (larger than safeDrawing.bottom = 28dp)
                                shellConsumedBottomPx = consumed.getBottom(density)
                                shellRemainingLargerBottomPx = largerBottom.exclude(consumed).getBottom(density)
                            },
                        )
                    }

                    // Proof of difference: consuming only actual PaddingValues(top = 20dp) leaves 20dp unconsumed
                    // rather than falsely reporting 0dp remaining as a blanket consumeWindowInsets(safe) would.
                    Box(
                        modifier = Modifier
                            .padding(top = 20.dp)
                            .consumeWindowInsets(PaddingValues(top = 20.dp))
                            .onConsumedWindowInsetsChanged { consumed ->
                                partialRemainingTopPx = safe.exclude(consumed).getTop(density)
                            },
                    )
                }
            }
        }
        composeRule.waitForIdle()

        assertEquals(108, shellConsumedBottomPx)
        assertEquals(0, shellRemainingLargerBottomPx)
        assertEquals(20, partialRemainingTopPx)
    }
}
