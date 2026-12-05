package com.miempresa.rutatrujillo.ui.screens


import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import androidx.core.content.ContextCompat
import com.google.android.gms.location.*
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MapStyleOptions
import com.google.maps.android.compose.*
import com.miempresa.rutatrujillo.R
import com.miempresa.rutatrujillo.data.model.Ruta
import com.miempresa.rutatrujillo.data.repository.AuthRepository
import com.miempresa.rutatrujillo.data.repository.RutaRepository
import com.miempresa.rutatrujillo.feature.mapa.data.ColaborativoBusRequest
import com.miempresa.rutatrujillo.feature.mapa.data.UnidadPosicionDto
import com.miempresa.rutatrujillo.ui.theme.TruxiGradientBrush
import com.miempresa.rutatrujillo.feature.mapa.ui.BusMarker
import com.miempresa.rutatrujillo.feature.mapa.ui.InnovacionHelper
import com.miempresa.rutatrujillo.feature.mapa.data.ParaderoSeguridadDto
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.miempresa.rutatrujillo.feature.mapa.data.PasajeroEsperandoDto
import com.miempresa.rutatrujillo.feature.mapa.data.PasajeroEsperandoRequest
import com.miempresa.rutatrujillo.feature.mapa.ui.PasajeroEsperandoMarker
import com.miempresa.rutatrujillo.feature.mapa.ui.calcularPosicionPasajeroSinSolape
import kotlinx.coroutines.Dispatchers


