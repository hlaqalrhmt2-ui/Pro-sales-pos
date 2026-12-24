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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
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
import com.example.auth.GoogleAuthHelper
import com.example.auth.GoogleSignInOutcome
import com.example.auth.authStateFlow
import com.example.data.local.ProSalesDatabase
import com.example.data.local.StoreSettingsRepository
import com.example.data.model.AppThemeMode
import com.example.data.model.StoreSettings
import com.example.data.remote.CloudSyncRepository
import com.example.data.repository.PosRepository
import com.example.ui.components.GeminiAssistantModalSheet
import com.example.ui.components.ReceiptDesignModalSheet
import com.example.ui.components.StoreSettingsModalSheet
import com.example.ui.screens.AuthWelcomeScreen
import com.example.ui.screens.CheckoutScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.OnboardingTutorialScreen
import com.example.ui.screens.PosScreen
import com.example.ui.screens.SalesHistoryScreen
import com.example.ui.state.GeminiUiCommand
import com.example.ui.state.ProSalesViewModel
import com.example.ui.theme.ProSalesTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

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
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settingsRepo = remember(context) { StoreSettingsRepository(context.applicationContext) }
    val storeSettingsNullable by settingsRepo.settingsFlow.collectAsStateWithLifecycle(
        initialValue = null
    )
    val storeSettingsForTheme = storeSettingsNullable ?: StoreSettings()
    val currentUser by remember { Firebase.auth.authStateFlow() }.collectAsStateWithLifecycle(
        initialValue = Firebase.auth.currentUser
    )

    var isSigningIn by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        val persisted = settingsRepo.settingsFlow.first()
        if (Firebase.auth.currentUser == null && !persisted.hasSkippedSignIn) {
            GoogleAuthHelper.attemptAutoSignIn(context)
        }
    }

    val isDarkTheme = when (storeSettingsForTheme.themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    ProSalesTheme(darkTheme = isDarkTheme) {
        val activeUser = currentUser
        val loadedSettings = storeSettingsNullable
        val showWelcome = loadedSettings != null && activeUser == null && !loadedSettings.hasSkippedSignIn
        if (loadedSettings == null) {
            // Brief wait for DataStore so returning users never see a login or onboarding flash
        } else if (showWelcome) {
            AuthWelcomeScreen(
                isSigningIn = isSigningIn,
                errorMessage = authError,
                onGoogleSignInClick = {
                    if (!isSigningIn) {
                        scope.launch {
                            isSigningIn = true
                            authError = null
                            when (val outcome = GoogleAuthHelper.signInWithGoogle(context)) {
                                is GoogleSignInOutcome.Success -> {
                                    settingsRepo.setSkippedSignIn(false)
                                    authError = null
                                }
                                is GoogleSignInOutcome.Cancelled -> {
                                    authError = outcome.reasonMessage
                                }
                                is GoogleSignInOutcome.Failure -> {
                                    authError = outcome.message
                                }
                            }
                            isSigningIn = false
                        }
                    }
                },
                onSkipSignInClick = {
                    if (!isSigningIn) {
                        scope.launch {
                            authError = null
                            settingsRepo.setSkippedSignIn(true)
                        }
                    }
                }
            )
        } else if (!showWelcome) {
            key(activeUser?.uid ?: "local_guest") {
                ProSalesMainContent(
                    user = activeUser,
                    persistedSettings = loadedSettings,
                    isDarkTheme = isDarkTheme,
                    isSigningInFromSettings = isSigningIn,
                    authErrorFromSettings = authError,
                    onLinkGoogleFromSettings = {
                        if (!isSigningIn) {
                            scope.launch {
                                isSigningIn = true
                                authError = null
                                when (val outcome = GoogleAuthHelper.signInWithGoogle(context)) {
                                    is GoogleSignInOutcome.Success -> {
                                        settingsRepo.setSkippedSignIn(false)
                                        authError = null
                                    }
                                    is GoogleSignInOutcome.Cancelled -> {
                                        authError = outcome.reasonMessage
                                    }
                                    is GoogleSignInOutcome.Failure -> {
                                        authError = outcome.message
                                    }
                                }
                                isSigningIn = false
                            }
                        }
                    },
                    onSignedOut = {
                        scope.launch {
                            settingsRepo.setSkippedSignIn(false)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun ProSalesMainContent(
    user: FirebaseUser?,
    persistedSettings: StoreSettings,
    isDarkTheme: Boolean,
    isSigningInFromSettings: Boolean,
    authErrorFromSettings: String?,
    onLinkGoogleFromSettings: () -> Unit,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val vmKey = user?.uid?.let { "prosales_vm_$it" } ?: "prosales_vm_local_guest"

    val viewModel: ProSalesViewModel = viewModel(
        key = vmKey,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val db = ProSalesDatabase.getInstance(app)
                val settingsRepo = StoreSettingsRepository(app)
                val cloudSync = if (user != null) CloudSyncRepository(app) else null
                ProSalesViewModel(
                    repository = PosRepository(db = db, cloudSync = cloudSync),
                    settingsRepository = settingsRepo,
                    currentUserId = user?.uid,
                    cloudSync = cloudSync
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
    val geminiMessages by viewModel.geminiMessages.collectAsStateWithLifecycle()
    val geminiRequestState by viewModel.geminiRequestState.collectAsStateWithLifecycle()
    val cloudSyncStatus by viewModel.cloudSyncStatus.collectAsStateWithLifecycle()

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
    var showGeminiSheet by remember { mutableStateOf(false) }
    var pendingInitialRoute by remember { mutableStateOf<String?>(null) }

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(persistedSettings.hasCompletedOnboarding, pendingInitialRoute) {
        val target = pendingInitialRoute
        if (persistedSettings.hasCompletedOnboarding && target != null) {
            pendingInitialRoute = null
            if (target != ROUTE_INVENTORY) openLowStockFilter = false
            navigateToTab(target)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.geminiUiCommands.collect { cmd ->
            when (cmd) {
                is GeminiUiCommand.NavigateTo -> {
                    if (cmd.route != ROUTE_INVENTORY) openLowStockFilter = false
                    showGeminiSheet = false
                    navigateToTab(cmd.route)
                }

                GeminiUiCommand.OpenSettings -> {
                    showGeminiSheet = false
                    showSettingsSheet = true
                }

                GeminiUiCommand.OpenReceiptDesign -> {
                    showGeminiSheet = false
                    showReceiptDesignSheet = true
                }
            }
        }
    }

    val lowStockCount = dashboardMetrics.lowStockProducts.size

    if (!persistedSettings.hasCompletedOnboarding) {
        OnboardingTutorialScreen(
            initialSettings = persistedSettings,
            isBusy = isBusy,
            onThemeModePreview = viewModel::updateThemeMode,
            onComplete = { name, subtitle, logo, currency, tax, theme, cats, openInv ->
                viewModel.completeOnboarding(
                    storeName = name,
                    subtitleOrAddress = subtitle,
                    storeLogoPath = logo,
                    currency = currency,
                    taxRatePercent = tax,
                    themeMode = theme,
                    customCategories = cats
                ) {
                    if (openInv) {
                        openLowStockFilter = false
                        pendingInitialRoute = ROUTE_INVENTORY
                    }
                }
            }
        )
        return
    }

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
                                cloudSyncStatus = cloudSyncStatus,
                                userEmail = user?.email,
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
                                onOpenGemini = { showGeminiSheet = true },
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
                                onOpenGemini = { showGeminiSheet = true },
                                onQrScanned = { code -> viewModel.handleScannedProductCode(code) },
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
                                onClearCart = viewModel::clearCart,
                                onCompleteOrder = viewModel::completeSale,
                                onDismissReceipt = viewModel::dismissReceipt,
                                onSelectTemplate = viewModel::updateReceiptTemplate,
                                onOpenDesignStudio = { showReceiptDesignSheet = true },
                                onOpenGemini = { showGeminiSheet = true },
                                onQrScanned = { code -> viewModel.handleScannedProductCode(code) },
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
                                onDeleteCategory = viewModel::deleteCategory,
                                onOpenGemini = { showGeminiSheet = true }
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
                                onOpenGemini = { showGeminiSheet = true },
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
                userDisplayName = user?.displayName,
                userEmail = user?.email,
                cloudSyncStatus = cloudSyncStatus,
                isSigningIn = isSigningInFromSettings,
                authErrorMessage = authErrorFromSettings,
                onSignInWithGoogle = onLinkGoogleFromSettings,
                onSyncNow = viewModel::syncNow,
                onSignOut = {
                    scope.launch {
                        GoogleAuthHelper.signOutSafely(context) {
                            viewModel.stopCloudSync()
                        }
                        onSignedOut()
                    }
                },
                onSave = viewModel::updateStoreSettings,
                onUpdateThemeMode = viewModel::updateThemeMode,
                onOpenReceiptDesign = { showReceiptDesignSheet = true },
                onReplayTutorial = viewModel::reopenTutorial,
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

        if (showGeminiSheet) {
            GeminiAssistantModalSheet(
                messages = geminiMessages,
                requestState = geminiRequestState,
                onSendMessage = { prompt -> viewModel.askGemini(prompt, currentRoute) },
                onClearChat = viewModel::clearGeminiChat,
                onDismissError = viewModel::dismissGeminiError,
                onDismiss = { showGeminiSheet = false }
            )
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
