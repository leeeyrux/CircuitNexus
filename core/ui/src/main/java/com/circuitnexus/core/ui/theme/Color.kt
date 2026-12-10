package com.circuitnexus.core.ui.theme

import androidx.compose.ui.graphics.Color

// Paleta Circuit Nexus — OLED negro + esmeralda, como en HyperNexus.
// Fondo negro puro, tarjetas gris muy oscuro, acentos de color solo donde importa.
object CircuitColors {
    // Fondos
    val Background = Color(0xFF000000)
    val Surface = Color(0xFF1C1C1E)
    val SurfaceAlt = Color(0xFF2C2C2E)
    val SurfaceVariant = Color(0xFF121417)

    // Texto y bordes
    val OnSurface = Color(0xFFFFFFFF)
    val OnSurfaceVariant = Color(0xFF9E9E9E)
    val OnSurfaceDisabled = Color(0xFF555555)
    val Outline = Color(0xFF2A2A2A)

    // Acentos
    val Emerald = Color(0xFF00E676)
    val EmeraldOn = Color(0xFF000000)
    val EmeraldContainer = Color(0xFF00331C)
    val Cyan = Color(0xFF00B0FF)
    val CyanOn = Color(0xFF000000)
    val Amber = Color(0xFFFF9100)
    val AmberOn = Color(0xFF000000)
    val AmberContainer = Color(0xFF332200)
    val Coral = Color(0xFFFF5252)
    val CoralOn = Color(0xFF000000)
    val Blue = Color(0xFF448AFF)
    val SelectedPill = Color(0xFF2E7CF6)

    // Switch estilo iOS (como en la captura de Gráficos de HyperNexus)
    val ToggleOn = Color(0xFF00E676)
    val ToggleOff = Color(0xFF3A3A3C)

    // Mesa / canvas
    val GridMinor = Color(0xFF1A1A1A)
    val GridMajor = Color(0xFF2A2A2A)
    val WireIdle = Color(0xFF444444)
    val ComponentPin = Color(0xFF00E676)

    // Cables por polaridad (estilo PROTO): rojo = lado positivo,
    // azul = retorno/negativo, esmeralda = sin lado claro.
    val WirePositive = Color(0xFFFF5252)
    val WireNegative = Color(0xFF448AFF)

    // Protoboard
    val ProtoBoard = Color(0xFF0F2010)
    val ProtoSurface = Color(0xFF152815)
    val PinEmpty = Color(0xFF2A4A2A)
    val PinHighlight = Color(0xFF00E5CC)
    val PinUsed = Color(0xFF4A9A4A)
    val PinGnd = Color(0xFF4A4AFF)
    val PinPwr = Color(0xFFFF4A4A)
    val WireActive = Color(0xFFFFD700)
    val WireDrawing = Color(0xFF00E5CC)

    // Componentes
    val Battery = Color(0xFF4FC3F7)
    val Resistor = Color(0xFFC8A87A)
    val LedOn = Color(0xFFFF3D3D)
    val LedOff = Color(0xFF4A1515)
    val LedGlow = Color(0x44FF3D3D)
    val Button = Color(0xFF78909C)
    val ButtonPressed = Color(0xFF00E5CC)
    val Ground = Color(0xFF4A4AFF)
}
