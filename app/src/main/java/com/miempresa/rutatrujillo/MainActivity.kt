package com.miempresa.rutatrujillo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.miempresa.rutatrujillo.data.repository.AuthRepository
import com.miempresa.rutatrujillo.feature.conductor.navigation.ConductorNavGraph
import com.miempresa.rutatrujillo.ui.components.BottomNavigationBar
import com.miempresa.rutatrujillo.ui.screens.*
import com.miempresa.rutatrujillo.ui.theme.RutaTrujilloTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RutaTrujilloTheme {
                val context = LocalContext.current
                val isConductorApp = BuildConfig.APP_ROLE == "CONDUCTOR"

                if (isConductorApp) {
                    // App dedicada y exclusiva para el Conductor
                    ConductorNavGraph(
                        onExitConductorMode = {
                            finish()
                        }
                    )
                } else {
                    // App dedicada y exclusiva para el Pasajero
                    val isLoggedIn = AuthRepository.isLoggedIn(context)
                    val navController = rememberNavController()
                    val navBackStackEntry by navController.currentBackStackEntryAsState()
                    val currentRoute = navBackStackEntry?.destination?.route

                    Scaffold(
                        bottomBar = {
                            if (currentRoute in listOf("mapa", "lineas", "guardados", "alertas")) {
                                BottomNavigationBar(
                                    currentRoute = currentRoute,
                                    onItemSelected = { route ->
                                        navController.navigate(route) {
                                            popUpTo(navController.graph.startDestinationId) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                )
                            }
                        }
                    ) { innerPadding ->
                        NavHost(
                            navController = navController,
                            startDestination = if (isLoggedIn) "mapa" else "login",
                            modifier = Modifier.padding(innerPadding)
                        ) {
                            composable("login") {
                                LoginScreen(
                                    onLoginSuccess = {
                                        navController.navigate("mapa") {
                                            popUpTo("login") { inclusive = true }
                                        }
                                    },
                                    onNavigateToRegister = {
                                        navController.navigate("register")
                                    }
                                )
                            }
                        composable("register") {
                            RegisterScreen(
                                onRegisterSuccess = {
                                    navController.navigate("welcome_success")
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable("welcome_success") {
                            WelcomeSuccessScreen(
                                onStartJourney = {
                                    navController.navigate("mapa") {
                                        popUpTo("login") { inclusive = true }
                                    }
                                },
                                onProfileClick = {
                                    navController.navigate("profile_settings")
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable("profile_settings") {
                            ProfileSettingsScreen(
                                onBack = { navController.popBackStack() },
                                onSave = { navController.popBackStack() },
                                onLogout = {
                                    navController.navigate("login") {
                                        popUpTo(0) { inclusive = true }
                                    }
                                }
                            )
                        }
                        composable("mapa") {
                            HomeScreen(
                                onNavigateToSearch = { navController.navigate("search") },
                                onNavigateToLines = { navController.navigate("lineas") },
                                onSelectLineDetail = { navController.navigate("route_detail/1") },
                                onProfileClick = { navController.navigate("profile_settings") },
                                onLogoutClick = {
                                    navController.navigate("login") {
                                        popUpTo(0) { inclusive = true }
                                    }
                                }
                            )
                        }
                        composable("gps_disabled") {
                            GpsDisabledScreen(
                                onEnableGps = { navController.popBackStack() },
                                onManualOrigin = { navController.navigate("search") }
                            )
                        }
                        composable("no_results") {
                            NoResultsScreen(
                                onRetrySearch = { navController.navigate("search") }
                            )
                        }
                        composable("search") {
                            SearchDestinationScreen(
                                onBack = { navController.popBackStack() },
                                onRouteSelected = { navController.navigate("lineas") },
                                onNavigateToFavorites = { navController.navigate("guardados") }
                            )
                        }
                        composable("lineas") {
                            RoutesListScreen(
                                onLineClick = { navController.navigate("route_detail/1") },
                                onSelectRouteDetail = { routeId -> navController.navigate("route_detail/$routeId") }
                            )
                        }
                        composable(
                            route = "route_detail/{routeId}",
                            arguments = listOf(navArgument("routeId") { type = NavType.LongType })
                        ) { backStackEntry ->
                            val routeId = backStackEntry.arguments?.getLong("routeId") ?: 1L
                            RouteDetailScreen(
                                routeId = routeId,
                                onBack = { navController.popBackStack() },
                                onStartNavigation = { navController.navigate("live_tracking") }
                            )
                        }
                        composable("live_tracking") {
                            LiveTrackingScreen(
                                onFinish = {
                                    navController.navigate("mapa") {
                                        popUpTo("mapa") { inclusive = true }
                                    }
                                }
                            )
                        }
                        composable("guardados") {
                            SavedScreen(
                                onSelectLine = { navController.navigate("route_detail/1") },
                                onSelectDestination = { navController.navigate("search") }
                            )
                        }
                        composable("alertas") {
                            AlertsScreen()
                        }
                    }
                }
            }
        }
    }
}
}
