package com.miempresa.rutatrujillo.data.api

import android.os.Build
import com.miempresa.rutatrujillo.data.model.*
import com.miempresa.rutatrujillo.feature.mapa.data.ColaborativoBusRequest
import com.miempresa.rutatrujillo.feature.mapa.data.OcupacionRequest
import com.miempresa.rutatrujillo.feature.mapa.data.ParaderoSeguridadDto
import com.miempresa.rutatrujillo.feature.mapa.data.ParaderoSeguridadRequest
import com.miempresa.rutatrujillo.feature.mapa.data.PasajeroEsperandoDto
import com.miempresa.rutatrujillo.feature.mapa.data.PasajeroEsperandoRequest
import com.miempresa.rutatrujillo.feature.mapa.data.UnidadPosicionDto
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.*
import java.util.concurrent.TimeUnit

interface RutaTrujilloApi {
    @GET("rutas")
    suspend fun getRutas(
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 20,
        @Query("empresaId") empresaId: Long? = null,
        @Query("lineaId") lineaId: Long? = null
    ): PageResponse<Ruta>

    @GET("rutas/{id}/coordenadas")
    suspend fun getRutaCoordenadas(@Path("id") rutaId: Long): GeoJsonFeature

    @GET("paraderos")
    suspend fun getParaderos(@Query("rutaId") rutaId: Long? = null): List<Paradero>

    @GET("paraderos/cercanos")
    suspend fun getParaderosCercanos(
        @Query("lat") lat: Double,
        @Query("lng") lng: Double,
        @Query("limite") limite: Int = 3
    ): List<ParaderoCercano>

    @POST("rutas/buscar")
    suspend fun buscarRutas(@Body request: BuscarRutaRequest): List<RutaSugerida>

    @GET("alertas")
    suspend fun getAlertas(
        @Query("rutaId") rutaId: Long? = null,
        @Query("tipo") tipo: String? = null
    ): List<AlertaRutaDto>

    @POST("alertas/pasajero")
    suspend fun reportarIncidenciaRuta(
        @Body request: com.miempresa.rutatrujillo.feature.conductor.data.IncidenciaRequest
    ): AlertaRutaDto

    @GET("unidades/posicion")
    suspend fun getPosicionesUnidades(
        @Query("rutaId") rutaId: Long? = null
    ): List<UnidadPosicionDto>

    @POST("unidades/colaborativo")
    suspend fun registrarBusColaborativo(
        @Body request: ColaborativoBusRequest
    ): UnidadPosicionDto

    @DELETE("unidades/colaborativo/{sessionKey}")
    suspend fun retirarBusColaborativo(
        @Path("sessionKey") sessionKey: String
    )

    @GET("unidades/pasajeros-esperando")
    suspend fun getPasajerosEsperando(
        @Query("rutaId") rutaId: Long? = null
    ): List<PasajeroEsperandoDto>

    @POST("unidades/pasajeros-esperando")
    suspend fun registrarPasajeroEsperando(
        @Body request: PasajeroEsperandoRequest
    ): PasajeroEsperandoDto

    @DELETE("unidades/pasajeros-esperando/{pasajeroKey}")
    suspend fun retirarPasajeroEsperando(
        @Path("pasajeroKey") pasajeroKey: String
    )

    @POST("unidades/{unidadId}/ocupacion")
    suspend fun actualizarOcupacionUnidad(
        @Path("unidadId") unidadId: Long,
        @Body request: OcupacionRequest
    ): UnidadPosicionDto

    @GET("unidades/paraderos-seguros")
    suspend fun getParaderosSeguros(): List<ParaderoSeguridadDto>

    @POST("unidades/paraderos-seguros")
    suspend fun calificarParaderoSeguro(
        @Body request: ParaderoSeguridadRequest
    ): ParaderoSeguridadDto

    companion object {
        const val API_KEY = "transport_api_key_dev_9a8f7c6e5d4b3a2f1e0d9c8b7a6f5e4d"

        private fun isEmulator(): Boolean {
            return (Build.FINGERPRINT.startsWith("generic")
                    || Build.FINGERPRINT.startsWith("unknown")
                    || Build.MODEL.contains("google_sdk")
                    || Build.MODEL.contains("Emulator")
                    || Build.MODEL.contains("Android SDK built for")
                    || Build.MANUFACTURER.contains("Genymotion")
                    || (Build.BRAND.startsWith("generic") && Build.DEVICE.startsWith("generic"))
                    || "google_sdk" == Build.PRODUCT
                    || Build.PRODUCT.contains("sdk_gphone"))
        }

        // Conectado a la API de Spring Boot desplegada en Render Cloud (funciona desde cualquier red Wi-Fi o datos móviles 4G/5G)
        var BASE_URL: String = "https://transporte-california-api.onrender.com/api/v1/"

        fun getWebBaseUrl(): String {
            return "https://gestion-transporte-california.onrender.com"
        }

        fun createOkHttpClient(tokenProvider: (() -> String?)? = null): OkHttpClient {
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
            return OkHttpClient.Builder()
                .connectTimeout(35, TimeUnit.SECONDS)
                .readTimeout(35, TimeUnit.SECONDS)
                .writeTimeout(35, TimeUnit.SECONDS)
                .addInterceptor(logging)
                .addInterceptor { chain ->
                    val builder = chain.request().newBuilder()
                        .addHeader("X-API-Key", API_KEY)
                    val token = tokenProvider?.invoke()
                    if (!token.isNullOrBlank()) {
                        builder.addHeader("Authorization", "Bearer $token")
                    }
                    chain.proceed(builder.build())
                }
                .build()
        }

        fun create(): RutaTrujilloApi {
            return Retrofit.Builder()
                .baseUrl(BASE_URL)
                .client(createOkHttpClient())
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(RutaTrujilloApi::class.java)
        }
    }
}
