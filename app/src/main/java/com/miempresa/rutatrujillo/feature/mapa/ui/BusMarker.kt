package com.miempresa.rutatrujillo.feature.mapa.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.rememberMarkerState
import com.miempresa.rutatrujillo.feature.mapa.data.PasajeroEsperandoDto
import com.miempresa.rutatrujillo.feature.mapa.data.UnidadPosicionDto
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Dibuja un autobús en 2D frontal, limpio, formal y de alta definición,
 * con colores corporativos de Nuevo California, parabrisas panorámico,
 * faros LED y badge superior con la línea y placa.
 */
fun crearIconoBus(
    letra: String,
    placa: String?,
    colorHex: String? = "#16845B",
    velocidadKmh: Float? = null
): BitmapDescriptor {
    val labelPlaca = if (!placa.isNullOrBlank()) placa else "EN RUTA"
    val lineaLabel = "L-${letra.uppercase()}"
    val badgeTexto = "$lineaLabel · $labelPlaca"

    val w = 240
    val h = 150
    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    val busColor = try {
        AndroidColor.parseColor(colorHex ?: "#16845B")
    } catch (_: Exception) {
        AndroidColor.parseColor("#16845B")
    }

    val cx = w / 2f

    // 1. Sombra suave en el asfalto (base)
    val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.argb(70, 15, 23, 42)
        style = Paint.Style.FILL
    }
    canvas.drawOval(RectF(cx - 48f, 136f, cx + 48f, 147f), shadowPaint)

    // 2. Ruedas 2D (Llantas visibles a los lados)
    val tirePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor("#1E293B")
        style = Paint.Style.FILL
    }
    // Rueda izquierda
    canvas.drawRoundRect(RectF(cx - 43f, 118f, cx - 33f, 140f), 4f, 4f, tirePaint)
    // Rueda derecha
    canvas.drawRoundRect(RectF(cx + 33f, 118f, cx + 43f, 140f), 4f, 4f, tirePaint)

    // 3. Espejos retrovisores laterales
    val mirrorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = busColor
        style = Paint.Style.FILL
    }
    val mirrorGlass = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor("#BAE6FD")
        style = Paint.Style.FILL
    }
    // Retrovisor izquierdo
    canvas.drawRoundRect(RectF(cx - 49f, 76f, cx - 42f, 94f), 3f, 3f, mirrorPaint)
    canvas.drawRoundRect(RectF(cx - 48f, 78f, cx - 43f, 92f), 2f, 2f, mirrorGlass)
    canvas.drawRect(RectF(cx - 43f, 83f, cx - 38f, 86f), mirrorPaint)
    // Retrovisor derecho
    canvas.drawRoundRect(RectF(cx + 42f, 76f, cx + 49f, 94f), 3f, 3f, mirrorPaint)
    canvas.drawRoundRect(RectF(cx + 43f, 78f, cx + 48f, 92f), 2f, 2f, mirrorGlass)
    canvas.drawRect(RectF(cx + 38f, 83f, cx + 43f, 86f), mirrorPaint)

    // 4. Carrocería principal del Autobús (Frontal 2D)
    val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = busColor
        style = Paint.Style.FILL
    }
    val bodyStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }
    val busBodyRect = RectF(cx - 38f, 54f, cx + 38f, 134f)
    canvas.drawRoundRect(busBodyRect, 14f, 14f, bodyPaint)
    canvas.drawRoundRect(busBodyRect, 14f, 14f, bodyStroke)

    // 5. Letrero LED Electrónico de Ruta (Ámbar)
    val ledSignBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor("#0F172A")
        style = Paint.Style.FILL
    }
    canvas.drawRoundRect(RectF(cx - 28f, 58f, cx + 28f, 68f), 4f, 4f, ledSignBg)

    val ledTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor("#FDE047") // Ámbar brillante
        textSize = 7.5f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    canvas.drawText("LÍNEA ${letra.uppercase()} · TRUXIGO", cx, 66f, ledTextPaint)

    // 6. Parabrisas Panorámico 2D con cristal celeste y reflejo
    val glassPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor("#38BDF8")
        style = Paint.Style.FILL
    }
    val glassRect = RectF(cx - 32f, 71f, cx + 32f, 98f)
    canvas.drawRoundRect(glassRect, 6f, 6f, glassPaint)

    // Reflejo diagonal blanco en el parabrisas
    val glarePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.argb(130, 255, 255, 255)
        strokeWidth = 2.5f
    }
    canvas.drawLine(cx - 18f, 95f, cx + 6f, 74f, glarePaint)
    canvas.drawLine(cx - 12f, 95f, cx + 12f, 74f, glarePaint)

    // Limpiaparabrisas
    val wiperPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor("#0F172A")
        strokeWidth = 1.5f
    }
    canvas.drawLine(cx - 10f, 97f, cx - 18f, 88f, wiperPaint)
    canvas.drawLine(cx + 10f, 97f, cx + 2f, 88f, wiperPaint)

    // 7. Franja decorativa corporativa y emblema
    val trimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor("#2DD4BF")
        style = Paint.Style.FILL
    }
    canvas.drawRect(RectF(cx - 38f, 101f, cx + 38f, 104f), trimPaint)

    // Círculo con letra en la máscara frontal
    val emblemCircle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        style = Paint.Style.FILL
    }
    canvas.drawCircle(cx, 110f, 6f, emblemCircle)
    val emblemText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = busColor
        textSize = 8.5f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    canvas.drawText(letra.uppercase(), cx, 113f, emblemText)

    // 8. Faros Delanteros Duales LED (Xenón)
    val headlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor("#FEF08A")
        style = Paint.Style.FILL
    }
    val headlightRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 1.5f
    }
    // Faro izquierdo
    canvas.drawCircle(cx - 26f, 111f, 5.5f, headlightPaint)
    canvas.drawCircle(cx - 26f, 111f, 5.5f, headlightRing)
    // Faro derecho
    canvas.drawCircle(cx + 26f, 111f, 5.5f, headlightPaint)
    canvas.drawCircle(cx + 26f, 111f, 5.5f, headlightRing)

    // Faros neblineros inferiores
    val fogPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor("#FDE047")
        style = Paint.Style.FILL
    }
    canvas.drawCircle(cx - 26f, 126f, 2.5f, fogPaint)
    canvas.drawCircle(cx + 26f, 126f, 2.5f, fogPaint)

    // 9. Parachoques y Rejilla de Ventilación
    val bumperPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor("#0F172A")
        style = Paint.Style.FILL
    }
    canvas.drawRoundRect(RectF(cx - 36f, 121f, cx + 36f, 131f), 4f, 4f, bumperPaint)

    // Placa peruana centrada en el parachoques
    val plateBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        style = Paint.Style.FILL
    }
    canvas.drawRoundRect(RectF(cx - 16f, 123f, cx + 16f, 130f), 2f, 2f, plateBg)
    val plateText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor("#0F172A")
        textSize = 5.5f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    canvas.drawText(labelPlaca, cx, 128.5f, plateText)

    // 10. Cápsula Superior Flotante (Badge Operativo)
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        textSize = 21f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val textWidth = textPaint.measureText(badgeTexto)
    val padH = 18f
    val pillW = textWidth + padH * 2
    val pillH = 38f
    val pillLeft = (w - pillW) / 2f
    val pillTop = 6f
    val pillRect = RectF(pillLeft, pillTop, pillLeft + pillW, pillTop + pillH)

    // Sombra del badge
    val badgeShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.argb(85, 0, 0, 0)
    }
    canvas.drawRoundRect(RectF(pillRect.left, pillRect.top + 3f, pillRect.right, pillRect.bottom + 3f), 19f, 19f, badgeShadow)

    // Fondo del badge con tono Slate / Petrol corporativo
    val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor("#0F172A")
        style = Paint.Style.FILL
    }
    canvas.drawRoundRect(pillRect, 19f, 19f, badgeBg)

    // Borde elegante
    val badgeStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor("#2DD4BF")
        style = Paint.Style.STROKE
        strokeWidth = 2.2f
    }
    canvas.drawRoundRect(pillRect, 19f, 19f, badgeStroke)

    // Texto del badge
    val fm = textPaint.fontMetrics
    val textY = pillRect.centerY() - (fm.ascent + fm.descent) / 2f
    canvas.drawText(badgeTexto, pillRect.left + padH, textY, textPaint)

    // Pequeño pin conector entre badge y techo del bus
    val pinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor("#2DD4BF")
        strokeWidth = 2.5f
    }
    canvas.drawLine(cx, pillTop + pillH, cx, 54f, pinPaint)

    return BitmapDescriptorFactory.fromBitmap(bitmap)
}

