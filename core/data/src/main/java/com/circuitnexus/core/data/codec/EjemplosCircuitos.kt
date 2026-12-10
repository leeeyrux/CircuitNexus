package com.circuitnexus.core.data.codec

import androidx.annotation.StringRes
import com.circuitnexus.core.strings.R as StringsR

// Los 3 circuitos de ejemplo: se siembran en "Mis Circuitos" la primera
// vez que se abre la app, y también aparecen en la pestaña Circuitos
// como galería (tocar uno lo copia a "Mis Circuitos").
// Nombres y descripciones sin tecnicismos. La mesa (Fase 2) les pondrá
// las piezas de verdad; por ahora son la plantilla con su historia.
//
// Los textos NO viven aquí: cada ejemplo apunta a su clave en
// core:strings y quien los muestra (o los siembra) resuelve el texto
// en el idioma de la app. Así, al añadir un idioma, los ejemplos se
// traducen solos.
data class EjemploDef(
    val id: String,
    @StringRes val nombreRes: Int,
    @StringRes val descripcionRes: Int
)

object EjemplosCircuitos {
    val ejemplos: List<EjemploDef> = listOf(
        EjemploDef(
            id = "led-parpadea",
            nombreRes = StringsR.string.example_led_name,
            descripcionRes = StringsR.string.example_led_description
        ),
        EjemploDef(
            id = "alarma-555",
            nombreRes = StringsR.string.example_alarm_name,
            descripcionRes = StringsR.string.example_alarm_description
        ),
        EjemploDef(
            id = "semaforo",
            nombreRes = StringsR.string.example_traffic_name,
            descripcionRes = StringsR.string.example_traffic_description
        )
    )
}
