package com.miempresa.rutatrujillo.data.model

data class PageResponse<T>(
    val content: List<T>,
    val totalPages: Int,
    val totalElements: Long,
    val number: Int,
    val size: Int
)

data class Ruta(
    val id: Long,
    val lineaId: Long?,
    val letra: String,
    val nombre: String?,
    val empresa: String?,
    val sentido: String?,
    val tarifa: Double,
    val color: String?,
    val origen: String?,
    val destino: String?,
    val longitudM: Double?,
    val frecuenciaMin: Int?,
    val estado: String?
)

data class Paradero(
    val id: Long,
    val nombre: String,
    val referencia: String?,
    val lat: Double?,
    val lng: Double?,
    val orden: Int?,
    val tipo: String?
)

data class ParaderoCercano(
    val id: Long,
    val nombre: String,
    val distanciaM: Int,
    val rutas: List<String>
)

data class PuntoGeo(
    val lat: Double,
    val lng: Double
)

data class BuscarRutaRequest(
    val origen: PuntoGeo,
    val destino: PuntoGeo
)

data class RutaSugerida(
    val rutaId: Long,
    val letra: String,
    val sentido: String?,
    val tarifa: Double,
    val color: String?,
    val paraderoSubida: Paradero,
    val paraderoBajada: Paradero,
    val distanciaAPieM: Int,
    val tiempoAPieMin: Int,
    val paradas: Int,
    val tiempoEnBusMin: Int?,
    val tiempoTotalMin: Int,
    val etaMin: Int?,
    val enVivo: Boolean
)

data class ErrorApi(
    val timestamp: String?,
    val status: Int,
    val error: String?,
    val message: String?,
    val path: String?
)

data class GeoJsonFeature(
    val type: String,
    val properties: GeoJsonProperties?,
    val geometry: GeoJsonGeometry
)

data class GeoJsonProperties(
    val rutaId: Long?,
    val letra: String?,
    val sentido: String?
)

data class GeoJsonGeometry(
    val type: String,
    val coordinates: List<List<Double>> // [longitude, latitude]
)

data class AlertaRutaDto(
    val id: Long,
    val incidenciaId: Long?,
    val rutaId: Long?,
    val letra: String?,
    val sentido: String?,
    val tipo: String?,
    val categoria: String?,
    val severidad: String?,
    val titulo: String?,
    val descripcion: String?,
    val ubicacion: String?,
    val vigenteDesde: String?,
    val vigenteHasta: String?,
    val activa: Boolean = true
)