/**
 * Genera el marcador para pasajeros esperando en la ruta o transmitiendo en vivo.
 */
fun crearIconoPasajero(
    cantidad: Int,
    enVivoApp: Boolean
): BitmapDescriptor {
    val texto = if (enVivoApp) {
        "🙋 EN VIVO ($cantidad)"
    } else {
        "🙋 $cantidad esp."
    }

    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        textSize = 25f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    val textWidth = textPaint.measureText(texto)
    val padH = 20f
    val pillWidth = (textWidth + padH * 2).coerceAtLeast(130f)
    val pillHeight = 52f
    val pointerHeight = 14f
    val totalW = (pillWidth + 14f).toInt()
    val totalH = (pillHeight + pointerHeight + 14f).toInt()

    val bitmap = Bitmap.createBitmap(totalW, totalH, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    val bgColor = if (enVivoApp) {
        AndroidColor.parseColor("#7C3AED")
    } else {
        AndroidColor.parseColor("#0F766E")
    }

    val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.argb(65, 0, 0, 0)
    }
    val pillRect = RectF(7f, 5f, 7f + pillWidth, 5f + pillHeight)
    canvas.drawRoundRect(
        RectF(pillRect.left, pillRect.top + 3f, pillRect.right, pillRect.bottom + 3f),
        26f,
        26f,
        shadowPaint
    )

    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = bgColor
        style = Paint.Style.FILL
    }
    canvas.drawRoundRect(pillRect, 26f, 26f, bgPaint)

    val cx = pillRect.centerX()
    val path = Path().apply {
        moveTo(cx - 11f, pillRect.bottom - 2f)
        lineTo(cx + 11f, pillRect.bottom - 2f)
        lineTo(cx, pillRect.bottom + pointerHeight)
        close()
    }
    canvas.drawPath(path, bgPaint)

    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 3.5f
    }
    canvas.drawRoundRect(pillRect, 26f, 26f, strokePaint)

    val fm = textPaint.fontMetrics
    val textY = pillRect.centerY() - (fm.ascent + fm.descent) / 2f
    canvas.drawText(texto, pillRect.left + padH, textY, textPaint)

    return BitmapDescriptorFactory.fromBitmap(bitmap)
}

