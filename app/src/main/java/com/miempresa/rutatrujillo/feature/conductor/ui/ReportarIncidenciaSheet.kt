package com.miempresa.rutatrujillo.feature.conductor.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportarIncidenciaSheet(
    onDismiss: () -> Unit,
    onReportar: (tipo: String, descripcion: String) -> Unit
) {
    var tipoSeleccionado by remember { mutableStateOf("TRAFICO_PESADO") }
    var descripcion by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .navigationBarsPadding()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Reportar incidencia en ruta", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text("Tipo de incidencia:", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                FilterChip(selected = tipoSeleccionado == "TRAFICO_PESADO", onClick = { tipoSeleccionado = "TRAFICO_PESADO" }, label = { Text("Tráfico") })
                FilterChip(selected = tipoSeleccionado == "DESVIO", onClick = { tipoSeleccionado = "DESVIO" }, label = { Text("Desvío") })
                FilterChip(selected = tipoSeleccionado == "AVERIA", onClick = { tipoSeleccionado = "AVERIA" }, label = { Text("Avería") })
                FilterChip(selected = tipoSeleccionado == "CHOQUE", onClick = { tipoSeleccionado = "CHOQUE" }, label = { Text("Accidente") })
                FilterChip(selected = tipoSeleccionado == "OTRO", onClick = { tipoSeleccionado = "OTRO" }, label = { Text("Otro") })
            }

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = descripcion,
                onValueChange = { if (it.length <= 500) descripcion = it },
                label = { Text("Detalle o ubicación (ej. Obras en Av. España)") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(modifier = Modifier.height(22.dp))

            Button(
                onClick = { onReportar(tipoSeleccionado, descripcion) },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                Text("Publicar incidencia", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 15.sp)
            }
        }
    }
}
