package com.miempresa.rutatrujillo.feature.conductor.data

import android.content.Context
import com.miempresa.rutatrujillo.data.api.RutaTrujilloApi
import com.miempresa.rutatrujillo.feature.cuenta.data.AuthResponse
import com.miempresa.rutatrujillo.feature.cuenta.data.SesionStore
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class ConductorSessionExpiredException : Exception("Tu sesión de conductor ha expirado. Inicia sesión nuevamente.")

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

    suspend fun loginConductor(usuario: String, pass: String): AuthResponse {
        val clean = usuario.trim()
        val soloDni = if (clean.matches(Regex("^[0-9]{8}$"))) clean else null
        return api.loginConductor(LoginConductorRequest(usuario = clean, dni = soloDni, password = pass))
    }

    suspend fun getTurnosHoy(): List<TurnoConductorDto> {
        return try {
            api.getTurnosHoy()
        } catch (e: HttpException) {
            if (e.code() == 401 || e.code() == 403) {
                throw ConductorSessionExpiredException()
            }
            throw e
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