import kotlinx.coroutines.delay
import com.miempresa.rutatrujillo.ui.components.LineBadge
import kotlinx.coroutines.launch


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onNavigateToSearch: () -> Unit,
    onNavigateToLines: () -> Unit = {},
    onSelectLineDetail: () -> Unit = {},
    onSelectRouteById: (Long) -> Unit = { onSelectLineDetail() },
    onGpsDisabled: () -> Unit = {},
    onProfileClick: () -> Unit = {},
    onLogoutClick: () -> Unit = {},
    onNavigateToConductorMode: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val fusedLocationClient = remember { LocationServices.getFusedLocationProviderClient(context) }


    // Theme & User Session (Predeterminado: Concepto 2 OLED Carbon = 2)
    val isSystemDark = isSystemInDarkTheme()
    val observedTheme by AuthRepository.themeModeFlow.collectAsState()
    var themeMode by remember(observedTheme) {
        mutableIntStateOf(observedTheme ?: AuthRepository.getThemeMode(context))
    }
    val isDarkTheme = when (themeMode) {
        1 -> false
        2 -> true
        else -> isSystemDark
    }
    val userData = remember { AuthRepository.getUserData(context) }


    var showLogoutDialog by remember { mutableStateOf(false) }
    var showTermsSheet by remember { mutableStateOf(false) }
    var showTipsSheet by remember { mutableStateOf(false) }
    var showOnBoardSheet by remember { mutableStateOf(false) }

    // Modo A Bordo (Crowdsourcing estilo Waze/Moovit — 100% independiente sin depender de la app de conductor)
    var isOnBoardMode by remember { mutableStateOf(false) }
    var onBoardRutaId by remember { mutableStateOf(1L) }
    var onBoardLetra by remember { mutableStateOf("A") }
    var onBoardSentido by remember { mutableStateOf("IDA") }
    var onBoardOcupacion by remember { mutableStateOf("LIBRE") }
    var passengerSpeedKmh by remember { mutableStateOf(0f) }
    var passengerBearing by remember { mutableStateOf(0) }
    var rutasDisponibles by remember { mutableStateOf<List<Ruta>>(emptyList()) }


    val trujilloDefault = LatLng(-8.1116, -79.0287)
    var passengerLocation by remember { mutableStateOf(trujilloDefault) }
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.builder()
            .target(passengerLocation)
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
    ) { permissions ->
        hasLocationPermission = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
    }


    DisposableEffect(hasLocationPermission) {
        if (hasLocationPermission) {
            val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 3000L)
                .setMinUpdateIntervalMillis(1000L)
                .build()


            val locationCallback = object : LocationCallback() {
                override fun onLocationResult(locationResult: LocationResult) {
                    for (location in locationResult.locations) {
                        passengerLocation = LatLng(location.latitude, location.longitude)
                        passengerSpeedKmh = if (location.hasSpeed()) location.speed * 3.6f else 0f
                        passengerBearing = if (location.hasBearing()) location.bearing.toInt() % 360 else 0
                    }
                }
            }


            try {
                fusedLocationClient.requestLocationUpdates(locationRequest, locationCallback, Looper.getMainLooper())
                fusedLocationClient.lastLocation.addOnSuccessListener { location ->
                    if (location != null) {
                        val userLatLng = LatLng(location.latitude, location.longitude)
                        passengerLocation = userLatLng
                        cameraPositionState.position = CameraPosition.fromLatLngZoom(userLatLng, 16f)
                    }
                }
            } catch (e: SecurityException) {
                onGpsDisabled()
            }


            onDispose {
                fusedLocationClient.removeLocationUpdates(locationCallback)
            }
        } else {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
            onDispose {}
        }
    }


    var mapType by remember { mutableStateOf(MapType.NORMAL) }
    val isMapMoving = cameraPositionState.isMoving
    val rutaRepository = remember { RutaRepository() }
    val uniquePassengerKey = remember { AuthRepository.getUniquePassengerKey(context) }
    val displayName = remember { AuthRepository.getPassengerDisplayName(context) }
    var unidadesEnVivo by remember { mutableStateOf<List<UnidadPosicionDto>>(emptyList()) }
    var pasajerosEnVivo by remember { mutableStateOf<List<PasajeroEsperandoDto>>(emptyList()) }
    var paraderosSeguros by remember { mutableStateOf<List<ParaderoSeguridadDto>>(emptyList()) }
    var modoAhorroDatos by remember { mutableStateOf(AuthRepository.isDataSaverEnabled(context)) }
    LaunchedEffect(Unit) {
        try { paraderosSeguros = rutaRepository.getParaderosSeguros() } catch (_: Exception) {}
        try { rutasDisponibles = rutaRepository.getRutas() } catch (_: Exception) {}
    }


    // Retirar bus colaborativo si el usuario sale de Home (usa CoroutineScope independiente porque rememberCoroutineScope ya está cancelado en onDispose)
    DisposableEffect(uniquePassengerKey) {
        onDispose {
            kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
                try {
                    rutaRepository.retirarBusColaborativo(uniquePassengerKey)
                } catch (_: Exception) {}
            }
        }
    }

    val latestPassengerLocation by rememberUpdatedState(passengerLocation)
    val latestSpeedKmh by rememberUpdatedState(passengerSpeedKmh)
    val latestBearing by rememberUpdatedState(passengerBearing)

    // Transmitir Modo A Bordo solo si está activo y pollear buses en vivo (sin registrar pasajeros fantasma en Ruta 1)
    LaunchedEffect(hasLocationPermission, isOnBoardMode, onBoardRutaId, onBoardLetra, onBoardSentido, onBoardOcupacion) {
        while (true) {
            try {
                val locActual = latestPassengerLocation
                if (isOnBoardMode && hasLocationPermission && locActual != trujilloDefault) {
                    val rutaIdReal = rutasDisponibles.firstOrNull {
                        it.letra.equals(onBoardLetra, ignoreCase = true) &&
                            it.sentido.equals(onBoardSentido, ignoreCase = true)
                    }?.id ?: onBoardRutaId
                    rutaRepository.registrarBusColaborativo(
                        ColaborativoBusRequest(
                            sessionKey = uniquePassengerKey,
                            rutaId = rutaIdReal,
                            letra = onBoardLetra,
                            sentido = onBoardSentido,
                            color = "#A855F7",
                            lat = locActual.latitude,
                            lng = locActual.longitude,
                            velocidadKmh = latestSpeedKmh,
                            rumboGrados = latestBearing,
                            ocupacion = onBoardOcupacion
                        )
                    )
                }
                unidadesEnVivo = rutaRepository.getPosicionesUnidades(null)
            } catch (_: Exception) {}
            delay(2500L)
        }
    }


    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = drawerState.isOpen,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MaterialTheme.colorScheme.surface,
                modifier = Modifier.width(320.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp)
                ) {
                    // Logo TruxiGo transparente en el Drawer (sin caja blanca)
                    Image(
                        painter = painterResource(id = R.drawable.logo_truxigo),
                        contentDescription = "TruxiGo",
                        modifier = Modifier
                            .padding(vertical = 4.dp)
                            .height(32.dp),
                        contentScale = ContentScale.Fit
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    // 1. Header (Avatar + User Info + Chevron)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                scope.launch { drawerState.close() }
                                onProfileClick()
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = CircleShape,
                            modifier = Modifier.size(56.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = (userData["name"]?.take(1) ?: "R") + (userData["lastname"]?.take(1) ?: "P"),
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }


                        Spacer(modifier = Modifier.width(12.dp))


                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${userData["name"]} ${userData["lastname"]}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = userData["contact"] ?: "pasajero@truxigo.pe",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }


                        Icon(Icons.Default.ChevronRight, contentDescription = "Ver perfil", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }


                    Spacer(modifier = Modifier.height(20.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(16.dp))


                    // 2. Mis lugares
                    Text("Mis lugares", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(8.dp))
                    DrawerRowItem(icon = Icons.Default.Home, title = "Casa", subtitle = "Agregar dirección") { onNavigateToSearch() }
                    DrawerRowItem(icon = Icons.Default.Work, title = "Trabajo", subtitle = "Agregar dirección") { onNavigateToSearch() }


                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(16.dp))


                    // 3. Configuración & Tema
                    Text("Configuración", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(8.dp))


                    Text("Tema de la aplicación", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                    ) {
                        ThemeOptionChip(label = "Sistema", selected = themeMode == 0) {
                            themeMode = 0
                            AuthRepository.setThemeMode(context, 0)
                        }
                        ThemeOptionChip(label = "Claro", selected = themeMode == 1) {
                            themeMode = 1
                            AuthRepository.setThemeMode(context, 1)
                        }
                        ThemeOptionChip(label = "Oscuro", selected = themeMode == 2) {
                            themeMode = 2
                            AuthRepository.setThemeMode(context, 2)
                        }
                    }


                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(16.dp))


                    // 4 & 5. Ayuda y Soporte
                    Text("Ayuda e información", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(8.dp))
                    DrawerRowItem(icon = Icons.Default.HelpOutline, title = "Consejos de uso", subtitle = "Aprende a buscar rutas y avisar espera") { showTipsSheet = true }
                    DrawerRowItem(icon = Icons.Default.SupportAgent, title = "Soporte técnico", subtitle = "soporte@rutatrujillo.pe") {
                        try {
                            val intent = Intent(Intent.ACTION_SENDTO).apply {
                                data = Uri.parse("mailto:soporte@rutatrujillo.pe")
                                putExtra(Intent.EXTRA_SUBJECT, "Soporte - RutaTrujillo")
                            }
                            context.startActivity(intent)
                        } catch (e: Exception) { }
                    }
                    DrawerRowItem(icon = Icons.Default.Policy, title = "Términos y privacidad", subtitle = "Consulta las condiciones") {
                        showTermsSheet = true
                    }


                    Spacer(modifier = Modifier.weight(1f))
                    Spacer(modifier = Modifier.height(16.dp))

                    // Cerrar sesión
                    OutlinedButton(
                        onClick = { showLogoutDialog = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Cerrar sesión", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                    }


                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Versión 2.0.0 • TruxiGo",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )
                }
            }
        }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // --- MAPA DE GOOGLE (Estilos Claro/Oscuro per 4.2) ---
            val mapStyle = remember(isDarkTheme) {
                try {
                    MapStyleOptions.loadRawResourceStyle(
                        context,
                        if (isDarkTheme) R.raw.map_dark else R.raw.map_light
                    )
                } catch (e: Exception) {
                    null
                }
            }


            val mapTopPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 144.dp
            GoogleMap(
                modifier = Modifier.fillMaxSize(),
                cameraPositionState = cameraPositionState,
                contentPadding = PaddingValues(top = mapTopPadding, bottom = 220.dp),
                properties = MapProperties(
                    mapType = mapType,
                    isMyLocationEnabled = hasLocationPermission,
                    mapStyleOptions = mapStyle,
                    isBuildingEnabled = true
                ),
                uiSettings = MapUiSettings(
                    zoomControlsEnabled = false,
                    compassEnabled = true,
                    myLocationButtonEnabled = false,
                    mapToolbarEnabled = false
                )
            ) {
                paraderosSeguros.forEach { seguro ->
                    Marker(
                        state = MarkerState(position = LatLng(seguro.lat, seguro.lng)),
                        title = "🛡️ Paradero Seguro: ${seguro.nombre} (★ ${seguro.calificacion})",
                        snippet = "${if (seguro.iluminado) "💡 Iluminado" else "⚠️ Poca luz"} • ${if (seguro.serenazgo) "👮 Serenazgo" else "🏪 Comercios"}",
                        icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_VIOLET)
                    )
                }
                // Privacidad y rendimiento: en la app del pasajero solo se muestran buses y paraderos (no otros pasajeros)
                unidadesEnVivo.forEach { unidad ->
                    BusMarker(unidad = unidad, onClick = { onSelectRouteById(unidad.rutaId) })
                }
            }

            // --- CONTROLES SUPERIORES MINIMALISTAS (0 Lag / Borde 1dp) ---
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.DirectionsBus,
                            contentDescription = "TruxiGo",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onNavigateToSearch() }
                        ) {
                            Text(
                                text = "¿A dónde vas en Trujillo?",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (hasLocationPermission) "Tránsito de Trujillo • GPS en vivo" else "Ubicación desactivada",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        // Botón rápido para alternar Oscuro OLED (Concepto 2) / Tema Claro
                        IconButton(
                            onClick = {
                                val next = if (isDarkTheme) 1 else 2
                                themeMode = next
                                AuthRepository.setThemeMode(context, next)
                            },
                            modifier = Modifier
                                .background(MaterialTheme.colorScheme.surfaceContainer, CircleShape)
                                .size(34.dp)
                        ) {
                            Icon(
                                imageVector = if (isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                                contentDescription = "Cambiar tema",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        // Avatar M05 -> Abre Navigation Drawer
                        IconButton(
                            onClick = { scope.launch { drawerState.open() } },
                            modifier = Modifier
                                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                                .size(34.dp)
                        ) {
                            Text(
                                text = (userData["name"]?.take(1) ?: "T"),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontSize = 13.sp
                            )
                        }
                    }
                }


                Spacer(modifier = Modifier.height(10.dp))


                // Quick Chips
                AnimatedVisibility(
                    visible = !isMapMoving,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        // Chip principal de Crowdsourcing Independiente ("Modo A Bordo" estilo Waze/Moovit)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isOnBoardMode) Color(0xFFFB923C) else Color(0xFF9333EA),
                            modifier = Modifier.clickable { showOnBoardSheet = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isOnBoardMode) Icons.Default.Sensors else Icons.Default.DirectionsBus,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = if (isOnBoardMode) Color(0xFF140C04) else Color.White
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isOnBoardMode) "A bordo · Ruta $onBoardLetra" else "Voy a bordo",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isOnBoardMode) Color(0xFF140C04) else Color.White
                                )
                            }
                        }

                        QuickChip(
                            icon = Icons.Default.Chat,
                            label = "Bot WhatsApp",
                            onClick = {
                                InnovacionHelper.consultarBotWhatsApp(
                                    context,
                                    passengerLocation.latitude,
                                    passengerLocation.longitude,
                                    unidadesEnVivo.firstOrNull()
                                )
                            }
                        )
                        QuickChip(
                            icon = Icons.Default.Share,
                            label = "Viaje Seguro",
                            onClick = {
                                InnovacionHelper.compartirViajeSeguro(
                                    context,
                                    unidadesEnVivo.firstOrNull(),
                                    displayName
                                )
                            }
                        )
                        QuickChip(
                            icon = Icons.Default.DataSaverOn,
                            label = if (modoAhorroDatos) "⚡ Ahorro ON" else "Ahorro Datos",
                            onClick = {
                                modoAhorroDatos = !modoAhorroDatos
                                AuthRepository.setDataSaverEnabled(context, modoAhorroDatos)
                            }
                        )
                        QuickChip(icon = Icons.Default.DirectionsBus, label = "Vista Alegre · Línea A", onClick = { onSelectRouteById(1L) })
                        QuickChip(icon = Icons.Default.DirectionsBus, label = "Buenos Aires · Línea C", onClick = { onSelectRouteById(2L) })
                    }
                }
            }


            // --- CONTROLES DEL MAPA (Zoom, Capas, Centrar GPS) ---
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 16.dp, top = if (isMapMoving) 80.dp else 160.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FloatingActionButton(
                    onClick = {
                        mapType = if (mapType == MapType.NORMAL) MapType.SATELLITE else MapType.NORMAL
                    },
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(Icons.Default.Layers, contentDescription = "Cambiar tipo de mapa")
                }


                FloatingActionButton(
                    onClick = {
                        try {
                            fusedLocationClient.lastLocation.addOnSuccessListener { location ->
                                if (location != null) {
                                    val userLatLng = LatLng(location.latitude, location.longitude)
                                    passengerLocation = userLatLng
                                    cameraPositionState.position = CameraPosition.fromLatLngZoom(userLatLng, 16f)
                                }
                            }
                        } catch (e: SecurityException) {
                            onGpsDisabled()
                        }
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(Icons.Default.MyLocation, contentDescription = "Centrar ubicación")
                }


                FloatingActionButton(
                    onClick = {
                        cameraPositionState.position = CameraPosition.fromLatLngZoom(
                            cameraPositionState.position.target,
                            cameraPositionState.position.zoom + 1f
                        )
                    },
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Zoom In")
                }


                FloatingActionButton(
                    onClick = {
                        cameraPositionState.position = CameraPosition.fromLatLngZoom(
                            cameraPositionState.position.target,
                            cameraPositionState.position.zoom - 1f
                        )
                    },
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(Icons.Default.Remove, contentDescription = "Zoom Out")
                }
            }


            // --- PANEL INFERIOR DESLIZABLE CON EL DEDO (SWIPE DOWN / UP) ---
            val density = LocalDensity.current
            val peekHeightPx = with(density) { 76.dp.toPx() }
            var sheetHeightPx by remember { mutableIntStateOf(0) }
            var isSheetCollapsed by remember { mutableStateOf(false) }
            var dragDeltaPx by remember { mutableFloatStateOf(0f) }
            var isDraggingSheet by remember { mutableStateOf(false) }

            val maxCollapseOffsetPx = (sheetHeightPx - peekHeightPx).coerceAtLeast(0f)
            val baseOffsetPx = if (isSheetCollapsed) maxCollapseOffsetPx else 0f
            val liveOffsetPx = (baseOffsetPx + dragDeltaPx).coerceIn(0f, maxCollapseOffsetPx.coerceAtLeast(1f))
            val animatedOffsetPx by animateFloatAsState(
                targetValue = if (isDraggingSheet) liveOffsetPx else baseOffsetPx,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "homeBottomSheetOffset"
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .offset { IntOffset(0, animatedOffsetPx.roundToInt()) }
                    .onSizeChanged { size ->
                        if (size.height > 0) sheetHeightPx = size.height
                    }
                    .pointerInput(maxCollapseOffsetPx) {
                        detectVerticalDragGestures(
                            onDragStart = {
                                isDraggingSheet = true
                                dragDeltaPx = 0f
                            },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                dragDeltaPx += dragAmount
                            },
                            onDragEnd = {
                                val threshold = (maxCollapseOffsetPx * 0.2f).coerceAtLeast(36f)
                                isSheetCollapsed = when {
                                    !isSheetCollapsed && dragDeltaPx > threshold -> true
                                    isSheetCollapsed && dragDeltaPx < -threshold -> false
                                    else -> (baseOffsetPx + dragDeltaPx) > (maxCollapseOffsetPx * 0.5f)
                                }
                                dragDeltaPx = 0f
                                isDraggingSheet = false
                            },
                            onDragCancel = {
                                dragDeltaPx = 0f
                                isDraggingSheet = false
                            }
                        )
                    }
            ) {
                val activeBus = unidadesEnVivo.firstOrNull()

                Surface(
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp)
                    ) {
                        // Indicador superior de arrastre
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(38.dp)
                                    .height(4.dp)
                                    .background(MaterialTheme.colorScheme.outline, RoundedCornerShape(2.dp))
                            )
                        }

                        if (activeBus == null) {
                            // ESTADO REAL CUANDO NO HAY NINGÚN BUS TRANSMITIENDO GPS
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    shape = RoundedCornerShape(20.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DirectionsBus,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = "Sin unidades activas",
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                Surface(
                                    color = Color(0xFF9333EA),
                                    shape = RoundedCornerShape(20.dp),
                                    modifier = Modifier.clickable { onNavigateToLines() }
                                ) {
                                    Text(
                                        text = "Ver rutas",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Text(
                                text = "0 buses en ruta ahora",
                                fontSize = 21.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.4).sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Tránsito de Trujillo · Esperando salida de unidades",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showOnBoardSheet = true }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Sensors,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "¿Ya estás dentro de un micro?",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Toca aquí para activar 'Voy a bordo' y compartir su ubicación en vivo con la comunidad de Trujillo.",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        } else {
                            // ESTADO REAL CUANDO HAY UNIDADES ACTIVAS EN VIVO (Oficial o Comunidad)
                            val isCommunityBus = activeBus.placa.equals("COMUNIDAD", ignoreCase = true)
                            val routeCodeLabel = "Ruta ${activeBus.letra}"
                            val routeTitleLabel = if (isCommunityBus) {
                                "Ruta ${activeBus.letra} · Comunidad en vivo"
                            } else {
                                "Unidad ${activeBus.placa ?: "En ruta"} · Ruta ${activeBus.letra}"
                            }
                            val routeSubtitleLabel = if (isCommunityBus) {
                                "Compartido por pasajero a bordo · Próx.: ${activeBus.proximoParadero ?: "En recorrido"}"
                            } else {
                                "GPS Oficial · Próx.: ${activeBus.proximoParadero ?: "En recorrido"} · ${activeBus.velocidadKmh?.toInt() ?: 0} km/h"
                            }
                            val primaryEta = activeBus.etaMin ?: 1

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = Color(0xFFFB923C),
                                    shape = RoundedCornerShape(20.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Sensors,
                                            contentDescription = null,
                                            tint = Color(0xFF140C04),
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = "En vivo (${unidadesEnVivo.size})",
                                            color = Color(0xFF140C04),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }

                                Surface(
                                    color = Color(0xFF9333EA),
                                    shape = RoundedCornerShape(20.dp),
                                    modifier = Modifier.clickable { onNavigateToLines() }
                                ) {
                                    Text(
                                        text = routeCodeLabel,
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Text(
                                text = routeTitleLabel,
                                fontSize = 21.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.4).sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.clickable { onSelectRouteById(activeBus.rutaId) }
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = routeSubtitleLabel,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Ver rutas",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.clickable { onNavigateToLines() }
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectRouteById(activeBus.rutaId) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text(
                                            text = "Llegada est.",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "$primaryEta min",
                                            fontSize = 20.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }

                                    Box(
                                        modifier = Modifier
                                            .width(1.dp)
                                            .height(34.dp)
                                            .background(MaterialTheme.colorScheme.outline)
                                    )

                                    TabularStopTime(stopCode = "Vel.", minutes = "${activeBus.velocidadKmh?.toInt() ?: 0} km/h")
                                    TabularStopTime(stopCode = "Sentido", minutes = activeBus.sentido ?: "IDA")
                                    TabularStopTime(stopCode = "Estado", minutes = activeBus.ocupacion ?: "LIBRE")
                                }
                            }

                            if (unidadesEnVivo.size > 1) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 150.dp)
                                        .verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    unidadesEnVivo.drop(1).forEach { bus ->
                                        val ocupTag = when (bus.ocupacion?.uppercase()) {
                                            "LLENO" -> "Lleno"
                                            "DE_PIE" -> "De pie"
                                            else -> "Asientos libres"
                                        }
                                        BusNearbyCard(
                                            lineCode = bus.letra,
                                            lineType = "RUTA",
                                            colorHex = bus.color ?: "#A855F7",
                                            title = "Unidad ${bus.placa ?: "En Ruta"} • Ruta ${bus.letra}",
                                            route = "${bus.proximoParadero ?: "En recorrido"} • ${bus.velocidadKmh?.toInt() ?: 0} km/h",
                                            time = "${bus.etaMin ?: 1} min",
                                            nextTime = ocupTag,
                                            onClick = { onSelectRouteById(bus.rutaId) }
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


    // Modal Bottom Sheet: Modo A Bordo (Crowdsourcing Independiente estilo Waze / Moovit)
    if (showOnBoardSheet) {
        ModalBottomSheet(
            onDismissRequest = { showOnBoardSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            val lineasOpciones = remember(rutasDisponibles) {
                if (rutasDisponibles.isNotEmpty()) {
                    rutasDisponibles.distinctBy { it.letra }.take(6).map { it.id to it.letra }
                } else {
                    listOf(1L to "A", 2L to "B", 3L to "C")
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp)
                    .navigationBarsPadding()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isOnBoardMode) "Compartiendo bus en vivo" else "Modo A Bordo (Comunidad)",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Comparte de forma anónima el GPS del micro donde viajas para ayudar a otros pasajeros en Trujillo.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Text("¿En qué línea estás viajando?", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    lineasOpciones.forEach { (rId, letra) ->
                        val selected = onBoardLetra == letra
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier.clickable {
                                onBoardRutaId = rId
                                onBoardLetra = letra
                            }
                        ) {
                            Text(
                                text = "Ruta $letra",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text("Sentido del recorrido", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("IDA", "VUELTA").forEach { sentidoOpt ->
                        val selected = onBoardSentido == sentidoOpt
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    onBoardSentido = sentidoOpt
                                    rutasDisponibles.firstOrNull {
                                        it.letra.equals(onBoardLetra, ignoreCase = true) &&
                                            it.sentido.equals(sentidoOpt, ignoreCase = true)
                                    }?.let { onBoardRutaId = it.id }
                                }
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = sentidoOpt,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text("¿Cómo viene de asientos?", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("LIBRE" to "Libre", "DE_PIE" to "De pie", "LLENO" to "Lleno").forEach { (code, label) ->
                        val selected = onBoardOcupacion == code
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onBoardOcupacion = code }
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                if (isOnBoardMode) {
                    OutlinedButton(
                        onClick = {
                            isOnBoardMode = false
                            showOnBoardSheet = false
                            scope.launch(Dispatchers.IO) {
                                try {
                                    rutaRepository.retirarBusColaborativo(uniquePassengerKey)
                                    unidadesEnVivo = rutaRepository.getPosicionesUnidades(null)
                                } catch (_: Exception) {}
                            }
                        },
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        shape = RoundedCornerShape(26.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Text("Ya bajé del bus (Dejar de compartir)", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .clip(RoundedCornerShape(26.dp))
                            .background(TruxiGradientBrush)
                            .clickable {
                                isOnBoardMode = true
                                showOnBoardSheet = false
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Compartir ubicación del bus en vivo",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // Logout Confirmation Dialog
    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("¿Cerrar sesión?") },
            text = { Text("Tendrás que ingresar tu usuario y contraseña de nuevo para acceder a tu perfil.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        AuthRepository.logout(context)
                        onLogoutClick()
                    }
                ) {
                    Text("Cerrar sesión", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }


    // Terms Sheet
    if (showTermsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showTermsSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text("Términos y condiciones de uso", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "RutaTrujillo es una aplicación de información de transporte público para Trujillo, Perú. Al usar la app aceptas nuestras políticas de tratamiento de datos de ubicación y registro. La información de horarios y posiciones es referencial.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 18.sp
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = { showTermsSheet = false },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Entendido", fontWeight = FontWeight.Bold, color = Color.White)
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }


    if (showTipsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showTipsSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text("Consejos de uso · RutaTrujillo", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Spacer(modifier = Modifier.height(14.dp))
                TipItem(
                    icon = Icons.Default.DirectionsBus,
                    title = "Seguimiento satelital en vivo",
                    desc = "Visualiza la posición del bus sobre Google Maps, su velocidad y paradero más cercano en tiempo real."
                )
                Spacer(modifier = Modifier.height(12.dp))
                TipItem(
                    icon = Icons.Default.PanTool,
                    title = "Avisar que esperas la unidad",
                    desc = "En el seguimiento de la ruta pulsa 'Esperando bus'. Tu ubicación aparecerá en el mapa del conductor en tiempo real."
                )
                Spacer(modifier = Modifier.height(12.dp))
                TipItem(
                    icon = Icons.Default.Badge,
                    title = "Modo Conductor",
                    desc = "Para choferes afiliados a TruxiGo: ingresa con tu DNI para iniciar tus vueltas asignadas y transmitir tu GPS."
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = { showTipsSheet = false },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Entendido", fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }}


@Composable
fun TabularStopTime(stopCode: String, minutes: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = stopCode,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = minutes,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}


@Composable
fun QuickChip(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.width(6.dp))
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}


@Composable
fun DrawerRowItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}


@Composable
fun ThemeOptionChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.clickable { onClick() }
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}


@Composable
fun BusNearbyCard(
    lineCode: String,
    lineType: String,
    colorHex: String,
    title: String,
    route: String,
    time: String,
    nextTime: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LineBadge(code = lineCode, type = lineType, colorHex = colorHex, size = 44.dp)


            Spacer(modifier = Modifier.width(12.dp))


            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                Text(route, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }


            Column(horizontalAlignment = Alignment.End) {
                Text(time, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary, fontSize = 14.sp)
                Text(nextTime, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}


@Composable
private fun TipItem(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, desc: String) {
    Row(verticalAlignment = Alignment.Top) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = CircleShape,
            modifier = Modifier.size(36.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(18.dp))
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
            Text(desc, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
