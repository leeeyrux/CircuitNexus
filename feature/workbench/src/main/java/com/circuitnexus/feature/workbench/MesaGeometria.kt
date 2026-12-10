package com.circuitnexus.feature.workbench

import androidx.compose.ui.geometry.Offset
import com.circuitnexus.core.data.model.CableData
import com.circuitnexus.core.data.model.CircuitModel
import com.circuitnexus.core.data.model.ComponenteData
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

// Geometría de la mesa: todo en unidades de mundo (1 celda = 80).
// El modelo guarda posiciones en celdas; aquí se convierten a mundo
// y a pantalla. Sin Android: funciones puras.

// 1 celda de la cuadrícula, en unidades de mundo.
const val CELDA_MUNDO = 80f

fun celdasAMundo(celdas: Float): Float = celdas * CELDA_MUNDO

fun mundoACeldas(mundo: Float): Float = mundo / CELDA_MUNDO

// Mundo -> pantalla (con la cámara: escala y desplazamiento).
fun mundoAPantalla(mundo: Offset, escala: Float, desplazamiento: Offset): Offset =
    Offset(mundo.x * escala + desplazamiento.x, mundo.y * escala + desplazamiento.y)

// Pantalla -> mundo.
fun pantallaAMundo(pantalla: Offset, escala: Float, desplazamiento: Offset): Offset =
    Offset(
        (pantalla.x - desplazamiento.x) / escala,
        (pantalla.y - desplazamiento.y) / escala
    )

// Ancho/alto de una pieza ya rotada (90° o 270° intercambian lados).
fun anchoRotado(def: ParteDef, rotacion: Int): Float =
    if (rotacion == 90 || rotacion == 270) def.altoCeldas else def.anchoCeldas

fun altoRotado(def: ParteDef, rotacion: Int): Float =
    if (rotacion == 90 || rotacion == 270) def.anchoCeldas else def.altoCeldas

// Rota un punto (en celdas, relativo a la esquina de la pieza) alrededor
// del centro de la pieza. La rotación es en sentido horario (la pantalla
// tiene la Y hacia abajo): 90° manda (x, y) a (-y, x).
fun rotarPunto(
    dx: Float,
    dy: Float,
    ancho: Float,
    alto: Float,
    rotacion: Int
): Offset {
    val cx = dx - ancho / 2f
    val cy = dy - alto / 2f
    val (rx, ry) = when (rotacion) {
        90 -> -cy to cx
        180 -> -cx to -cy
        270 -> cy to -cx
        else -> cx to cy
    }
    return Offset(ancho / 2f + rx, alto / 2f + ry)
}

// Posición de un pin en celdas (relativa a la esquina de la pieza,
// ya con la rotación aplicada).
fun posicionPinCeldas(parte: ComponenteData, def: ParteDef, pin: PinDef): Offset =
    rotarPunto(pin.dx, pin.dy, def.anchoCeldas, def.altoCeldas, parte.rotacion) +
        Offset(parte.x, parte.y)

// Posición de un pin en unidades de mundo.
fun posicionPinMundo(parte: ComponenteData, def: ParteDef, pin: PinDef): Offset {
    val celdas = posicionPinCeldas(parte, def, pin)
    return Offset(celdasAMundo(celdas.x), celdasAMundo(celdas.y))
}

// Centro de una pieza en celdas (para la dirección de salida del cable).
fun centroPiezaCeldas(parte: ComponenteData, def: ParteDef): Offset =
    Offset(parte.x + anchoRotado(def, parte.rotacion) / 2f, parte.y + altoRotado(def, parte.rotacion) / 2f)

// Dirección en la que sale el cable de un pin: del centro de la pieza
// hacia el pin (en celdas, normalizada).
fun direccionPin(parte: ComponenteData, def: ParteDef, pin: PinDef): Offset {
    val centro = centroPiezaCeldas(parte, def)
    val pos = posicionPinCeldas(parte, def, pin)
    val d = pos - centro
    val largo = hypot(d.x, d.y)
    return if (largo < 0.001f) Offset(1f, 0f) else Offset(d.x / largo, d.y / largo)
}

