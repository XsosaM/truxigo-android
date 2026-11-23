package com.miempresa.rutatrujillo.feature.cuenta.data

data class RegistroPasajeroApiRequest(
    val telefonoOCorreo: String,
    val password: String,
    val aceptaTerminos: Boolean = true,
    val versionTerminos: String = "v1"
)

data class LoginPasajeroApiRequest(
    val username: String,
    val password: String
)

data class AuthPasajeroResponse(
    val token: String,
    val tipoToken: String = "Bearer",
    val expiraEnSegundos: Long = 28800,
    val username: String,
    val rol: String = "PASAJERO"
)

data class UsuarioAppDto(
    val id: Long = 1,
    val tipo: String = "PASAJERO",
    val nombre: String? = null,
    val email: String? = null,
    val telefono: String? = null,
    val fotoUrl: String? = null,
    val proveedor: String? = "PASSWORD",
    val debeCambiarPassword: Boolean = false
)

data class ConductorDataDto(
    val personalId: Long,
    val nombres: String,
    val apellidos: String,
    val licenciaCategoria: String?,
    val licenciaVencimiento: String?
)

data class AuthResponse(
    val accessToken: String,
    val refreshToken: String,
    val tokenType: String = "Bearer",
    val expiraEn: String?,
    val usuario: UsuarioAppDto,
    val conductor: ConductorDataDto? = null
)
