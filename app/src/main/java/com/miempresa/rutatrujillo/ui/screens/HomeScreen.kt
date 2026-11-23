package com.miempresa.rutatrujillo.ui.screens


import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.google.android.gms.location.*
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MapStyleOptions
import com.google.maps.android.compose.*
import com.miempresa.rutatrujillo.R
import com.miempresa.rutatrujillo.data.repository.AuthRepository
import com.miempresa.rutatrujillo.data.repository.RutaRepository
import com.miempresa.rutatrujillo.feature.mapa.data.UnidadPosicionDto
import com.miempresa.rutatrujillo.feature.mapa.ui.BusMarker
import com.miempresa.rutatrujillo.feature.mapa.ui.InnovacionHelper
import com.miempresa.rutatrujillo.feature.mapa.data.ParaderoSeguridadDto
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.miempresa.rutatrujillo.feature.mapa.data.PasajeroEsperandoDto
import com.miempresa.rutatrujillo.feature.mapa.data.PasajeroEsperandoRequest
import com.miempresa.rutatrujillo.feature.mapa.ui.PasajeroEsperandoMarker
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
    onGpsDisabled: () -> Unit = {},
    onProfileClick: () -> Unit = {},
    onLogoutClick: () -> Unit = {},
    onNavigateToConductorMode: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val fusedLocationClient = remember { LocationServices.getFusedLocationProviderClient(context) }


    // Theme & User Session
    val isSystemDark = isSystemInDarkTheme()
    var themeMode by remember { mutableIntStateOf(AuthRepository.getThemeMode(context)) }
    val isDarkTheme = when (themeMode) {
        1 -> false
        2 -> true
        else -> isSystemDark
    }
    val userData = remember { AuthRepository.getUserData(context) }


    var showLogoutDialog by remember { mutableStateOf(false) }
    var showTermsSheet by remember { mutableStateOf(false) }
    var showTipsSheet by remember { mutableStateOf(false) }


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
    }


    // Retirar presencia si la app se destruye o sale de Home
    DisposableEffect(uniquePassengerKey) {
        onDispose {
            scope.launch(Dispatchers.IO) {
                try {
                    rutaRepository.retirarPasajeroEsperando(uniquePassengerKey)
                } catch (_: Exception) {}
            }
        }
    }


    // Transmitir presencia de este pasajero a la red global de buses y Django web
    LaunchedEffect(hasLocationPermission, passengerLocation) {
        while (true) {
            try {
                if (hasLocationPermission && passengerLocation != trujilloDefault) {
                    rutaRepository.registrarPasajeroEsperando(
                        PasajeroEsperandoRequest(
                            pasajeroKey = uniquePassengerKey,
                            nombre = displayName,
                            rutaId = 1L,
                            letra = "A",
                            lat = passengerLocation.latitude,
                            lng = passengerLocation.longitude,
                            cantidadPersonas = 1,
                            paraderoCercano = "En ruta · Nuevo California"
                        )
                    )
                }
                unidadesEnVivo = rutaRepository.getPosicionesUnidades(null)
                pasajerosEnVivo = rutaRepository.getPasajerosEsperando(null)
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
                                text = userData["contact"] ?: "pasajero@rutatrujillo.pe",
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


                    // 6. Modo Conductor Button (Section 6.1)
                    Button(
                        onClick = {
                            scope.launch { drawerState.close() }
                            onNavigateToConductorMode()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Icon(Icons.Default.DirectionsBus, contentDescription = null, tint = Color.White)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Modo conductor", fontWeight = FontWeight.Bold, color = Color.White)
                    }


                    Spacer(modifier = Modifier.height(12.dp))


                    // 7. Cerrar sesión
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
                        text = "Versión 1.0.0 • RutaTrujillo",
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


            GoogleMap(
                modifier = Modifier.fillMaxSize(),
                cameraPositionState = cameraPositionState,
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
                        icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN)
                    )
                }
                pasajerosEnVivo.forEach { pasajero ->
                    PasajeroEsperandoMarker(pasajero = pasajero)
                }
                unidadesEnVivo.forEach { unidad ->
                    BusMarker(unidad = unidad, onClick = { onSelectLineDetail() })
                }
            }
            /*
                )
            )


            */
            // --- CONTROLES SUPERIORES (M01 & M05) ---
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(16.dp)
            ) {
                Card(
                    shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.DirectionsBus,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onNavigateToSearch() }
                        ) {
                            Text(
                                text = "¿A dónde quieres ir?",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (hasLocationPermission) "GPS activo • Trujillo" else "Ubicación desactivada",
                                fontSize = 12.sp,
                                color = if (hasLocationPermission) Color(0xFF2E7A5C) else MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.Bold
                            )
                        }


                        // Avatar M05 -> Opens Navigation Drawer
                        IconButton(
                            onClick = { scope.launch { drawerState.open() } },
                            modifier = Modifier
                                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                                .size(36.dp)
                        ) {
                            Text(
                                text = (userData["name"]?.take(1) ?: "R"),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontSize = 14.sp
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
                        QuickChip(icon = Icons.Default.ShoppingBag, label = "Mall Plaza", onClick = onNavigateToSearch)
                        QuickChip(icon = Icons.Default.School, label = "U.N.T.", onClick = onNavigateToSearch)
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


            // --- PANEL INFERIOR: LÍNEAS CERCANAS ---
            AnimatedVisibility(
                visible = !isMapMoving,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
            ) {
                Card(
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(36.dp)
                                    .height(4.dp)
                                    .background(MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(2.dp))
                            )
                        }


                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.DirectionsBus, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Líneas cercanas", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface)
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    color = Color(0xFFDFF0E7),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(
                                        "En vivo",
                                        color = Color(0xFF2E7A5C),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                "Ver todas",
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                modifier = Modifier.clickable { onNavigateToLines() }
                            )
                        }


                        Spacer(modifier = Modifier.height(12.dp))
                        if (unidadesEnVivo.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onNavigateToLines() }
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Esperando salida de unidades", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Text("Inicia una vuelta en Modo Conductor para ver la unidad aquí en tiempo real.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 260.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                unidadesEnVivo.forEach { bus ->
                                    val ocupTag = when (bus.ocupacion?.uppercase()) {
                                        "LLENO" -> "🔴 Lleno"
                                        "DE_PIE" -> "🟡 De pie"
                                        else -> "🟢 Libre"
                                    }
                                    BusNearbyCard(
                                        lineCode = bus.letra,
                                        lineType = "MICRO",
                                        colorHex = bus.color ?: "#2E7A5C",
                                        title = "Unidad ${bus.placa ?: "En Ruta"} • Línea ${bus.letra} (${bus.sentido ?: "IDA"})",
                                        route = "Próx.: ${bus.proximoParadero ?: "En recorrido"} • ${bus.velocidadKmh?.toInt() ?: 28} km/h",
                                        time = "${bus.etaMin ?: 2} min",
                                        nextTime = "$ocupTag • ${bus.conductorNombre ?: "GPS en vivo"}",
                                        onClick = onSelectLineDetail
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                }
                            }
                        }
                    }
                }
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
                    desc = "En el detalle de la ruta pulsa 'Avisar espera'. Tu punto aparecerá en la pantalla del conductor y en el centro de control Django."
                )
                Spacer(modifier = Modifier.height(12.dp))
                TipItem(
                    icon = Icons.Default.Badge,
                    title = "Modo Conductor",
                    desc = "Para choferes autorizados de Nuevo California: ingresa con tu DNI para iniciar tus vueltas asignadas y transmitir tu GPS."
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
fun QuickChip(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        modifier = Modifier.clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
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
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LineBadge(code = lineCode, type = lineType, colorHex = colorHex, size = 48.dp)


            Spacer(modifier = Modifier.width(12.dp))


            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                Text(route, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }


            Column(horizontalAlignment = Alignment.End) {
                Text(time, fontWeight = FontWeight.ExtraBold, color = Color(0xFF2E7A5C), fontSize = 14.sp)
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
