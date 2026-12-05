package com.miempresa.rutatrujillo.feature.mapa.data

import retrofit2.http.GET
import retrofit2.http.Query

data class UnidadPosicionDto(
    val viajeId: Long,
    val unidadId: Long,
    val rutaId: Long,
    val letra: String,
    val sentido: String?,
    val color: String? = "#2E7A5C",
    val placa: String? = null,
    val numeroPadron: String? = null,
    val conductorNombre: String? = null,
    val lat: Double,
    val lng: Double,
    val velocidadKmh: Float?,
    val rumboGrados: Int?,
    val registradoEn: String?,
    val enVivo: Boolean = true,
    val proximoParadero: String? = null,
    val etaMin: Int? = null,
    val ocupacion: String? = "LIBRE"
)

data class OcupacionRequest(
    val ocupacion: String
)

data class ColaborativoBusRequest(
    val sessionKey: String,
    val rutaId: Long,
    val letra: String,
    val sentido: String = "IDA",
    val color: String = "#A855F7",
    val lat: Double,
    val lng: Double,
    val velocidadKmh: Float = 0f,
    val rumboGrados: Int = 0,
    val ocupacion: String = "LIBRE"
)

data class ParaderoSeguridadDto(
    val paraderoId: Long,
    val nombre: String,
    val lat: Double,
    val lng: Double,
    val iluminado: Boolean = true,
    val serenazgo: Boolean = true,
    val comerciosCerca: Boolean = true,
    val calificacion: Double = 4.7,
    val totalReportes: Int = 20,
    val nivelSeguridad: String = "ALTO",
    val recomendacion: String = "Paradero iluminado y seguro"
)

data class ParaderoSeguridadRequest(
    val paraderoId: Long,
    val nombre: String,
    val lat: Double? = null,
    val lng: Double? = null,
    val iluminado: Boolean = true,
    val serenazgo: Boolean = true,
    val comerciosCerca: Boolean = true,
    val calificacion: Int = 5
)

data class PasajeroEsperandoRequest(
    val pasajeroKey: String,
    val nombre: String,
    val rutaId: Long,
    val letra: String,
    val lat: Double,
    val lng: Double,
    val cantidadPersonas: Int = 1,
    val paraderoCercano: String? = null
)

data class PasajeroEsperandoDto(
    val id: Long,
    val pasajeroKey: String,
    val nombre: String,
    val rutaId: Long?,
    val letra: String?,
    val sentido: String?,
    val lat: Double,
    val lng: Double,
    val cantidadPersonas: Int = 1,
    val paraderoNombre: String?,
    val tiempoEspera: String?,
    val enVivoApp: Boolean = false
)

interface UnidadesApi {
    @GET("unidades/posicion")
    suspend fun getPosicionesUnidades(@Query("rutaId") rutaId: Long? = null): List<UnidadPosicionDto>
}
