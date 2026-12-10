package com.circuitnexus.feature.workbench

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.circuitnexus.core.data.model.CableData
import com.circuitnexus.core.data.model.CircuitModel
import com.circuitnexus.core.data.model.ComponenteData
import kotlin.math.abs
import kotlin.math.hypot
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

// Eje dominante de una dirección (horizontal o vertical, unitario):
// el cable sale del pin por este eje.
fun ejeDominante(dir: Offset): Offset =
    if (abs(dir.x) >= abs(dir.y)) {
        Offset(if (dir.x >= 0f) 1f else -1f, 0f)
    } else {
        Offset(0f, if (dir.y >= 0f) 1f else -1f)
    }

// Los puntos de un cable ortogonal entre dos pines (en mundo),
// estilo Proteus: solo tramos horizontales y verticales, siguiendo
// la cuadrícula, nunca curvas libres. Sale de cada pin por su eje
// dominante (un stub de media celda) y entre los dos stubs une con
// una L (una esquina) o, si la L cruzaría una pieza, con una Z por
// un carril libre a 1-2 celdas. Devuelve la polilínea completa
// (desde, ..., hasta); el dibujo la traza tal cual y la pulsación
// larga para borrar recorre los mismos tramos rectos.
fun puntosCable(
    desde: Offset,
    dirDesde: Offset,
    hasta: Offset,
    dirHasta: Offset,
    obstaculos: List<Rect> = emptyList()
): List<Offset> {
    val ejeDesde = ejeDominante(dirDesde)
    val ejeHasta = ejeDominante(dirHasta)
    val mediaCelda = CELDA_MUNDO / 2f
    val a = desde + ejeDesde * mediaCelda
    val b = hasta + ejeHasta * mediaCelda

    // Candidatos en orden de preferencia: recto (pines alineados),
    // L (primero la que sigue el eje de salida del pin), L al revés,
    // y Z por carriles libres a 1-2 celdas del tramo largo.
    val candidatos = mutableListOf<List<Offset>>()
    if (abs(a.x - b.x) < 1f || abs(a.y - b.y) < 1f) {
        candidatos += listOf(a, b)
    }
    val lHorizontalPrimero = listOf(a, Offset(b.x, a.y), b)
    val lVerticalPrimero = listOf(a, Offset(a.x, b.y), b)
    if (ejeDesde.x != 0f) {
        candidatos += lHorizontalPrimero
        candidatos += lVerticalPrimero
    } else {
        candidatos += lVerticalPrimero
        candidatos += lHorizontalPrimero
    }
    for (d in listOf(CELDA_MUNDO, -CELDA_MUNDO, CELDA_MUNDO * 2f, -CELDA_MUNDO * 2f)) {
        if (ejeDesde.x != 0f) {
            val carrilY = a.y + d
            candidatos += listOf(a, Offset(a.x, carrilY), Offset(b.x, carrilY), b)
        } else {
            val carrilX = a.x + d
            candidatos += listOf(a, Offset(carrilX, a.y), Offset(carrilX, b.y), b)
        }
    }
    // La primera ruta limpia gana; si ninguna lo es, la más corta.
    val elegida = candidatos.firstOrNull { rutaLimpia(it, obstaculos) }
        ?: candidatos.minByOrNull { largoRuta(it) }
        ?: listOf(a, b)
    return (listOf(desde) + elegida + listOf(hasta)).sinRepetidosSeguidos()
}

// Largo total de una ruta (suma de sus tramos).
fun largoRuta(puntos: List<Offset>): Float {
    var largo = 0f
    for (i in 0 until puntos.size - 1) {
        largo += hypot(puntos[i + 1].x - puntos[i].x, puntos[i + 1].y - puntos[i].y)
    }
    return largo
}

// Quita puntos repetidos seguidos (tramos de largo cero).
fun List<Offset>.sinRepetidosSeguidos(): List<Offset> {
    val salida = mutableListOf<Offset>()
    for (p in this) {
        if (salida.isEmpty() || hypot(p.x - salida.last().x, p.y - salida.last().y) > 0.5f) {
            salida += p
        }
    }
    return salida
}

