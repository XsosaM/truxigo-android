package com.miempresa.rutatrujillo.data.repository

import com.miempresa.rutatrujillo.data.api.RutaTrujilloApi
import com.miempresa.rutatrujillo.data.model.*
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

    private val _favoriteDestinations = MutableStateFlow<List<String>>(listOf("Mall Plaza Trujillo", "Plaza de Armas", "Universidad Nacional de Trujillo (UNT)"))
    val favoriteDestinations: StateFlow<List<String>> = _favoriteDestinations.asStateFlow()

    private val _recentSearches = MutableStateFlow<List<String>>(listOf("Óvalo Papal > Balneario Huanchaco", "Av. América Sur > Terrapuerto Trujillo"))
    val recentSearches: StateFlow<List<String>> = _recentSearches.asStateFlow()

    suspend fun getRutas(page: Int = 0, size: Int = 20, empresaId: Long? = null, lineaId: Long? = null, forceRefresh: Boolean = false): List<Ruta> {
        if (!forceRefresh && cachedRutas != null && cachedRutas!!.isNotEmpty()) {
            return cachedRutas!!
        }
        val response = api.getRutas(page = page, size = size, empresaId = empresaId, lineaId = lineaId)
        cachedRutas = response.content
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

    suspend fun getPosicionesUnidades(rutaId: Long? = null): List<UnidadPosicionDto> {
        return api.getPosicionesUnidades(rutaId = rutaId)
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
            listOf(
                ParaderoSeguridadDto(1L, "Óvalo Mansiche", -8.1018, -79.0378, true, true, true, 4.8, 34, "ALTO", "Paradero iluminado LED y Serenazgo"),
                ParaderoSeguridadDto(2L, "Av. España - Centro Histórico", -8.1095, -79.0265, true, true, true, 4.6, 28, "ALTO", "Zona comercial iluminada"),
                ParaderoSeguridadDto(3L, "U.N.T. Puerta Principal", -8.1146, -79.0385, true, true, true, 4.7, 41, "ALTO", "Vigilancia universitaria e iluminación"),
                ParaderoSeguridadDto(4L, "Óvalo Papal", -8.1225, -79.0398, true, false, true, 4.3, 19, "MEDIO", "Comercios abiertos y buena luz"),
                ParaderoSeguridadDto(5L, "Óvalo Larco", -8.1245, -79.0315, true, true, true, 4.9, 52, "ALTO", "Paradero seguro con patrullaje")
            )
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
