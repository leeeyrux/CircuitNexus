package com.circuitnexus.core.data.codec

import com.circuitnexus.core.data.model.CircuitModel

// Los 3 circuitos de ejemplo: se siembran en "Mis Circuitos" la primera
// vez que se abre la app, y también aparecen en la pestaña Circuitos
// como galería (tocar uno lo copia a "Mis Circuitos").
// Nombres y descripciones sin tecnicismos. La mesa (Fase 2) les pondrá
// las piezas de verdad; por ahora son la plantilla con su historia.
object EjemplosCircuitos {
    val ejemplos: List<CircuitModel> = listOf(
        CircuitModel(
            nombre = "LED que parpadea",
            descripcion = "Un LED que se enciende y se apaga solo, con el Cerebro de Pulsos."
        ),
        CircuitModel(
            nombre = "Alarma con 555",
            descripcion = "Un zumbador que suena cuando se abre la puerta."
        ),
        CircuitModel(
            nombre = "Semáforo",
            descripcion = "Tres luces que cambian como un semáforo de verdad."
        )
    )
}