@Composable
fun BusMarker(
    unidad: UnidadPosicionDto,
    onClick: (UnidadPosicionDto) -> Unit = {}
) {
    val icon = remember(unidad.letra, unidad.placa, unidad.color, unidad.velocidadKmh) {
        crearIconoBus(
            letra = unidad.letra,
            placa = unidad.placa,
            colorHex = unidad.color,
            velocidadKmh = unidad.velocidadKmh
        )
    }
    val placaLabel = if (!unidad.placa.isNullOrBlank()) " (${unidad.placa})" else ""
    val proxLabel = if (!unidad.proximoParadero.isNullOrBlank()) {
        " • Próx: ${unidad.proximoParadero} (${unidad.etaMin ?: 1} min)"
    } else ""

    Marker(
        state = MarkerState(position = LatLng(unidad.lat, unidad.lng)),
        title = "🚌 Línea ${unidad.letra}$placaLabel • ${if (unidad.enVivo) "GPS en vivo" else " Señal reciente"}",
        snippet = "${unidad.conductorNombre ?: "En ruta"} • ${unidad.velocidadKmh?.toInt() ?: 0} km/h$proxLabel",
        icon = icon,
        anchor = Offset(0.5f, 0.94f),
        alpha = if (unidad.enVivo) 1.0f else 0.75f,
        onClick = {
            onClick(unidad)
            false
        }
    )
}

/**
 * Evita que 2 o más pasajeros en el mismo paradero (o probando juntos) se tapen entre sí
 * distribuyéndolos en un micro-anillo de ~14 m cuando están a menos de 10 m de distancia.
 */
