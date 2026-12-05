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
    private const val KEY_THEME = "app_theme_oled_v2" // 0 = Sistema, 1 = Claro, 2 = Oscuro (Predeterminado Concepto 2)

    val themeModeFlow = kotlinx.coroutines.flow.MutableStateFlow<Int?>(null)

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

    fun registerUser(context: Context, contact: String, pass: String, name: String = "Usuario", lastName: String = "TruxiGo", city: String = "Trujillo") {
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
        // Por defecto 2 = Oscuro (Concepto 2 OLED Carbon)
        val saved = getPrefs(context).getInt(KEY_THEME, 2)
        if (themeModeFlow.value == null) {
            themeModeFlow.value = saved
        }
        return saved
    }

    fun setThemeMode(context: Context, mode: Int) {
        getPrefs(context).edit().putInt(KEY_THEME, mode).apply()
        themeModeFlow.value = mode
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
            return if (lastname.isNotEmpty() && lastname != "TruxiGo" && lastname != "Nuevo California") "$name ${lastname.take(1)}." else name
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

    // --- GUARDADOS PERSISTENTES (SOLO RUTAS REALES DE NUEVO CALIFORNIA S.A. Y DESTINOS EN TRUJILLO) ---
    private const val KEY_FAV_ROUTES = "fav_route_ids_nc_v2"
    private const val KEY_FAV_DESTS = "fav_destinations_nc_v2"

    data class SavedDestinationDto(
        val title: String,
        val category: String,
        val address: String
    )

    fun getFavoriteRouteIds(context: Context): Set<Long> {
        val prefs = getPrefs(context)
        val raw = prefs.getString(KEY_FAV_ROUTES, null)
        if (raw == null) {
            val defaults = setOf(1L, 2L)
            saveFavoriteRouteIds(context, defaults)
            return defaults
        }
        if (raw.isBlank()) return emptySet()
        return raw.split(",").mapNotNull { it.trim().toLongOrNull() }.toSet()
    }

    fun saveFavoriteRouteIds(context: Context, ids: Set<Long>) {
        getPrefs(context).edit().putString(KEY_FAV_ROUTES, ids.joinToString(",")).apply()
    }

    fun isFavoriteRoute(context: Context, routeId: Long): Boolean {
        return getFavoriteRouteIds(context).contains(routeId)
    }

    fun toggleFavoriteRouteId(context: Context, routeId: Long): Set<Long> {
        val current = getFavoriteRouteIds(context).toMutableSet()
        if (current.contains(routeId)) {
            current.remove(routeId)
        } else {
            current.add(routeId)
        }
        saveFavoriteRouteIds(context, current)
        return current
    }

    fun getFavoriteDestinations(context: Context): List<SavedDestinationDto> {
        val prefs = getPrefs(context)
        val raw = prefs.getString(KEY_FAV_DESTS, null)
        if (raw == null) {
            val defaults = listOf(
                SavedDestinationDto("Casa", "Hogar", "Urb. California, Calle Las Dalias 120 · Ruta A"),
                SavedDestinationDto("U.N.T.", "Estudio", "Ciudad Universitaria, Av. Juan Pablo II · Ruta A / C"),
                SavedDestinationDto("Mall Plaza Trujillo", "Comercial", "Av. Mansiche 1750 · Ruta A / C"),
                SavedDestinationDto("Centro Histórico", "Trabajo", "Jr. Pizarro / Plaza de Armas · Ruta A / C")
            )
            saveFavoriteDestinations(context, defaults)
            return defaults
        }
        if (raw.isBlank()) return emptyList()
        return raw.split(";;").mapNotNull { entry ->
            val parts = entry.split("||")
            if (parts.size >= 3) SavedDestinationDto(parts[0], parts[1], parts[2]) else null
        }
    }

    fun saveFavoriteDestinations(context: Context, list: List<SavedDestinationDto>) {
        val serialized = list.joinToString(";;") { "${it.title}||${it.category}||${it.address}" }
        getPrefs(context).edit().putString(KEY_FAV_DESTS, serialized).apply()
    }
}
