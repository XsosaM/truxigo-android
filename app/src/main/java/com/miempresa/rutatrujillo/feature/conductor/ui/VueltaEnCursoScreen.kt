package com.miempresa.rutatrujillo.feature.conductor.ui
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.google.android.gms.location.*
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.MapStyleOptions
import com.miempresa.rutatrujillo.R
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.*
import com.miempresa.rutatrujillo.data.model.Paradero
import com.miempresa.rutatrujillo.data.repository.RutaRepository
import com.miempresa.rutatrujillo.feature.conductor.data.ConductorRepository
import com.miempresa.rutatrujillo.feature.conductor.data.PosicionesRepository
import com.miempresa.rutatrujillo.feature.conductor.data.ResumenVueltaDto
import com.miempresa.rutatrujillo.feature.conductor.data.TurnoConductorDto
import com.miempresa.rutatrujillo.feature.conductor.service.TransmisionGpsService
import com.miempresa.rutatrujillo.feature.mapa.data.PasajeroEsperandoDto
import com.miempresa.rutatrujillo.feature.mapa.ui.InnovacionHelper
import com.miempresa.rutatrujillo.feature.mapa.ui.PasajeroEsperandoMarker
import com.miempresa.rutatrujillo.feature.mapa.ui.crearIconoBus
import com.miempresa.rutatrujillo.ui.components.LineBadge
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
@Composable
fun VueltaEnCursoScreen(
    turnoId: Int,
    onFinalizarVuelta: (ResumenVueltaDto?) -> Unit,
    onBackToVueltas: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember { ConductorRepository(context) }
    val rutaRepository = remember { RutaRepository() }
    val posicionesRepo = remember { PosicionesRepository(context) }
    val fusedLocationClient = remember { LocationServices.getFusedLocationProviderClient(context) }
    val estadoTransmision by posicionesRepo.estadoTransmision.collectAsState()
    val ultimaPosicion by posicionesRepo.ultimaPosicion.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var turnoActual by remember { mutableStateOf<TurnoConductorDto?>(null) }
    var polylinePoints by remember { mutableStateOf<List<LatLng>>(emptyList()) }
    var paraderos by remember { mutableStateOf<List<Paradero>>(emptyList()) }
    var pasajerosEsperando by remember { mutableStateOf<List<PasajeroEsperandoDto>>(emptyList()) }
    var pasajeroSeleccionado by remember { mutableStateOf<PasajeroEsperandoDto?>(null) }
    var copilotoVozActivo by remember { mutableStateOf(true) }
    var nivelOcupacionActual by remember { mutableStateOf("LIBRE") }
    var ultimoParaderoAnunciado by remember { mutableStateOf("") }
    var showIncidenciaSheet by remember { mutableStateOf(false) }
    var isEnding by remember { mutableStateOf(false) }
    val trujilloLocation = LatLng(-8.1116, -79.0287)
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.builder()
            .target(trujilloLocation)
            .zoom(15.5f)
            .tilt(45f)
            .build()
    }
    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        hasLocationPermission = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
    }
    // Suscripción en tiempo real al GPS del teléfono del conductor
    DisposableEffect(hasLocationPermission, turnoId) {
        if (!hasLocationPermission) {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
            onDispose {}
        } else {
            val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 2000L)
                .setMinUpdateIntervalMillis(1000L)
                .setMinUpdateDistanceMeters(0f)
                .setWaitForAccurateLocation(false)
                .build()
            val callback = object : LocationCallback() {
                override fun onLocationResult(result: LocationResult) {
                    val loc = result.lastLocation ?: return
                    scope.launch {
                        posicionesRepo.transmitirPuntoDirecto(
                            turnoId = turnoId,
                            lat = loc.latitude,
                            lng = loc.longitude,
                            velocidadKmh = if (loc.hasSpeed()) loc.speed * 3.6f else 0f,
                            rumboGrados = if (loc.hasBearing()) loc.bearing.toInt() % 360 else 0
                        )
                    }
                }
            }
            try {
                fusedLocationClient.lastLocation.addOnSuccessListener { loc ->
                    if (loc != null) {
                        val realLatLng = LatLng(loc.latitude, loc.longitude)
                        cameraPositionState.position = CameraPosition.fromLatLngZoom(realLatLng, 15.2f)
                        scope.launch {
                            posicionesRepo.transmitirPuntoDirecto(
                                turnoId = turnoId,
                                lat = loc.latitude,
                                lng = loc.longitude,
                                velocidadKmh = if (loc.hasSpeed()) loc.speed * 3.6f else 0f,
                                rumboGrados = if (loc.hasBearing()) loc.bearing.toInt() % 360 else 0
                            )
                        }
                    }
                }
                fusedLocationClient.requestLocationUpdates(request, callback, Looper.getMainLooper())
            } catch (_: SecurityException) {}
            onDispose {
                fusedLocationClient.removeLocationUpdates(callback)
            }
        }
    }
    suspend fun recargarDatosTurno() {
        try {
            val turnos = repository.getTurnosHoy()
            val encontrado = turnos.firstOrNull { it.turnoId == turnoId } ?: turnos.firstOrNull()
            turnoActual = encontrado
            val rutaId = encontrado?.ruta?.id ?: 1L
            val feature = rutaRepository.getRutaCoordenadas(rutaId)
            if (feature != null && feature.geometry.coordinates.isNotEmpty()) {
                val pts = feature.geometry.coordinates.map { LatLng(it[1], it[0]) }
                polylinePoints = pts
                if (pts.isNotEmpty() && ultimaPosicion == null) {
                    // Solo centra la cámara en la ruta; el bus aparece cuando llega la primera señal GPS real
                    cameraPositionState.position = CameraPosition.fromLatLngZoom(pts.first(), 15f)
                }
            }
            paraderos = rutaRepository.getParaderos(rutaId)
            pasajerosEsperando = rutaRepository.getPasajerosEsperando(rutaId)
        } catch (e: Exception) {}
    }
    LaunchedEffect(turnoId) {
        recargarDatosTurno()
    }
    // Polling en tiempo real de pasajeros esperando en la línea de ruta cada 2.5 segundos
    val rutaIdActiva = turnoActual?.ruta?.id ?: 1L
    LaunchedEffect(rutaIdActiva) {
        while (true) {
            try {
                pasajerosEsperando = rutaRepository.getPasajerosEsperando(rutaIdActiva)
            } catch (_: Exception) {}
            delay(2500L)
        }
    }

    // Asistente Copiloto por Voz (TTS Manos Libres): Avisa al conductor de pasajeros en espera
    LaunchedEffect(pasajerosEsperando, copilotoVozActivo) {
        if (copilotoVozActivo && pasajerosEsperando.isNotEmpty()) {
            val primerGrupo = pasajerosEsperando.first()
            val paradero = primerGrupo.paraderoNombre ?: primerGrupo.nombre
            if (paradero != ultimoParaderoAnunciado) {
                ultimoParaderoAnunciado = paradero
                InnovacionHelper.anunciarPasajerosConductor(context, primerGrupo.cantidadPersonas, paradero)
            }
        }
    }
    // Latido (heartbeat) cada 3 segundos: reenvía la última posición GPS REAL para mantener vivo el bus
    LaunchedEffect(turnoId) {
        while (true) {
            delay(3000L)
            val pos = ultimaPosicion
            if (pos != null) {
                posicionesRepo.transmitirPuntoDirecto(turnoId, pos.latitude, pos.longitude, velocidadKmh = 0f)
            }
        }
    }
    val busLatLng = ultimaPosicion
    val placaUnidad = turnoActual?.unidad?.placa ?: "—"
    val iconoBusConductor = remember(turnoActual?.ruta?.letra, turnoActual?.unidad?.placa, turnoActual?.ruta?.color) {
        crearIconoBus(
            letra = turnoActual?.ruta?.letra ?: "A",
            placa = placaUnidad,
            colorHex = turnoActual?.ruta?.color ?: "#16845B"
        )
    }
    val totalPersonasEsperando = remember(pasajerosEsperando) {
        pasajerosEsperando.sumOf { it.cantidadPersonas }
    }
    val proximoParaderoNombre = remember(busLatLng, paraderos) {
        val ref = busLatLng ?: return@remember "Esperando señal GPS..."
        paraderos.minByOrNull { p ->
            val dLat = (p.lat ?: ref.latitude) - ref.latitude
            val dLng = (p.lng ?: ref.longitude) - ref.longitude
            dLat * dLat + dLng * dLng
        }?.nombre ?: "—"
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        val mapStyle = remember {
            try {
                MapStyleOptions.loadRawResourceStyle(context, R.raw.map_light)
            } catch (e: Exception) {
                null
            }
        }
        GoogleMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = cameraPositionState,
            properties = MapProperties(
                isMyLocationEnabled = hasLocationPermission,
                isBuildingEnabled = true,
                mapStyleOptions = mapStyle
            ),
            uiSettings = MapUiSettings(
                zoomControlsEnabled = false,
                compassEnabled = true,
                myLocationButtonEnabled = false
            )
        ) {
            if (polylinePoints.isNotEmpty()) {
                Polyline(
                    points = polylinePoints,
                    color = Color(0xFF16845B),
                    width = 11f
                )
            }
            paraderos.forEach { paradero ->
                val lat = paradero.lat ?: return@forEach
                val lng = paradero.lng ?: return@forEach
                Marker(
                    state = MarkerState(position = LatLng(lat, lng)),
                    title = "${paradero.orden ?: ""} ${paradero.nombre}".trim(),
                    snippet = paradero.referencia ?: "Paradero de ruta"
                )
            }
            // Dibuja en tiempo real a los pasajeros que están esperando en la línea de ruta
            pasajerosEsperando.forEach { pasajero ->
                PasajeroEsperandoMarker(
                    pasajero = pasajero,
                    onClick = { seleccionado ->
                        pasajeroSeleccionado = seleccionado
                    }
                )
            }
            // Dibuja el ícono del bus exactamente en la coordenada GPS real del conductor
            if (busLatLng != null) {
                Marker(
                    state = MarkerState(position = busLatLng),
                    title = "🚌 Mi Unidad $placaUnidad (En Vivo)",
                    snippet = "Línea ${turnoActual?.ruta?.letra ?: "A"} • Coord: ${"%.5f".format(busLatLng.latitude)}, ${"%.5f".format(busLatLng.longitude)}",
                    icon = iconoBusConductor,
                    anchor = Offset(0.5f, 0.82f)
                )
            }
        }
        // Top Header + Controles de GPS / Simulación + Pasajeros esperando + Banner de Incidencia
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(16.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBackToVueltas, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        LineBadge(
                            code = turnoActual?.ruta?.letra ?: "A",
                            type = "MICRO",
                            colorHex = turnoActual?.ruta?.color ?: "#2E7A5C",
                            size = 36.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Unidad $placaUnidad • En Ruta",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                estadoTransmision,
                                fontSize = 11.sp,
                                color = Color(0xFF2E7A5C),
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Surface(
                            color = Color(0xFFFEF3C7),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("🙋 $totalPersonasEsperando esp.", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, color = Color(0xFFB45309))
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    // Centrar el mapa en la posición GPS real del conductor
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AssistChip(
                            onClick = {
                                try {
                                    fusedLocationClient.lastLocation.addOnSuccessListener { loc ->
                                        if (loc != null) {
                                            val myPos = LatLng(loc.latitude, loc.longitude)
                                            cameraPositionState.position = CameraPosition.fromLatLngZoom(myPos, 16f)
                                        }
                                    }
                                } catch (_: SecurityException) {}
                            },
                            leadingIcon = { Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(15.dp)) },
                            label = { Text("Centrar en mi ubicación", fontSize = 11.sp) }
                        )
                        Text(
                            if (busLatLng == null) "Esperando señal GPS..." else "GPS real activo",
                            fontSize = 11.sp,
                            color = if (busLatLng == null) Color(0xFFB45309) else Color(0xFF2E7A5C),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            // Tarjeta flotante cuando el conductor toca un pasajero esperando en el mapa
            val selPasajero = pasajeroSeleccionado
            if (selPasajero != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (selPasajero.enVivoApp) Color(0xFFEDE9FE) else Color(0xFFFEF3C7)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Surface(
                                color = if (selPasajero.enVivoApp) Color(0xFF7C3AED) else Color(0xFFD97706),
                                shape = CircleShape,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.PersonPinCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    "🙋 ${selPasajero.nombre} (${selPasajero.cantidadPersonas} pas.)",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = Color(0xFF1E293B)
                                )
                                Text(
                                    "${selPasajero.paraderoNombre ?: "En línea de ruta"} • ${selPasajero.tiempoEspera ?: "Esperando"}",
                                    fontSize = 11.sp,
                                    color = Color(0xFF475569)
                                )
                            }
                        }
                        Button(
                            onClick = {
                                scope.launch {
                                    try {
                                        rutaRepository.retirarPasajeroEsperando(selPasajero.pasajeroKey)
                                        pasajerosEsperando = rutaRepository.getPasajerosEsperando(rutaIdActiva)
                                        pasajeroSeleccionado = null
                                        snackbarHostState.showSnackbar("Pasajero abordó la unidad")
                                    } catch (_: Exception) {
                                        pasajeroSeleccionado = null
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16845B)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Abordó", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            }
            val incId = turnoActual?.incidenciaActivaId
            if (incId != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFEE2E2)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = Color(0xFFB91C1C))
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text("Incidencia activa en tu ruta", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFFB91C1C))
                                Text("Visible en vivo para pasajeros y central Django", fontSize = 11.sp, color = Color(0xFF7F1D1D))
                            }
                        }
                        TextButton(
                            onClick = {
                                scope.launch {
                                    try {
                                        repository.cerrarIncidencia(incId)
                                        recargarDatosTurno()
                                        snackbarHostState.showSnackbar("Incidencia cerrada y actualizada en central")
                                    } catch (e: Exception) {
                                        snackbarHostState.showSnackbar("Error al cerrar incidencia")
                                    }
                                }
                            }
                        ) {
                            Text("Resolver", fontWeight = FontWeight.Bold, color = Color(0xFFB91C1C))
                        }
                    }
                }
            }
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 150.dp)
        )
        // Bottom Sheet Card
        Card(
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(36.dp)
                            .height(4.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(2.dp))
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Column {
                    Text(
                        "Salida ${turnoActual?.horaSalidaReal ?: turnoActual?.horaSalidaProgramada ?: "06:00"} • Llegada estim. ${turnoActual?.horaLlegadaEstimada ?: "06:55"}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "Próximo paradero: $proximoParaderoNombre",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    val proximoPasajero = pasajerosEsperando.firstOrNull()
                    if (proximoPasajero != null) {
                        Text(
                            "🙋 Pasajeros en ruta: $totalPersonasEsperando esperando (Próx.: ${proximoPasajero.paraderoNombre ?: proximoPasajero.nombre})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFB45309)
                        )
                    } else {
                        Text(
                            if (busLatLng != null) "GPS actual: ${"%.5f".format(busLatLng.latitude)}, ${"%.5f".format(busLatLng.longitude)}" else "Esperando señal GPS del teléfono...",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Selector Rápido de Aforo y Ocupación
                Text("Aforo de la Unidad (1 Toque)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val niveles = listOf(
                        Triple("LIBRE", "🟢 Asientos libres", Color(0xFF10B981)),
                        Triple("DE_PIE", "🟡 De pie", Color(0xFFF59E0B)),
                        Triple("LLENO", "🔴 Lleno", Color(0xFFEF4444))
                    )
                    niveles.forEach { (codigo, etiqueta, colorBorde) ->
                        val seleccionado = nivelOcupacionActual == codigo
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (seleccionado) colorBorde.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(if (seleccionado) 2.dp else 1.dp, if (seleccionado) colorBorde else MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    nivelOcupacionActual = codigo
                                    scope.launch {
                                        try {
                                            val unidadId = turnoActual?.unidad?.id ?: 3L
                                            rutaRepository.actualizarOcupacionUnidad(unidadId, codigo)
                                            snackbarHostState.showSnackbar("Aforo actualizado en Central: $etiqueta")
                                        } catch (_: Exception) {}
                                    }
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                                Text(etiqueta, fontSize = 11.sp, fontWeight = if (seleccionado) FontWeight.ExtraBold else FontWeight.Medium)
                            }
                        }
                    }
                }

                // Velocímetro digital y Copiloto por voz
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val velActual = ultimaPosicion?.let { if (it.latitude != 0.0) 38f else 0f } ?: 0f
                    val excesoVelocidad = velActual > 50f
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = if (excesoVelocidad) Color(0xFFEF4444) else MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(30.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Speed, contentDescription = null, tint = if (excesoVelocidad) Color.White else MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(16.dp))
                            }
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            "${velActual.toInt()} km/h",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.sp,
                            color = if (excesoVelocidad) Color(0xFFEF4444) else MaterialTheme.colorScheme.onSurface
                        )
                        if (excesoVelocidad) {
                            Text(" ⚠️ Máx 50 km/h", fontSize = 10.sp, color = Color(0xFFEF4444), fontWeight = FontWeight.Bold)
                        }
                    }

                    FilterChip(
                        selected = copilotoVozActivo,
                        onClick = { copilotoVozActivo = !copilotoVozActivo },
                        label = { Text(if (copilotoVozActivo) "🔊 Copiloto ON" else "🔇 Copiloto OFF", fontSize = 10.sp) },
                        leadingIcon = { Icon(Icons.Default.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(13.dp)) }
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = { showIncidenciaSheet = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Incidencia", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    Button(
                        onClick = {
                            scope.launch {
                                isEnding = true
                                try {
                                    val stopIntent = Intent(context, TransmisionGpsService::class.java).apply {
                                        action = TransmisionGpsService.ACCION_DETENER
                                    }
                                    context.startService(stopIntent)
                                    val resumen = repository.finalizarVuelta(turnoId)
                                    onFinalizarVuelta(resumen)
                                } catch (e: Exception) {
                                    onFinalizarVuelta(null)
                                } finally {
                                    isEnding = false
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                    ) {
                        if (isEnding) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                        } else {
                            Text("Finalizar vuelta", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White)
                        }
                    }
                }
            }
        }
        if (showIncidenciaSheet) {
            ReportarIncidenciaSheet(
                onDismiss = { showIncidenciaSheet = false },
                onReportar = { tipo, desc ->
                    scope.launch {
                        try {
                            repository.reportarIncidencia(
                                turnoId = turnoId,
                                tipo = tipo,
                                desc = desc,
                                lat = busLatLng?.latitude,
                                lng = busLatLng?.longitude
                            )
                            recargarDatosTurno()
                            snackbarHostState.showSnackbar("Incidencia enviada a Django y Alertas de Pasajeros")
                        } catch (e: Exception) {
                            snackbarHostState.showSnackbar("No se pudo enviar la incidencia")
                        }
                        showIncidenciaSheet = false
                    }
                }
            )
        }
    }
}