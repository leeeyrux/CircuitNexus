package com.circuitnexus.feature.home

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Fecha corta en español: "9 dic 2026".
internal fun formatearFecha(millis: Long): String =
    SimpleDateFormat("d MMM yyyy", Locale("es")).format(Date(millis))
