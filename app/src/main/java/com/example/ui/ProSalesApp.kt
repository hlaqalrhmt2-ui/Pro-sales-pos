package com.example.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.local.ProSalesDatabase
import com.example.data.local.StoreSettingsRepository
import com.example.data.model.AppThemeMode
import com.example.data.repository.PosRepository
import com.example.ui.components.ReceiptDesignModalSheet
import com.example.ui.components.StoreSettingsModalSheet
import com.example.ui.screens.CheckoutScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.PosScreen
import com.example.ui.screens.SalesHistoryScreen
import com.example.ui.state.ProSalesViewModel
import com.example.ui.theme.ProSalesTheme

const val ROUTE_DASHBOARD = "dashboard"
const val ROUTE_POS = "pos"
const val ROUTE_CHECKOUT = "checkout"
const val ROUTE_INVENTORY = "inventory"
const val ROUTE_SALES = "sales"

private data class NavTabItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val navTabs = listOf(
    NavTabItem(
        route = ROUTE_DASHBOARD,
        label = "الرئيسية",
        selectedIcon = Icons.Filled.Dashboard,
        unselectedIcon = Icons.Outlined.Dashboard,
        testTag = "nav_dashboard"
    ),
    NavTabItem(
        route = ROUTE_POS,
        label = "نقطة البيع",
        selectedIcon = Icons.Filled.PointOfSale,
        unselectedIcon = Icons.Outlined.PointOfSale,
        testTag = "nav_pos"
    ),
    NavTabItem(
        route = ROUTE_CHECKOUT,
        label = "تشيك أوت",
        selectedIcon = Icons.Filled.ShoppingBag,
        unselectedIcon = Icons.Outlined.ShoppingBag,
        testTag = "nav_checkout"
    ),
    NavTabItem(
        route = ROUTE_INVENTORY,
        label = "المخزون",
        selectedIcon = Icons.Filled.Inventory2,
        unselectedIcon = Icons.Outlined.Inventory2,
        testTag = "nav_inventory"
    ),
    NavTabItem(
        route = ROUTE_SALES,
        label = "المبيعات",
        selectedIcon = Icons.Filled.ReceiptLong,
        unselectedIcon = Icons.Outlined.ReceiptLong,
        testTag = "nav_sales"
    )
)

