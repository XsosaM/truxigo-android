package com.miempresa.rutatrujillo.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.miempresa.rutatrujillo.data.api.RutaTrujilloApi
import com.miempresa.rutatrujillo.feature.cuenta.data.*
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object AuthRepository {
    private const val PREF_NAME = "ruta_trujillo_auth"
    private const val KEY_REGISTERED = "is_registered"
    private const val KEY_CONTACT = "contact"
    private const val KEY_PASSWORD = "password"
    private const val KEY_NAME = "name"
    private const val KEY_LASTNAME = "lastname"
    private const val KEY_CITY = "city"
    private const val KEY_THEME = "app_theme" // 0 = Sistema, 1 = Claro, 2 = Oscuro

    private fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
    }

    private val api: CuentaApi by lazy {
        Retrofit.Builder()
            .baseUrl(RutaTrujilloApi.BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(CuentaApi::class.java)
    }

    suspend fun registerPasajeroApi(
        context: Context,
        contact: String,
        pass: String,
        aceptaTerminos: Boolean = true
    ): AuthPasajeroResponse {
        val request = RegistroPasajeroApiRequest(
            telefonoOCorreo = contact,
            password = pass,
            aceptaTerminos = aceptaTerminos,
            versionTerminos = "v1"
        )
        val response = api.registroPasajero(request)
        SesionStore(context).guardarSesionPasajeroToken(response)
        val prefs = getPrefs(context)
        prefs.edit().apply {
            putBoolean(KEY_REGISTERED, true)
            putString(KEY_CONTACT, response.username)
            apply()
        }
        return response
    }

    suspend fun loginPasajeroApi(
        context: Context,
        username: String,
        pass: String
    ): AuthPasajeroResponse {
        val request = LoginPasajeroApiRequest(
            username = username,
            password = pass
        )
        val response = api.loginPasajero(request)
        SesionStore(context).guardarSesionPasajeroToken(response)
        val prefs = getPrefs(context)
        prefs.edit().apply {
            putBoolean(KEY_REGISTERED, true)
            putString(KEY_CONTACT, response.username)
            apply()
        }
        return response
    }

    fun registerUser(context: Context, contact: String, pass: String, name: String = "Usuario", lastName: String = "Nuevo California", city: String = "Trujillo") {
        val prefs = getPrefs(context)
        prefs.edit().apply {
            putBoolean(KEY_REGISTERED, true)
            putString(KEY_CONTACT, contact)
            putString(KEY_PASSWORD, pass)
            putString(KEY_NAME, name)
            putString(KEY_LASTNAME, lastName)
            putString(KEY_CITY, city)
            apply()
        }
    }

    fun loginUser(context: Context, contact: String, pass: String): Boolean {
        val prefs = getPrefs(context)
        val savedContact = prefs.getString(KEY_CONTACT, "")
        val savedPass = prefs.getString(KEY_PASSWORD, "")
        
        if (savedContact.isNullOrEmpty() || savedPass.isNullOrEmpty()) {
            return false
        }
        val success = contact == savedContact && pass == savedPass
        if (success) {
            prefs.edit().putBoolean(KEY_REGISTERED, true).apply()
        }
        return success
    }

    fun isLoggedIn(context: Context): Boolean {
        return getPrefs(context).getBoolean(KEY_REGISTERED, false) || SesionStore(context).tieneSesionPasajero()
    }

    fun logout(context: Context) {
        val prefs = getPrefs(context)
        prefs.edit().putBoolean(KEY_REGISTERED, false).apply()
        SesionStore(context).borrarSesionPasajero()
        SesionStore(context).borrarSesionConductor()
    }

    fun getThemeMode(context: Context): Int {
        return getPrefs(context).getInt(KEY_THEME, 0)
    }

    fun setThemeMode(context: Context, mode: Int) {
        getPrefs(context).edit().putInt(KEY_THEME, mode).apply()
    }

    fun getUserData(context: Context): Map<String, String> {
        val prefs = getPrefs(context)
        return mapOf(
            "contact" to (prefs.getString(KEY_CONTACT, "") ?: ""),
            "name" to (prefs.getString(KEY_NAME, "") ?: ""),
            "lastname" to (prefs.getString(KEY_LASTNAME, "") ?: ""),
            "city" to (prefs.getString(KEY_CITY, "Trujillo") ?: "Trujillo")
        )
    }

    fun updateUserData(context: Context, name: String, lastName: String, email: String, city: String, phone: String) {
        val prefs = getPrefs(context)
        prefs.edit().apply {
            putString(KEY_NAME, name)
            putString(KEY_LASTNAME, lastName)
            putString(KEY_CONTACT, phone.ifEmpty { email })
            putString(KEY_CITY, city)
            apply()
        }
    }

    fun getUniquePassengerKey(context: Context): String {
        val prefs = getPrefs(context)
        var key = prefs.getString("unique_passenger_key", null)
        if (key.isNullOrBlank()) {
            key = "pasajero-" + java.util.UUID.randomUUID().toString().replace("-", "").take(8)
            prefs.edit().putString("unique_passenger_key", key).apply()
        }
        return key
    }

    fun getPassengerDisplayName(context: Context): String {
        val data = getUserData(context)
        val name = data["name"].orEmpty().trim()
        val lastname = data["lastname"].orEmpty().trim()
        if (name.isNotEmpty() && name != "Usuario") {
            return if (lastname.isNotEmpty() && lastname != "Nuevo California") "$name ${lastname.take(1)}." else name
        }
        val key = getUniquePassengerKey(context)
        return "Pasajero #${key.takeLast(4).uppercase()}"
    }

    fun isDataSaverEnabled(context: Context): Boolean {
        return getPrefs(context).getBoolean("modo_ahorro_datos", false)
    }

    fun setDataSaverEnabled(context: Context, enabled: Boolean) {
        getPrefs(context).edit().putBoolean("modo_ahorro_datos", enabled).apply()
    }

    fun isVoiceAlertEnabled(context: Context): Boolean {
        return getPrefs(context).getBoolean("alerta_acustica_bolsillo", true)
    }

    fun setVoiceAlertEnabled(context: Context, enabled: Boolean) {
        getPrefs(context).edit().putBoolean("alerta_acustica_bolsillo", enabled).apply()
    }
}
