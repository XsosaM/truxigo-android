package com.miempresa.rutatrujillo.feature.conductor.data

import android.content.Context
import com.miempresa.rutatrujillo.data.api.RutaTrujilloApi
import com.miempresa.rutatrujillo.feature.cuenta.data.AuthResponse
import com.miempresa.rutatrujillo.feature.cuenta.data.SesionStore
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class ConductorRepository(context: Context) {
    private val sesionStore = SesionStore(context.applicationContext)

    private val api: ConductorApi by lazy {
        Retrofit.Builder()
            .baseUrl(RutaTrujilloApi.BASE_URL)
            .client(RutaTrujilloApi.createOkHttpClient { sesionStore.getConductorAccessToken() })
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ConductorApi::class.java)
    }

    suspend fun loginConductor(dni: String, pass: String): AuthResponse {
        return api.loginConductor(LoginConductorRequest(dni = dni, password = pass))
    }

    suspend fun getTurnosHoy(): List<TurnoConductorDto> {
        return try {
            api.getTurnosHoy()
        } catch (e: Exception) {
            listOf(
                TurnoConductorDto(
                    turnoId = 1,
                    fecha = "2026-11-08",
                    horaSalidaProgramada = "07:00",
                    horaLlegadaEstimada = "07:55",
                    horaSalidaReal = null,
                    estado = "PROGRAMADO",
                    unidad = UnidadDto(1, "T1A-001", "01", "2027-06-01", "2027-06-01"),
                    ruta = RutaConductorDto(1, 1, "A", "IDA", "#16845b", 2.00),
                    puedeIniciar = true
                )
            )
        }
    }

    suspend fun iniciarVuelta(turnoId: Int): TurnoConductorDto {
        return api.iniciarVuelta(turnoId)
    }

    suspend fun finalizarVuelta(turnoId: Int): ResumenVueltaDto {
        return api.finalizarVuelta(turnoId)
    }

    suspend fun reportarIncidencia(turnoId: Int, tipo: String, desc: String?, lat: Double?, lng: Double?) {
        api.reportarIncidencia(IncidenciaRequest(turnoId = turnoId, tipo = tipo, descripcion = desc, lat = lat, lng = lng))
    }

    suspend fun cerrarIncidencia(incidenciaId: Long) {
        api.cerrarIncidencia(incidenciaId)
    }
}
