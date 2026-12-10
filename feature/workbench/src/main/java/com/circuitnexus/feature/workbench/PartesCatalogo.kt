package com.circuitnexus.feature.workbench

import androidx.annotation.StringRes
import com.circuitnexus.core.data.model.TiposPieza
import com.circuitnexus.core.strings.R as StringsR

// Qué ajuste muestra el panel rápido de cada pieza.
enum class TipoAjuste {
    PERILLA, // un valor con mínimo y máximo (Ω, V, Hz), con perilla
    COLOR, // elegir entre 4 colores (LED)
    INTERRUPTOR // encendido o apagado
}

// Un pin de una pieza: su clave ("a", "b", "1".."8") y su posición
// dentro de la pieza, en celdas, antes de rotar. La posición es la
// esquina de la pieza: (0, 0) es arriba a la izquierda.
data class PinDef(
    val clave: String,
    val dx: Float,
    val dy: Float
)

// La definición de una pieza: su tamaño en la mesa, sus pines y su
// ajuste principal. El nombre bonito vive en core:strings.
data class ParteDef(
    val tipo: String,
    @StringRes val nombreRes: Int,
    val anchoCeldas: Float,
    val altoCeldas: Float,
    val pines: List<PinDef>,
    val ajuste: TipoAjuste,
    @StringRes val ajusteNombreRes: Int,
    @StringRes val unidadRes: Int,
    val valorDefecto: Float,
    val valorMin: Float,
    val valorMax: Float,
    // Paso al que se redondea el valor (0,1 V y 0,1 Hz). La
    // resistencia no usa paso lineal: es escala logarítmica (10 Ω a
    // 1 GΩ) y se redondea a 3 cifras significativas en el ViewModel.
    val valorPaso: Float,
    val escalaLog: Boolean = false,
    // Segundo tramo (solo la batería): por debajo de `umbralPaso2`
    // se usa `valorPaso` (0,1 V) y desde ahí `valorPaso2` (1 V).
    // Así la perilla llega fina a 5,0 V y gruesa hasta 120 V.
    val valorPaso2: Float = 0f,
    val umbralPaso2: Float = Float.MAX_VALUE
) {
    // ¿Este ajuste tiene dos tramos de paso (batería: 0,1 V y 1 V)?
    fun tieneDosTramos(): Boolean =
        valorPaso2 > 0f && umbralPaso2 > valorMin && umbralPaso2 < valorMax
}

// Catálogo de las 5 piezas que la app conoce (las de los ejemplos).
// La batería usa "a" = lado negativo y "b" = lado positivo; en las
// demás piezas de 2 pines, "a" y "b" son simplemente sus dos extremos.
// El 555 usa sus números de pin reales (1-8), 4 por cada lado.
object PartesCatalogo {

    // Claves de los pines de la batería: "a" = negativo (−), "b" =
    // positivo (+). El + se pinta rojo y el − azul, como en PROTO.
    const val PIN_BATERIA_NEGATIVO = "a"
    const val PIN_BATERIA_POSITIVO = "b"

    val bateria = ParteDef(
        tipo = TiposPieza.BATERIA,
        nombreRes = StringsR.string.wb_part_battery,
        anchoCeldas = 2f,
        altoCeldas = 1f,
        pines = listOf(PinDef("a", 0f, 0.5f), PinDef("b", 2f, 0.5f)),
        ajuste = TipoAjuste.PERILLA,
        ajusteNombreRes = StringsR.string.wb_setting_voltage,
        unidadRes = StringsR.string.wb_unit_volt,
        valorDefecto = 9f,
        valorMin = 0.1f,
        valorMax = 120f,
        valorPaso = 0.1f,
        valorPaso2 = 1f,
        umbralPaso2 = 12f
    )