fun calcularPosicionPasajeroSinSolape(
    pasajeros: List<PasajeroEsperandoDto>,
    index: Int
): LatLng {
    val actual = pasajeros[index]
    val cercanos = pasajeros.withIndex().filter { (_, otro) ->
        abs(otro.lat - actual.lat) < 0.00010 && abs(otro.lng - actual.lng) < 0.00010
    }
    if (cercanos.size <= 1) return LatLng(actual.lat, actual.lng)
    val posEnGrupo = cercanos.indexOfFirst { it.index == index }.coerceAtLeast(0)
    val angulo = (2.0 * Math.PI * posEnGrupo) / cercanos.size
    val radioDeg = 0.00013
    return LatLng(
        actual.lat + radioDeg * cos(angulo),
        actual.lng + radioDeg * sin(angulo)
    )
}

/**
 * Grupo de pasajeros esperando en una misma zona (~80 m) conservando todas las pasajeroKeys
 * para que al pulsar "Abordó" se retiren todos los integrantes del grupo.
 */
data class PasajeroGrupo(
    val dto: PasajeroEsperandoDto,
    val pasajeroKeys: List<String>
)

fun agruparPasajerosPorZona(
    pasajeros: List<PasajeroEsperandoDto>
): List<PasajeroGrupo> {
    if (pasajeros.isEmpty()) return emptyList()
    val usados = BooleanArray(pasajeros.size)
    val grupos = mutableListOf<PasajeroGrupo>()
    val umbralDeg = 0.00072 // ~80 metros
    for (i in pasajeros.indices) {
        if (usados[i]) continue
        usados[i] = true
        val base = pasajeros[i]
        var sumaLat = base.lat
        var sumaLng = base.lng
        var totalPersonas = base.cantidadPersonas.coerceAtLeast(1)
        var cuenta = 1
        val keys = mutableListOf(base.pasajeroKey)
        for (j in i + 1 until pasajeros.size) {
            if (usados[j]) continue
            val otro = pasajeros[j]
            if (abs(otro.lat - base.lat) <= umbralDeg && abs(otro.lng - base.lng) <= umbralDeg) {
                usados[j] = true
                sumaLat += otro.lat
                sumaLng += otro.lng
                totalPersonas += otro.cantidadPersonas.coerceAtLeast(1)
                keys.add(otro.pasajeroKey)
                cuenta++
            }
        }
        grupos.add(
            PasajeroGrupo(
                dto = base.copy(
                    nombre = "Pasajero esperando",
                    lat = sumaLat / cuenta,
                    lng = sumaLng / cuenta,
                    cantidadPersonas = totalPersonas
                ),
                pasajeroKeys = keys
            )
        )
    }
    return grupos
}

@Composable
fun PasajeroEsperandoMarker(
    pasajero: PasajeroEsperandoDto,
    positionOverride: LatLng? = null,
    titleOverride: String? = null,
    onClick: (PasajeroEsperandoDto) -> Unit = {}
) {
    val targetPos = positionOverride ?: LatLng(pasajero.lat, pasajero.lng)
    val markerState = rememberMarkerState(
        key = pasajero.pasajeroKey,
        position = targetPos
    )
    LaunchedEffect(targetPos) {
        markerState.position = targetPos
    }

    val icon = remember(pasajero.cantidadPersonas, pasajero.enVivoApp) {
        crearIconoPasajero(
            cantidad = pasajero.cantidadPersonas,
            enVivoApp = pasajero.enVivoApp
        )
    }

    val tituloAnonimo = titleOverride ?: if (pasajero.cantidadPersonas > 1) {
        "🙋 ${pasajero.cantidadPersonas} pasajeros esperando"
    } else {
        "🙋 Pasajero esperando"
    }

    Marker(
        state = markerState,
        title = tituloAnonimo,
        snippet = "${pasajero.paraderoNombre ?: "En línea de ruta"} • ${pasajero.tiempoEspera ?: "Esperando unidad"}",
        icon = icon,
        anchor = Offset(0.5f, 0.92f),
        zIndex = 2f,
        onClick = {
            onClick(pasajero)
            false
        }
    )
}
