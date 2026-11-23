package com.miempresa.rutatrujillo.feature.cuenta.data

import retrofit2.http.*

interface CuentaApi {
    @POST("auth/pasajeros/registro")
    suspend fun registroPasajero(@Body request: RegistroPasajeroApiRequest): AuthPasajeroResponse

    @POST("auth/pasajeros/login")
    suspend fun loginPasajero(@Body request: LoginPasajeroApiRequest): AuthPasajeroResponse

    @GET("app/me")
    suspend fun getMe(): UsuarioAppDto
}
