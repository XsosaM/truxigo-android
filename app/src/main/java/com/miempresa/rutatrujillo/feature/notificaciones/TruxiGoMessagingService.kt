package com.miempresa.rutatrujillo.feature.notificaciones

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.miempresa.rutatrujillo.BuildConfig
import com.miempresa.rutatrujillo.MainActivity
import com.miempresa.rutatrujillo.R

class TruxiGoMessagingService : FirebaseMessagingService() {

    companion object {
        private const val CHANNEL_ID = "truxigo_push_alerts"
        private const val CHANNEL_NAME = "Alertas y Notificaciones TruxiGo"

        fun suscribirTemas() {
            try {
                val messaging = FirebaseMessaging.getInstance()
                messaging.subscribeToTopic("truxigo_alertas")
                val roleTopic = if (BuildConfig.APP_ROLE == "CONDUCTOR") {
                    "truxigo_conductores"
                } else {
                    "truxigo_pasajeros"
                }
                messaging.subscribeToTopic(roleTopic)
            } catch (e: Exception) {
                Log.w("TruxiGoFCM", "No se pudo suscribir a temas FCM aún: ${e.message}")
            }
        }
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d("TruxiGoFCM", "Nuevo token FCM registrado: $token")
        suscribirTemas()
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val title = message.notification?.title
            ?: message.data["titulo"]
            ?: "TruxiGo · Aviso de Ruta"
        val body = message.notification?.body
            ?: message.data["mensaje"]
            ?: "Tienes una nueva actualización de transporte en Trujillo."

        mostrarNotificacion(title, body)
    }

    private fun mostrarNotificacion(title: String, body: String) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notificaciones en tiempo real de rutas, desvíos e incidencias de TruxiGo"
                enableVibration(true)
            }
            manager.createNotificationChannel(channel)
        }

        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        manager.notify(System.currentTimeMillis().toInt(), notification)
    }
}
