package com.miempresa.rutatrujillo.feature.conductor.ui

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.miempresa.rutatrujillo.feature.conductor.data.ConductorRepository
import com.miempresa.rutatrujillo.feature.conductor.data.TurnoConductorDto
import com.miempresa.rutatrujillo.feature.conductor.service.TransmisionGpsService
import com.miempresa.rutatrujillo.feature.cuenta.data.SesionStore
import com.miempresa.rutatrujillo.ui.components.LineBadge
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MisVueltasScreen(
    onIniciarVueltaClick: (Int) -> Unit,
    onLogoutConductor: () -> Unit,
    onBackToPassenger: () -> Unit = onLogoutConductor
) {
    val context = LocalContext.current
    val repository = remember { ConductorRepository(context) }
    val sesionStore = remember { SesionStore(context) }
    var turnos by remember { mutableStateOf<List<TurnoConductorDto>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var startingTurnoId by remember { mutableStateOf<Int?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    val scope = rememberCoroutineScope()

    fun cargarTurnos() {
        scope.launch {
            isLoading = true
            turnos = repository.getTurnosHoy()
            isLoading = false
        }
    }

    LaunchedEffect(Unit) {
        cargarTurnos()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBackToPassenger) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Modo Pasajero")
                    }
                },
                title = {
                    Column {
                        Text("Mis vueltas de hoy", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text("Transmisión GPS en tiempo real", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                actions = {
                    IconButton(onClick = { cargarTurnos() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Actualizar")
                    }
                    IconButton(onClick = onLogoutConductor) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Cerrar sesión conductor")
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
        ) {
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            } else if (turnos.isEmpty()) {
                Text("No tienes vueltas asignadas hoy", modifier = Modifier.align(Alignment.Center))
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(turnos, key = { it.turnoId }) { turno ->
                        TurnoCard(
                            turno = turno,
                            isStarting = startingTurnoId == turno.turnoId,
                            onIniciar = {
                                scope.launch {
                                    startingTurnoId = turno.turnoId
                                    try {
                                        if (turno.estado.uppercase() != "EN_CURSO") {
                                            repository.iniciarVuelta(turno.turnoId)
                                        }
                                        sesionStore.guardarTurnoActivoConductor(turno.turnoId)
                                    } catch (e: Exception) {
                                        snackbarHostState.showSnackbar("Iniciando transmisión local de vuelta #${turno.turnoId}")
                                    }
                                    try {
                                        val serviceIntent = Intent(context, TransmisionGpsService::class.java).apply {
                                            putExtra(TransmisionGpsService.EXTRA_TURNO_ID, turno.turnoId)
                                            putExtra(TransmisionGpsService.EXTRA_PLACA, turno.unidad?.placa ?: "")
                                        }
                                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                                            context.startForegroundService(serviceIntent)
                                        } else {
                                            context.startService(serviceIntent)
                                        }
                                    } catch (e: Exception) {}
                                    startingTurnoId = null
                                    onIniciarVueltaClick(turno.turnoId)
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TurnoCard(
    turno: TurnoConductorDto,
    isStarting: Boolean = false,
    onIniciar: () -> Unit
) {
    val enCurso = turno.estado.uppercase() == "EN_CURSO"
    val completado = turno.estado.uppercase() == "COMPLETADO"

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LineBadge(
                        code = turno.ruta?.letra ?: "A",
                        type = "MICRO",
                        colorHex = turno.ruta?.color ?: "#2E7A5C",
                        size = 48.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text("Línea ${turno.ruta?.letra ?: "A"} · ${turno.ruta?.sentido ?: "IDA"}", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text("Placa: ${turno.unidad?.placa ?: "T1A-001"} · Padrón ${turno.unidad?.numeroPadron ?: "01"}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                Surface(
                    color = if (enCurso) Color(0xFFDFF0E7) else MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        if (enCurso) "EN RUTA (GPS)" else turno.estado,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (enCurso) Color(0xFF2E7A5C) else MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Salida programada", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(turno.horaSalidaProgramada ?: "06:00", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Llegada estimada", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(turno.horaLlegadaEstimada ?: "06:55", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                }
            }

            if (!turno.motivoNoPuedeIniciar.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = turno.motivoNoPuedeIniciar,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = onIniciar,
                enabled = (turno.puedeIniciar || enCurso) && !completado && !isStarting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (enCurso) Color(0xFF065F46) else MaterialTheme.colorScheme.primary
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
            ) {
                if (isStarting) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(22.dp))
                } else {
                    Icon(
                        if (enCurso) Icons.Default.MyLocation else Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = Color.White
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        when {
                            completado -> "Vuelta finalizada"
                            enCurso -> "Ver mapa GPS en curso"
                            else -> "Iniciar vuelta y transmitir GPS"
                        },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}