@Composable
fun ProSalesApp() {
    val viewModel: ProSalesViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val db = ProSalesDatabase.getInstance(app)
                val settingsRepo = StoreSettingsRepository(app)
                ProSalesViewModel(
                    repository = PosRepository(db),
                    settingsRepository = settingsRepo
                )
            }
        }
    )

    val storeSettings by viewModel.storeSettings.collectAsStateWithLifecycle()
    val productsState by viewModel.productsState.collectAsStateWithLifecycle()
    val categoriesState by viewModel.categoriesState.collectAsStateWithLifecycle()
    val salesState by viewModel.salesState.collectAsStateWithLifecycle()
    val cartItems by viewModel.cartItems.collectAsStateWithLifecycle()
    val nextOrderNumber by viewModel.nextOrderNumber.collectAsStateWithLifecycle()
    val dashboardMetrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val latestReceipt by viewModel.latestReceipt.collectAsStateWithLifecycle()
    val saleItemsState by viewModel.saleItemsState.collectAsStateWithLifecycle()
    val appUpdateState by viewModel.appUpdateState.collectAsStateWithLifecycle()

    val isDarkTheme = when (storeSettings.themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    ProSalesTheme(darkTheme = isDarkTheme) {
        val snackbarHostState = remember { SnackbarHostState() }
        LaunchedEffect(snackbarMessage) {
            val msg = snackbarMessage ?: return@LaunchedEffect
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }

        val navController = rememberNavController()
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_DASHBOARD
        var openLowStockFilter by remember { mutableStateOf(false) }
        var showSettingsSheet by remember { mutableStateOf(false) }
        var showReceiptDesignSheet by remember { mutableStateOf(false) }

        val navigateToTab: (String) -> Unit = { route ->
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }

        val lowStockCount = dashboardMetrics.lowStockProducts.size

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 600.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                containerColor = MaterialTheme.colorScheme.background,
                bottomBar = {
                    if (!useNavRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            navTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        if (tab.route != ROUTE_INVENTORY) openLowStockFilter = false
                                        navigateToTab(tab.route)
                                    },
                                    icon = {
                                        TabIconWithBadge(
                                            tab = tab,
                                            selected = selected,
                                            lowStockCount = lowStockCount,
                                            cartUnits = cartItems.sumOf { it.quantity }.toInt()
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            navTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        if (tab.route != ROUTE_INVENTORY) openLowStockFilter = false
                                        navigateToTab(tab.route)
                                    },
                                    icon = {
                                        TabIconWithBadge(
                                            tab = tab,
                                            selected = selected,
                                            lowStockCount = lowStockCount,
                                            cartUnits = cartItems.sumOf { it.quantity }.toInt()
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_DASHBOARD
                        ) {
                            composable(ROUTE_DASHBOARD) {
                                DashboardScreen(
                                    storeSettings = storeSettings,
                                    isDarkTheme = isDarkTheme,
                                    metrics = dashboardMetrics,
                                    productsState = productsState,
                                    onNavigateToPos = { navigateToTab(ROUTE_POS) },
                                    onNavigateToLowStock = {
                                        openLowStockFilter = true
                                        navigateToTab(ROUTE_INVENTORY)
                                    },
                                    onNavigateToInventory = {
                                        openLowStockFilter = false
                                        navigateToTab(ROUTE_INVENTORY)
                                    },
                                    onToggleDarkMode = { viewModel.toggleDarkMode(isDarkTheme) },
                                    onOpenReceiptDesign = { showReceiptDesignSheet = true },
                                    onOpenSettings = { showSettingsSheet = true },
                                    onRestockProduct = viewModel::restockProduct
                                )
                            }

                            composable(ROUTE_POS) {
                                PosScreen(
                                    storeSettings = storeSettings,
                                    productsState = productsState,
                                    categoriesState = categoriesState,
                                    cartItems = cartItems,
                                    isBusy = isBusy,
                                    latestReceipt = latestReceipt,
                                    onAddToCart = viewModel::addToCart,
                                    onDecrementFromCart = viewModel::decrementFromCart,
                                    onRemoveFromCart = viewModel::removeFromCart,
                                    onClearCart = viewModel::clearCart,
                                    onCompleteSale = { method, discount, note ->
                                        viewModel.completeSale(method, discount, note)
                                    },
                                    onDismissReceipt = viewModel::dismissReceipt,
                                    onSelectTemplate = viewModel::updateReceiptTemplate,
                                    onOpenDesignStudio = { showReceiptDesignSheet = true },
                                    onOpenSettings = { showSettingsSheet = true },
                                    onNavigateToInventory = { navigateToTab(ROUTE_INVENTORY) }
                                )
                            }

                            composable(ROUTE_CHECKOUT) {
                                CheckoutScreen(
                                    storeSettings = storeSettings,
                                    nextOrderNumber = nextOrderNumber,
                                    productsState = productsState,
                                    cartItems = cartItems,
                                    isBusy = isBusy,
                                    latestReceipt = latestReceipt,
                                    onAddToCart = viewModel::addToCart,
                                    onDecrementFromCart = viewModel::decrementFromCart,
                                    onRemoveFromCart = viewModel::removeFromCart,
                                    onUpdateItemAddOns = viewModel::updateCartItemAddOns,
                                    onToggleItemAddOnChip = viewModel::toggleCartItemAddOnChip,
                                    onClearCart = viewModel::clearCart,
                                    onCompleteOrder = viewModel::completeSale,
                                    onDismissReceipt = viewModel::dismissReceipt,
                                    onSelectTemplate = viewModel::updateReceiptTemplate,
                                    onOpenDesignStudio = { showReceiptDesignSheet = true },
                                    onNavigateToInventory = { navigateToTab(ROUTE_INVENTORY) },
                                    onNavigateToPos = { navigateToTab(ROUTE_POS) }
                                )
                            }

                            composable(ROUTE_INVENTORY) {
                                InventoryScreen(
                                    currency = storeSettings.currency,
                                    productsState = productsState,
                                    categoriesState = categoriesState,
                                    initialLowStockOnly = openLowStockFilter,
                                    isBusy = isBusy,
                                    onAddProduct = viewModel::addProduct,
                                    onUpdateProduct = viewModel::updateProduct,
                                    onRestockProduct = viewModel::restockProduct,
                                    onDeleteProduct = viewModel::deleteProduct,
                                    onAddCategory = viewModel::addCategory,
                                    onAddSuggestedCategories = viewModel::addSuggestedCategories,
                                    onDeleteCategory = viewModel::deleteCategory
                                )
                            }

                            composable(ROUTE_SALES) {
                                SalesHistoryScreen(
                                    storeSettings = storeSettings,
                                    salesState = salesState,
                                    saleItemsState = saleItemsState,
                                    onSelectSale = { sale -> viewModel.loadSaleItems(sale.id) },
                                    onClearSelectedSale = viewModel::clearSaleItems,
                                    onDeleteSale = viewModel::deleteSale,
                                    onSelectTemplate = viewModel::updateReceiptTemplate,
                                    onOpenDesignStudio = { showReceiptDesignSheet = true },
                                    onNavigateToPos = { navigateToTab(ROUTE_POS) }
                                )
                            }
                        }
                    }
                }
            }

            if (showSettingsSheet) {
                StoreSettingsModalSheet(
                    currentSettings = storeSettings,
                    appUpdateState = appUpdateState,
                    onSave = viewModel::updateStoreSettings,
                    onUpdateThemeMode = viewModel::updateThemeMode,
                    onOpenReceiptDesign = { showReceiptDesignSheet = true },
                    onCheckAppUpdate = viewModel::checkForAppUpdate,
                    onDismiss = { showSettingsSheet = false }
                )
            }

            if (showReceiptDesignSheet) {
                ReceiptDesignModalSheet(
                    currentSettings = storeSettings,
                    onSave = viewModel::updateReceiptDesign,
                    onDismiss = { showReceiptDesignSheet = false }
                )
            }
        }
    }
}

@Composable
private fun TabIconWithBadge(
    tab: NavTabItem,
    selected: Boolean,
    lowStockCount: Int,
    cartUnits: Int
) {
    val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
    val badgeCount = when (tab.route) {
        ROUTE_INVENTORY -> lowStockCount
        ROUTE_CHECKOUT -> cartUnits
        else -> 0
    }
    if (badgeCount > 0) {
        BadgedBox(
            badge = {
                Badge {
                    Text(text = if (badgeCount > 99) "99+" else "$badgeCount")
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = tab.label)
        }
    } else {
        Icon(imageVector = icon, contentDescription = tab.label)
    }
}
