package com.miempresa.rutatrujillo.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.miempresa.rutatrujillo.data.model.Paradero
import com.miempresa.rutatrujillo.data.model.PuntoGeo
import com.miempresa.rutatrujillo.data.model.Ruta
import com.miempresa.rutatrujillo.data.model.RutaSugerida
import com.miempresa.rutatrujillo.data.repository.AuthRepository
import com.miempresa.rutatrujillo.data.repository.RutaRepository
import com.miempresa.rutatrujillo.ui.components.LineBadge
import kotlinx.coroutines.launch

@Composable
fun SearchDestinationScreen(
    onBackClick: () -> Unit = {},
    onDestinationSelected: (String) -> Unit = {},
    onBack: () -> Unit = {},
    onRouteSelected: () -> Unit = {},
    onSelectRouteDetail: (Long) -> Unit = {},
    onNavigateToFavorites: () -> Unit = {}
) {
    val context = LocalContext.current
    val repository = remember { RutaRepository() }
    val scope = rememberCoroutineScope()

    var originText by remember { mutableStateOf("Paradero Nuevo California") }
    var destinationText by remember { mutableStateOf("") }
    var originLat by remember { mutableDoubleStateOf(-8.0905) }
    var originLng by remember { mutableDoubleStateOf(-79.0215) }
    var destLat by remember { mutableDoubleStateOf(-8.1340) }
    var destLng by remember { mutableDoubleStateOf(-79.0470) }

    var paraderosReales by remember { mutableStateOf<List<Paradero>>(emptyList()) }
    var rutasReales by remember { mutableStateOf<List<Ruta>>(emptyList()) }
    var paraderosPorRuta by remember { mutableStateOf<Map<Long, List<Paradero>>>(emptyMap()) }
    var rutasSugeridasPostgis by remember { mutableStateOf<List<RutaSugerida>>(emptyList()) }
    var isSearchingApi by remember { mutableStateOf(false) }

    val savedDestinations = remember { AuthRepository.getFavoriteDestinations(context) }

    LaunchedEffect(Unit) {
        try {
            val rutas = repository.getRutas()
            rutasReales = rutas
            val todosParaderos = repository.getParaderos(null)
            paraderosReales = todosParaderos
            val map = mutableMapOf<Long, List<Paradero>>()
            rutas.forEach { r ->
                try {
                    map[r.id] = repository.getParaderos(r.id)
                } catch (_: Exception) {}
            }
            paraderosPorRuta = map
        } catch (_: Exception) {}
    }

    fun consultarPostgisRecomendacion(oLat: Double, oLng: Double, dLat: Double, dLng: Double) {
        scope.launch {
            isSearchingApi = true
            try {
                rutasSugeridasPostgis = repository.buscarRutas(
                    origen = PuntoGeo(oLat, oLng),
                    destino = PuntoGeo(dLat, dLng)
                )
            } catch (_: Exception) {
                rutasSugeridasPostgis = emptyList()
            } finally {
                isSearchingApi = false
            }
        }
    }

    // Filtra en vivo los paraderos reales de Nuevo California S.A. según lo que escribe el usuario
    val filteredParaderos = remember(paraderosReales, destinationText) {
        val q = destinationText.trim()
        if (q.isEmpty()) {
            paraderosReales
        } else {
            paraderosReales.filter { p ->
                p.nombre.contains(q, ignoreCase = true) ||
                        (p.referencia ?: "").contains(q, ignoreCase = true)
            }
        }
    }

    // Rutas de Nuevo California que pasan por el destino buscado o seleccionado
    val matchingRoutes = remember(rutasReales, paraderosPorRuta, destinationText, originText) {
        val qDest = destinationText.trim()
        val qOrig = originText.trim()
        if (qDest.isEmpty()) {
            rutasReales
        } else {
            rutasReales.filter { r ->
                val stops = paraderosPorRuta[r.id].orEmpty()
                val matchesStop = stops.any { s ->
                    s.nombre.contains(qDest, ignoreCase = true) ||
                            (s.referencia ?: "").contains(qDest, ignoreCase = true)
                }
                val matchesHeader = (r.destino ?: "").contains(qDest, ignoreCase = true) ||
                        (r.origen ?: "").contains(qDest, ignoreCase = true) ||
                        r.letra.equals(qDest, ignoreCase = true) ||
                        "línea ${r.letra}".contains(qDest, ignoreCase = true)
                matchesStop || matchesHeader
            }.sortedByDescending { r ->
                val stops = paraderosPorRuta[r.id].orEmpty()
                val origIdx = stops.indexOfFirst { it.nombre.contains(qOrig, ignoreCase = true) }
                val destIdx = stops.indexOfFirst { it.nombre.contains(qDest, ignoreCase = true) }
                if (origIdx >= 0 && destIdx > origIdx) 2 else if (destIdx >= 0) 1 else 0
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
            ) {
                Box(modifier = Modifier.padding(16.dp)) {
                    Button(
                        onClick = {
                            val bestRouteId = matchingRoutes.firstOrNull()?.id
                                ?: rutasSugeridasPostgis.firstOrNull()?.rutaId
                            if (bestRouteId != null && destinationText.isNotBlank()) {
                                onSelectRouteDetail(bestRouteId)
                            } else {
                                onRouteSelected()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            val bestRoute = matchingRoutes.firstOrNull()
                            Text(
                                text = if (destinationText.isNotBlank() && bestRoute != null) {
                                    "Ver Línea ${bestRoute.letra} (${bestRoute.sentido ?: "IDA"}) en el mapa"
                                } else {
                                    "Ver todas las rutas de Nuevo California"
                                },
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = Color.White)
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            // --- TOP BAR ---
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { onBack(); onBackClick() },
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.surface, CircleShape)
                        .size(40.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Atrás", tint = MaterialTheme.colorScheme.onSurface)
                }

                Text(
                    text = "Planificador de ruta",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .background(Color(0xFF2E7A5C), CircleShape)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Nuevo California",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // --- ORIGIN / DESTINATION CARD ---
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.width(24.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .background(Color(0xFF2E7A5C), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(4.dp)
                                        .background(Color.White, CircleShape)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .height(32.dp)
                                    .width(2.dp)
                                    .background(MaterialTheme.colorScheme.outlineVariant)
                            )
                            Icon(
                                Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            // Punto de partida
                            Column {
                                Text(
                                    text = "PARADERO O PUNTO DE PARTIDA",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    BasicTextField(
                                        value = originText,
                                        onValueChange = { originText = it },
                                        singleLine = true,
                                        textStyle = LocalTextStyle.current.copy(
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        ),
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = {
                                            originText = "Paradero Nuevo California"
                                            originLat = -8.0905
                                            originLng = -79.0215
                                        },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Default.MyLocation, contentDescription = "GPS", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp, modifier = Modifier.padding(vertical = 5.dp))

                            // Destino final
                            Column {
                                Text(
                                    text = "¿A QUÉ PARADERO O AVENIDA VAS?",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        if (destinationText.isEmpty()) {
                                            Text(
                                                "Ej. Vista Alegre, Buenos Aires, Av. España, Larco...",
                                                fontSize = 13.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        BasicTextField(
                                            value = destinationText,
                                            onValueChange = { destinationText = it },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                            keyboardActions = KeyboardActions(
                                                onSearch = {
                                                    val firstStop = filteredParaderos.firstOrNull()
                                                    if (firstStop?.lat != null && firstStop.lng != null) {
                                                        destLat = firstStop.lat
                                                        destLng = firstStop.lng
                                                        consultarPostgisRecomendacion(originLat, originLng, destLat, destLng)
                                                    }
                                                }
                                            ),
                                            textStyle = LocalTextStyle.current.copy(
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            ),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                    if (destinationText.isNotEmpty()) {
                                        IconButton(
                                            onClick = {
                                                destinationText = ""
                                                rutasSugeridasPostgis = emptyList()
                                            },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(Icons.Default.Close, contentDescription = "Borrar", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        // Swap button
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = CircleShape,
                            modifier = Modifier
                                .size(36.dp)
                                .clickable {
                                    val temp = originText
                                    originText = destinationText.ifBlank { "Vista Alegre" }
                                    destinationText = temp
                                    val tLat = originLat
                                    val tLng = originLng
                                    originLat = destLat
                                    originLng = destLng
                                    destLat = tLat
                                    destLng = tLng
                                    consultarPostgisRecomendacion(originLat, originLng, destLat, destLng)
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.SwapVert,
                                    contentDescription = "Intercambiar",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onBack(); onBackClick() },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                        ) {
                            Icon(Icons.Default.Map, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ver en mapa", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = { onNavigateToFavorites() },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                        ) {
                            Icon(Icons.Default.BookmarkBorder, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Mis guardados", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // --- LISTA DINÁMICA DE RUTAS RECOMENDADAS Y PARADEROS REALES ---
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // 1. Si hay rutas de Nuevo California recomendadas para el destino buscado
                if (destinationText.isNotBlank() && matchingRoutes.isNotEmpty()) {
                    item {
                        Text(
                            text = "Rutas de Nuevo California que te llevan a '$destinationText'",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }
                    items(matchingRoutes, key = { "rec-${it.id}" }) { ruta ->
                        val stopsText = paraderosPorRuta[ruta.id]?.joinToString(" → ") { it.nombre }
                            ?: "${ruta.origen ?: "Origen"} → ${ruta.destino ?: "Destino"}"
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectRouteDetail(ruta.id) }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                LineBadge(code = ruta.letra, type = "MICRO", colorHex = ruta.color, size = 44.dp)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Línea ${ruta.letra} · ${ruta.sentido ?: "IDA"}",
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 14.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = stopsText,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "S/ %.2f".format(ruta.tarifa),
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Abrir ruta →",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. Paraderos Oficiales de Nuevo California S.A. (Desde Neon PostgreSQL)
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Place, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Paraderos oficiales (${filteredParaderos.size})",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "Toca para elegir destino",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                items(filteredParaderos, key = { "stop-${it.id}" }) { paradero ->
                    // Identificar qué líneas pasan por este paradero
                    val lineasQuePasan = rutasReales.filter { r ->
                        paraderosPorRuta[r.id]?.any { p -> p.id == paradero.id || p.nombre.equals(paradero.nombre, ignoreCase = true) } == true
                    }.map { "Línea ${it.letra} (${it.sentido ?: "IDA"})" }.distinct().ifEmpty { listOf("Línea A / C") }

                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                destinationText = paradero.nombre
                                onDestinationSelected(paradero.nombre)
                                if (paradero.lat != null && paradero.lng != null) {
                                    destLat = paradero.lat
                                    destLng = paradero.lng
                                    consultarPostgisRecomendacion(originLat, originLng, destLat, destLng)
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = CircleShape,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Default.DirectionsBus,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    paradero.nombre,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${paradero.referencia ?: "Paradero oficial"} • ${lineasQuePasan.joinToString(", ")}",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Icon(
                                Icons.Default.NorthEast,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // 3. Tus destinos guardados
                if (savedDestinations.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Bookmark, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Tus destinos guardados",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    itemsIndexed(savedDestinations, key = { idx, it -> "fav-${idx}-${it.title}-${it.address}" }) { _, fav ->
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    destinationText = fav.address.ifBlank { fav.title }
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Star, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(fav.title, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                                    Text(fav.address, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