// Ids de pines: "piezaId:clave".
fun idPin(parteId: String, clavePin: String): String = "$parteId:$clavePin"

fun parteDePin(idPin: String): String = idPin.substringBefore(":")

fun claveDePin(idPin: String): String = idPin.substringAfter(":")

// Posición en mundo de todos los pines del modelo, por id de pin.
fun posicionesPines(modelo: CircuitModel): Map<String, Offset> {
    val mapa = mutableMapOf<String, Offset>()
    for (parte in modelo.componentes) {
        val def = PartesCatalogo.porTipo(parte.tipo) ?: continue
        for (pin in def.pines) {
            mapa[idPin(parte.id, pin.clave)] = posicionPinMundo(parte, def, pin)
        }
    }
    return mapa
}

// Dirección de salida de todos los pines, por id de pin.
fun direccionesPines(modelo: CircuitModel): Map<String, Offset> {
    val mapa = mutableMapOf<String, Offset>()
    for (parte in modelo.componentes) {
        val def = PartesCatalogo.porTipo(parte.tipo) ?: continue
        for (pin in def.pines) {
            mapa[idPin(parte.id, pin.clave)] = direccionPin(parte, def, pin)
        }
    }
    return mapa
}

// Un punto de una curva de Bézier cúbica.
fun puntoBezier(p0: Offset, p1: Offset, p2: Offset, p3: Offset, t: Float): Offset {
    val u = 1f - t
    val a = u * u * u
    val b = 3f * u * u * t
    val c = 3f * u * t * t
    val d = t * t * t
    return Offset(
        a * p0.x + b * p1.x + c * p2.x + d * p3.x,
        a * p0.y + b * p1.y + c * p2.y + d * p3.y
    )
}

// Los puntos de un cable curvo entre dos pines (en mundo). Los puntos
// de control salen en la dirección de cada pin, así el cable no cruza
// por encima de la pieza.
fun puntosCable(desde: Offset, dirDesde: Offset, hasta: Offset, dirHasta: Offset): List<Offset> {
    val distancia = hypot(hasta.x - desde.x, hasta.y - desde.y)
    val empuje = max(60f, distancia / 3f)
    val p1 = desde + dirDesde * empuje
    val p2 = hasta + dirHasta * empuje
    return (0..24).map { i -> puntoBezier(desde, p1, p2, hasta, i / 24f) }
}

// Puntos de un cable del modelo (si un extremo ya no existe, null).
fun puntosCableModelo(
    cable: CableData,
    pines: Map<String, Offset>,
    direcciones: Map<String, Offset>
): List<Offset>? {
    val desde = pines[cable.desde] ?: return null
    val hasta = pines[cable.hasta] ?: return null
    val dirDesde = direcciones[cable.desde] ?: Offset(1f, 0f)
    val dirHasta = direcciones[cable.hasta] ?: Offset(-1f, 0f)
    return puntosCable(desde, dirDesde, hasta, dirHasta)
}

// Distancia de un punto a un segmento (para saber si un toque cae
// encima de un cable).
fun distanciaASegmento(p: Offset, a: Offset, b: Offset): Float {
    val dx = b.x - a.x
    val dy = b.y - a.y
    val largo2 = dx * dx + dy * dy
    val t = if (largo2 == 0f) 0f else {
        ((p.x - a.x) * dx + (p.y - a.y) * dy) / largo2
    }.coerceIn(0f, 1f)
    val cerca = Offset(a.x + t * dx, a.y + t * dy)
    return hypot(p.x - cerca.x, p.y - cerca.y)
}

// Snap a la cuadrícula: la esquina de la pieza cae en celdas enteras.
fun snapCeldas(valor: Float): Float = valor.roundToInt().toFloat()