    val resistencia = ParteDef(
        tipo = TiposPieza.RESISTENCIA,
        nombreRes = StringsR.string.wb_part_resistor,
        anchoCeldas = 2f,
        altoCeldas = 1f,
        pines = listOf(PinDef("a", 0f, 0.5f), PinDef("b", 2f, 0.5f)),
        ajuste = TipoAjuste.PERILLA,
        ajusteNombreRes = StringsR.string.wb_setting_resistance,
        unidadRes = StringsR.string.wb_unit_ohm,
        valorDefecto = 330f,
        valorMin = 10f,
        valorMax = 1000000000f,
        valorPaso = 10f,
        escalaLog = true
    )

    val led = ParteDef(
        tipo = TiposPieza.LED,
        nombreRes = StringsR.string.wb_part_led,
        anchoCeldas = 2f,
        altoCeldas = 1f,
        pines = listOf(PinDef("a", 0f, 0.5f), PinDef("b", 2f, 0.5f)),
        ajuste = TipoAjuste.COLOR,
        ajusteNombreRes = StringsR.string.wb_setting_color,
        unidadRes = StringsR.string.wb_unit_volt,
        valorDefecto = 0f,
        valorMin = 0f,
        valorMax = 0f,
        valorPaso = 1f
    )

    val interruptor = ParteDef(
        tipo = TiposPieza.INTERRUPTOR,
        nombreRes = StringsR.string.wb_part_switch,
        anchoCeldas = 2f,
        altoCeldas = 1f,
        pines = listOf(PinDef("a", 0f, 0.5f), PinDef("b", 2f, 0.5f)),
        ajuste = TipoAjuste.INTERRUPTOR,
        ajusteNombreRes = StringsR.string.wb_setting_switch,
        unidadRes = StringsR.string.wb_unit_volt,
        valorDefecto = 0f,
        valorMin = 0f,
        valorMax = 1f,
        valorPaso = 1f
    )

    val cerebro = ParteDef(
        tipo = TiposPieza.CEREBRO,
        nombreRes = StringsR.string.wb_part_555,
        anchoCeldas = 2f,
        altoCeldas = 2f,
        pines = listOf(
            PinDef("1", 0f, 0.25f),
            PinDef("2", 0f, 0.75f),
            PinDef("3", 0f, 1.25f),
            PinDef("4", 0f, 1.75f),
            PinDef("8", 2f, 0.25f),
            PinDef("7", 2f, 0.75f),
            PinDef("6", 2f, 1.25f),
            PinDef("5", 2f, 1.75f)
        ),
        ajuste = TipoAjuste.PERILLA,
        ajusteNombreRes = StringsR.string.wb_setting_speed,
        unidadRes = StringsR.string.wb_unit_hz,
        valorDefecto = 1f,
        valorMin = 1f,
        valorMax = 10f,
        valorPaso = 0.1f
    )

    // El orden en el que salen en la paleta inferior.
    val paleta: List<ParteDef> =
        listOf(bateria, resistencia, led, interruptor, cerebro)

    private val porTipo: Map<String, ParteDef> =
        paleta.associateBy { it.tipo }

    fun porTipo(tipo: String): ParteDef? = porTipo[tipo]

    // Los 4 colores del LED, en el orden del índice de color del modelo.
    // (Color de Compose; se resuelven aquí porque son valores fijos,
    // no textos.)
    val coloresLed: List<androidx.compose.ui.graphics.Color> = listOf(
        androidx.compose.ui.graphics.Color(0xFFFF3D3D), // rojo
        androidx.compose.ui.graphics.Color(0xFF00E676), // verde
        androidx.compose.ui.graphics.Color(0xFF448AFF), // azul
        androidx.compose.ui.graphics.Color(0xFFFF9100) // ámbar
    )

    val coloresLedNombreRes: List<Int> = listOf(
        StringsR.string.wb_led_red,
        StringsR.string.wb_led_green,
        StringsR.string.wb_led_blue,
        StringsR.string.wb_led_amber
    )
}
