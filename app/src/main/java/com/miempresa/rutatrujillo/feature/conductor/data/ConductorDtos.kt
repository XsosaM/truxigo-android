package com.miempresa.rutatrujillo.feature.conductor.data

data class LoginConductorRequest(
    val usuario: String,
    val dni: String? = null,
    val password: String
)

data class UnidadDto(
    val id: Long,
    val placa: String,
    val numeroPadron: String?,
    val soatVencimiento: String?,
    val revisionTecnicaVencimiento: String?
)

data class RutaConductorDto(
    val id: Long,
    val lineaId: Long?,
    val letra: String,
    val sentido: String?,
    val color: String?,
    val tarifa: Double
)

data class TurnoConductorDto(
    val turnoId: Int,
    val fecha: String?,
    val horaSalidaProgramada: String?,
    val horaLlegadaEstimada: String?,
    val horaSalidaReal: String?,
    val estado: String,
    val unidad: UnidadDto?,
    val ruta: RutaConductorDto?,
    val puedeIniciar: Boolean = true,
    val motivoNoPuedeIniciar: String? = null,
    val incidenciaActivaId: Long? = null
)

data class ResumenVueltaDto(
    val turnoId: Int,
    val horaSalidaReal: String?,
    val horaLlegadaReal: String?,
    val duracionMin: Int,
    val diferenciaMin: Int,
    val cumplioHorario: Boolean
)

data class PosicionItem(
    val lat: Double,
    val lng: Double,
    val velocidadKmh: Float?,
    val rumboGrados: Int?,
    val precisionM: Float?,
    val registradoEn: String
)

data class PosicionesRequest(
    val turnoId: Int,
    val posiciones: List<PosicionItem>
)

data class IncidenciaRequest(
    val turnoId: Int,
    val tipo: String,
    val descripcion: String?,
    val lat: Double?,
    val lng: Double?
)
