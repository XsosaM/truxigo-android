package com.miempresa.rutatrujillo.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MapStyleOptions
import com.google.maps.android.compose.*
import com.miempresa.rutatrujillo.R
import com.miempresa.rutatrujillo.data.model.Paradero
import com.miempresa.rutatrujillo.data.model.Ruta
import com.miempresa.rutatrujillo.data.repository.AuthRepository
import com.miempresa.rutatrujillo.data.repository.RutaRepository
import com.miempresa.rutatrujillo.feature.mapa.data.UnidadPosicionDto
import com.miempresa.rutatrujillo.feature.mapa.ui.BusMarker
import com.miempresa.rutatrujillo.ui.components.LineBadge
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun RouteDetailScreen(
    routeId: Long = 1L,
    onBack: () -> Unit = {},
    onStartNavigation: () -> Unit = {}
) {
    val context = LocalContext.current
    val repository = remember { RutaRepository() }
    val trujilloLocation = LatLng(-8.1116, -79.0287)
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(trujilloLocation, 14.3f)
    }
    var rutaActual by remember { mutableStateOf<Ruta?>(null) }
    var polylinePoints by remember { mutableStateOf<List<LatLng>>(emptyList()) }
    var paraderos by remember { mutableStateOf<List<Paradero>>(emptyList()) }
    var unidadesEnVivo by remember { mutableStateOf<List<UnidadPosicionDto>>(emptyList()) }
    var isFavorite by remember { mutableStateOf(AuthRepository.isFavoriteRoute(context, routeId)) }
    val scope = rememberCoroutineScope()

    val observedTheme by AuthRepository.themeModeFlow.collectAsState()
    val isDarkMap = (observedTheme ?: AuthRepository.getThemeMode(context)) != 1

    LaunchedEffect(routeId) {
        scope.launch {
            try {
                rutaActual = repository.getRutas().firstOrNull { it.id == routeId }
                val feature = repository.getRutaCoordenadas(routeId)
                if (feature != null && feature.geometry.coordinates.isNotEmpty()) {
                    val pts = feature.geometry.coordinates.map { coord ->
                        LatLng(coord[1], coord[0])
                    }
                    polylinePoints = pts
                    if (pts.isNotEmpty()) {
                        cameraPositionState.position = CameraPosition.fromLatLngZoom(pts[pts.size / 2], 13.8f)
                    }
                }
                paraderos = repository.getParaderos(routeId)
            } catch (_: Exception) {
                polylinePoints = emptyList()
                paraderos = emptyList()
            }
        }
    }

    LaunchedEffect(routeId) {
        while (true) {
            try {
                val todas = repository.getPosicionesUnidades(routeId)
                unidadesEnVivo = todas.filter { it.rutaId == routeId }
            } catch (_: Exception) {}
            delay(2500L)
        }
    }

    val letra = rutaActual?.letra ?: if (routeId == 2L || routeId == 4L) "C" else "A"
    val sentido = rutaActual?.sentido ?: if (routeId == 3L || routeId == 4L) "VUELTA" else "IDA"
    val colorHex = rutaActual?.color ?: "#A855F7"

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
            } catch (_: Exception) {
                null
            }
        }

        GoogleMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = cameraPositionState,
            properties = MapProperties(mapStyleOptions = mapStyle),
            uiSettings = MapUiSettings(zoomControlsEnabled = false, compassEnabled = false)
        ) {
            if (polylinePoints.isNotEmpty()) {
                Polyline(
                    points = polylinePoints,
                    color = Color(0xFFA855F7),
                    width = 10f
                )
            }
            paraderos.forEach { paradero ->
                val lat = paradero.lat ?: return@forEach
                val lng = paradero.lng ?: return@forEach
                Marker(
                    state = MarkerState(position = LatLng(lat, lng)),
                    title = paradero.nombre,
                    snippet = paradero.referencia ?: "Paradero oficial"
                )
            }
            unidadesEnVivo.forEach { unidad ->
                BusMarker(unidad = unidad)
            }
        }

        // Top Floating Bar
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.surfaceContainer, CircleShape)
                            .size(36.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Atrás", tint = MaterialTheme.colorScheme.onSurface)
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    LineBadge(code = letra, type = "MICRO", colorHex = colorHex, size = 36.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Línea $letra · $sentido",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${unidadesEnVivo.size} unidad(es) en vivo · Nuevo California S.A.",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (unidadesEnVivo.isNotEmpty()) Color(0xFFFB923C) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                IconButton(
                    onClick = {
                        val updated = AuthRepository.toggleFavoriteRouteId(context, routeId)
                        isFavorite = updated.contains(routeId)
                    }
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                        contentDescription = "Guardar ruta",
                        tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Bottom Sheet Deslizable con el dedo (0 hueco inferior)
        val densityDetail = LocalDensity.current
        val peekDetailPx = with(densityDetail) { 82.dp.toPx() }
        var detailSheetHeightPx by remember { mutableIntStateOf(0) }
        var isDetailSheetCollapsed by remember { mutableStateOf(false) }
        var detailDragDeltaPx by remember { mutableFloatStateOf(0f) }
        var isDraggingDetailSheet by remember { mutableStateOf(false) }

        val maxDetailCollapsePx = (detailSheetHeightPx - peekDetailPx).coerceAtLeast(0f)
        val baseDetailOffsetPx = if (isDetailSheetCollapsed) maxDetailCollapsePx else 0f
        val liveDetailOffsetPx = (baseDetailOffsetPx + detailDragDeltaPx).coerceIn(0f, maxDetailCollapsePx.coerceAtLeast(1f))
        val animatedDetailOffsetPx by animateFloatAsState(
            targetValue = if (isDraggingDetailSheet) liveDetailOffsetPx else baseDetailOffsetPx,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "routeDetailBottomSheetOffset"
        )

        Card(
            shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            elevation = CardDefaults.cardElevation(defaultElevation = 12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .offset { IntOffset(0, animatedDetailOffsetPx.roundToInt()) }
                .onSizeChanged { size ->
                    if (size.height > 0) detailSheetHeightPx = size.height
                }
                .pointerInput(maxDetailCollapsePx) {
                    detectVerticalDragGestures(
                        onDragStart = {
                            isDraggingDetailSheet = true
                            detailDragDeltaPx = 0f
                        },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            detailDragDeltaPx += dragAmount
                        },
                        onDragEnd = {
                            val threshold = (maxDetailCollapsePx * 0.2f).coerceAtLeast(36f)
                            isDetailSheetCollapsed = when {
                                !isDetailSheetCollapsed && detailDragDeltaPx > threshold -> true
                                isDetailSheetCollapsed && detailDragDeltaPx < -threshold -> false
                                else -> (baseDetailOffsetPx + detailDragDeltaPx) > (maxDetailCollapsePx * 0.5f)
                            }
                            detailDragDeltaPx = 0f
                            isDraggingDetailSheet = false
                        },
                        onDragCancel = {
                            detailDragDeltaPx = 0f
                            isDraggingDetailSheet = false
                        }
                    )
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(38.dp)
                            .height(4.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(2.dp))
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${rutaActual?.origen ?: "Paradero Inicial"} → ${rutaActual?.destino ?: "Destino Final"}",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${paraderos.size} paraderos oficiales • Tarifa S/ ${"%.2f".format(rutaActual?.tarifa ?: 2.50)}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (paraderos.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 175.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(paraderos) { paradero ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp))
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(paradero.nombre, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                                        if (!paradero.referencia.isNullOrBlank()) {
                                            Text(paradero.referencia, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = onStartNavigation,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Icon(Icons.Default.Navigation, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Ver seguimiento en tiempo real", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.White)
                }
            }
        }
    }
}
