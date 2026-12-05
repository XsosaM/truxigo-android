package com.miempresa.rutatrujillo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.miempresa.rutatrujillo.data.repository.AuthRepository
import com.miempresa.rutatrujillo.feature.conductor.navigation.ConductorNavGraph
import com.miempresa.rutatrujillo.feature.notificaciones.TruxiGoMessagingService
import com.miempresa.rutatrujillo.ui.components.BottomNavigationBar
import com.miempresa.rutatrujillo.ui.screens.*
import com.miempresa.rutatrujillo.ui.theme.RutaTrujilloTheme
import com.miempresa.rutatrujillo.ui.theme.TruxiGradientBrush
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    companion object {
        // Se mantiene en true mientras el proceso de la app siga vivo en segundo plano.
        // Solo vuelve a ser false cuando la app se cierra por completo (Cold Start).
        private var hasShownColdStartSplash = false
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        TruxiGoMessagingService.suscribirTemas()
        enableEdgeToEdge()
        setContent {
            RutaTrujilloTheme {
                val context = LocalContext.current
                val isConductorApp = BuildConfig.APP_ROLE == "CONDUCTOR"
                var showSplash by rememberSaveable { mutableStateOf(!hasShownColdStartSplash) }

                LaunchedEffect(showSplash) {
                    if (showSplash) {
                        delay(1900L)
                        hasShownColdStartSplash = true
                        showSplash = false
                    }
                }

                Crossfade(
                    targetState = showSplash,
                    animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
                    label = "ColdStartSplashTransition"
                ) { isSplashVisible ->
                    if (isSplashVisible) {
                        TruxiGoColdStartSplash(isConductorApp = isConductorApp)
                    } else {
                        if (isConductorApp) {
                            ConductorNavGraph(
                                onExitConductorMode = {
                                    finish()
                                }
                            )
                        } else {
                            val isLoggedIn = AuthRepository.isLoggedIn(context)
                            val navController = rememberNavController()
                            val navBackStackEntry by navController.currentBackStackEntryAsState()
                            val currentRoute = navBackStackEntry?.destination?.route

                            fun navigateToBottomTab(targetRoute: String) {
                                if (currentRoute == targetRoute) return
                                if (targetRoute == "mapa") {
                                    val popped = navController.popBackStack("mapa", inclusive = false)
                                    if (!popped) {
                                        navController.navigate("mapa") {
                                            popUpTo(0) { inclusive = true }
                                            launchSingleTop = true
                                        }
                                    }
                                } else {
                                    val hasMapa = navController.popBackStack("mapa", inclusive = false)
                                    if (!hasMapa) {
                                        navController.navigate("mapa") {
                                            popUpTo(0) { inclusive = true }
                                            launchSingleTop = true
                                        }
                                    }
                                    navController.navigate(targetRoute) {
                                        launchSingleTop = true
                                    }
                                }
                            }

                            Scaffold(
                                bottomBar = {
                                    if (currentRoute in listOf("mapa", "lineas", "guardados", "alertas")) {
                                        BottomNavigationBar(
                                            currentRoute = currentRoute,
                                            onItemSelected = { route ->
                                                navigateToBottomTab(route)
                                            }
                                        )
                                    }
                                }
                            ) { innerPadding ->
                                NavHost(
                                    navController = navController,
                                    startDestination = if (isLoggedIn) "mapa" else "login",
                                    modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding())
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
                                            onNavigateToLines = { navigateToBottomTab("lineas") },
                                            onSelectLineDetail = { navController.navigate("route_detail/1") },
                                            onSelectRouteById = { routeId -> navController.navigate("route_detail/$routeId") },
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
                                            onRouteSelected = { navigateToBottomTab("lineas") },
                                            onSelectRouteDetail = { routeId -> navController.navigate("route_detail/$routeId") },
                                            onNavigateToFavorites = { navigateToBottomTab("guardados") }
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
                                            onStartNavigation = { navController.navigate("live_tracking/$routeId") }
                                        )
                                    }
                                    composable(
                                        route = "live_tracking/{routeId}",
                                        arguments = listOf(navArgument("routeId") { type = NavType.LongType })
                                    ) { backStackEntry ->
                                        val routeId = backStackEntry.arguments?.getLong("routeId") ?: 1L
                                        LiveTrackingScreen(
                                            initialRouteId = routeId,
                                            onFinish = {
                                                navigateToBottomTab("mapa")
                                            }
                                        )
                                    }
                                    composable("guardados") {
                                        SavedScreen(
                                            onSelectLine = { navController.navigate("route_detail/1") },
                                            onSelectRouteDetail = { routeId -> navController.navigate("route_detail/$routeId") },
                                            onSelectDestination = { navigateToBottomTab("lineas") },
                                            onExploreLines = { navigateToBottomTab("lineas") }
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
    }
}

@Composable
private fun TruxiGoColdStartSplash(isConductorApp: Boolean) {
    var startWordAnim by remember { mutableStateOf(false) }
    var startBusAnim by remember { mutableStateOf(false) }
    var startSubtitleAnim by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        startWordAnim = true
        delay(220L)
        startBusAnim = true
        delay(240L)
        startSubtitleAnim = true
    }

    // 1. Entrada minimalista de las letras "TruxiG" (sin contorno ni fondo blanco)
    val wordAlpha by animateFloatAsState(
        targetValue = if (startWordAnim) 1f else 0f,
        animationSpec = tween(durationMillis = 560, easing = FastOutSlowInEasing),
        label = "splashWordAlpha"
    )
    val wordOffsetY by animateFloatAsState(
        targetValue = if (startWordAnim) 0f else 22f,
        animationSpec = tween(durationMillis = 580, easing = FastOutSlowInEasing),
        label = "splashWordOffsetY"
    )

    // 2. El bus entra suavemente desde la derecha con rebote elástico sutil para completar "TruxiG🚌"
    val busAlpha by animateFloatAsState(
        targetValue = if (startBusAnim) 1f else 0f,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "splashBusAlpha"
    )
    val busOffsetX by animateFloatAsState(
        targetValue = if (startBusAnim) 0f else 56f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "splashBusOffsetX"
    )
    val busScale by animateFloatAsState(
        targetValue = if (startBusAnim) 1f else 0.80f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "splashBusScale"
    )

    // 3. Entrada escalonada del subtítulo y barra minimalista
    val subtitleAlpha by animateFloatAsState(
        targetValue = if (startSubtitleAnim) 1f else 0f,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "splashSubtitleAlpha"
    )
    val subtitleOffsetY by animateFloatAsState(
        targetValue = if (startSubtitleAnim) 0f else 12f,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "splashSubtitleOffsetY"
    )

    // 4. Movimiento vivo ultra sutil (respiración del halo y micro-flotación del bus)
    val infiniteTransition = rememberInfiniteTransition(label = "splashPulse")
    val busFloatY by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = -4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "busFloatY"
    )
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.07f,
        targetValue = 0.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glowAlpha"
    )

    val progressAnim by animateFloatAsState(
        targetValue = if (startWordAnim) 1f else 0.05f,
        animationSpec = tween(durationMillis = 1650, easing = FastOutSlowInEasing),
        label = "splashProgress"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        // Halo ambiental suave detrás del logo (100 % sin caja ni borde blanco)
        Box(
            modifier = Modifier
                .size(260.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFA855F7).copy(alpha = glowAlpha),
                            Color(0xFFFF6B4A).copy(alpha = glowAlpha * 0.55f),
                            Color.Transparent
                        )
                    )
                )
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Logo TruxiGo transparente en dos capas animadas perfectamente alineadas
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.logo_truxigo_word),
                    contentDescription = "TruxiGo",
                    modifier = Modifier
                        .height(58.dp)
                        .graphicsLayer {
                            alpha = wordAlpha
                            translationY = wordOffsetY
                        },
                    contentScale = ContentScale.Fit
                )
                Image(
                    painter = painterResource(id = R.drawable.logo_truxigo_bus),
                    contentDescription = null,
                    modifier = Modifier
                        .height(58.dp)
                        .graphicsLayer {
                            alpha = busAlpha
                            scaleX = busScale
                            scaleY = busScale
                            translationX = busOffsetX
                            translationY = busFloatY
                        },
                    contentScale = ContentScale.Fit
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = if (isConductorApp) "Operación de Flota · Trujillo" else "Tránsito de Trujillo",
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.graphicsLayer {
                    alpha = subtitleAlpha
                    translationY = subtitleOffsetY
                }
            )

            Spacer(modifier = Modifier.height(34.dp))

            // Línea de carga minimalista con degradado Amatista-a-Coral
            Box(
                modifier = Modifier
                    .width(120.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .graphicsLayer { alpha = subtitleAlpha }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progressAnim)
                        .clip(RoundedCornerShape(2.dp))
                        .background(TruxiGradientBrush)
                )
            }
        }

        Text(
            text = "TruxiGo · Movilidad Urbana",
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.4.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 14.dp)
                .graphicsLayer { alpha = subtitleAlpha }
        )
    }
}
