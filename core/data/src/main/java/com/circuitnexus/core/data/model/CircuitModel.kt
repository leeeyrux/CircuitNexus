package com.circuitnexus.core.data.model

import kotlinx.serialization.Serializable

// Modelo de un circuito: lo que se guarda en la base de datos (como JSON)
// y lo que viaja en un código CN1: para compartir.
// En Fase 1 las listas de piezas y cables van vacías: la mesa de trabajo
// (Fase 2) es la que las llena. El modelo ya está preparado para eso.
@Serializable
data class CircuitModel(
    val version: Int = CircuitModelVersion.ACTUAL,
    val nombre: String,
    val descripcion: String = "",
    val componentes: List<ComponenteData> = emptyList(),
    val cables: List<CableData> = emptyList()
)

object CircuitModelVersion {
    const val ACTUAL: Int = 1
}

// Una pieza puesta en la mesa. El "tipo" es el nombre amigable
// ("Cerebro de Pulsos", "Perilla Reguladora"...). La posición es en
// coordenadas de la mesa; la Fase 2 la usa para dibujar.
@Serializable
data class ComponenteData(
    val id: String,
    val tipo: String,
    val x: Float = 0f,
    val y: Float = 0f
)

// Un cable entre dos pines (por sus ids). La Fase 2 lo dibuja curvo.
@Serializable
data class CableData(
    val id: String,
    val desde: String,
    val hasta: String
)
