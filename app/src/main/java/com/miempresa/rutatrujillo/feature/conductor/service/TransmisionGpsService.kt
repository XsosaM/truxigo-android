package com.miempresa.rutatrujillo.feature.conductor.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.location.*
import com.miempresa.rutatrujillo.R
import com.miempresa.rutatrujillo.feature.conductor.data.PosicionesRepository
import com.miempresa.rutatrujillo.feature.conductor.local.PosicionPendiente
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TransmisionGpsService : Service() {

    companion object {
        const val EXTRA_TURNO_ID = "turnoId"
        const val EXTRA_PLACA = "placa"
        const val ACCION_DETENER = "detener"
        private const val CANAL_ID = "transmision_gps"
        private const val NOTIF_ID = 1001
        private const val INTERVALO_MS = 2_000L
        private const val DISTANCIA_MIN_M = 0f
    }

    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private lateinit var fused: FusedLocationProviderClient
    private lateinit var repo: PosicionesRepository
    private var turnoId: Int = -1

    private fun formatIsoUtc(millis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
        sdf.timeZone = java.util.TimeZone.getTimeZone("UTC")
        return sdf.format(Date(millis))
    }

    private val callback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val loc = result.lastLocation ?: return
            if (turnoId <= 0) return
            serviceScope.launch {
                repo.encolar(
                    PosicionPendiente(
                        turnoId = turnoId,
                        lat = loc.latitude,
                        lng = loc.longitude,
                        velocidadKmh = if (loc.hasSpeed()) loc.speed * 3.6f else 0f,
                        rumboGrados = if (loc.hasBearing()) loc.bearing.toInt() % 360 else 0,
                        precisionM = if (loc.hasAccuracy()) loc.accuracy else 10f,
                        registradoEn = formatIsoUtc(loc.time)
                    )
                )
                repo.enviarPendientes(turnoId)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        repo = PosicionesRepository(applicationContext)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACCION_DETENER) {
            detener()
            return START_NOT_STICKY
        }

        val hasFine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!hasFine && !hasCoarse) {
            // En Android 14+ (API 34+), iniciar un ForegroundService de tipo LOCATION sin permiso otorgado lanza SecurityException.
            stopSelf()
            return START_NOT_STICKY
        }

        turnoId = intent?.getIntExtra(EXTRA_TURNO_ID, -1) ?: -1
        val placa = intent?.getStringExtra(EXTRA_PLACA).orEmpty()
        crearCanal()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceCompat.startForeground(
                    this, NOTIF_ID, notificacion(placa),
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
                )
            } else {
                startForeground(NOTIF_ID, notificacion(placa))
            }
        } catch (e: Exception) {
            stopSelf()
            return START_NOT_STICKY
        }

        fused = LocationServices.getFusedLocationProviderClient(this)
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, INTERVALO_MS)
            .setMinUpdateIntervalMillis(1_000L)
            .setMinUpdateDistanceMeters(DISTANCIA_MIN_M)
            .setWaitForAccurateLocation(false)
            .build()
        try {
            fused.lastLocation.addOnSuccessListener { loc ->
                if (loc != null && turnoId > 0) {
                    serviceScope.launch {
                        repo.transmitirPuntoDirecto(
                            turnoId = turnoId,
                            lat = loc.latitude,
                            lng = loc.longitude,
                            velocidadKmh = if (loc.hasSpeed()) loc.speed * 3.6f else 0f,
                            rumboGrados = if (loc.hasBearing()) loc.bearing.toInt() % 360 else 0
                        )
                    }
                }
            }
            fused.requestLocationUpdates(request, callback, Looper.getMainLooper())
        } catch (e: SecurityException) {
            detener()
        }
        return START_REDELIVER_INTENT
    }

    private fun notificacion(placa: String): Notification =
        NotificationCompat.Builder(this, CANAL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Vuelta en curso · GPS en tiempo real")
            .setContentText("Transmitiendo ubicación de la unidad $placa")
            .setOngoing(true)
            .build()

    private fun crearCanal() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val canal = NotificationChannel(
                CANAL_ID, "Transmisión de ubicación", NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(canal)
        }
    }

    private fun detener() {
        try {
            if (::fused.isInitialized) fused.removeLocationUpdates(callback)
        } catch (_: Exception) {}
        try {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } catch (_: Exception) {}
        stopSelf()
    }

    override fun onDestroy() {
        try {
            if (::fused.isInitialized) fused.removeLocationUpdates(callback)
        } catch (_: Exception) {}
        serviceScope.cancel()
        super.onDestroy()
    }
}
