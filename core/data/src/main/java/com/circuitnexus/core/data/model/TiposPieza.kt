package com.circuitnexus.core.data.model

// Ids estables de las piezas que la mesa conoce. Son ids internos
// (nunca se muestran tal cual): el nombre bonito de cada pieza vive
// en core:strings y lo resuelve la mesa de trabajo.
object TiposPieza {
    const val BATERIA = "bateria"
    const val RESISTENCIA = "resistencia"
    const val LED = "led"
    const val INTERRUPTOR = "interruptor"
    const val CEREBRO = "555"

    val todos: List<String> =
        listOf(BATERIA, RESISTENCIA, LED, INTERRUPTOR, CEREBRO)
}
