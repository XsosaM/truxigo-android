package com.miempresa.rutatrujillo.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MapStyleOptions
import com.google.maps.android.compose.*
import com.miempresa.rutatrujillo.R
import com.miempresa.rutatrujillo.data.model.Paradero
import com.miempresa.rutatrujillo.data.repository.AuthRepository
import com.miempresa.rutatrujillo.data.repository.RutaRepository
import com.miempresa.rutatrujillo.feature.mapa.data.ParaderoSeguridadDto
import com.miempresa.rutatrujillo.feature.mapa.data.ParaderoSeguridadRequest
import com.miempresa.rutatrujillo.feature.mapa.data.PasajeroEsperandoDto
import com.miempresa.rutatrujillo.feature.mapa.data.PasajeroEsperandoRequest
import com.miempresa.rutatrujillo.feature.mapa.data.UnidadPosicionDto
import com.miempresa.rutatrujillo.feature.mapa.ui.BusMarker
import com.miempresa.rutatrujillo.feature.mapa.ui.InnovacionHelper
import com.miempresa.rutatrujillo.feature.mapa.ui.PasajeroEsperandoMarker
import com.miempresa.rutatrujillo.feature.mapa.ui.calcularPosicionPasajeroSinSolape
import com.miempresa.rutatrujillo.ui.components.LineBadge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveTrackingScreen(
    initialRouteId: Long = 1L,
    onFinish: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember { RutaRepository() }
    val fusedLocationClient = remember { LocationServices.getFusedLocationProviderClient(context) }

    val trujilloLocation = LatLng(-8.1116, -79.0287)
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.builder()
            .target(trujilloLocation)
            .zoom(15.5f)
            .tilt(45f)
            .build()
    }

    var unidadesEnVivo by remember { mutableStateOf<List<UnidadPosicionDto>>(emptyList()) }
    var pasajerosEnRuta by remember { mutableStateOf<List<PasajeroEsperandoDto>>(emptyList()) }
    var paraderosSeguros by remember { mutableStateOf<List<ParaderoSeguridadDto>>(emptyList()) }
    var selectedUnidadId by remember { mutableStateOf<Long?>(null) }
    var polylinePoints by remember { mutableStateOf<List<LatLng>>(emptyList()) }
    var paraderos by remember { mutableStateOf<List<Paradero>>(emptyList()) }
    var mapType by remember { mutableStateOf(MapType.NORMAL) }
    var followBus by remember { mutableStateOf(true) }
    var esperandoEnRuta by remember { mutableStateOf(true) }
    var miUbicacionEspera by remember { mutableStateOf<LatLng?>(null) }

    // Nuevas funciones gratuitas de alto impacto
    var modoAhorroDatos by remember { mutableStateOf(AuthRepository.isDataSaverEnabled(context)) }
    var alertaVozBolsillo by remember { mutableStateOf(AuthRepository.isVoiceAlertEnabled(context)) }
    var ultimoEtaAnunciado by remember { mutableStateOf<Int?>(null) }
    var ocupacionSeleccionada by remember { mutableStateOf("LIBRE") }
    var showParaderoSeguroDialog by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }

    val unidadActiva = remember(unidadesEnVivo, selectedUnidadId, initialRouteId) {
        unidadesEnVivo.firstOrNull { it.unidadId == selectedUnidadId }
            ?: unidadesEnVivo.firstOrNull { it.rutaId == initialRouteId }
            ?: unidadesEnVivo.firstOrNull()
    }

    LaunchedEffect(unidadActiva?.ocupacion) {
        unidadActiva?.ocupacion?.let { ocupacionSeleccionada = it.uppercase() }
    }

    val rutaIdActiva = initialRouteId
    LaunchedEffect(rutaIdActiva) {
        InnovacionHelper.inicializarVoz(context)
        try {
            // Usa caché local automática para Modo Ahorro de Datos
            val feature = repository.getRutaCoordenadas(rutaIdActiva, forceRefresh = false)
            if (feature != null && feature.geometry.coordinates.isNotEmpty()) {
                polylinePoints = feature.geometry.coordinates.map { LatLng(it[1], it[0]) }
            }
            paraderos = repository.getParaderos(rutaIdActiva, forceRefresh = false)
            paraderosSeguros = repository.getParaderosSeguros(forceRefresh = false)
        } catch (_: Exception) {}
    }

    var ubicacionManual by remember { mutableStateOf(false) }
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

    DisposableEffect(hasLocationPermission, modoAhorroDatos) {
        if (!hasLocationPermission) {
            permissionLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
            onDispose {}
        } else {
            val interval = if (modoAhorroDatos) 8000L else 3000L
            val priority = if (modoAhorroDatos) Priority.PRIORITY_BALANCED_POWER_ACCURACY else Priority.PRIORITY_HIGH_ACCURACY
            val request = LocationRequest.Builder(priority, interval)
                .setMinUpdateIntervalMillis(interval / 2)
                .build()
            val callback = object : LocationCallback() {
                override fun onLocationResult(result: LocationResult) {
                    val loc = result.lastLocation ?: return
                    if (!ubicacionManual) {
                        miUbicacionEspera = LatLng(loc.latitude, loc.longitude)
                    }
                }
            }
            try {
                fusedLocationClient.lastLocation.addOnSuccessListener { loc ->
                    if (loc != null && !ubicacionManual) {
                        miUbicacionEspera = LatLng(loc.latitude, loc.longitude)
                    }
                }
                fusedLocationClient.requestLocationUpdates(request, callback, Looper.getMainLooper())
            } catch (_: SecurityException) {}
            onDispose { fusedLocationClient.removeLocationUpdates(callback) }
        }
    }

    val uniquePassengerKey = remember { AuthRepository.getUniquePassengerKey(context) }
    val nombrePasajero = remember { AuthRepository.getPassengerDisplayName(context) }

    DisposableEffect(uniquePassengerKey) {
        onDispose {
            InnovacionHelper.cancelarNotificacionPantallaBloqueo(context)
            kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
                try {
                    repository.retirarPasajeroEsperando(uniquePassengerKey)
                } catch (_: Exception) {}
            }
        }
    }

    val latestWaitPos by rememberUpdatedState(miUbicacionEspera)

    // Polling adaptativo (Modo Normal: 2s / Modo Ahorro de Datos: 6s) sin reiniciarse por cada cambio de GPS
    LaunchedEffect(rutaIdActiva, esperandoEnRuta, modoAhorroDatos, alertaVozBolsillo) {
        val letraRuta = if (rutaIdActiva == 2L || rutaIdActiva == 4L) "C" else "A"
        while (true) {
            try {
                val waitPos = latestWaitPos
                if (esperandoEnRuta && waitPos != null) {
                    repository.registrarPasajeroEsperando(
                        PasajeroEsperandoRequest(
                            pasajeroKey = uniquePassengerKey,
                            nombre = "Pasajero esperando",
                            rutaId = rutaIdActiva,
                            letra = unidadActiva?.letra ?: letraRuta,
                            lat = waitPos.latitude,
                            lng = waitPos.longitude,
                            cantidadPersonas = 1,
                            paraderoCercano = ""
                        )
                    )
                }
                val posiciones = repository.getPosicionesUnidades(rutaIdActiva)
                unidadesEnVivo = posiciones
                val activa = posiciones.firstOrNull { it.unidadId == selectedUnidadId } ?: posiciones.firstOrNull()

                // Actualizar Notificación en Pantalla de Bloqueo solo si hay una unidad real activa
                if (activa != null) {
                    InnovacionHelper.actualizarNotificacionPantallaBloqueo(context, activa, modoAhorroDatos)
                    val etaActual = activa.etaMin
                    if (alertaVozBolsillo && etaActual != null && etaActual <= 3 && ultimoEtaAnunciado != etaActual) {
                        ultimoEtaAnunciado = etaActual
                        InnovacionHelper.anunciarProximidadBus(context, activa)
                    }
                } else {
                    InnovacionHelper.cancelarNotificacionPantallaBloqueo(context)
                }

                if (activa != null && followBus) {
                    cameraPositionState.position = CameraPosition.fromLatLngZoom(
                        LatLng(activa.lat, activa.lng),
                        cameraPositionState.position.zoom.coerceAtLeast(14.5f)
                    )
                }
            } catch (_: Exception) {}
            delay(if (modoAhorroDatos) 6000L else 2000L)
        }
    }

    val observedTheme by AuthRepository.themeModeFlow.collectAsState()
    val isDarkMap = (observedTheme ?: AuthRepository.getThemeMode(context)) != 1

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val mapStyle = remember(isDarkMap) {
            try {
                MapStyleOptions.loadRawResourceStyle(
                    context,
                    if (isDarkMap) R.raw.map_dark else R.raw.map_light
                )
            } catch (e: Exception) {
                null
            }
        }
        val mapTopPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 88.dp
        GoogleMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = cameraPositionState,
            contentPadding = PaddingValues(top = mapTopPadding, bottom = 200.dp),
            properties = MapProperties(
                mapType = mapType,
                isBuildingEnabled = !modoAhorroDatos,
                mapStyleOptions = mapStyle
            ),
            uiSettings = MapUiSettings(zoomControlsEnabled = false, compassEnabled = true),
            onMapClick = { latLng ->
                miUbicacionEspera = latLng
                ubicacionManual = true
                esperandoEnRuta = true
                followBus = false
                scope.launch {
                    snackbarHostState.showSnackbar("Tu punto de espera se actualizó para el conductor")
                }
            }
        ) {
            if (polylinePoints.isNotEmpty()) {
                Polyline(
                    points = polylinePoints,
                    color = Color(0xFF16845B),
                    width = 9f
                )
            }

            paraderos.forEach { paradero ->
                val lat = paradero.lat ?: return@forEach
                val lng = paradero.lng ?: return@forEach
                Marker(
                    state = MarkerState(position = LatLng(lat, lng)),
                    title = paradero.nombre,
                    snippet = paradero.referencia ?: "Paradero"
                )
            }

            // Mapa Colaborativo de Paraderos Seguros e Iluminados
            paraderosSeguros.forEach { seguro ->
                Marker(
                    state = MarkerState(position = LatLng(seguro.lat, seguro.lng)),
                    title = "🛡️ Paradero Seguro: ${seguro.nombre} (★ ${seguro.calificacion})",
                    snippet = "${if (seguro.iluminado) "💡 Iluminado" else "⚠️ Poca luz"} • ${if (seguro.serenazgo) "👮 Serenazgo" else "🏪 Comercios"}",
                    icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN)
                )
            }

            // Privacidad y rendimiento: mostrar únicamente el propio punto de espera del pasajero (nunca a otros usuarios)
            val miPunto = miUbicacionEspera
            if (esperandoEnRuta && miPunto != null) {
                key(uniquePassengerKey) {
                    PasajeroEsperandoMarker(
                        pasajero = PasajeroEsperandoDto(
                            id = 0L,
                            pasajeroKey = uniquePassengerKey,
                            nombre = "Tu punto de espera",
                            rutaId = rutaIdActiva,
                            letra = unidadActiva?.letra ?: "A",
                            sentido = unidadActiva?.sentido ?: "IDA",
                            lat = miPunto.latitude,
                            lng = miPunto.longitude,
                            cantidadPersonas = 1,
                            paraderoNombre = "Visible para el conductor de tu ruta",
                            tiempoEspera = "Esperando bus",
                            enVivoApp = true
                        ),
                        titleOverride = "Tu punto de espera"
                    )
                }
            }

            unidadesEnVivo.forEach { unidad ->
                BusMarker(
                    unidad = unidad,
                    onClick = { seleccionada ->
                        selectedUnidadId = seleccionada.unidadId
                        followBus = true
                    }
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            IconButton(
                                onClick = onFinish,
                                modifier = Modifier
                                    .background(MaterialTheme.colorScheme.surfaceContainer, CircleShape)
                                    .size(34.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Atrás", tint = MaterialTheme.colorScheme.onSurface)
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            LineBadge(
                                code = unidadActiva?.letra ?: "A",
                                type = "MICRO",
                                colorHex = unidadActiva?.color ?: "#2E7A5C",
                                size = 34.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Seguimiento GPS en vivo",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (modoAhorroDatos) "⚡ Modo Ahorro (-85% megas) • Pantalla bloqueo activa" else "🔒 Visible en pantalla de bloqueo",
                                    fontSize = 10.sp,
                                    color = Color(0xFF2E7A5C),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        // Switch rápido Modo Ahorro de Datos
                        Surface(
                            color = if (modoAhorroDatos) Color(0xFFFEF3C7) else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.clickable {
                                modoAhorroDatos = !modoAhorroDatos
                                AuthRepository.setDataSaverEnabled(context, modoAhorroDatos)
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        if (modoAhorroDatos) "⚡ Modo Ahorro de Datos activado (rutas en caché local)" else "Modo tiempo real de alta frecuencia activado"
                                    )
                                }
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.DataSaverOn,
                                    contentDescription = "Ahorro de datos",
                                    tint = if (modoAhorroDatos) Color(0xFFD97706) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    if (modoAhorroDatos) "Ahorro ON" else "Ahorro",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (modoAhorroDatos) Color(0xFFB45309) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Alerta Acústica en Bolsillo (Modo Antirrobo)
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isDarkMap) Color(0xFF13241F) else Color(0xFFDFF0E7)
                    ),
                    border = BorderStroke(1.dp, if (isDarkMap) Color(0xFF1F4D3D) else Color(0xFFA7F3D0)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = Color(0xFF2E7A5C),
                            shape = CircleShape,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (unidadActiva != null) {
                                    "Próx.: ${unidadActiva.proximoParadero ?: "En ruta"} (~${unidadActiva.etaMin ?: 1} min)"
                                } else {
                                    "Sin unidades transmitiendo GPS en esta ruta"
                                },
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isDarkMap) Color(0xFF6EE7B7) else Color(0xFF166534)
                            )
                            Text(
                                text = if (alertaVozBolsillo) "🔊 Alerta por Voz en Bolsillo ACTIVA (Antirrobo)" else "🔇 Toca el parlante para activar aviso por voz",
                                fontSize = 11.sp,
                                color = if (isDarkMap) Color(0xFFA7F3D0) else Color(0xFF166534),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        IconButton(
                            onClick = {
                                alertaVozBolsillo = !alertaVozBolsillo
                                AuthRepository.setVoiceAlertEnabled(context, alertaVozBolsillo)
                                if (alertaVozBolsillo) {
                                    InnovacionHelper.anunciarProximidadBus(context, unidadActiva, forzar = true)
                                    scope.launch {
                                        snackbarHostState.showSnackbar("🔊 Alerta Acústica activada: puedes guardar tu celular en el bolsillo")
                                    }
                                } else {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Alerta por voz silenciada")
                                    }
                                }
                            }
                        ) {
                            Icon(
                                if (alertaVozBolsillo) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                                contentDescription = "Alerta por voz",
                                tint = if (isDarkMap) Color(0xFF6EE7B7) else Color(0xFF2E7A5C)
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.CenterEnd
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FloatingActionButton(
                        onClick = {
                            followBus = true
                            unidadActiva?.let {
                                cameraPositionState.position = CameraPosition.fromLatLngZoom(LatLng(it.lat, it.lng), 15.5f)
                            }
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(Icons.Default.DirectionsBus, contentDescription = "Centrar en unidad")
                    }
                    FloatingActionButton(
                        onClick = { showParaderoSeguroDialog = true },
                        containerColor = Color(0xFF059669),
                        contentColor = Color.White,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(Icons.Default.Shield, contentDescription = "Paraderos Seguros")
                    }
                    FloatingActionButton(
                        onClick = {
                            mapType = if (mapType == MapType.NORMAL) MapType.SATELLITE else MapType.NORMAL
                        },
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(Icons.Default.Layers, contentDescription = "Capas")
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 145.dp)
        )

        // Panel Inferior Deslizable con el dedo (Swipe Down / Up)
        val densityLive = LocalDensity.current
        val peekLivePx = with(densityLive) { 78.dp.toPx() }
        var liveSheetHeightPx by remember { mutableIntStateOf(0) }
        var isLiveSheetCollapsed by remember { mutableStateOf(false) }
        var liveDragDeltaPx by remember { mutableFloatStateOf(0f) }
        var isDraggingLiveSheet by remember { mutableStateOf(false) }

        val maxLiveCollapsePx = (liveSheetHeightPx - peekLivePx).coerceAtLeast(0f)
        val baseLiveOffsetPx = if (isLiveSheetCollapsed) maxLiveCollapsePx else 0f
        val currentLiveOffsetPx = (baseLiveOffsetPx + liveDragDeltaPx).coerceIn(0f, maxLiveCollapsePx.coerceAtLeast(1f))
        val animatedLiveOffsetPx by animateFloatAsState(
            targetValue = if (isDraggingLiveSheet) currentLiveOffsetPx else baseLiveOffsetPx,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "liveTrackingBottomSheetOffset"
        )

        Card(
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .offset { IntOffset(0, animatedLiveOffsetPx.roundToInt()) }
                .onSizeChanged { size ->
                    if (size.height > 0) liveSheetHeightPx = size.height
                }
                .pointerInput(maxLiveCollapsePx) {
                    detectVerticalDragGestures(
                        onDragStart = {
                            isDraggingLiveSheet = true
                            liveDragDeltaPx = 0f
                        },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            liveDragDeltaPx += dragAmount
                        },
                        onDragEnd = {
                            val threshold = (maxLiveCollapsePx * 0.2f).coerceAtLeast(36f)
                            isLiveSheetCollapsed = when {
                                !isLiveSheetCollapsed && liveDragDeltaPx > threshold -> true
                                isLiveSheetCollapsed && liveDragDeltaPx < -threshold -> false
                                else -> (baseLiveOffsetPx + liveDragDeltaPx) > (maxLiveCollapsePx * 0.5f)
                            }
                            liveDragDeltaPx = 0f
                            isDraggingLiveSheet = false
                        },
                        onDragCancel = {
                            liveDragDeltaPx = 0f
                            isDraggingLiveSheet = false
                        }
                    )
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp)
            ) {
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

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        LineBadge(
                            code = unidadActiva?.letra ?: "A",
                            type = "MICRO",
                            colorHex = unidadActiva?.color ?: "#2E7A5C",
                            size = 42.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = if (unidadActiva != null) {
                                    "Unidad ${unidadActiva.placa ?: "En ruta"} (Padrón ${unidadActiva.numeroPadron ?: "-"})"
                                } else {
                                    "Ninguna unidad activa en este momento"
                                },
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (unidadActiva != null) {
                                    "Conductor: ${unidadActiva.conductorNombre ?: "En servicio"}"
                                } else {
                                    "Esperando que un conductor inicie turno"
                                },
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (unidadActiva != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    "${unidadActiva.etaMin ?: 1} min",
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontSize = 14.sp
                                )
                                Text(
                                    "${unidadActiva.velocidadKmh?.toInt() ?: 0} km/h",
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Indicador Comunitario de Ocupación ("¿Viene lleno o con asiento?")
                Text(
                    "Indicador comunitario de ocupación (toca para reportar):",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(5.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        Triple("LIBRE", "🟢 Libre", Color(0xFFDCFCE7)),
                        Triple("DE_PIE", "🟡 De pie", Color(0xFFFEF3C7)),
                        Triple("LLENO", "🔴 Lleno", Color(0xFFFEE2E2))
                    ).forEach { (codigo, etiqueta, bgColor) ->
                        val activo = ocupacionSeleccionada == codigo
                        Surface(
                            color = if (activo) bgColor else MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (activo) Color(0xFF16845B) else MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    ocupacionSeleccionada = codigo
                                    scope.launch {
                                        try {
                                            repository.actualizarOcupacionUnidad(unidadActiva?.unidadId ?: 3L, codigo)
                                            snackbarHostState.showSnackbar("Ocupación actualizada: $etiqueta")
                                        } catch (_: Exception) {
                                            snackbarHostState.showSnackbar("Ocupación marcada localmente: $etiqueta")
                                        }
                                    }
                                }
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    etiqueta,
                                    fontSize = 11.sp,
                                    fontWeight = if (activo) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = if (activo) Color(0xFF0F172A) else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Acciones Gratuitas: Viaje Seguro Web + Bot WhatsApp + Paraderos Seguros
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AssistChip(
                        onClick = {
                            InnovacionHelper.compartirViajeSeguro(context, unidadActiva, nombrePasajero)
                        },
                        leadingIcon = { Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(15.dp)) },
                        label = { Text("🛡️ Compartir Viaje Seguro", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    )
                    AssistChip(
                        onClick = {
                            val pos = miUbicacionEspera ?: trujilloLocation
                            InnovacionHelper.consultarBotWhatsApp(context, pos.latitude, pos.longitude, unidadActiva)
                        },
                        leadingIcon = { Icon(Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(15.dp), tint = Color(0xFF16845B)) },
                        label = { Text("💬 Bot WhatsApp", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    )
                    AssistChip(
                        onClick = { showParaderoSeguroDialog = true },
                        leadingIcon = { Icon(Icons.Default.Lightbulb, contentDescription = null, modifier = Modifier.size(15.dp), tint = Color(0xFFD97706)) },
                        label = { Text("💡 Paraderos Seguros", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            esperandoEnRuta = !esperandoEnRuta
                            scope.launch {
                                if (!esperandoEnRuta) {
                                    try { repository.retirarPasajeroEsperando(uniquePassengerKey) } catch (_: Exception) {}
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (esperandoEnRuta) Color(0xFF7C3AED) else MaterialTheme.colorScheme.primaryContainer,
                            contentColor = if (esperandoEnRuta) Color.White else MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                    ) {
                        Icon(Icons.Default.PanTool, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            if (esperandoEnRuta) "Esperando bus" else "Avisar espera",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            InnovacionHelper.cancelarNotificacionPantallaBloqueo(context)
                            scope.launch {
                                try { repository.retirarPasajeroEsperando(uniquePassengerKey) } catch (_: Exception) {}
                                onFinish()
                            }
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Salir", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }

    // Modal Colaborativo de Paraderos Seguros e Iluminados
    if (showParaderoSeguroDialog) {
        AlertDialog(
            onDismissRequest = { showParaderoSeguroDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Shield, contentDescription = null, tint = Color(0xFF059669))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Paraderos Seguros e Iluminados", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Recomendación colaborativa de iluminación LED, Serenazgo y comercios abiertos en Trujillo:",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    paraderosSeguros.forEach { s ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("🛡️ ${s.nombre}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text("★ ${s.calificacion}", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, color = Color(0xFFD97706))
                                }
                                Text(
                                    "${if (s.iluminado) "💡 Iluminado" else "⚠️ Poca luz"} • ${if (s.serenazgo) "👮 Serenazgo" else "🏪 Comercios"}",
                                    fontSize = 11.sp,
                                    color = Color(0xFF059669),
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(s.recomendacion, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val stopName = unidadActiva?.proximoParadero ?: paraderos.firstOrNull()?.nombre ?: "Óvalo Mansiche"
                        val matchedStopId = paraderosSeguros.firstOrNull {
                            it.nombre.equals(stopName, ignoreCase = true)
                        }?.paraderoId ?: paraderos.firstOrNull {
                            it.nombre.equals(stopName, ignoreCase = true)
                        }?.id ?: 1L
                        scope.launch {
                            try {
                                repository.calificarParaderoSeguro(
                                    ParaderoSeguridadRequest(
                                        paraderoId = matchedStopId,
                                        nombre = stopName,
                                        iluminado = true,
                                        serenazgo = true,
                                        comerciosCerca = true,
                                        calificacion = 5
                                    )
                                )
                                paraderosSeguros = repository.getParaderosSeguros(forceRefresh = true)
                            } catch (_: Exception) {}
                            snackbarHostState.showSnackbar("¡Gracias! Reportaste '$stopName' como Paradero Iluminado y Seguro")
                            showParaderoSeguroDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669))
                ) {
                    Text("💡 Confirmar Paradero Iluminado", fontSize = 12.sp)
                }
            },
            dismissButton = {
                TextButton(onClick = { showParaderoSeguroDialog = false }) {
                    Text("Cerrar")
                }
            }
        )
    }
}
