package com.circuitnexus.feature.workbench

import com.circuitnexus.core.data.model.TiposPieza

// Nombre bonito de un pin ("Batería · +", "Resistencia · Entrada",
// "Cerebro de Pulsos · Salida", "Cerebro de Pulsos · Pin 2"): lo
// comparten el multímetro y el osciloscopio para que el mismo pin se
// llame igual en los dos sitios. Las palabras vienen resueltas de
// core:strings (el ViewModel con contexto, la pantalla con
// stringResource) y se pasan aquí ya resueltas.
data class EtiquetasPin(
    val formatoNombre: String,
    val positivo: String,
    val negativo: String,
    val entrada: String,
    val salida: String,
    val alimentacion: String,
    val tierra: String,
    val formatoPin: String
)

fun nombrePin(
    tipo: String,
    clave: String,
    nombrePieza: String,
    e: EtiquetasPin
): String {
    val etiqueta = when (tipo) {
        TiposPieza.BATERIA -> if (clave == "b") e.positivo else e.negativo
        TiposPieza.CEREBRO -> when (clave) {
            "3" -> e.salida
            "8" -> e.alimentacion
            "1" -> e.tierra
            else -> e.formatoPin.format(clave)
        }
        else -> if (clave == "a") e.entrada else e.salida
    }
    return e.formatoNombre.format(nombrePieza, etiqueta)
}
