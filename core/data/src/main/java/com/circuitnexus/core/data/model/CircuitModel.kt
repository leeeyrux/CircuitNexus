package com.circuitnexus.core.data.model

import kotlinx.serialization.Serializable

// Modelo de un circuito: lo que se guarda en la base de datos (como JSON)
// y lo que viaja en un código CN1: para compartir.
// En Fase 2 la mesa de trabajo llena las listas de piezas y cables.
// Los campos nuevos tienen valor por defecto: un JSON viejo (Fase 1,
// listas vacías) se lee sin problema.
@Serializable
data class CircuitModel(
    val version: Int = CircuitModelVersion.ACTUAL,
    val nombre: String,
    val descripcion: String = "",
    val componentes: List<ComponenteData> = emptyList(),
    val cables: List<CableData> = emptyList(),
    // Plantilla de origen ("led-parpadea", "alarma-555", "semaforo").
    // Null = circuito creado por el usuario. La mesa lo usa para poner
    // las piezas de la plantilla cuando el circuito aún está vacío.
    val ejemploId: String? = null
)

object CircuitModelVersion {
    const val ACTUAL: Int = 1
}

// Una pieza puesta en la mesa. El "tipo" es un id estable (ver TiposPieza),
// NO el nombre bonito: el nombre que ve el usuario vive en core:strings
// y lo resuelve la mesa. La posición (x, y) es en celdas de la cuadrícula
// (normalmente números enteros; la esquina superior izquierda de la pieza);
// la mesa convierte celdas a píxeles (1 celda = 80 unidades de mundo).
// `rotacion` es 0, 90, 180 o 270 grados. `valor` es el ajuste principal
// de la pieza (Ω, V, Hz, o 0/1 para el interruptor). `color` es el color
// del LED (0 rojo, 1 verde, 2 azul, 3 ámbar).
@Serializable
data class ComponenteData(
    val id: String,
    val tipo: String,
    val x: Float = 0f,
    val y: Float = 0f,
    val rotacion: Int = 0,
    val valor: Float = 0f,
    val color: Int = 0
)

// Un cable entre dos pines (por sus ids, con forma "piezaId:pin").
// La Fase 2 lo dibuja curvo.
@Serializable
data class CableData(
    val id: String,
    val desde: String,
    val hasta: String
)
