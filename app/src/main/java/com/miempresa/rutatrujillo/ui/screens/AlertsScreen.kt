package com.miempresa.rutatrujillo.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.miempresa.rutatrujillo.data.model.AlertaRutaDto
import com.miempresa.rutatrujillo.data.repository.RutaRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class AlertItem(
    val id: Long,
    val title: String,
    val description: String,
    val type: String, // "Desvío" or "Tráfico"
    val timestamp: String,
    val severityColor: Color,
    val location: String? = null
)

private fun AlertaRutaDto.toAlertItem(): AlertItem {
    val catLower = (categoria ?: "").lowercase()
    val tipoUpper = (tipo ?: "").uppercase()
    val isDesvio = tipoUpper == "DESVIOS" || catLower in listOf("roadblock", "accident", "delay")
    val typeLabel = if (isDesvio) "Desvío" else "Tráfico"

    val sevColor = when ((severidad ?: "medium").lowercase()) {
        "critical", "high" -> Color(0xFFB4473F)
        "low" -> Color(0xFF2E7A5C)
        else -> Color(0xFF9A6312)
    }

    val routeBadge = if (!letra.isNullOrBlank()) "Línea $letra (${sentido ?: "IDA"})" else "Ruta General"
    val locText = if (!ubicacion.isNullOrBlank()) " • $ubicacion" else ""

    return AlertItem(
        id = id,
        title = titulo ?: "Incidencia en $routeBadge",
        description = "${descripcion ?: "Alerta operativa en ruta"}$locText",
        type = typeLabel,
        timestamp = "En vivo • $routeBadge",
        severityColor = sevColor,
        location = ubicacion
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlertsScreen() {
    val repository = remember { RutaRepository() }
    val scope = rememberCoroutineScope()
    var selectedCategory by remember { mutableStateOf("Todas") }
    var isRefreshing by remember { mutableStateOf(false) }

    val alertsList = remember { mutableStateListOf<AlertItem>() }

    suspend fun cargarAlertas() {
        isRefreshing = true
        try {
            val remotas = repository.getAlertas()
            alertsList.clear()
            alertsList.addAll(remotas.map { it.toAlertItem() })
        } catch (e: Exception) {
            if (alertsList.isEmpty()) {
                alertsList.add(
                    AlertItem(
                        1,
                        "Sin conexión temporal con el servidor de alertas",
                        "Verifica que transporte-api esté en ejecución para recibir incidencias en tiempo real desde Django y conductores.",
                        "Tráfico",
                        "Modo sin conexión",
                        Color(0xFF9A6312)
                    )
                )
            }
        } finally {
            isRefreshing = false
        }
    }

    // Sincronización automática en tiempo real cada 6 segundos (Django <-> API <-> App)
    LaunchedEffect(Unit) {
        while (true) {
            cargarAlertas()
            delay(6000L)
        }
    }

    val filteredAlerts = if (selectedCategory == "Todas") {
        alertsList
    } else {
        alertsList.filter { it.type == selectedCategory }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 2.dp,
            shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Alertas e incidencias",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Sincronizado en tiempo real con Central Django y Conductores",
                            fontSize = 11.sp,
                            color = Color(0xFF2E7A5C),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    IconButton(onClick = { scope.launch { cargarAlertas() } }) {
                        if (isRefreshing) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = "Actualizar alertas")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AlertFilterChip("Todas (${alertsList.size})", selectedCategory == "Todas") { selectedCategory = "Todas" }
                    AlertFilterChip("Desvíos", selectedCategory == "Desvío") { selectedCategory = "Desvío" }
                    AlertFilterChip("Tráfico / Averías", selectedCategory == "Tráfico") { selectedCategory = "Tráfico" }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (filteredAlerts.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 60.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Default.CheckCircleOutline, contentDescription = null, tint = Color(0xFF2E7A5C), modifier = Modifier.size(56.dp))
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Operación sin incidencias activas", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Cualquier incidencia registrada en el panel Django o por un conductor aparecerá aquí automáticamente.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
            } else {
                items(filteredAlerts, key = { it.id }) { alert ->
                    AlertCard(alert = alert)
                }
            }
            item {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
fun AlertFilterChip(label: String, isSelected: Boolean, onClick: () -> Unit) {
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
fun AlertCard(alert: AlertItem) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Surface(
                color = alert.severityColor.copy(alpha = 0.15f),
                shape = CircleShape,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = when (alert.type) {
                            "Desvío" -> Icons.Default.Warning
                            else -> Icons.Default.Traffic
                        },
                        contentDescription = null,
                        tint = alert.severityColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = alert.severityColor.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            alert.type,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = alert.severityColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        alert.timestamp,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = alert.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = alert.description,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 16.sp
                )
            }
        }
    }
}
