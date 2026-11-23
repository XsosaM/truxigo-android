package com.miempresa.rutatrujillo.feature.conductor.data

import com.miempresa.rutatrujillo.feature.cuenta.data.AuthResponse
import retrofit2.http.*

interface ConductorApi {
    @POST("conductor/auth/login")
    suspend fun loginConductor(@Body request: LoginConductorRequest): AuthResponse

    @GET("conductor/turnos-hoy")
    suspend fun getTurnosHoy(): List<TurnoConductorDto>

    @POST("conductor/vueltas/{turnoId}/iniciar")
    suspend fun iniciarVuelta(@Path("turnoId") turnoId: Int): TurnoConductorDto

    @POST("conductor/vueltas/{turnoId}/finalizar")
    suspend fun finalizarVuelta(@Path("turnoId") turnoId: Int): ResumenVueltaDto

    @POST("conductor/posiciones")
    suspend fun enviarPosiciones(@Body request: PosicionesRequest)

    @POST("conductor/incidencias")
    suspend fun reportarIncidencia(@Body request: IncidenciaRequest)

    @POST("conductor/incidencias/{id}/cerrar")
    suspend fun cerrarIncidencia(@Path("id") incidenciaId: Long)
}
