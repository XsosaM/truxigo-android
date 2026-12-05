package com.miempresa.rutatrujillo.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AltRoute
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
import com.miempresa.rutatrujillo.data.model.Ruta
import com.miempresa.rutatrujillo.data.repository.AuthRepository
import com.miempresa.rutatrujillo.data.repository.RutaRepository
import com.miempresa.rutatrujillo.feature.mapa.data.UnidadPosicionDto
import com.miempresa.rutatrujillo.ui.components.LineBadge
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoutesListScreen(
    onLineClick: (String) -> Unit = {},
    onSelectRouteDetail: (Long) -> Unit = {}
) {
    val context = LocalContext.current
    val repository = remember { RutaRepository() }
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("Todas") }

    var rutas by remember { mutableStateOf<List<Ruta>>(emptyList()) }
    var unidadesEnVivo by remember { mutableStateOf<List<UnidadPosicionDto>>(emptyList()) }
    var favoriteIds by remember { mutableStateOf(AuthRepository.getFavoriteRouteIds(context)) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun loadRutas(forceRefresh: Boolean = false) {
        scope.launch {
            isLoading = true
            errorMessage = null
            try {
                rutas = repository.getRutas(forceRefresh = forceRefresh)
                unidadesEnVivo = try { repository.getPosicionesUnidades(null) } catch (_: Exception) { emptyList() }
            } catch (e: Exception) {
                errorMessage = "No se pudo conectar al servidor. Comprueba tu conexión a internet."
            } finally {
                isLoading = false
            }
        }
    }

    LaunchedEffect(Unit) {
        loadRutas()
        while (true) {
            delay(3000L)
            try {
                unidadesEnVivo = repository.getPosicionesUnidades(null)
            } catch (_: Exception) {}
        }
    }

    // letras disponibles dinámicamente de Nuevo California (ej. A, C)
    val letrasDisponibles = remember(rutas) {
        rutas.map { it.letra.uppercase() }.distinct().sorted()
    }

    val filteredLines = remember(rutas, searchQuery, selectedFilter, unidadesEnVivo, favoriteIds) {
        rutas.filter { ruta ->
            val q = searchQuery.trim()
            val matchesQuery = q.isEmpty() ||
                    ruta.letra.contains(q, ignoreCase = true) ||
                    "línea ${ruta.letra}".contains(q, ignoreCase = true) ||
                    "linea ${ruta.letra}".contains(q, ignoreCase = true) ||
                    (ruta.sentido ?: "").contains(q, ignoreCase = true) ||
                    (ruta.empresa ?: "Nuevo California").contains(q, ignoreCase = true) ||
                    (ruta.origen ?: "").contains(q, ignoreCase = true) ||
                    (ruta.destino ?: "").contains(q, ignoreCase = true)

            val activeCountForRoute = unidadesEnVivo.count { u ->
                u.rutaId == ruta.id
            }

            val matchesFilter = when {
                selectedFilter == "Todas" -> true
                selectedFilter == "En vivo" -> activeCountForRoute > 0
                selectedFilter == "Guardadas" -> favoriteIds.contains(ruta.id)
                selectedFilter == "Ida" -> (ruta.sentido ?: "IDA").equals("IDA", ignoreCase = true)
                selectedFilter == "Vuelta" -> (ruta.sentido ?: "").equals("VUELTA", ignoreCase = true)
                selectedFilter.startsWith("Línea ") -> {
                    val targetLetra = selectedFilter.removePrefix("Línea ").trim()
                    ruta.letra.equals(targetLetra, ignoreCase = true)
                }
                else -> true
            }

            matchesQuery && matchesFilter
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Líneas y rutas",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Nuevo California S.A. · Recorridos y GPS en tiempo real",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = { loadRutas(forceRefresh = true) }) {
                Icon(Icons.Default.Refresh, contentDescription = "Actualizar rutas", tint = MaterialTheme.colorScheme.primary)
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Buscar por línea (A, C), sentido, origen o destino...", fontSize = 13.sp) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Default.Close, contentDescription = "Limpiar", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Chips de filtro 100% funcionales y conectados a los datos reales de Nuevo California
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            FilterChipItem(
                label = "Todas (${rutas.size})",
                isSelected = selectedFilter == "Todas",
                onClick = { selectedFilter = "Todas" }
            )
            FilterChipItem(
                label = "En vivo (${unidadesEnVivo.size})",
                isSelected = selectedFilter == "En vivo",
                onClick = { selectedFilter = "En vivo" }
            )
            letrasDisponibles.forEach { letra ->
                val label = "Línea $letra"
                FilterChipItem(
                    label = label,
                    isSelected = selectedFilter == label,
                    onClick = { selectedFilter = label }
                )
            }
            FilterChipItem(
                label = "Ida",
                isSelected = selectedFilter == "Ida",
                onClick = { selectedFilter = "Ida" }
            )
            FilterChipItem(
                label = "Vuelta",
                isSelected = selectedFilter == "Vuelta",
                onClick = { selectedFilter = "Vuelta" }
            )
            FilterChipItem(
                label = "Guardadas",
                isSelected = selectedFilter == "Guardadas",
                onClick = { selectedFilter = "Guardadas" }
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Box(modifier = Modifier.fillMaxSize()) {
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            } else if (errorMessage != null) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(48.dp))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        errorMessage ?: "Error",
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(onClick = { loadRutas() }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)) {
                        Text("Reintentar", color = Color.White)
                    }
                }
            } else if (filteredLines.isEmpty()) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Default.SearchOff, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(48.dp))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (selectedFilter == "En vivo") {
                            "No hay unidades transmitiendo GPS en este momento"
                        } else {
                            "No encontramos rutas para el filtro '$selectedFilter'"
                        },
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 14.sp,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    TextButton(onClick = {
                        selectedFilter = "Todas"
                        searchQuery = ""
                    }) {
                        Text("Mostrar todas las rutas", fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(filteredLines, key = { it.id }) { ruta ->
                        val activeBusesOnRoute = unidadesEnVivo.count { u -> u.rutaId == ruta.id }
                        val isFav = favoriteIds.contains(ruta.id)
                        RealBusLineCard(
                            ruta = ruta,
                            activeBusesCount = activeBusesOnRoute,
                            isFavorite = isFav,
                            onToggleFavorite = {
                                favoriteIds = AuthRepository.toggleFavoriteRouteId(context, ruta.id)
                            },
                            onClick = { onSelectRouteDetail(ruta.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FilterChipItem(label: String, isSelected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        border = if (isSelected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = if (isSelected) 2.dp else 0.dp,
        modifier = Modifier.clickable { onClick() }
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}

@Composable
fun RealBusLineCard(
    ruta: Ruta,
    activeBusesCount: Int = 0,
    isFavorite: Boolean = false,
    onToggleFavorite: () -> Unit = {},
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    LineBadge(code = ruta.letra, type = "MICRO", colorHex = ruta.color, size = 48.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            "Línea ${ruta.letra} · ${ruta.sentido ?: "Ida"}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            ruta.empresa ?: "Nuevo California S.A.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "S/ %.2f".format(ruta.tarifa),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(onClick = onToggleFavorite, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = "Guardar ruta",
                            tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                "${ruta.origen ?: "Origen"} → ${ruta.destino ?: "Destino"}",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(10.dp))

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp)

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.AccessTime, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(12.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                "Cada ${ruta.frecuenciaMin ?: 5} min",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (activeBusesCount > 0) {
                        Surface(
                            color = Color(0xFFFB923C),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "$activeBusesCount en vivo",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF140C04),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Filled.AltRoute, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        "${"%.1f".format((ruta.longitudM ?: 5000.0) / 1000.0)} km",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
