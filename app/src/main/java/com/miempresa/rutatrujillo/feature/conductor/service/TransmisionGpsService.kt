package com.miempresa.rutatrujillo.feature.conductor.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.google.android.gms.location.*
import com.miempresa.rutatrujillo.R
import com.miempresa.rutatrujillo.feature.conductor.data.PosicionesRepository
import com.miempresa.rutatrujillo.feature.conductor.local.PosicionPendiente
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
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

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", Locale.US)

    private val callback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            result.locations.forEach { loc ->
                serviceScope.launch {
                    repo.encolar(
                        PosicionPendiente(
                            turnoId = turnoId,
                            lat = loc.latitude,
                            lng = loc.longitude,
                            velocidadKmh = if (loc.hasSpeed() && loc.speed > 0f) loc.speed * 3.6f else 26f,
                            rumboGrados = if (loc.hasBearing()) loc.bearing.toInt() % 360 else 90,
                            precisionM = if (loc.hasAccuracy()) loc.accuracy else 10f,
                            registradoEn = dateFormat.format(Date(loc.time))
                        )
                    )
                    repo.enviarPendientes(turnoId)
                }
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

        turnoId = intent?.getIntExtra(EXTRA_TURNO_ID, -1) ?: -1
        val placa = intent?.getStringExtra(EXTRA_PLACA).orEmpty()
        crearCanal()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this, NOTIF_ID, notificacion(placa),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            )
        } else {
            startForeground(NOTIF_ID, notificacion(placa))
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
                            velocidadKmh = if (loc.hasSpeed() && loc.speed > 0f) loc.speed * 3.6f else 26f,
                            rumboGrados = if (loc.hasBearing()) loc.bearing.toInt() % 360 else 90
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
        if (::fused.isInitialized) fused.removeLocationUpdates(callback)
        serviceScope.launch { repo.enviarPendientes(turnoId) }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }
}
