package com.miempresa.rutatrujillo.data.repository

import com.miempresa.rutatrujillo.data.api.RutaTrujilloApi
import com.miempresa.rutatrujillo.data.model.*
import com.miempresa.rutatrujillo.feature.mapa.data.ColaborativoBusRequest
import com.miempresa.rutatrujillo.feature.mapa.data.OcupacionRequest
import com.miempresa.rutatrujillo.feature.mapa.data.ParaderoSeguridadDto
import com.miempresa.rutatrujillo.feature.mapa.data.ParaderoSeguridadRequest
import com.miempresa.rutatrujillo.feature.mapa.data.PasajeroEsperandoDto
import com.miempresa.rutatrujillo.feature.mapa.data.PasajeroEsperandoRequest
import com.miempresa.rutatrujillo.feature.mapa.data.UnidadPosicionDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

class RutaRepository(private val api: RutaTrujilloApi = RutaTrujilloApi.create()) {

    companion object {
        // Caché en memoria compartida para Modo Ahorro de Datos (evita re-descargar GeoJSON pesado)
        private var cachedRutas: List<Ruta>? = null
        private val cachedCoordenadas = ConcurrentHashMap<Long, GeoJsonFeature>()
        private val cachedParaderos = ConcurrentHashMap<Long, List<Paradero>>()
        private var cachedParaderosSeguros: List<ParaderoSeguridadDto>? = null
    }

    private val _favoriteLines = MutableStateFlow<List<Ruta>>(emptyList())
    val favoriteLines: StateFlow<List<Ruta>> = _favoriteLines.asStateFlow()

    private val _favoriteDestinations = MutableStateFlow<List<String>>(emptyList())
    val favoriteDestinations: StateFlow<List<String>> = _favoriteDestinations.asStateFlow()

    private val _recentSearches = MutableStateFlow<List<String>>(emptyList())
    val recentSearches: StateFlow<List<String>> = _recentSearches.asStateFlow()

    suspend fun getRutas(page: Int = 0, size: Int = 20, empresaId: Long? = null, lineaId: Long? = null, forceRefresh: Boolean = false): List<Ruta> {
        val sinFiltros = page == 0 && size == 20 && empresaId == null && lineaId == null
        if (!forceRefresh && sinFiltros && cachedRutas != null && cachedRutas!!.isNotEmpty()) {
            return cachedRutas!!
        }
        val response = api.getRutas(page = page, size = size, empresaId = empresaId, lineaId = lineaId)
        if (sinFiltros) {
            cachedRutas = response.content
        }
        return response.content
    }

    suspend fun getRutaCoordenadas(rutaId: Long, forceRefresh: Boolean = false): GeoJsonFeature? {
        if (!forceRefresh && cachedCoordenadas.containsKey(rutaId)) {
            return cachedCoordenadas[rutaId]
        }
        val feat = api.getRutaCoordenadas(rutaId)
        cachedCoordenadas[rutaId] = feat
        return feat
    }

    suspend fun getParaderos(rutaId: Long? = null, forceRefresh: Boolean = false): List<Paradero> {
        val key = rutaId ?: -1L
        if (!forceRefresh && cachedParaderos.containsKey(key)) {
            return cachedParaderos[key]!!
        }
        val list = api.getParaderos(rutaId)
        cachedParaderos[key] = list
        return list
    }

    suspend fun getParaderosCercanos(lat: Double, lng: Double, limite: Int = 3): List<ParaderoCercano> {
        return api.getParaderosCercanos(lat, lng, limite)
    }

    suspend fun buscarRutas(origen: PuntoGeo, destino: PuntoGeo): List<RutaSugerida> {
        return api.buscarRutas(BuscarRutaRequest(origen, destino))
    }

    suspend fun getAlertas(rutaId: Long? = null, tipo: String? = null): List<AlertaRutaDto> {
        return api.getAlertas(rutaId = rutaId, tipo = tipo)
    }

    suspend fun reportarIncidenciaRuta(tipo: String, descripcion: String, turnoId: Int = 1): AlertaRutaDto {
        return api.reportarIncidenciaRuta(
            com.miempresa.rutatrujillo.feature.conductor.data.IncidenciaRequest(
                turnoId = turnoId,
                tipo = tipo,
                descripcion = descripcion.ifBlank { null },
                lat = -8.1116,
                lng = -79.0287
            )
        )
    }

    suspend fun getPosicionesUnidades(rutaId: Long? = null): List<UnidadPosicionDto> {
        return api.getPosicionesUnidades(rutaId = rutaId)
    }

    suspend fun registrarBusColaborativo(request: ColaborativoBusRequest): UnidadPosicionDto {
        return api.registrarBusColaborativo(request)
    }

    suspend fun retirarBusColaborativo(sessionKey: String) {
        api.retirarBusColaborativo(sessionKey)
    }

    suspend fun getPasajerosEsperando(rutaId: Long? = null): List<PasajeroEsperandoDto> {
        return api.getPasajerosEsperando(rutaId = rutaId)
    }

    suspend fun registrarPasajeroEsperando(request: PasajeroEsperandoRequest): PasajeroEsperandoDto {
        return api.registrarPasajeroEsperando(request)
    }

    suspend fun retirarPasajeroEsperando(pasajeroKey: String) {
        api.retirarPasajeroEsperando(pasajeroKey)
    }

    suspend fun actualizarOcupacionUnidad(unidadId: Long, ocupacion: String): UnidadPosicionDto {
        return api.actualizarOcupacionUnidad(unidadId, OcupacionRequest(ocupacion))
    }

    suspend fun getParaderosSeguros(forceRefresh: Boolean = false): List<ParaderoSeguridadDto> {
        if (!forceRefresh && cachedParaderosSeguros != null) {
            return cachedParaderosSeguros!!
        }
        return try {
            val res = api.getParaderosSeguros()
            cachedParaderosSeguros = res
            res
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun calificarParaderoSeguro(request: ParaderoSeguridadRequest): ParaderoSeguridadDto {
        val updated = api.calificarParaderoSeguro(request)
        cachedParaderosSeguros = null
        return updated
    }

    fun toggleFavoriteLine(ruta: Ruta) {
        val current = _favoriteLines.value.toMutableList()
        if (current.any { it.id == ruta.id }) {
            current.removeAll { it.id == ruta.id }
        } else {
            current.add(ruta)
        }
        _favoriteLines.value = current
    }

    fun addRecentSearch(search: String) {
        val current = _recentSearches.value.toMutableList()
        if (!current.contains(search)) {
            current.add(0, search)
            _recentSearches.value = current
        }
    }

    fun clearRecentSearches() {
        _recentSearches.value = emptyList()
    }
}
