package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.components.LumenAmbientBackground
import com.example.ui.components.LumenBottomBar
import com.example.ui.components.LumenDrawerContent
import com.example.ui.components.LumenTopBar
import com.example.ui.screens.*
import com.example.ui.theme.LocalLumenColors
import com.example.ui.theme.PanelBazaarTheme
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PanelBazaarApp()
        }
    }
}

@Composable
fun PanelBazaarApp(vm: MainViewModel = viewModel()) {
    val isDark by vm.isDarkTheme.collectAsStateWithLifecycle()
    val lang by vm.lang.collectAsStateWithLifecycle()
    val strings by vm.strings.collectAsStateWithLifecycle()
    val siteSettings by vm.siteSettings.collectAsStateWithLifecycle()
    val user by vm.currentUser.collectAsStateWithLifecycle()
    val isLoading by vm.isLoading.collectAsStateWithLifecycle()

    val categories by vm.categories.collectAsStateWithLifecycle()
    val products by vm.products.collectAsStateWithLifecycle()
    val packages by vm.packages.collectAsStateWithLifecycle()
    val stockCounts by vm.stockCounts.collectAsStateWithLifecycle()
    val announcements by vm.announcements.collectAsStateWithLifecycle()
    val bundles by vm.bundles.collectAsStateWithLifecycle()
    val userOrders by vm.userOrders.collectAsStateWithLifecycle()
    val deliveredKeys by vm.deliveredKeys.collectAsStateWithLifecycle()
    val transactions by vm.transactions.collectAsStateWithLifecycle()
    val userRequests by vm.userStockRequests.collectAsStateWithLifecycle()

    val adminProducts by vm.adminProducts.collectAsStateWithLifecycle()
    val adminCategories by vm.adminCategories.collectAsStateWithLifecycle()
    val adminPackages by vm.adminPackages.collectAsStateWithLifecycle()
    val adminStockItems by vm.adminStockItems.collectAsStateWithLifecycle()
    val adminOrders by vm.adminOrders.collectAsStateWithLifecycle()
    val adminRequests by vm.adminRequests.collectAsStateWithLifecycle()
    val adminAnnouncements by vm.adminAnnouncements.collectAsStateWithLifecycle()

    PanelBazaarTheme(
        darkTheme = isDark,
        accentHexOverride = siteSettings.primaryColor
    ) {
        val c = LocalLumenColors.current
        val navController = rememberNavController()
        val drawerState = rememberDrawerState(DrawerValue.Closed)
        val scope = rememberCoroutineScope()
        val snackbarHostState = remember { SnackbarHostState() }
        var lastToastError by remember { mutableStateOf(false) }

        LaunchedEffect(Unit) {
            vm.toastEvents.collect { evt ->
                lastToastError = evt.isError
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(
                    message = evt.message,
                    duration = SnackbarDuration.Short
                )
            }
        }

        val backStackEntry by navController.currentBackStackEntryAsState()
        val rawRoute = backStackEntry?.destination?.route ?: "home"
        val baseRoute = rawRoute.substringBefore("/").substringBefore("?")

        fun navigateTopLevel(route: String) {
            val isAuthRoute = route == "login" || route.startsWith("register")
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = !isAuthRoute
                }
                launchSingleTop = true
                restoreState = !isAuthRoute
            }
        }

        fun navigateAuthSibling(route: String, popRoute: String) {
            navController.navigate(route) {
                popUpTo(popRoute) { inclusive = true }
                launchSingleTop = true
            }
        }

        ModalNavigationDrawer(
            drawerState = drawerState,
            gesturesEnabled = user != null || drawerState.isOpen,
            drawerContent = {
                LumenDrawerContent(
                    siteSettings = siteSettings,
                    user = user,
                    strings = strings,
                    currentRoute = baseRoute,
                    onNavigate = { route ->
                        if (route == "home") {
                            navController.navigate("home") {
                                popUpTo("home") { inclusive = true }
                                launchSingleTop = true
                            }
                        } else {
                            navigateTopLevel(route)
                        }
                    },
                    onLogout = {
                        vm.signOut {
                            navController.navigate("home") {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    },
                    onClose = { scope.launch { drawerState.close() } }
                )
            }
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                LumenAmbientBackground()

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val isWideScreen = maxWidth >= 720.dp

                    Scaffold(
                        containerColor = Color.Transparent,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        topBar = {
                            LumenTopBar(
                                siteSettings = siteSettings,
                                user = user,
                                lang = lang,
                                isDark = isDark,
                                strings = strings,
                                onToggleLang = { vm.toggleLanguage() },
                                onToggleTheme = { vm.toggleTheme() },
                                onRefreshBalance = { vm.refreshBalanceOnly() },
                                onOpenDrawer = { scope.launch { drawerState.open() } },
                                onNavigateHome = { navigateTopLevel("home") },
                                onNavigateLogin = { navigateTopLevel("login") },
                                onNavigateRegister = { navigateTopLevel("register") }
                            )
                        },
                        bottomBar = {
                            if (user != null && baseRoute != "admin" && !isWideScreen) {
                                LumenBottomBar(
                                    currentRoute = baseRoute,
                                    strings = strings,
                                    onNavigate = { route -> navigateTopLevel(route) }
                                )
                            }
                        },
                        snackbarHost = {
                            SnackbarHost(hostState = snackbarHostState) { data ->
                                Snackbar(
                                    snackbarData = data,
                                    shape = RoundedCornerShape(14.dp),
                                    containerColor = if (lastToastError) c.danger else c.bg3,
                                    contentColor = if (lastToastError) Color.White else c.text,
                                    actionColor = c.accent
                                )
                            }
                        }
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            if (user != null && isWideScreen) {
                                NavigationRail(
                                    containerColor = c.bg1.copy(alpha = 0.92f),
                                    contentColor = c.text
                                ) {
                                    val railItems = listOf(
                                        Triple("home", strings.home, Icons.Filled.Home),
                                        Triple("bundles", strings.bundles, Icons.Outlined.Inventory2),
                                        Triple("add-fund", strings.funds, Icons.Filled.CreditCard),
                                        Triple("orders", strings.orders, Icons.Filled.ReceiptLong),
                                        Triple("codes", strings.keys, Icons.Filled.VpnKey),
                                        Triple("stock-request", strings.stockRequest, Icons.Outlined.Send),
                                        Triple("account", strings.account, Icons.Filled.AccountCircle)
                                    )
                                    railItems.forEach { (route, label, icon) ->
                                        NavigationRailItem(
                                            selected = baseRoute == route,
                                            onClick = { navigateTopLevel(route) },
                                            icon = { Icon(icon, contentDescription = label) },
                                            label = { Text(label, maxLines = 1) },
                                            colors = NavigationRailItemDefaults.colors(
                                                selectedIconColor = c.accent,
                                                selectedTextColor = c.accent,
                                                indicatorColor = c.accentSoft,
                                                unselectedIconColor = c.textMute,
                                                unselectedTextColor = c.textMute
                                            )
                                        )
                                    }
                                    if (user?.role == "admin") {
                                        NavigationRailItem(
                                            selected = baseRoute == "admin",
                                            onClick = { navigateTopLevel("admin") },
                                            icon = { Icon(Icons.Outlined.AdminPanelSettings, contentDescription = strings.adminPanel) },
                                            label = { Text("Admin") }
                                        )
                                    }
                                }
                            }

                            NavHost(
                                navController = navController,
                                startDestination = "home",
                                modifier = Modifier.weight(1f).fillMaxHeight()
                            ) {
                                composable("home") {
                                    HomeScreen(
                                        isLiveBackend = vm.isLiveBackend,
                                        isLoading = isLoading,
                                        products = products,
                                        categories = categories,
                                        packages = packages,
                                        stockCounts = stockCounts,
                                        announcements = announcements,
                                        strings = strings,
                                        onProductClick = { productId ->
                                            navController.navigate("product/$productId")
                                        },
                                        onBundlesClick = { navController.navigate("bundles") },
                                        onRefresh = { vm.refreshAll() }
                                    )
                                }

                                composable("login") {
                                    LaunchedEffect(Unit) {
                                        if (user != null) {
                                            if (!navController.popBackStack("login", inclusive = true)) {
                                                navigateTopLevel("home")
                                            }
                                        }
                                    }
                                    LoginScreen(
                                        isLiveBackend = vm.isLiveBackend,
                                        strings = strings,
                                        onBackHome = {
                                            if (!navController.popBackStack()) navigateTopLevel("home")
                                        },
                                        onNavigateRegister = { navigateAuthSibling("register", "login") },
                                        onLogin = { email, pass -> vm.signIn(email, pass) },
                                        onSendPasswordReset = { email -> vm.sendPasswordReset(email) },
                                        onResendConfirmation = { email -> vm.resendConfirmationEmail(email) },
                                        onLoginSuccess = {
                                            if (!navController.popBackStack("login", inclusive = true)) {
                                                navigateTopLevel("home")
                                            }
                                        }
                                    )
                                }

                                composable(
                                    route = "register?ref={ref}",
                                    arguments = listOf(
                                        navArgument("ref") {
                                            type = NavType.StringType
                                            defaultValue = ""
                                            nullable = true
                                        }
                                    )
                                ) { entry ->
                                    val ref = entry.arguments?.getString("ref")?.takeIf { it.isNotBlank() }
                                    LaunchedEffect(Unit) {
                                        if (user != null) {
                                            if (!navController.popBackStack("register?ref={ref}", inclusive = true)) {
                                                navigateTopLevel("home")
                                            }
                                        }
                                    }
                                    RegisterScreen(
                                        initialReferrerId = ref,
                                        strings = strings,
                                        onBackHome = {
                                            if (!navController.popBackStack()) navigateTopLevel("home")
                                        },
                                        onNavigateLogin = { navigateAuthSibling("login", "register?ref={ref}") },
                                        onRegister = { name, email, pass, refId ->
                                            vm.register(name, email, pass, refId)
                                        },
                                        onRegisterSuccess = {
                                            if (!navController.popBackStack("register?ref={ref}", inclusive = true)) {
                                                navigateTopLevel("home")
                                            }
                                        }
                                    )
                                }

                                composable("bundles") {
                                    BundlesScreen(
                                        bundles = bundles,
                                        user = user,
                                        strings = strings,
                                        onBack = { navController.popBackStack() },
                                        onNavigateLogin = { navController.navigate("login") },
                                        onNavigateAddFund = { navController.navigate("add-fund") },
                                        onNavigateMyKeys = { navigateTopLevel("codes") },
                                        onPurchaseBundle = { bundle -> vm.purchaseBundle(bundle) },
                                        onShowInfo = { msg -> vm.showToast(msg, false) }
                                    )
                                }

                                composable(
                                    route = "product/{id}",
                                    arguments = listOf(navArgument("id") { type = NavType.StringType })
                                ) { entry ->
                                    val productId = entry.arguments?.getString("id").orEmpty()
                                    val product = products.find { it.id == productId }
                                    val productPackages = remember(packages, productId) {
                                        packages.filter { it.productId == productId }.sortedBy { it.days }
                                    }
                                    ProductDetailScreen(
                                        product = product,
                                        packages = productPackages,
                                        stockCounts = stockCounts,
                                        user = user,
                                        strings = strings,
                                        onBack = { navController.popBackStack() },
                                        onNavigateLogin = { navController.navigate("login") },
                                        onNavigateAddFund = { navController.navigate("add-fund") },
                                        onNavigateMyKeys = { navigateTopLevel("codes") },
                                        onPurchasePackage = { pkgId -> vm.purchasePackage(pkgId) },
                                        onShowInfo = { msg -> vm.showToast(msg, false) }
                                    )
                                }

                                composable("add-fund") {
                                    if (user == null) {
                                        LoginScreen(
                                            isLiveBackend = vm.isLiveBackend,
                                            strings = strings,
                                            onBackHome = { navigateTopLevel("home") },
                                            onNavigateRegister = { navigateTopLevel("register") },
                                            onLogin = { email, pass -> vm.signIn(email, pass) },
                                            onSendPasswordReset = { email -> vm.sendPasswordReset(email) },
                                            onResendConfirmation = { email -> vm.resendConfirmationEmail(email) },
                                            onLoginSuccess = {}
                                        )
                                    } else {
                                        AddFundScreen(
                                            isLiveBackend = vm.isLiveBackend,
                                            user = user,
                                            strings = strings,
                                            onBackHome = { navigateTopLevel("home") },
                                            onInitiateTopup = { amt, method -> vm.initiateTopup(amt, method) },
                                            onPollSession = { sid -> vm.pollTopupSession(sid) },
                                            onShowError = { msg -> vm.showToast(msg, true) }
                                        )
                                    }
                                }

                                composable("orders") {
                                    if (user == null) {
                                        LoginScreen(
                                            isLiveBackend = vm.isLiveBackend,
                                            strings = strings,
                                            onBackHome = { navigateTopLevel("home") },
                                            onNavigateRegister = { navigateTopLevel("register") },
                                            onLogin = { email, pass -> vm.signIn(email, pass) },
                                            onSendPasswordReset = { email -> vm.sendPasswordReset(email) },
                                            onResendConfirmation = { email -> vm.resendConfirmationEmail(email) },
                                            onLoginSuccess = {}
                                        )
                                    } else {
                                        OrdersScreen(
                                            orders = userOrders,
                                            strings = strings,
                                            onBackHome = { navigateTopLevel("home") },
                                            onNavigateAddFund = { navigateTopLevel("add-fund") },
                                            onRefresh = { vm.refreshAll() }
                                        )
                                    }
                                }

                                composable("codes") {
                                    if (user == null) {
                                        LoginScreen(
                                            isLiveBackend = vm.isLiveBackend,
                                            strings = strings,
                                            onBackHome = { navigateTopLevel("home") },
                                            onNavigateRegister = { navigateTopLevel("register") },
                                            onLogin = { email, pass -> vm.signIn(email, pass) },
                                            onSendPasswordReset = { email -> vm.sendPasswordReset(email) },
                                            onResendConfirmation = { email -> vm.resendConfirmationEmail(email) },
                                            onLoginSuccess = {}
                                        )
                                    } else {
                                        MyKeysScreen(
                                            deliveredKeys = deliveredKeys,
                                            strings = strings,
                                            onBackHome = { navigateTopLevel("home") },
                                            onRefresh = { vm.refreshAll() },
                                            onShowInfo = { msg -> vm.showToast(msg, false) }
                                        )
                                    }
                                }

                                composable("stock-request") {
                                    if (user == null) {
                                        LoginScreen(
                                            isLiveBackend = vm.isLiveBackend,
                                            strings = strings,
                                            onBackHome = { navigateTopLevel("home") },
                                            onNavigateRegister = { navigateTopLevel("register") },
                                            onLogin = { email, pass -> vm.signIn(email, pass) },
                                            onSendPasswordReset = { email -> vm.sendPasswordReset(email) },
                                            onResendConfirmation = { email -> vm.resendConfirmationEmail(email) },
                                            onLoginSuccess = {}
                                        )
                                    } else {
                                        StockRequestScreen(
                                            requests = userRequests,
                                            strings = strings,
                                            onBackHome = { navigateTopLevel("home") },
                                            onSubmitRequest = { name, note -> vm.submitStockRequest(name, note) },
                                            onRefresh = { vm.refreshAll() },
                                            onShowError = { msg -> vm.showToast(msg, true) }
                                        )
                                    }
                                }

                                composable("account") {
                                    if (user == null) {
                                        LoginScreen(
                                            isLiveBackend = vm.isLiveBackend,
                                            strings = strings,
                                            onBackHome = { navigateTopLevel("home") },
                                            onNavigateRegister = { navigateTopLevel("register") },
                                            onLogin = { email, pass -> vm.signIn(email, pass) },
                                            onSendPasswordReset = { email -> vm.sendPasswordReset(email) },
                                            onResendConfirmation = { email -> vm.resendConfirmationEmail(email) },
                                            onLoginSuccess = {}
                                        )
                                    } else {
                                        AccountScreen(
                                            user = user,
                                            orders = userOrders,
                                            transactions = transactions,
                                            strings = strings,
                                            onBackHome = { navigateTopLevel("home") },
                                            onNavigateAddFund = { navigateTopLevel("add-fund") },
                                            onNavigateAdmin = { navController.navigate("admin") },
                                            onRefreshBalance = { vm.refreshAll() },
                                            onUpdateDisplayName = { name -> vm.updateDisplayName(name) },
                                            onUpdatePassword = { pass -> vm.updatePassword(pass) },
                                            onLogout = {
                                                vm.signOut {
                                                    navController.navigate("home") {
                                                        popUpTo(0) { inclusive = true }
                                                    }
                                                }
                                            },
                                            onShowToast = { msg, err -> vm.showToast(msg, err) }
                                        )
                                    }
                                }

                                composable("admin") {
                                    AdminScreen(
                                        user = user,
                                        products = adminProducts,
                                        categories = adminCategories,
                                        packages = adminPackages,
                                        stockItems = adminStockItems,
                                        orders = adminOrders,
                                        requests = adminRequests,
                                        announcements = adminAnnouncements,
                                        siteSettings = siteSettings,
                                        strings = strings,
                                        onBackHome = { navigateTopLevel("home") },
                                        onRefreshAdmin = { vm.refreshAdmin() },
                                        onSaveProduct = { id, name, desc, cat, img, act, sort ->
                                            vm.saveProduct(id, name, desc, cat, img, act, sort)
                                        },
                                        onToggleProduct = { id, cur -> vm.toggleProductActive(id, cur) },
                                        onDeleteProduct = { id -> vm.deleteProduct(id) },
                                        onAddCategory = { name, slug, sort -> vm.addCategory(name, slug, sort) },
                                        onToggleCategory = { id, cur -> vm.toggleCategoryActive(id, cur) },
                                        onDeleteCategory = { id -> vm.deleteCategory(id) },
                                        onSavePackage = { id, pId, days, price, act ->
                                            vm.savePackage(id, pId, days, price, act)
                                        },
                                        onDeletePackage = { id -> vm.deletePackage(id) },
                                        onAddStock = { pkgId, type, bulk, key, u, p, lines ->
                                            vm.addStock(pkgId, type, bulk, key, u, p, lines)
                                        },
                                        onDeleteStock = { id -> vm.deleteStock(id) },
                                        onMarkRequestDone = { id -> vm.markRequestDone(id) },
                                        onSaveAnnouncement = { id, title, msg, type, act ->
                                            vm.saveAnnouncement(id, title, msg, type, act)
                                        },
                                        onToggleAnnouncement = { id, cur -> vm.toggleAnnouncementActive(id, cur) },
                                        onDeleteAnnouncement = { id -> vm.deleteAnnouncement(id) },
                                        onSaveBranding = { name, logo, color -> vm.saveBranding(name, logo, color) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
