package com.miempresa.rutatrujillo.feature.cuenta.data

import android.content.Context
import android.content.SharedPreferences

class SesionStore(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("ruta_trujillo_session_prefs", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_PASAJERO_ACCESS = "pasajero_access"
        private const val KEY_PASAJERO_REFRESH = "pasajero_refresh"
        private const val KEY_PASAJERO_NOMBRE = "pasajero_nombre"
        private const val KEY_PASAJERO_EMAIL = "pasajero_email"
        private const val KEY_PASAJERO_FOTO = "pasajero_foto"

        private const val KEY_CONDUCTOR_ACCESS = "conductor_access"
        private const val KEY_CONDUCTOR_REFRESH = "conductor_refresh"
        private const val KEY_CONDUCTOR_DNI = "conductor_dni"
        private const val KEY_CONDUCTOR_NOMBRE = "conductor_nombre"
        private const val KEY_CONDUCTOR_TURNO_ACTIVO = "conductor_turno_activo"
    }

    fun guardarSesionPasajeroToken(response: AuthPasajeroResponse) {
        prefs.edit().apply {
            putString(KEY_PASAJERO_ACCESS, response.token)
            putString(KEY_PASAJERO_EMAIL, response.username)
            apply()
        }
    }

    fun guardarSesionPasajero(authResponse: AuthResponse) {
        prefs.edit().apply {
            putString(KEY_PASAJERO_ACCESS, authResponse.accessToken)
            putString(KEY_PASAJERO_REFRESH, authResponse.refreshToken)
            putString(KEY_PASAJERO_NOMBRE, authResponse.usuario.nombre)
            putString(KEY_PASAJERO_EMAIL, authResponse.usuario.email)
            putString(KEY_PASAJERO_FOTO, authResponse.usuario.fotoUrl)
            apply()
        }
    }

    fun getPasajeroAccessToken(): String? = prefs.getString(KEY_PASAJERO_ACCESS, null)
    fun getPasajeroRefreshToken(): String? = prefs.getString(KEY_PASAJERO_REFRESH, null)

    fun tieneSesionPasajero(): Boolean = !getPasajeroAccessToken().isNullOrEmpty()

    fun borrarSesionPasajero() {
        prefs.edit().apply {
            remove(KEY_PASAJERO_ACCESS)
            remove(KEY_PASAJERO_REFRESH)
            remove(KEY_PASAJERO_NOMBRE)
            remove(KEY_PASAJERO_EMAIL)
            remove(KEY_PASAJERO_FOTO)
            apply()
        }
    }

    fun guardarSesionConductor(authResponse: AuthResponse) {
        val nombreCompleto = "${authResponse.conductor?.nombres ?: ""} ${authResponse.conductor?.apellidos ?: ""}".trim()
            .ifBlank { authResponse.usuario.nombre }
        prefs.edit().apply {
            putString(KEY_CONDUCTOR_ACCESS, authResponse.accessToken)
            putString(KEY_CONDUCTOR_REFRESH, authResponse.refreshToken)
            putString(KEY_CONDUCTOR_NOMBRE, nombreCompleto)
            putString(KEY_CONDUCTOR_DNI, authResponse.usuario.email ?: "")
            apply()
        }
    }

    fun getConductorAccessToken(): String? = prefs.getString(KEY_CONDUCTOR_ACCESS, null)
    fun getConductorRefreshToken(): String? = prefs.getString(KEY_CONDUCTOR_REFRESH, null)
    fun getConductorNombre(): String = prefs.getString(KEY_CONDUCTOR_NOMBRE, "") ?: ""
    fun getConductorUsuario(): String = prefs.getString(KEY_CONDUCTOR_DNI, "") ?: ""

    fun tieneSesionConductor(): Boolean = !getConductorAccessToken().isNullOrEmpty()

    fun guardarTurnoActivoConductor(turnoId: Int) {
        prefs.edit().putInt(KEY_CONDUCTOR_TURNO_ACTIVO, turnoId).apply()
    }

    fun getTurnoActivoConductor(): Int = prefs.getInt(KEY_CONDUCTOR_TURNO_ACTIVO, -1)

    fun borrarTurnoActivoConductor() {
        prefs.edit().remove(KEY_CONDUCTOR_TURNO_ACTIVO).apply()
    }

    fun borrarSesionConductor() {
        prefs.edit().apply {
            remove(KEY_CONDUCTOR_ACCESS)
            remove(KEY_CONDUCTOR_REFRESH)
            remove(KEY_CONDUCTOR_NOMBRE)
            remove(KEY_CONDUCTOR_TURNO_ACTIVO)
            apply()
        }
    }
}