// Imán a los pines: al soltar una pieza, si uno de sus pines queda
// cerca del pin de otra pieza, la pieza se mueve lo justo para que
// los dos pines coincidan exactos. Devuelve el desplazamiento en
// celdas (0, 0) si no hay ningún pin cerca.
fun imanPin(
    movida: ComponenteData,
    modelo: CircuitModel,
    umbralCeldas: Float = 0.6f
): Offset {
    val def = PartesCatalogo.porTipo(movida.tipo) ?: return Offset.Zero
    val otrosPines = mutableListOf<Offset>()
    for (otra in modelo.componentes) {
        if (otra.id == movida.id) continue
        val defOtra = PartesCatalogo.porTipo(otra.tipo) ?: continue
        for (pin in defOtra.pines) {
            otrosPines += posicionPinCeldas(otra, defOtra, pin)
        }
    }
    var mejor: Offset? = null
    var mejorDistancia = Float.MAX_VALUE
    for (pin in def.pines) {
        val pos = posicionPinCeldas(movida, def, pin)
        for (otro in otrosPines) {
            val d = hypot(otro.x - pos.x, otro.y - pos.y)
            if (d < umbralCeldas && d < mejorDistancia) {
                mejorDistancia = d
                mejor = otro - pos
            }
        }
    }
    return mejor ?: Offset.Zero
}

// --- Detección de toques (todo en unidades de mundo) ---

// El pin más cercano a un punto, si está dentro del radio. Devuelve
// su id ("piezaId:clave") o null.
fun pinEnPunto(
    puntoMundo: Offset,
    modelo: CircuitModel,
    radioMundo: Float
): String? {
    var mejor: String? = null
    var mejorDistancia = Float.MAX_VALUE
    for ((id, pos) in posicionesPines(modelo)) {
        val d = hypot(pos.x - puntoMundo.x, pos.y - puntoMundo.y)
        if (d < radioMundo && d < mejorDistancia) {
            mejorDistancia = d
            mejor = id
        }
    }
    return mejor
}

// La pieza de más arriba bajo un punto (la última de la lista gana),
// o null si el punto cae en vacío.
fun piezaEnPunto(puntoMundo: Offset, modelo: CircuitModel): ComponenteData? {
    for (parte in modelo.componentes.asReversed()) {
        val def = PartesCatalogo.porTipo(parte.tipo) ?: continue
        val x0 = celdasAMundo(parte.x)
        val y0 = celdasAMundo(parte.y)
        val x1 = x0 + celdasAMundo(anchoRotado(def, parte.rotacion))
        val y1 = y0 + celdasAMundo(altoRotado(def, parte.rotacion))
        if (puntoMundo.x in x0..x1 && puntoMundo.y in y0..y1) return parte
    }
    return null
}

// El cable bajo un punto (muestreando su curva), o null.
fun cableEnPunto(
    puntoMundo: Offset,
    modelo: CircuitModel,
    radioMundo: Float
): CableData? {
    val pines = posicionesPines(modelo)
    val direcciones = direccionesPines(modelo)
    for (cable in modelo.cables) {
        val puntos = puntosCableModelo(cable, pines, direcciones) ?: continue
        for (i in 0 until puntos.size - 1) {
            if (distanciaASegmento(puntoMundo, puntos[i], puntos[i + 1]) < radioMundo) {
                return cable
            }
        }
    }
    return null
}

// El rectángulo que ocupan las piezas (en mundo), o null si no hay.
fun limitesContenido(modelo: CircuitModel): Pair<Offset, Offset>? {
    var minX = Float.MAX_VALUE
    var minY = Float.MAX_VALUE
    var maxX = -Float.MAX_VALUE
    var maxY = -Float.MAX_VALUE
    var hay = false
    for (parte in modelo.componentes) {
        val def = PartesCatalogo.porTipo(parte.tipo) ?: continue
        val x0 = celdasAMundo(parte.x)
        val y0 = celdasAMundo(parte.y)
        val x1 = x0 + celdasAMundo(anchoRotado(def, parte.rotacion))
        val y1 = y0 + celdasAMundo(altoRotado(def, parte.rotacion))
        minX = minOf(minX, x0)
        minY = minOf(minY, y0)
        maxX = maxOf(maxX, x1)
        maxY = maxOf(maxY, y1)
        hay = true
    }
    return if (hay) Offset(minX, minY) to Offset(maxX, maxY) else null
}
