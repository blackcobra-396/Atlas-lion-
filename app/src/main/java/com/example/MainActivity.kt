package com.example

import android.app.UiModeManager
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.screens.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.AtlasLionViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // TV: forced landscape. Phone/tablet: free rotation (portrait + landscape).
        val uiModeManager = getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
        val isTv = uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
        requestedOrientation = if (isTv) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR
        }
        enableEdgeToEdge()
        setContent {
            AtlasLionTheme {
                AtlasLionAppShell()
            }
        }
    }
}

@Composable
fun AtlasLionAppShell(
    viewModel: AtlasLionViewModel = viewModel()
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentSubscriber by viewModel.currentSubscriber.collectAsStateWithLifecycle()
    val currentAdmin by viewModel.currentAdmin.collectAsStateWithLifecycle()
    val packages by viewModel.packages.collectAsStateWithLifecycle()
    val subscribers by viewModel.subscribers.collectAsStateWithLifecycle()
    val channels by viewModel.channels.collectAsStateWithLifecycle()
    val filteredChannels by viewModel.filteredChannels.collectAsStateWithLifecycle()
    val filteredMovies by viewModel.filteredMovies.collectAsStateWithLifecycle()
    val filteredSeries by viewModel.filteredSeries.collectAsStateWithLifecycle()
    val vodItems by viewModel.vodItems.collectAsStateWithLifecycle()
    val providers by viewModel.providers.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
    val xtreamCredentials by viewModel.xtreamCredentials.collectAsStateWithLifecycle()
    val xtreamAccountInfo by viewModel.xtreamAccountInfo.collectAsStateWithLifecycle()
    val isXtreamAuthenticated by viewModel.isXtreamAuthenticated.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.initializeXtream(context)
    }

    LaunchedEffect(uiState.statusMessage) {
        uiState.statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    // Android back navigation: return to the previous screen, not always Home.
    val routeHistory = remember { mutableStateListOf<AtlasRoute>() }
    LaunchedEffect(uiState.currentRoute) {
        if (routeHistory.lastOrNull() != uiState.currentRoute) {
            routeHistory.add(uiState.currentRoute)
            if (routeHistory.size > 24) routeHistory.removeAt(0)
        }
    }
    if (uiState.currentRoute != AtlasRoute.Home) {
        BackHandler {
            // Drop the current route, then go to the one visited before it.
            if (routeHistory.lastOrNull() == uiState.currentRoute) {
                routeHistory.removeAt(routeHistory.lastIndex)
            }
            val previous = routeHistory.lastOrNull() ?: AtlasRoute.Home
            if (routeHistory.isNotEmpty()) routeHistory.removeAt(routeHistory.lastIndex)
            viewModel.navigateTo(previous)
        }
    }

    // Admin Login Modal Dialog
    if (uiState.showAdminLoginModal) {
        AdminLoginDialog(
            onDismiss = { viewModel.setShowAdminLoginModal(false) },
            onLogin = { email, pass ->
                viewModel.loginAdmin(email, pass) { success, err ->
                    if (!success && err != null) {
                        viewModel.clearStatusMessage()
                    }
                }
            }
        )
    }

    // Subscriber Login Modal Dialog
    if (uiState.showSubscriberLoginModal) {
        SubscriberLoginDialog(
            onDismiss = { viewModel.setShowSubscriberLoginModal(false) },
            onLogin = { email, pass ->
                viewModel.loginSubscriber(email, pass) { success, _ ->
                    /* State updated */
                }
            },
            onForgotPassword = { email ->
                viewModel.sendPasswordReset(email)
            }
        )
    }

    // Create Subscriber Dialog
    if (uiState.showCreateSubscriberDialog) {
        CreateSubscriberDialog(
            packages = packages,
            onDismiss = { viewModel.setShowCreateSubscriberDialog(false) },
            onCreate = { email, name, pkgId ->
                viewModel.createSubscriber(email, name, pkgId) { _, _ -> }
            }
        )
    }

    // Firebase Backend Configuration Guide Modal
    if (uiState.showFirebaseConfigDialog) {
        FirebaseConfigGuideDialog(
            onDismiss = { viewModel.setShowFirebaseConfigDialog(false) }
        )
    }

    // Admin Access Denied Dialog
    if (uiState.showAdminAccessDeniedDialog) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissAdminDeniedDialog() },
            containerColor = AtlasSurface,
            icon = {
                Icon(Icons.Default.Warning, contentDescription = null, tint = AtlasLiveRed)
            },
            title = {
                Text("Administrator Access Restricted", color = AtlasTextPrimary)
            },
            text = {
                Text(
                    "Protected administrative routes (/admin/*) require active Administrator credentials. Please authenticate with your admin account to continue.",
                    color = AtlasTextSecondary
                )
            },
            confirmButton = {
                GoldenButton(
                    text = "Admin Login",
                    onClick = {
                        viewModel.dismissAdminDeniedDialog()
                        viewModel.setShowAdminLoginModal(true)
                    }
                )
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.dismissAdminDeniedDialog() }
                ) {
                    Text("Dismiss", color = AtlasTextMuted)
                }
            }
        )
    }

    // Simultaneous Connection Limit Warning Dialog (Trilingual FR / EN / AR)
    if (uiState.streamPlaybackError != null) {
        AlertDialog(
            onDismissRequest = { viewModel.clearStreamPlaybackError() },
            containerColor = AtlasSurface,
            icon = {
                Icon(Icons.Default.Warning, contentDescription = null, tint = AtlasWarningAmber)
            },
            title = {
                Text("Limite de lecture simultanée", color = AtlasTextPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "FR: Limite de lecture simultanée atteinte. Votre abonnement autorise 1 lecture à la fois. Veuillez arrêter la lecture sur votre autre appareil.",
                        fontSize = 12.5.sp,
                        color = AtlasTextSecondary
                    )
                    Text(
                        "EN: Simultaneous connection limit reached. Your subscription allows 1 active stream at a time. Please stop playback on your other device.",
                        fontSize = 12.5.sp,
                        color = AtlasTextMuted
                    )
                    Text(
                        "AR: تم الوصول إلى الحد الأقصى للمشاهدة المتزامنة. يرجى إيقاف التشغيل على جهازك الآخر.",
                        fontSize = 12.5.sp,
                        color = AtlasGold
                    )
                }
            },
            confirmButton = {
                GoldenButton(
                    text = "Compris / OK",
                    onClick = { viewModel.clearStreamPlaybackError() }
                )
            }
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(AtlasBlack)) {
        val isWideScreen = maxWidth >= 720.dp

        Row(modifier = Modifier.fillMaxSize()) {
            // Adaptive Navigation Rail for Tablets / Large Screens / TV (Hidden on immersive TV screens)
            val isImmersiveScreen = uiState.currentRoute is AtlasRoute.Home ||
                uiState.currentRoute is AtlasRoute.LiveTv ||
                uiState.currentRoute is AtlasRoute.Movies ||
                uiState.currentRoute is AtlasRoute.Series ||
                uiState.currentRoute is AtlasRoute.Favorites

            if (isWideScreen &&
                !isImmersiveScreen &&
                uiState.currentRoute !is AtlasRoute.AdminDashboard &&
                uiState.currentRoute !is AtlasRoute.AdminClients &&
                uiState.currentRoute !is AtlasRoute.AdminPackages &&
                uiState.currentRoute !is AtlasRoute.AdminProviders &&
                uiState.currentRoute !is AtlasRoute.AdminLogs &&
                uiState.currentRoute !is AtlasRoute.Distribution &&
                uiState.currentRoute !is AtlasRoute.XtreamLogin) {
                AtlasNavRail(
                    currentRoute = uiState.currentRoute,
                    onNavigate = { route -> viewModel.navigateTo(route) }
                )
            }

            Scaffold(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                topBar = {
                    if (!isImmersiveScreen) {
                        AtlasTopBar(
                            currentRoute = uiState.currentRoute,
                            userRole = currentSubscriber?.role ?: UserRole.SUBSCRIBER,
                            subscriber = currentSubscriber,
                            admin = currentAdmin,
                            isFirebaseConfigured = viewModel.isFirebaseConfigured,
                            isXtreamAuthenticated = isXtreamAuthenticated,
                            onAdminClick = {
                                if (currentAdmin != null) {
                                    viewModel.navigateTo(AtlasRoute.AdminDashboard)
                                } else {
                                    viewModel.setShowAdminLoginModal(true)
                                }
                            },
                            onSubscriberClick = {
                                if (currentSubscriber != null) {
                                    viewModel.navigateTo(AtlasRoute.Profile)
                                } else {
                                    viewModel.setShowSubscriberLoginModal(true)
                                }
                            },
                            onFirebaseConfigClick = { viewModel.setShowFirebaseConfigDialog(true) },
                            onSearchClick = { viewModel.navigateTo(AtlasRoute.Search) },
                            onDistributionClick = { viewModel.navigateTo(AtlasRoute.Distribution) },
                            onXtreamClick = { viewModel.navigateTo(AtlasRoute.XtreamLogin) }
                        )
                    }
                },
                bottomBar = {
                    // Bottom Navigation for Handheld Phones (Hidden on immersive TV screens)
                    if (!isWideScreen &&
                        !isImmersiveScreen &&
                        uiState.currentRoute !is AtlasRoute.AdminDashboard &&
                        uiState.currentRoute !is AtlasRoute.AdminClients &&
                        uiState.currentRoute !is AtlasRoute.AdminPackages &&
                        uiState.currentRoute !is AtlasRoute.AdminProviders &&
                        uiState.currentRoute !is AtlasRoute.AdminLogs &&
                        uiState.currentRoute !is AtlasRoute.Distribution &&
                        uiState.currentRoute !is AtlasRoute.XtreamLogin) {
                        AtlasBottomNav(
                            currentRoute = uiState.currentRoute,
                            onNavigate = { route -> viewModel.navigateTo(route) }
                        )
                    }
                },
                snackbarHost = { SnackbarHost(snackbarHostState) },
                containerColor = AtlasBlack,
                contentWindowInsets = WindowInsets(0, 0, 0, 0)
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    when (uiState.currentRoute) {
                        AtlasRoute.Home -> HomeScreen(
                            channels = filteredChannels,
                            vodItems = vodItems,
                            activeChannel = uiState.activePlayingChannel,
                            selectedCategory = uiState.selectedCategory,
                            onCategorySelect = { viewModel.setCategory(it) },
                            onChannelSelect = { viewModel.selectChannel(it) },
                            onFavoriteToggle = { viewModel.toggleFavorite(it) },
                            onVodFavoriteToggle = { viewModel.toggleVodFavorite(it) },
                            onExploreLive = { viewModel.navigateTo(AtlasRoute.LiveTv) },
                            onExploreAdmin = {
                                if (currentAdmin != null) {
                                    viewModel.navigateTo(AtlasRoute.AdminDashboard)
                                } else {
                                    viewModel.setShowAdminLoginModal(true)
                                }
                            },
                            onExploreMovies = { viewModel.navigateTo(AtlasRoute.Movies) },
                            onExploreSeries = { viewModel.navigateTo(AtlasRoute.Series) },
                            onExploreFavorites = { viewModel.navigateTo(AtlasRoute.Favorites) },
                            onExploreProfile = { viewModel.navigateTo(AtlasRoute.Profile) },
                            onVodDetailClick = { /* Handled in VodScreen or navigate */ },
                            userRole = currentSubscriber?.role ?: UserRole.SUBSCRIBER,
                            isAdmin = currentAdmin != null,
                            subscriber = currentSubscriber,
                            xtreamAccountInfo = xtreamAccountInfo,
                            onSearchClick = { viewModel.navigateTo(AtlasRoute.Search) },
                            onXtreamLoginClick = { viewModel.navigateTo(AtlasRoute.XtreamLogin) },
                            onReloadContent = {
                                viewModel.refreshXtreamCatalog()
                            },
                            isCatalogRefreshing = uiState.isCatalogRefreshing,
                            onRefreshCatalog = {
                                if (xtreamCredentials != null || viewModel.hasSavedXtreamCredentials()) {
                                    viewModel.refreshXtreamCatalog()
                                } else {
                                    viewModel.navigateTo(AtlasRoute.XtreamLogin)
                                }
                            }
                        )

                        AtlasRoute.LiveTv -> LiveTvScreen(
                            channels = filteredChannels,
                            activeChannel = uiState.activePlayingChannel,
                            onChannelSelect = { viewModel.selectChannel(it) },
                            onFavoriteToggle = { viewModel.toggleFavorite(it) },
                            onError = { msg, isLimit -> viewModel.reportPlaybackNetworkError(msg, isLimit) },
                            onBackClick = { viewModel.navigateTo(AtlasRoute.Home) }
                        )

                        AtlasRoute.Movies -> VodScreen(
                            title = "Movies Library",
                            items = filteredMovies,
                            onFavoriteToggle = { viewModel.toggleVodFavorite(it) },
                            activePlayingItem = uiState.activePlayingVod,
                            onPlayItem = { viewModel.playVod(it) },
                            onStopPlayback = { viewModel.stopVod() },
                            onError = { msg, isLimit -> viewModel.reportPlaybackNetworkError(msg, isLimit) },
                            selectedSeriesItem = uiState.selectedSeriesItem,
                            selectedSeriesDetails = uiState.selectedSeriesDetails,
                            isSeriesLoading = uiState.isSeriesDetailsLoading,
                            selectedSeasonNumber = uiState.selectedSeasonNumber,
                            seriesErrorMessage = uiState.seriesErrorMessage,
                            onSeriesSelect = { viewModel.selectSeries(it) },
                            onSeasonSelect = { viewModel.selectSeason(it) },
                            onCloseSeriesDetails = { viewModel.closeSeriesDetails() },
                            onPlayEpisode = { series, seasonNum, ep -> viewModel.playEpisode(series, seasonNum, ep) },
                            onBackClick = { viewModel.navigateTo(AtlasRoute.Home) }
                        )

                        AtlasRoute.Series -> VodScreen(
                            title = "TV Series",
                            items = filteredSeries,
                            onFavoriteToggle = { viewModel.toggleVodFavorite(it) },
                            activePlayingItem = uiState.activePlayingVod,
                            onPlayItem = { viewModel.playVod(it) },
                            onStopPlayback = { viewModel.stopVod() },
                            onError = { msg, isLimit -> viewModel.reportPlaybackNetworkError(msg, isLimit) },
                            selectedSeriesItem = uiState.selectedSeriesItem,
                            selectedSeriesDetails = uiState.selectedSeriesDetails,
                            isSeriesLoading = uiState.isSeriesDetailsLoading,
                            selectedSeasonNumber = uiState.selectedSeasonNumber,
                            seriesErrorMessage = uiState.seriesErrorMessage,
                            onSeriesSelect = { viewModel.selectSeries(it) },
                            onSeasonSelect = { viewModel.selectSeason(it) },
                            onCloseSeriesDetails = { viewModel.closeSeriesDetails() },
                            onPlayEpisode = { series, seasonNum, ep -> viewModel.playEpisode(series, seasonNum, ep) },
                            onBackClick = { viewModel.navigateTo(AtlasRoute.Home) }
                        )

                        AtlasRoute.Favorites -> {
                            val favChannels = channels.filter { it.isFavorite }
                            LiveTvScreen(
                                channels = favChannels,
                                activeChannel = uiState.activePlayingChannel,
                                onChannelSelect = { viewModel.selectChannel(it) },
                                onFavoriteToggle = { viewModel.toggleFavorite(it) },
                                onError = { msg, isLimit -> viewModel.reportPlaybackNetworkError(msg, isLimit) },
                                onBackClick = { viewModel.navigateTo(AtlasRoute.Home) }
                            )
                        }

                        AtlasRoute.Search -> SearchScreen(
                            searchQuery = uiState.searchQuery,
                            onQueryChange = { viewModel.updateSearchQuery(it) },
                            channels = filteredChannels,
                            movies = filteredMovies,
                            activeChannel = uiState.activePlayingChannel,
                            onChannelSelect = { viewModel.selectChannel(it) },
                            onChannelFavoriteToggle = { viewModel.toggleFavorite(it) },
                            onVodFavoriteToggle = { viewModel.toggleVodFavorite(it) }
                        )

                        AtlasRoute.Profile -> ProfileScreen(
                            user = currentSubscriber,
                            admin = currentAdmin,
                            isFirebaseConfigured = viewModel.isFirebaseConfigured,
                            xtreamCredentials = xtreamCredentials,
                            xtreamAccountInfo = xtreamAccountInfo,
                            onSignInClick = { viewModel.setShowSubscriberLoginModal(true) },
                            onSignOutClick = { viewModel.logoutSubscriber() },
                            onAdminLoginClick = {
                                if (currentAdmin != null) {
                                    viewModel.navigateTo(AtlasRoute.AdminDashboard)
                                } else {
                                    viewModel.setShowAdminLoginModal(true)
                                }
                            },
                            onFirebaseSetupClick = { viewModel.setShowFirebaseConfigDialog(true) },
                            onNavigateToDistribution = { viewModel.navigateTo(AtlasRoute.Distribution) },
                            onXtreamConfigureClick = { viewModel.navigateTo(AtlasRoute.XtreamLogin) },
                            onXtreamLogoutClick = { viewModel.logoutXtream() }
                        )

                        AtlasRoute.XtreamLogin -> XtreamLoginScreen(
                            savedCredentials = xtreamCredentials,
                            cachedAccountInfo = xtreamAccountInfo,
                            isLoading = uiState.isXtreamLoading,
                            errorMessage = uiState.xtreamErrorMessage,
                            onLogin = { creds -> viewModel.loginXtream(creds) },
                            onEnterCatalog = { viewModel.navigateTo(AtlasRoute.Home) },
                            onClearSaved = { viewModel.clearSavedXtreamCredentials() }
                        )

                        AtlasRoute.Distribution -> DistributionScreen(
                            onBack = { viewModel.navigateTo(AtlasRoute.Home) }
                        )

                        AtlasRoute.AdminDashboard,
                        AtlasRoute.AdminClients,
                        AtlasRoute.AdminPackages,
                        AtlasRoute.AdminProviders,
                        AtlasRoute.AdminLogs -> AdminPortalScreen(
                            admin = currentAdmin,
                            subscribers = subscribers,
                            packages = packages,
                            providers = providers,
                            auditLogs = auditLogs,
                            onCreateSubscriberClick = { viewModel.setShowCreateSubscriberDialog(true) },
                            onToggleSubscriberStatus = { id -> viewModel.toggleSubscriberStatus(id) },
                            onExtendSubscriber = { id, days -> viewModel.extendSubscriberExpiration(id, days) },
                            onAssignPackage = { subId, pkgId -> viewModel.assignPackage(subId, pkgId) },
                            onSendPasswordReset = { email -> viewModel.sendPasswordReset(email) },
                            onBackToHome = { viewModel.navigateTo(AtlasRoute.Home) },
                            onLogoutAdmin = { viewModel.logoutAdmin() }
                        )

                        else -> HomeScreen(
                            channels = filteredChannels,
                            vodItems = vodItems,
                            activeChannel = uiState.activePlayingChannel,
                            selectedCategory = uiState.selectedCategory,
                            onCategorySelect = { viewModel.setCategory(it) },
                            onChannelSelect = { viewModel.selectChannel(it) },
                            onFavoriteToggle = { viewModel.toggleFavorite(it) },
                            onVodFavoriteToggle = { viewModel.toggleVodFavorite(it) },
                            onExploreLive = { viewModel.navigateTo(AtlasRoute.LiveTv) },
                            onExploreAdmin = {
                                if (currentAdmin != null) {
                                    viewModel.navigateTo(AtlasRoute.AdminDashboard)
                                } else {
                                    viewModel.setShowAdminLoginModal(true)
                                }
                            },
                            onExploreMovies = { viewModel.navigateTo(AtlasRoute.Movies) },
                            onExploreSeries = { viewModel.navigateTo(AtlasRoute.Series) },
                            onExploreFavorites = { viewModel.navigateTo(AtlasRoute.Favorites) },
                            onExploreProfile = { viewModel.navigateTo(AtlasRoute.Profile) },
                            onVodDetailClick = { /* Detail */ },
                            userRole = currentSubscriber?.role ?: UserRole.SUBSCRIBER,
                            isAdmin = currentAdmin != null,
                            subscriber = currentSubscriber,
                            xtreamAccountInfo = xtreamAccountInfo,
                            onSearchClick = { viewModel.navigateTo(AtlasRoute.Search) },
                            onXtreamLoginClick = { viewModel.navigateTo(AtlasRoute.XtreamLogin) },
                            onReloadContent = { viewModel.refreshXtreamCatalog() },
                            isCatalogRefreshing = uiState.isCatalogRefreshing,
                            onRefreshCatalog = {
                                if (xtreamCredentials != null || viewModel.hasSavedXtreamCredentials()) {
                                    viewModel.refreshXtreamCatalog()
                                } else {
                                    viewModel.navigateTo(AtlasRoute.XtreamLogin)
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
