package com.miempresa.rutatrujillo.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Acentos de Identidad TruxiGo (Concepto 2 OLED Carbon & Electric Amethyst)
val TruxiPurple = Color(0xFF9333EA)
val TruxiAmethyst = Color(0xFFA855F7)
val TruxiCoral = Color(0xFFFB923C)
val TruxiOrange = Color(0xFFF97316)

val TruxiGradientBrush = Brush.horizontalGradient(
    colors = listOf(
        Color(0xFF9333EA),
        Color(0xFFB967FF),
        Color(0xFFFB923C)
    )
)

// Claro - Concepto 1 "Swiss Pure Minimal"
val Primary = Color(0xFF7C3AED)
val OnPrimary = Color(0xFFFFFFFF)
val PrimaryContainer = Color(0xFFEDE9FE)
val OnPrimaryContainer = Color(0xFF3B0764)
val Secondary = Color(0xFFF97316)
val SecondaryContainer = Color(0xFFFFEDD5)
val OnSecondaryContainer = Color(0xFF7C2D12)
val Background = Color(0xFFFAFAFC)
val Surface = Color(0xFFFFFFFF)
val SurfaceContainer = Color(0xFFF3F4F8)
val SurfaceContainerHigh = Color(0xFFE9ECF2)
val OnSurface = Color(0xFF090D16)
val OnSurfaceVariant = Color(0xFF64748B)
val Outline = Color(0xFFCBD5E1)
val OutlineVariant = Color(0xFFE2E8F0)
val Error = Color(0xFFDC2626)
val ErrorContainer = Color(0xFFFEE2E2)

// Oscuro (Predeterminado) - Concepto 2 "OLED Carbon & Electric Amethyst"
val PrimaryDark = Color(0xFFA855F7)
val OnPrimaryDark = Color(0xFFFFFFFF)
val PrimaryContainerDark = Color(0xFF281945)
val OnPrimaryContainerDark = Color(0xFFF3E8FF)
val SecondaryDark = Color(0xFFFB923C)
val SecondaryContainerDark = Color(0xFF3B2110)
val OnSecondaryContainerDark = Color(0xFFFFEDD5)
val BackgroundDark = Color(0xFF0A0A0E)
val SurfaceDark = Color(0xFF13151D)
val SurfaceContainerDark = Color(0xFF1A1C26)
val SurfaceContainerHighDark = Color(0xFF222532)
val OnSurfaceDark = Color(0xFFF8FAFC)
val OnSurfaceVariantDark = Color(0xFF8A90A2)
val OutlineDark = Color(0xFF2A2E3D)
val OutlineVariantDark = Color(0xFF222532)
val ErrorDark = Color(0xFFF87171)
val ErrorContainerDark = Color(0xFF451A1A)

// Colores de estado minimalistas
val SuccessColor = Color(0xFF10B981)
val SuccessContainerColor = Color(0xFFD1FAE5)
val WarningColor = Color(0xFFF59E0B)
val WarningContainerColor = Color(0xFFFEF3C7)
val DangerColor = Color(0xFFEF4444)
val DangerContainerColor = Color(0xFFFEE2E2)
val InfoColor = Color(0xFF8B5CF6)
val InfoContainerColor = Color(0xFFEDE9FE)

// Líneas (respaldo cuando la API no envía color)
val LinePalette = listOf(
    Color(0xFFA855F7), Color(0xFFFB923C), Color(0xFF10B981), Color(0xFF3B82F6),
    Color(0xFFF43F5E), Color(0xFF8B5CF6), Color(0xFF14B8A6), Color(0xFFEAB308)
)
