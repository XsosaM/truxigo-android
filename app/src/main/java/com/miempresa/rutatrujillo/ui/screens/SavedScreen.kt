package com.miempresa.rutatrujillo.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
fun SavedScreen(
    onSelectLine: (String) -> Unit = {},
    onSelectRouteDetail: (Long) -> Unit = {},
    onSelectDestination: (String) -> Unit = {},
    onExploreLines: () -> Unit = {}
) {
    val context = LocalContext.current
    val repository = remember { RutaRepository() }
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableIntStateOf(0) }
    var isEditing by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedLineFilter by remember { mutableStateOf("Todas") }
    var selectedDestFilter by remember { mutableStateOf("Todos") }

    var allRutas by remember { mutableStateOf<List<Ruta>>(emptyList()) }
    var unidadesEnVivo by remember { mutableStateOf<List<UnidadPosicionDto>>(emptyList()) }
    var favoriteRouteIds by remember { mutableStateOf(AuthRepository.getFavoriteRouteIds(context)) }
    var favoriteDestinations by remember { mutableStateOf(AuthRepository.getFavoriteDestinations(context)) }
    var isLoading by remember { mutableStateOf(true) }
    var showAddDestinationDialog by remember { mutableStateOf(false) }

    fun recargarRutasNuevoCalifornia() {
        scope.launch {
            isLoading = true
            try {
                allRutas = repository.getRutas()
                unidadesEnVivo = try { repository.getPosicionesUnidades(null) } catch (_: Exception) { emptyList() }
            } catch (_: Exception) {
            } finally {
                isLoading = false
            }
        }
    }

    LaunchedEffect(Unit) {
        recargarRutasNuevoCalifornia()
        while (true) {
            delay(3000L)
            try {
                unidadesEnVivo = repository.getPosicionesUnidades(null)
            } catch (_: Exception) {}
        }
    }

    // Rutas guardadas reales de Nuevo California S.A.
    val savedRoutes = remember(allRutas, favoriteRouteIds, searchQuery, selectedLineFilter) {
        allRutas.filter { favoriteRouteIds.contains(it.id) }.filter { ruta ->
            val q = searchQuery.trim()
            val matchesQuery = q.isEmpty() ||
                    ruta.letra.contains(q, ignoreCase = true) ||
                    "línea ${ruta.letra}".contains(q, ignoreCase = true) ||
                    "linea ${ruta.letra}".contains(q, ignoreCase = true) ||
                    (ruta.sentido ?: "").contains(q, ignoreCase = true) ||
                    (ruta.origen ?: "").contains(q, ignoreCase = true) ||
                    (ruta.destino ?: "").contains(q, ignoreCase = true)

            val matchesFilter = when (selectedLineFilter) {
                "Todas" -> true
                "Línea A" -> ruta.letra.equals("A", ignoreCase = true)
                "Línea C" -> ruta.letra.equals("C", ignoreCase = true)
                "Ida" -> (ruta.sentido ?: "IDA").equals("IDA", ignoreCase = true)
                "Vuelta" -> (ruta.sentido ?: "").equals("VUELTA", ignoreCase = true)
                else -> true
            }
            matchesQuery && matchesFilter
        }
    }

    // Destinos guardados filtrados
    val filteredDestinations = remember(favoriteDestinations, searchQuery, selectedDestFilter) {
        favoriteDestinations.filter { dest ->
            val q = searchQuery.trim()
            val matchesQuery = q.isEmpty() ||
                    dest.title.contains(q, ignoreCase = true) ||
                    dest.category.contains(q, ignoreCase = true) ||
                    dest.address.contains(q, ignoreCase = true)
            val matchesFilter = selectedDestFilter == "Todos" ||
                    dest.category.equals(selectedDestFilter, ignoreCase = true)
            matchesQuery && matchesFilter
        }
    }

    val totalSavedRoutesCount = allRutas.count { favoriteRouteIds.contains(it.id) }.let {
        if (allRutas.isEmpty()) favoriteRouteIds.size else it
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // --- TOP HEADER ---
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 2.dp,
            shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    ) {
                        Text(
                            text = "Mis guardados",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Tus rutas y destinos favoritos en Trujillo",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isEditing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, if (isEditing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.clickable { isEditing = !isEditing }
                    ) {
                        Text(
                            text = if (isEditing) "Listo" else "Editar",
                            fontWeight = FontWeight.Bold,
                            color = if (isEditing) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                            fontSize = 13.sp,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Selector segmentado Líneas vs Destinos
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (selectedTab == 0) MaterialTheme.colorScheme.surface else Color.Transparent,
                            shadowElevation = if (selectedTab == 0) 1.dp else 0.dp,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable { selectedTab = 0 }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    "Líneas ($totalSavedRoutesCount)",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = if (selectedTab == 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (selectedTab == 1) MaterialTheme.colorScheme.surface else Color.Transparent,
                            shadowElevation = if (selectedTab == 1) 1.dp else 0.dp,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable { selectedTab = 1 }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    "Destinos (${favoriteDestinations.size})",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = if (selectedTab == 1) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Buscador dentro de Guardados
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            if (selectedTab == 0) "Filtrar líneas guardadas (A, C, Ida, Vuelta)..."
                            else "Filtrar destinos guardados...",
                            fontSize = 12.sp
                        )
                    },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Limpiar", modifier = Modifier.size(18.dp))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Chips de filtro funcionales según la pestaña activa
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    if (selectedTab == 0) {
                        listOf("Todas", "Línea A", "Línea C", "Ida", "Vuelta").forEach { filtro ->
                            FilterChipItem(
                                label = filtro,
                                isSelected = selectedLineFilter == filtro,
                                onClick = { selectedLineFilter = filtro }
                            )
                        }
                    } else {
                        listOf("Todos", "Hogar", "Estudio", "Comercial", "Trabajo").forEach { filtro ->
                            FilterChipItem(
                                label = filtro,
                                isSelected = selectedDestFilter == filtro,
                                onClick = { selectedDestFilter = filtro }
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // --- CONTENT LIST ---
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (selectedTab == 0) {
                if (isLoading && allRutas.isEmpty()) {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                } else if (savedRoutes.isEmpty()) {
                    item {
                        G07EmptyState(
                            title = if (searchQuery.isNotEmpty() || selectedLineFilter != "Todas") {
                                "No hay rutas guardadas para el filtro '$selectedLineFilter'"
                            } else {
                                "Aún no tienes rutas guardadas de Nuevo California"
                            },
                            buttonText = if (searchQuery.isNotEmpty() || selectedLineFilter != "Todas") "Limpiar filtro" else "Explorar rutas",
                            onAction = {
                                if (searchQuery.isNotEmpty() || selectedLineFilter != "Todas") {
                                    searchQuery = ""
                                    selectedLineFilter = "Todas"
                                } else {
                                    onExploreLines()
                                }
                            }
                        )
                    }
                } else {
                    item {
                        Text(
                            "Rutas favoritas · Nuevo California S.A.",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                    }
                    items(savedRoutes, key = { it.id }) { ruta ->
                        val activeCount = unidadesEnVivo.count { it.rutaId == ruta.id }
                        SavedNuevoCaliforniaRouteCard(
                            ruta = ruta,
                            activeBusesCount = activeCount,
                            isEditing = isEditing,
                            onClick = { onSelectRouteDetail(ruta.id) },
                            onRemove = {
                                favoriteRouteIds = AuthRepository.toggleFavoriteRouteId(context, ruta.id)
                            }
                        )
                    }
                    item {
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = onExploreLines,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.DirectionsBus, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Explorar o agregar más rutas", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Lugares y destinos guardados",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(onClick = { showAddDestinationDialog = true }) {
                            Icon(Icons.Default.AddLocationAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Agregar destino", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (filteredDestinations.isEmpty()) {
                    item {
                        G07EmptyState(
                            title = "No hay destinos guardados para este filtro",
                            buttonText = "Agregar destino",
                            onAction = { showAddDestinationDialog = true }
                        )
                    }
                } else {
                    itemsIndexed(filteredDestinations, key = { idx, it -> "${idx}_${it.title}_${it.address}" }) { _, dest ->
                        FavoriteDestinationCard(
                            destination = dest,
                            isEditing = isEditing,
                            onClick = { onSelectDestination(dest.title) },
                            onRemove = {
                                val updated = favoriteDestinations.filterNot { it.title == dest.title && it.address == dest.address }
                                AuthRepository.saveFavoriteDestinations(context, updated)
                                favoriteDestinations = updated
                            }
                        )
                    }
                }
            }
            item {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (showAddDestinationDialog) {
        var newTitle by remember { mutableStateOf("") }
        var newCategory by remember { mutableStateOf("Estudio") }
        var newAddress by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddDestinationDialog = false },
            title = { Text("Guardar nuevo destino", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newTitle,
                        onValueChange = { newTitle = it },
                        label = { Text("Nombre (ej. Campus Tecsup)") },
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Hogar", "Estudio", "Comercial", "Trabajo").forEach { cat ->
                            FilterChipItem(
                                label = cat,
                                isSelected = newCategory == cat,
                                onClick = { newCategory = cat }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = newAddress,
                        onValueChange = { newAddress = it },
                        label = { Text("Dirección o referencia en Trujillo") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newTitle.isNotBlank()) {
                            val item = AuthRepository.SavedDestinationDto(
                                title = newTitle.trim(),
                                category = newCategory,
                                address = newAddress.trim().ifEmpty { "Trujillo · Ruta Nuevo California" }
                            )
                            val updated = favoriteDestinations + item
                            AuthRepository.saveFavoriteDestinations(context, updated)
                            favoriteDestinations = updated
                            showAddDestinationDialog = false
                        }
                    }
                ) {
                    Text("Guardar", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDestinationDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
fun G07EmptyState(title: String, buttonText: String, onAction: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(Icons.Default.BookmarkBorder, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(56.dp))
        Spacer(modifier = Modifier.height(12.dp))
        Text(title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Spacer(modifier = Modifier.height(14.dp))
        Button(
            onClick = onAction,
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(buttonText, color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun SavedNuevoCaliforniaRouteCard(
    ruta: Ruta,
    activeBusesCount: Int,
    isEditing: Boolean,
    onClick: () -> Unit,
    onRemove: () -> Unit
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
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LineBadge(code = ruta.letra, type = "MICRO", colorHex = ruta.color, size = 48.dp)

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Línea ${ruta.letra} · ${ruta.sentido ?: "Ida"} (Nuevo California)",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(onClick = onRemove, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = if (isEditing) Icons.Default.DeleteOutline else Icons.Default.Bookmark,
                            contentDescription = "Quitar de guardados",
                            tint = if (isEditing) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    "${ruta.origen ?: "Origen"} → ${ruta.destino ?: "Destino"}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.AccessTime, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(12.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                "Cada ${ruta.frecuenciaMin ?: 5} min",
                                fontSize = 10.sp,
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
                                "$activeBusesCount unidad(es) en vivo",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF140C04),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun iconForCategory(category: String): ImageVector {
    return when (category.lowercase()) {
        "hogar" -> Icons.Default.Home
        "estudio" -> Icons.Default.School
        "comercial" -> Icons.Default.ShoppingBag
        "trabajo" -> Icons.Default.Work
        else -> Icons.Default.Place
    }
}

@Composable
fun FavoriteDestinationCard(
    destination: AuthRepository.SavedDestinationDto,
    isEditing: Boolean,
    onClick: () -> Unit,
    onRemove: () -> Unit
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
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = CircleShape,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(iconForCategory(destination.category), contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(22.dp))
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(destination.title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                destination.category,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    IconButton(onClick = onRemove, modifier = Modifier.size(24.dp)) {
                        Icon(
                            imageVector = if (isEditing) Icons.Default.DeleteOutline else Icons.Default.Bookmark,
                            contentDescription = "Guardado",
                            tint = if (isEditing) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(destination.address, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
