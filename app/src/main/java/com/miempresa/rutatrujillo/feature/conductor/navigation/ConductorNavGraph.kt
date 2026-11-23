package com.miempresa.rutatrujillo.feature.conductor.navigation

import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.miempresa.rutatrujillo.feature.conductor.data.ResumenVueltaDto
import com.miempresa.rutatrujillo.feature.conductor.ui.*
import com.miempresa.rutatrujillo.feature.cuenta.data.SesionStore

@Composable
fun ConductorNavGraph(
    onExitConductorMode: () -> Unit
) {
    val context = LocalContext.current
    val sesionStore = remember { SesionStore(context) }
    val navController = rememberNavController()
    var ultimoResumen by remember { mutableStateOf<ResumenVueltaDto?>(null) }

    val startDest = if (sesionStore.tieneSesionConductor()) "mis_vueltas" else "ingreso_conductor"

    NavHost(
        navController = navController,
        startDestination = startDest
    ) {
        composable("ingreso_conductor") {
            IngresoConductorScreen(
                onLoginSuccess = {
                    navController.navigate("mis_vueltas") {
                        popUpTo("ingreso_conductor") { inclusive = true }
                    }
                },
                onBackToPassenger = onExitConductorMode
            )
        }

        composable("mis_vueltas") {
            MisVueltasScreen(
                onIniciarVueltaClick = { turnoId ->
                    navController.navigate("vuelta_en_curso/$turnoId")
                },
                onLogoutConductor = {
                    sesionStore.borrarSesionConductor()
                    navController.navigate("ingreso_conductor") {
                        popUpTo("mis_vueltas") { inclusive = true }
                    }
                },
                onBackToPassenger = onExitConductorMode
            )
        }

        composable(
            route = "vuelta_en_curso/{turnoId}",
            arguments = listOf(navArgument("turnoId") { type = NavType.IntType })
        ) { backStackEntry ->
            val turnoId = backStackEntry.arguments?.getInt("turnoId") ?: 1
            VueltaEnCursoScreen(
                turnoId = turnoId,
                onFinalizarVuelta = { resumen ->
                    ultimoResumen = resumen
                    sesionStore.borrarTurnoActivoConductor()
                    navController.navigate("vuelta_finalizada") {
                        popUpTo("mis_vueltas") { inclusive = false }
                    }
                },
                onBackToVueltas = { navController.popBackStack() }
            )
        }

        composable("vuelta_finalizada") {
            VueltaFinalizadaScreen(
                resumen = ultimoResumen,
                onVolverAMisVueltas = {
                    navController.navigate("mis_vueltas") {
                        popUpTo("mis_vueltas") { inclusive = true }
                    }
                }
            )
        }
    }
}
