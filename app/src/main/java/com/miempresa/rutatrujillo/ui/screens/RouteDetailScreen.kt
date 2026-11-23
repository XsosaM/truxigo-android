package com.miempresa.rutatrujillo.ui.screens
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.*
import com.miempresa.rutatrujillo.data.model.Paradero
import com.miempresa.rutatrujillo.data.repository.RutaRepository
import com.miempresa.rutatrujillo.feature.mapa.data.UnidadPosicionDto
import com.miempresa.rutatrujillo.feature.mapa.ui.BusMarker
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
@Composable
fun RouteDetailScreen(
    routeId: Long = 1L,
    onBack: () -> Unit = {},
    onStartNavigation: () -> Unit = {}
) {
    val repository = remember { RutaRepository() }
    val trujilloLocation = LatLng(-8.1116, -79.0287)
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(trujilloLocation, 14f)
    }
    var polylinePoints by remember { mutableStateOf<List<LatLng>>(emptyList()) }
    var paraderos by remember { mutableStateOf<List<Paradero>>(emptyList()) }
    var unidadesEnVivo by remember { mutableStateOf<List<UnidadPosicionDto>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var isExpanded by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val sheetHeight by animateFloatAsState(
        targetValue = if (isExpanded) 0.70f else 0.30f,
        label = "sheetHeight"
    )
    LaunchedEffect(routeId) {
        scope.launch {
            isLoading = true
            try {
                val feature = repository.getRutaCoordenadas(routeId)
                if (feature != null && feature.geometry.coordinates.isNotEmpty()) {
                    polylinePoints = feature.geometry.coordinates.map { coord ->
                        LatLng(coord[1], coord[0])
                    }
                }
                paraderos = repository.getParaderos(routeId)
            } catch (e: Exception) {
                polylinePoints = listOf(LatLng(-8.1118, -79.0301), LatLng(-8.1089, -79.0215))
                paraderos = try { repository.getParaderos(null) } catch (_: Exception) { emptyList() }
            } finally {
                isLoading = false
            }
        }
    }
    // Polling de buses en vivo cada 5 segundos
    LaunchedEffect(routeId) {
        while (true) {
            try {
                val todas = repository.getPosicionesUnidades(null)
                unidadesEnVivo = todas.filter { it.rutaId == routeId }.ifEmpty { todas }
            } catch (_: Exception) {}
            delay(2500L)
        }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF8FAFC))
            .statusBarsPadding()
    ) {
        GoogleMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = cameraPositionState,
            uiSettings = MapUiSettings(zoomControlsEnabled = false, compassEnabled = false)
        ) {
            if (polylinePoints.isNotEmpty()) {
                Polyline(
                    points = polylinePoints,
                    color = Color(0xFF1E3A8A),
                    width = 8f
                )
            }
            paraderos.forEach { paradero ->
                val lat = paradero.lat ?: -8.1118
                val lng = paradero.lng ?: -79.0301
                Marker(
                    state = MarkerState(position = LatLng(lat, lng)),
                    title = paradero.nombre,
                    snippet = paradero.referencia ?: "Paradero"
                )
            }
            unidadesEnVivo.forEach { unidad ->
                BusMarker(unidad = unidad)
            }
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .background(Color.White, CircleShape)
                            .size(40.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Atrás", tint = Color(0xFF0F172A))
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Surface(
                        color = Color(0xFF1E3A8A),
                        shape = CircleShape,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.DirectionsBus, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Detalle de línea",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A)
                        )
                        Text(
                            text = "${unidadesEnVivo.size} unidad(es) transmitiendo GPS en vivo",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF065F46)
                        )
                    }
                }
            }
        }
        Card(
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .fillMaxHeight(sheetHeight)
                .navigationBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { isExpanded = !isExpanded }
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .width(36.dp)
                                .height(4.dp)
                                .background(Color.LightGray, RoundedCornerShape(2.dp))
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Icon(
                            imageVector = if (isExpanded) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                            contentDescription = "Expandir/Minimizar",
                            tint = Color.Gray,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { isExpanded = !isExpanded },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = Color(0xFF1E3A8A),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("ID $routeId", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                Text("RUTA", color = Color.White, fontSize = 8.sp)
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                "Trayecto Oficial - Ruta #$routeId",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = Color(0xFF0F172A)
                            )
                            Text(
                                "Paraderos: ${paraderos.size} • Unidades GPS: ${unidadesEnVivo.size}",
                                fontSize = 11.sp,
                                color = Color.Gray
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                if (isExpanded) {
                    HorizontalDivider(color = Color(0xFFF1F5F9), thickness = 1.dp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Paraderos de la ruta", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFF0F172A))
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(paraderos) { paradero ->
                            Surface(
                                color = Color(0xFFF8FAFC),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.LocationOn, contentDescription = null, tint = Color(0xFF1E3A8A), modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(paradero.nombre, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF0F172A))
                                        Text(paradero.referencia ?: "Sin referencia", fontSize = 11.sp, color = Color.Gray)
                                    }
                                }
                            }
                        }
                        item {
                            Spacer(modifier = Modifier.height(12.dp))
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }
                Button(
                    onClick = onStartNavigation,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF065F46)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Default.Navigation, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Ver seguimiento en tiempo real", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.White)
                }
            }
        }
    }
}