// ¿La ruta cruza alguna pieza? Los tramos se prueban contra los
// rectángulos de las piezas encogidos un poco (6 unidades), para que
// rozar el borde no cuente como cruzar: el stub sale del pin, que
// está justo en el borde de su pieza.
fun rutaLimpia(ruta: List<Offset>, obstaculos: List<Rect>): Boolean {
    if (obstaculos.isEmpty()) return true
    val encogidos = obstaculos.map { it.deflate(6f) }
    for (i in 0 until ruta.size - 1) {
        val p = ruta[i]
        val q = ruta[i + 1]
        for (rect in encogidos) {
            if (segmentoCruzaRect(p, q, rect)) return false
        }
    }
    return true
}

// ¿El segmento cruza el rectángulo? (Rozar el borde no cuenta.)
fun segmentoCruzaRect(a: Offset, b: Offset, rect: Rect): Boolean {
    if (rect.contains(a) || rect.contains(b)) return true
    val esquinas = listOf(
        Offset(rect.left, rect.top),
        Offset(rect.right, rect.top),
        Offset(rect.right, rect.bottom),
        Offset(rect.left, rect.bottom)
    )
    for (i in esquinas.indices) {
        val c = esquinas[i]
        val d = esquinas[(i + 1) % esquinas.size]
        if (segmentosSeCruzan(a, b, c, d)) return true
    }
    return false
}

// ¿Los dos segmentos se cruzan (sin contar toques en los extremos)?
fun segmentosSeCruzan(p1: Offset, p2: Offset, p3: Offset, p4: Offset): Boolean {
    fun orient(a: Offset, b: Offset, c: Offset): Float =
        (b.x - a.x) * (c.y - a.y) - (b.y - a.y) * (c.x - a.x)
    val d1 = orient(p3, p4, p1)
    val d2 = orient(p3, p4, p2)
    val d3 = orient(p1, p2, p3)
    val d4 = orient(p1, p2, p4)
    return ((d1 > 0f) != (d2 > 0f)) && ((d3 > 0f) != (d4 > 0f))
}

// Rectángulos de las piezas del modelo (en mundo), para que el
// trazado de cables los rodee en vez de cruzarlos.
fun rectangulosPiezas(modelo: CircuitModel): List<Rect> {
    val rects = mutableListOf<Rect>()
    for (parte in modelo.componentes) {
        val def = PartesCatalogo.porTipo(parte.tipo) ?: continue
        val x0 = celdasAMundo(parte.x)
        val y0 = celdasAMundo(parte.y)
        val x1 = x0 + celdasAMundo(anchoRotado(def, parte.rotacion))
        val y1 = y0 + celdasAMundo(altoRotado(def, parte.rotacion))
        rects += Rect(x0, y0, x1, y1)
    }
    return rects
}

// Puntos de un cable del modelo (si un extremo ya no existe, null).
// `obstaculos` son los rectángulos de las piezas (en mundo).
fun puntosCableModelo(
    cable: CableData,
    pines: Map<String, Offset>,
    direcciones: Map<String, Offset>,
    obstaculos: List<Rect> = emptyList()
): List<Offset>? {
    val desde = pines[cable.desde] ?: return null
    val hasta = pines[cable.hasta] ?: return null
    val dirDesde = direcciones[cable.desde] ?: Offset(1f, 0f)
    val dirHasta = direcciones[cable.hasta] ?: Offset(-1f, 0f)
    return puntosCable(desde, dirDesde, hasta, dirHasta, obstaculos)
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

// El cable bajo un punto (recorriendo sus tramos rectos), o null.
fun cableEnPunto(
    puntoMundo: Offset,
    modelo: CircuitModel,
    radioMundo: Float
): CableData? {
    val pines = posicionesPines(modelo)
    val direcciones = direccionesPines(modelo)
    val obstaculos = rectangulosPiezas(modelo)
    for (cable in modelo.cables) {
        val puntos = puntosCableModelo(cable, pines, direcciones, obstaculos) ?: continue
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
