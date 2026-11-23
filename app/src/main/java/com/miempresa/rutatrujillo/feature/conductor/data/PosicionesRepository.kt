package com.miempresa.rutatrujillo.feature.conductor.data

import android.content.Context
import com.google.android.gms.maps.model.LatLng
import com.miempresa.rutatrujillo.data.api.RutaTrujilloApi
import com.miempresa.rutatrujillo.feature.conductor.local.ConductorDatabase
import com.miempresa.rutatrujillo.feature.conductor.local.PosicionPendiente
import com.miempresa.rutatrujillo.feature.cuenta.data.SesionStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PosicionesRepository(context: Context) {
    private val appContext = context.applicationContext
    private val db = ConductorDatabase.getInstance(appContext)
    private val posicionesDao = db.posicionesDao()
    private val sesionStore = SesionStore(appContext)

    private val api: ConductorApi by lazy {
        Retrofit.Builder()
            .baseUrl(RutaTrujilloApi.BASE_URL)
            .client(RutaTrujilloApi.createOkHttpClient { sesionStore.getConductorAccessToken() })
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ConductorApi::class.java)
    }

    val estadoTransmision: StateFlow<String> = _sharedEstadoTransmision.asStateFlow()
    val ultimaPosicion: StateFlow<LatLng?> = _sharedUltimaPosicion.asStateFlow()

    suspend fun encolar(posicion: PosicionPendiente) {
        _sharedUltimaPosicion.value = LatLng(posicion.lat, posicion.lng)
        posicionesDao.insertar(posicion)
    }

    suspend fun enviarPendientes(turnoId: Int) {
        val pendientes = posicionesDao.getPendientesPorTurno(turnoId)
        if (pendientes.isEmpty()) return

        val items = pendientes.map { p ->
            PosicionItem(
                lat = p.lat,
                lng = p.lng,
                velocidadKmh = p.velocidadKmh,
                rumboGrados = p.rumboGrados,
                precisionM = p.precisionM,
                registradoEn = p.registradoEn
            )
        }

        try {
            api.enviarPosiciones(PosicionesRequest(turnoId = turnoId, posiciones = items))
            posicionesDao.borrarPorIds(pendientes.map { it.id })
            val ultimo = pendientes.last()
            _sharedUltimaPosicion.value = LatLng(ultimo.lat, ultimo.lng)
            _sharedEstadoTransmision.value = "GPS en vivo · ${items.size} enviada(s) a central"
        } catch (e: Exception) {
            val count = posicionesDao.getCantidadPendientes(turnoId)
            _sharedEstadoTransmision.value = "Sin red · $count posición(es) en cola"
        }
    }

    suspend fun transmitirPuntoDirecto(turnoId: Int, lat: Double, lng: Double, velocidadKmh: Float = 28f, rumboGrados: Int = 90) {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", Locale.US)
        encolar(
            PosicionPendiente(
                turnoId = turnoId,
                lat = lat,
                lng = lng,
                velocidadKmh = velocidadKmh,
                rumboGrados = rumboGrados,
                precisionM = 8f,
                registradoEn = fmt.format(Date())
            )
        )
        enviarPendientes(turnoId)
    }

    companion object {
        private val _sharedEstadoTransmision = MutableStateFlow("GPS activo · Transmitiendo cada 5 s")
        private val _sharedUltimaPosicion = MutableStateFlow<LatLng?>(null)
    }
}
