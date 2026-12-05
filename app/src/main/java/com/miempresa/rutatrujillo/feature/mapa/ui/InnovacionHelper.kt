package com.miempresa.rutatrujillo.feature.mapa.ui

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import androidx.core.app.NotificationCompat
import com.miempresa.rutatrujillo.MainActivity
import com.miempresa.rutatrujillo.R
import com.miempresa.rutatrujillo.data.api.RutaTrujilloApi
import com.miempresa.rutatrujillo.feature.mapa.data.UnidadPosicionDto
import java.net.URLEncoder
import java.util.Locale

object InnovacionHelper {

    private const val CHANNEL_LOCK_SCREEN = "canal_seguimiento_pantalla_bloqueo"
    private const val NOTIF_ID_LOCK_SCREEN = 4402

    private var tts: TextToSpeech? = null
    private var ttsReady = false

    fun inicializarVoz(context: Context) {
        if (tts != null) return
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val res = tts?.setLanguage(Locale("es", "PE"))
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts?.setLanguage(Locale("es", "ES"))
                }
                ttsReady = true
            }
        }
    }

    /**
     * 1. ALERTA ACÚSTICA EN BOLSILLO (MODO ANTIRROBO - 100% GRATUITO)
     * Habla por auriculares/altavoz y vibra para que el pasajero no tenga que sacar el celular en la calle.
     */
    fun anunciarProximidadBus(context: Context, unidad: UnidadPosicionDto?, forzar: Boolean = false) {
        inicializarVoz(context)
        val placa = unidad?.placa ?: "T4A-812"
        val letra = unidad?.letra ?: "A"
        val eta = unidad?.etaMin ?: 2
        val paradero = unidad?.proximoParadero ?: "Óvalo Mansiche"
        val ocupTxt = when (unidad?.ocupacion?.uppercase()) {
            "LLENO" -> "micro lleno"
            "DE_PIE" -> "solo pasajeros de pie"
            else -> "asientos libres disponibles"
        }

        // Vibración táctil preventiva en el bolsillo
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 250, 150, 250), -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(400)
            }
        } catch (_: Exception) {}

        val mensaje = "Atención TruxiGo: Línea $letra, unidad $placa, llega en $eta minutos hacia $paradero, con $ocupTxt."
        if (ttsReady) {
            tts?.speak(mensaje, TextToSpeech.QUEUE_FLUSH, null, "alerta_bus_id")
        } else if (forzar) {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    tts?.setLanguage(Locale("es", "PE"))
                    ttsReady = true
                    tts?.speak(mensaje, TextToSpeech.QUEUE_FLUSH, null, "alerta_bus_id")
                }
            }
        }
    }

    /**
     * 2. NOTIFICACIÓN EN PANTALLA DE BLOQUEO (LIVE ACTIVITY ANDROID NATIVA)
     * Muestra el tiempo real, placa y ocupación directamente en la pantalla bloqueada sin desbloquear el equipo.
     */
    fun actualizarNotificacionPantallaBloqueo(context: Context, unidad: UnidadPosicionDto?, modoAhorro: Boolean = false) {
        try {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_LOCK_SCREEN,
                    "Seguimiento en Pantalla de Bloqueo",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Muestra en vivo la llegada de tu micro en la pantalla de bloqueo"
                    lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                }
                nm.createNotificationChannel(channel)
            }

            val placa = unidad?.placa ?: "T4A-812"
            val letra = unidad?.letra ?: "A"
            val eta = unidad?.etaMin ?: 2
            val paradero = unidad?.proximoParadero ?: "Óvalo Mansiche"
            val ocupEmoji = when (unidad?.ocupacion?.uppercase()) {
                "LLENO" -> "🔴 Lleno"
                "DE_PIE" -> "🟡 De pie"
                else -> "🟢 Asientos libres"
            }

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                0,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(context, CHANNEL_LOCK_SCREEN)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("🚌 Línea $letra ($placa) • Llega en ~$eta min")
                .setContentText("Próx.: $paradero • $ocupEmoji" + if (modoAhorro) " • ⚡ Ahorro" else "")
                .setStyle(
                    NotificationCompat.BigTextStyle().bigText(
                        "Próx. paradero: $paradero (~$eta min)\n" +
                                "Ocupación: $ocupEmoji • Conductor: ${unidad?.conductorNombre ?: "Carlos Vásquez"}\n" +
                                "Visible en pantalla de bloqueo para tu seguridad."
                    )
                )
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(pendingIntent)
                .build()

            nm.notify(NOTIF_ID_LOCK_SCREEN, notification)
        } catch (_: Exception) {}
    }

    fun cancelarNotificacionPantallaBloqueo(context: Context) {
        try {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.cancel(NOTIF_ID_LOCK_SCREEN)
        } catch (_: Exception) {}
    }

    /**
     * 3. ENLACE WEB DE SEGUIMIENTO COMPARTIDO ("LLEGUÉ SEGURO" - 100% GRATUITO)
     * Envía un link web público que cualquier familiar abre sin instalar la app.
     */
    fun compartirViajeSeguro(context: Context, unidad: UnidadPosicionDto?, pasajeroNombre: String) {
        if (unidad == null) {
            android.widget.Toast.makeText(
                context,
                "Espera a que haya un bus transmitiendo en vivo para compartir tu viaje.",
                android.widget.Toast.LENGTH_SHORT
            ).show()
            return
        }
        val placa = unidad.placa ?: "En ruta"
        val letra = unidad.letra
        val paradero = unidad.proximoParadero ?: "En recorrido"
        val eta = unidad.etaMin ?: 2
        val webUrl = "${RutaTrujilloApi.getWebBaseUrl()}/viaje-seguro/${URLEncoder.encode(placa, "UTF-8")}/"

        val texto = "🛡️ *Viaje Seguro · TruxiGo*\n" +
                "Estoy viajando en la *Línea $letra (Unidad $placa)*.\n" +
                "📍 Próximo paradero: $paradero (~$eta min)\n" +
                "Sigue la ubicación GPS en vivo aquí (sin instalar app):\n$webUrl"

        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Sigue mi viaje en vivo - TruxiGo")
            putExtra(Intent.EXTRA_TEXT, texto)
        }
        context.startActivity(Intent.createChooser(sendIntent, "Compartir Viaje Seguro por..."))
    }

    /**
     * 4. BOT DE CONSULTA RÁPIDA POR WHATSAPP (100% GRATUITO VÍA WA.ME)
     */
    fun consultarBotWhatsApp(context: Context, lat: Double, lng: Double, unidad: UnidadPosicionDto?) {
        if (unidad == null) {
            android.widget.Toast.makeText(
                context,
                "No hay buses transmitiendo en esta ruta en este momento.",
                android.widget.Toast.LENGTH_SHORT
            ).show()
            return
        }
        val placa = unidad.placa ?: "En ruta"
        val letra = unidad.letra
        val eta = unidad.etaMin ?: 2
        val paradero = unidad.proximoParadero ?: "En recorrido"
        val ocup = when (unidad?.ocupacion?.uppercase()) {
            "LLENO" -> "🔴 Micro lleno"
            "DE_PIE" -> "🟡 Pasajeros de pie"
            else -> "🟢 Asientos libres"
        }

        val msg = "🤖 *Consulta Bot TruxiGo*\n" +
                "📍 Mi ubicación GPS: ${"%.5f".format(lat)}, ${"%.5f".format(lng)}\n" +
                "🚌 Unidad más cercana detectada: *Línea $letra (Placa $placa)*\n" +
                "⏱️ Tiempo estimado: *~$eta min* ($paradero)\n" +
                "💺 Ocupación: *$ocup*\n" +
                "🙋 Solicito aviso de parada al conductor."

        val url = "https://wa.me/?text=${URLEncoder.encode(msg, "UTF-8")}"
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            context.startActivity(intent)
        } catch (_: Exception) {}
    }

    /**
     * ALERTA COPILOTO POR VOZ PARA CONDUCTOR (MANOS LIBRES)
     * Avisa al chofer con anticipación los pasajeros esperando en el próximo paradero.
     */
    fun anunciarPasajerosConductor(context: Context, cantidad: Int, paradero: String) {
        inicializarVoz(context)
        val mensaje = if (cantidad > 1) {
            "Atención: $cantidad pasajeros esperando en $paradero."
        } else {
            "Atención: Un pasajero esperando en $paradero."
        }
        if (ttsReady) {
            tts?.speak(mensaje, TextToSpeech.QUEUE_FLUSH, null, "tts_conductor_${System.currentTimeMillis()}")
        }
    }
}
