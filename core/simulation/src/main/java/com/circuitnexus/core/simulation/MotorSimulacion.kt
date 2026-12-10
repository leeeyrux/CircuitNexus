package com.circuitnexus.core.simulation

import kotlin.math.abs

// Motor de simulación (Fase 3): Kotlin puro, sin ninguna dependencia
// Android, para poder probarlo con tests unitarios en la JVM.
//
// Qué hace: dado un circuito (piezas + cables), calcula el voltaje y
// la corriente reales de cada pieza y de cada cable, en un instante
// de tiempo. El 555 alterna su salida con el tiempo, así que el LED
// parpadea de verdad.
//
// Cómo funciona, en pocas palabras: los pines unidos por cables son
// el mismo punto eléctrico (un nodo). Cada pieza es una rama entre
// dos nodos: la batería y el 555 son fuentes de voltaje, la
// resistencia y el interruptor cerrado son conductancias, y el LED
// es un diodo de dos tramos (apagado = abierto, encendido = 2 V en
// serie con 2 Ω). Todo se resuelve con análisis nodal modificado
// (MNA) y eliminación de Gauss con pivoteo.
//
// OJO — los nodos se forman SOLO con los cables: el interior de una
// pieza NO une sus dos pines (si lo hiciera, la resistencia quedaría
// cortocircuitada y no pasaría nada por ella). La lógica de "unir por
// dentro" de la v6 era solo para pintar los cables de colores, no
// para simular. La batería tampoco une sus dos terminales.
//
// Simplificaciones documentadas:
// - LED: modelo de dos tramos con Vf = 2 V y resistencia dinámica
//   de 2 Ω cuando está encendido. No es el modelo de Shockley: da
//   la corriente correcta al miliamperio en los casos de la app
//   (9 V + 330 Ω + LED = unos 21 mA) y es estable sin iteraciones
//   de Newton.
// - 555: modelo de comportamiento, no el chip por dentro. Su salida
//   (pin 3) se modela como una fuente de voltaje entre su pin 8
//   (alimentación) y su pin 3, como la etapa de salida del chip de
//   verdad: arriba, el pin 3 queda unido al pin 8 (sale Vcc); abajo,
//   el pin 3 queda a 0 V. Así la corriente del LED sale de la
//   batería, pasa por el pin 8 y el pin 3, y vuelve por tierra, y la
//   batería mide su corriente real (unos 63 mA en el Semáforo).
//   La salida alterna a la frecuencia puesta (1-10 Hz, mitad del
//   tiempo arriba). Vcc es el voltaje de la batería que alimenta su
//   pin 8: si el pin 8 no está conectado a ninguna batería (por
//   ejemplo, con el interruptor abierto en la Alarma), Vcc es 0 y
//   la salida no se mueve. Los pines 2, 4, 5, 6 y 7 no se modelan:
//   en las plantillas no llevan nada conectado. El consumo propio
//   del 555 no se cuenta.
// - Capacitor / inductor / op-amp: NO están en la paleta todavía,
//   así que no hay piezas para ellos. El motor queda listo con el
//   modelo acompañante de ModeloAcompanante (para un capacitor
//   futuro) sin inventar ninguna pieza nueva.
// - Los cables son ideales (sin resistencia): la corriente de cada
//   cable se toma de la rama que pasa por él (ver cableCorriente).

// Tipos de pieza que el motor conoce (los mismos ids estables de
// TiposPieza en core:data, repetidos aquí para que este módulo no
// dependa de ningún módulo Android).
const val TIPO_BATERIA = "bateria"
const val TIPO_RESISTENCIA = "resistencia"
const val TIPO_LED = "led"
const val TIPO_INTERRUPTOR = "interruptor"
const val TIPO_555 = "555"

// Voltaje a partir del cual el LED se enciende, resistencia que
// ofrece encendido, corriente a partir de la cual se considera
// encendido, y corriente a partir de la cual corre peligro.
const val LED_VOLTAJE_ENCENDIDO = 2.0
const val LED_RESISTENCIA_ENCENDIDO = 2.0
const val LED_CORRIENTE_MINIMA_ENCENDIDO = 0.001
const val LED_CORRIENTE_PELIGRO = 0.030

// Resistencia de un interruptor cerrado (casi un cable).
const val INTERRUPTOR_RESISTENCIA_CERRADO = 0.01

// Una conductancia minúscula de cada nodo a tierra: evita matrices
// singulares cuando un nodo flota sin camino a ninguna batería
// (un circuito abierto mide 0 V, no se rompe el cálculo).
const val CONDUCTANCIA_MINIMA = 1e-9

// Una pieza para simular: su id, su tipo, su valor principal
// (V de la batería, Ω de la resistencia, Hz del 555, 0/1 del
// interruptor) y el color del LED (no afecta a la simulación).
data class PiezaSim(
    val id: String,
    val tipo: String,
    val valor: Double,
    val color: Int = 0
)

// Un cable para simular: su id y los dos pines que une, con forma
// "piezaId:pin" (igual que en el modelo de la mesa).
data class CableSim(
    val id: String,
    val desde: String,
    val hasta: String
)

// Un circuito para simular: piezas + cables.
data class CircuitoSim(
    val piezas: List<PiezaSim>,
    val cables: List<CableSim>
)

// Lo que el motor devuelve de una pieza: su voltaje (V) y su
// corriente (A, en valor absoluto), y si está encendida (LED con
// corriente suficiente, o 555 con la salida arriba).
data class ResultadoPieza(
    val id: String,
    val voltajeVoltios: Double,
    val corrienteAmperios: Double,
    val encendido: Boolean
)

// Lo que el motor devuelve de un cable: su corriente (A), con signo:
// positiva si va de "desde" a "hasta", negativa si va al revés.
// El signo marca la dirección de las partículas de energía.
data class ResultadoCable(
    val id: String,
    val corrienteAmperios: Double
)

// Todo el resultado de una simulación en un instante de tiempo.
// `voltajesPin` es el voltaje de cada pin contra tierra (el − de la
// batería es 0 V): lo usan el multímetro y el osciloscopio de la
// Fase 4 para medir en cualquier punto sin volver a resolver.
data class ResultadoSim(
    val piezas: Map<String, ResultadoPieza>,
    val cables: Map<String, ResultadoCable>,
    val tiempoSeg: Double,
    val ledsEncendidos: Set<String>,
    val peligroLedIds: Set<String>,
    val voltajesPin: Map<String, Double> = emptyMap()
) {
    val hayPeligro: Boolean get() = peligroLedIds.isNotEmpty()
}

// Unión-find pequeño: une pines que son el mismo nodo eléctrico.
private class UnionFind(ids: Collection<String>) {
    private val padre = ids.associateWith { it }.toMutableMap()
    fun raiz(id: String): String {
        var r = id
        while (padre[r] != r) r = padre.getValue(r)
        var n = id
        while (padre[n] != r) {
            val siguiente = padre.getValue(n)
            padre[n] = r
            n = siguiente
        }
        return r
    }
    fun unir(a: String, b: String) {
        val ra = raiz(a)
        val rb = raiz(b)
        if (ra != rb) padre[ra] = rb
    }
}

// Los pines que tiene cada tipo de pieza ("a" es la izquierda y "b"
// la derecha en las piezas de 2 pines; el 555 usa sus números de
// pin reales).
fun pinesDe(tipo: String): List<String> = when (tipo) {
    TIPO_555 -> listOf("1", "2", "3", "4", "5", "6", "7", "8")
    else -> listOf("a", "b")
}

private fun parteDePin(idPin: String): String = idPin.substringBefore(":")
private fun claveDePin(idPin: String): String = idPin.substringAfter(":")

// Una rama resuelta: sus dos pines y su corriente de "a" a "b".
// Para el 555, pinA es "8" y pinB es "3" (la corriente de salida,
// que entra por el pin 8 y sale por el pin 3 hacia la carga).
private data class RamaResuelta(
    val tipo: String,
    val pinA: String,
    val pinB: String,
    val corrienteAB: Double
)

// El circuito ya resuelto: voltajes de nodo y corrientes de rama.
private class Resuelto(
    private val voltajePin: (String) -> Double,
    private val ramas: Map<String, RamaResuelta>
) {
    fun voltajeEntre(pinA: String, pinB: String): Double =
        voltajePin(pinB) - voltajePin(pinA)

    // Voltaje de una pieza en el sentido de su corriente: V(a) − V(b).
    // La corriente de la rama va de "a" a "b" (así lo estampan la
    // resistencia, el interruptor y el LED: I = G·(Va − Vb − Vf)), así
    // que el voltaje que enciende el LED es Va − Vb. Antes devolvía
    // V(b) − V(a) y el LED veía −9 V en serie (nunca llegaba a 2 V):
    // por eso ninguna rama tenía corriente, ni halo, ni partículas,
    // ni aviso de peligro, aunque el panel mostrara |−12| = 12 V.
    fun voltajePieza(pieza: PiezaSim): Double =
        voltajeEntre(pieza.id + ":" + "b", pieza.id + ":" + "a")

    fun corrientePieza(pieza: PiezaSim): Double =
        ramas[pieza.id]?.corrienteAB ?: 0.0

    // Voltaje de un pin contra tierra (0 V = el − de la batería).
    fun voltajePin(pin: String): Double = voltajePin(pin)

    fun ramaDe(piezaId: String): RamaResuelta? = ramas[piezaId]
}

object MotorSimulacion {

    // Simula el circuito en el instante `tiempoSeg` (el 555 depende
    // del tiempo; el resto del circuito es instantáneo).
    fun simular(circuito: CircuitoSim, tiempoSeg: Double = 0.0): ResultadoSim {
        val piezas = circuito.piezas
        // Todos los pines que existen, para el union-find.
        val todosPines = mutableSetOf<String>()
        for (pieza in piezas) {
            for (pin in pinesDe(pieza.tipo)) todosPines += pieza.id + ":" + pin
        }
        // Nodos: solo los cables unen pines (ver el comentario de
        // arriba: el interior de las piezas NO es un cable).
        val nodos = UnionFind(todosPines)
        for (cable in circuito.cables) {
            if (cable.desde in todosPines && cable.hasta in todosPines) {
                nodos.unir(cable.desde, cable.hasta)
            }
        }
        // Alimentación: como los nodos, pero el interruptor cerrado
        // también une sus dos pines (en la Alarma, batería →
        // interruptor → pin 8 del 555). Sirve solo para saber si el
        // pin 8 del 555 está alimentado.
        val alimentacion = UnionFind(todosPines)
        for (cable in circuito.cables) {
            if (cable.desde in todosPines && cable.hasta in todosPines) {
                alimentacion.unir(cable.desde, cable.hasta)
            }
        }
        for (pieza in piezas) {
            if (pieza.tipo == TIPO_INTERRUPTOR && pieza.valor >= 1.0) {
                alimentacion.unir(pieza.id + ":" + "a", pieza.id + ":" + "b")
            }
        }

        // Voltaje que alimenta a cada 555 (Vcc): el de la batería
        // cuyo + llega a su pin 8 y cuyo − llega a su pin 1.
        fun vccDe(cerebro: PiezaSim): Double {
            val pin8 = alimentacion.raiz(cerebro.id + ":" + "8")
            val pin1 = alimentacion.raiz(cerebro.id + ":" + "1")
            for (bateria in piezas) {
                if (bateria.tipo != TIPO_BATERIA) continue
                if (alimentacion.raiz(bateria.id + ":" + "b") == pin8 &&
                    alimentacion.raiz(bateria.id + ":" + "a") == pin1
                ) {
                    return bateria.valor
                }
            }
            return 0.0
        }

        // Salida del 555 en este instante: arriba la mitad del ciclo.
        fun salidaAlta(cerebro: PiezaSim): Boolean {
            val frecuencia = cerebro.valor.coerceIn(0.1, 100.0)
            val fase = (tiempoSeg * frecuencia) % 1.0
            return fase < 0.5
        }

        // Iteración del LED: empieza apagado; si el voltaje entre sus
        // pines llega a 2 V se enciende, y si encendido la corriente
        // sale negativa se apaga. Unas pocas vueltas bastan.
        val ledEncendido = mutableMapOf<String, Boolean>()
        for (pieza in piezas) {
            if (pieza.tipo == TIPO_LED) ledEncendido[pieza.id] = false
        }
        var resuelto = resolver(circuito, nodos, ledEncendido, ::vccDe, ::salidaAlta)
        for (vuelta in 0 until 11) {
            var cambio = false
            for (pieza in piezas) {
                if (pieza.tipo != TIPO_LED) continue
                val voltaje = resuelto.voltajePieza(pieza)
                val encendido = ledEncendido.getValue(pieza.id)
                if (!encendido && voltaje >= LED_VOLTAJE_ENCENDIDO) {
                    ledEncendido[pieza.id] = true
                    cambio = true
                } else if (encendido) {
                    val corriente = (voltaje - LED_VOLTAJE_ENCENDIDO) / LED_RESISTENCIA_ENCENDIDO
                    if (corriente <= 0.0005) {
                        ledEncendido[pieza.id] = false
                        cambio = true
                    }
                }
            }
            if (!cambio) break
            resuelto = resolver(circuito, nodos, ledEncendido, ::vccDe, ::salidaAlta)
        }

        // Resultados por pieza.
        val resultadosPiezas = mutableMapOf<String, ResultadoPieza>()
        val ledsEncendidos = mutableSetOf<String>()
        val peligro = mutableSetOf<String>()
        for (pieza in piezas) {
            val voltaje = when (pieza.tipo) {
                // La batería se mide de − a + (su voltaje es positivo).
                TIPO_BATERIA -> resuelto.voltajeEntre(pieza.id + ":" + "a", pieza.id + ":" + "b")
                // El 555 se mide por su alimentación (pin 8 contra pin 1).
                TIPO_555 -> resuelto.voltajeEntre(pieza.id + ":" + "1", pieza.id + ":" + "8")
                else -> resuelto.voltajePieza(pieza)
            }
            val corriente = abs(resuelto.corrientePieza(pieza))
            val encendido = when (pieza.tipo) {
                TIPO_LED -> corriente > LED_CORRIENTE_MINIMA_ENCENDIDO
                TIPO_555 -> salidaAlta(pieza) && vccDe(pieza) > 0.0
                else -> corriente > LED_CORRIENTE_MINIMA_ENCENDIDO
            }
            if (pieza.tipo == TIPO_LED && encendido) ledsEncendidos += pieza.id
            if (pieza.tipo == TIPO_LED && corriente > LED_CORRIENTE_PELIGRO) peligro += pieza.id
            resultadosPiezas[pieza.id] = ResultadoPieza(
                id = pieza.id,
                voltajeVoltios = abs(voltaje),
                corrienteAmperios = corriente,
                encendido = encendido
            )
        }

        // Corriente de cada cable (ver cableCorriente).
        val resultadosCables = mutableMapOf<String, ResultadoCable>()
        for (cable in circuito.cables) {
            resultadosCables[cable.id] = ResultadoCable(
                id = cable.id,
                corrienteAmperios = cableCorriente(cable, resuelto)
            )
        }
        // Voltaje de cada pin contra tierra (Fase 4: multímetro y
        // osciloscopio leen aquí sin volver a resolver).
        val voltajesPin = todosPines.associateWith { resuelto.voltajePin(it) }
        return ResultadoSim(
            piezas = resultadosPiezas,
            cables = resultadosCables,
            tiempoSeg = tiempoSeg,
            ledsEncendidos = ledsEncendidos,
            peligroLedIds = peligro,
            voltajesPin = voltajesPin
        )
    }

    // Corriente de un cable, con signo (positiva = de "desde" a
    // "hasta"). El cable es ideal, así que su corriente es la de la
    // rama que pasa por él: se mira la pieza de cada extremo y se
    // prefiere la rama de 2 pines (resistencia, LED, interruptor),
    // luego la batería y luego la salida del 555. En un circuito en
    // serie todas dan lo mismo; en el Semáforo cada cable a una
    // resistencia lleva solo la corriente de su propia rama.
    private fun cableCorriente(cable: CableSim, resuelto: Resuelto): Double {
        var mejor: Double? = null
        var mejorPuntaje = Int.MAX_VALUE
        for (extremo in listOf(cable.desde, cable.hasta)) {
            val piezaId = parteDePin(extremo)
            val rama = resuelto.ramaDe(piezaId) ?: continue
            val clave = claveDePin(extremo)
            if (clave != rama.pinA && clave != rama.pinB) continue
            val puntaje = when (rama.tipo) {
                TIPO_RESISTENCIA, TIPO_LED, TIPO_INTERRUPTOR -> 0
                TIPO_BATERIA -> 1
                else -> 2
            }
            // Corriente que entra a la pieza por este pin: si el pin
            // es "a", la corriente de la rama entra por él; si es
            // "b", sale por él.
            val entraPorPin = if (clave == rama.pinA) rama.corrienteAB else -rama.corrienteAB
            // Sentido en el cable (desde → hasta): si el extremo es
            // "desde", la corriente que entra a la pieza viene del
            // otro lado, así que el signo se invierte.
            val conSigno = if (extremo == cable.desde) -entraPorPin else entraPorPin
            if (puntaje < mejorPuntaje || (puntaje == mejorPuntaje && abs(conSigno) > abs(mejor ?: 0.0))) {
                mejorPuntaje = puntaje
                mejor = conSigno
            }
        }
        return mejor ?: 0.0
    }

    // Resuelve un paso MNA con los LED en el estado dado.
    // `nodos` es el union-find de cables (no se vuelve a construir).
    private fun resolver(
        circuito: CircuitoSim,
        nodos: UnionFind,
        ledEncendido: Map<String, Boolean>,
        vccDe: (PiezaSim) -> Double,
        salidaAlta: (PiezaSim) -> Boolean
    ): Resuelto {
        val piezas = circuito.piezas
        val raicesTierra = piezas
            .filter { it.tipo == TIPO_BATERIA }
            .map { nodos.raiz(it.id + ":" + "a") }
            .toSet()
        val indiceNodo = mutableMapOf<String, Int>()
        for (pieza in piezas) {
            for (pin in pinesDe(pieza.tipo)) {
                val r = nodos.raiz(pieza.id + ":" + pin)
                if (r !in raicesTierra && r !in indiceNodo) {
                    indiceNodo[r] = indiceNodo.size
                }
            }
        }
        val n = indiceNodo.size
        fun idx(pin: String): Int? {
            val r = nodos.raiz(pin)
            if (r in raicesTierra) return null
            return indiceNodo[r]
        }
        fun voltaje(pin: String, x: DoubleArray): Double {
            val i = idx(pin) ?: return 0.0
            return x[i]
        }

        // Fuentes de voltaje: batería (a → b) y 555 (pin 8 → pin 3).
        data class Fuente(val pinA: String, val pinB: String, val voltios: Double, val piezaId: String)
        val fuentes = mutableListOf<Fuente>()
        for (pieza in piezas) {
            when (pieza.tipo) {
                TIPO_BATERIA -> fuentes += Fuente(pieza.id + ":" + "a", pieza.id + ":" + "b", pieza.valor, pieza.id)
                TIPO_555 -> {
                    val vcc = vccDe(pieza)
                    // V(pin 3) - V(pin 8): 0 arriba (pin 3 = Vcc),
                    // -Vcc abajo (pin 3 = 0).
                    val salida = if (salidaAlta(pieza)) 0.0 else -vcc
                    fuentes += Fuente(pieza.id + ":" + "8", pieza.id + ":" + "3", salida, pieza.id)
                }
            }
        }
        val m = fuentes.size
        val tam = n + m
        val matriz = Array(tam) { DoubleArray(tam + 1) }

        // Conductancias: resistencia, interruptor cerrado y LED
        // encendido (con su fuente de 2 V en serie). El LED apagado
        // y el interruptor abierto no ponen rama: son un circuito
        // abierto. La rama del LED es I = G * (Va - Vb - Vf): en la
        // matriz suma G a la diagonal y G * Vf al lado derecho.
        fun estamparConductancia(pinA: String, pinB: String, g: Double, fuenteSerie: Double = 0.0) {
            val a = idx(pinA)
            val b = idx(pinB)
            if (a != null) {
                matriz[a][a] += g
                if (b != null) matriz[a][b] -= g
                matriz[a][tam] += g * fuenteSerie
            }
            if (b != null) {
                matriz[b][b] += g
                if (a != null) matriz[b][a] -= g
                matriz[b][tam] -= g * fuenteSerie
            }
        }
        for (pieza in piezas) {
            when (pieza.tipo) {
                TIPO_RESISTENCIA -> {
                    val r = pieza.valor.coerceAtLeast(1.0)
                    estamparConductancia(pieza.id + ":" + "a", pieza.id + ":" + "b", 1.0 / r)
                }
                TIPO_INTERRUPTOR -> {
                    if (pieza.valor >= 1.0) {
                        estamparConductancia(
                            pieza.id + ":" + "a", pieza.id + ":" + "b",
                            1.0 / INTERRUPTOR_RESISTENCIA_CERRADO
                        )
                    }
                }
                TIPO_LED -> {
                    if (ledEncendido.getValue(pieza.id)) {
                        estamparConductancia(
                            pieza.id + ":" + "a", pieza.id + ":" + "b",
                            1.0 / LED_RESISTENCIA_ENCENDIDO, LED_VOLTAJE_ENCENDIDO
                        )
                    }
                }
            }
        }
        // Conductancia mínima a tierra en cada nodo (nodos flotantes).
        for (i in 0 until n) matriz[i][i] += CONDUCTANCIA_MINIMA
        // Fuentes de voltaje (MNA): una incógnita de corriente por
        // fuente, que circula de pin A a pin B por dentro de la
        // fuente. La fila de la fuente dice Vb - Va = voltios.
        for ((k, fuente) in fuentes.withIndex()) {
            val col = n + k
            val a = idx(fuente.pinA)
            val b = idx(fuente.pinB)
            if (a != null) matriz[a][col] += 1.0
            if (b != null) matriz[b][col] -= 1.0
            if (a != null) matriz[col][a] -= 1.0
            if (b != null) matriz[col][b] += 1.0
            matriz[col][tam] = fuente.voltios
        }

        val x = resolverGauss(matriz, tam)
        val ramas = mutableMapOf<String, RamaResuelta>()
        for (pieza in piezas) {
            when (pieza.tipo) {
                TIPO_BATERIA, TIPO_555 -> {
                    val k = fuentes.indexOfFirst { it.piezaId == pieza.id }
                    val corriente = if (k >= 0) x[n + k] else 0.0
                    val (pinA, pinB) = if (pieza.tipo == TIPO_BATERIA) {
                        "a" to "b"
                    } else {
                        "8" to "3"
                    }
                    ramas[pieza.id] = RamaResuelta(pieza.tipo, pinA, pinB, corriente)
                }
                TIPO_RESISTENCIA -> {
                    val va = voltaje(pieza.id + ":" + "a", x)
                    val vb = voltaje(pieza.id + ":" + "b", x)
                    val r = pieza.valor.coerceAtLeast(1.0)
                    ramas[pieza.id] = RamaResuelta(pieza.tipo, "a", "b", (va - vb) / r)
                }
                TIPO_INTERRUPTOR -> {
                    val va = voltaje(pieza.id + ":" + "a", x)
                    val vb = voltaje(pieza.id + ":" + "b", x)
                    val corriente = if (pieza.valor >= 1.0) {
                        (va - vb) / INTERRUPTOR_RESISTENCIA_CERRADO
                    } else {
                        0.0
                    }
                    ramas[pieza.id] = RamaResuelta(pieza.tipo, "a", "b", corriente)
                }
                TIPO_LED -> {
                    val va = voltaje(pieza.id + ":" + "a", x)
                    val vb = voltaje(pieza.id + ":" + "b", x)
                    val corriente = if (ledEncendido.getValue(pieza.id)) {
                        (va - vb - LED_VOLTAJE_ENCENDIDO) / LED_RESISTENCIA_ENCENDIDO
                    } else {
                        0.0
                    }
                    ramas[pieza.id] = RamaResuelta(pieza.tipo, "a", "b", corriente)
                }
            }
        }
        val voltajePin: (String) -> Double = { pin -> voltaje(pin, x) }
        return Resuelto(voltajePin, ramas)
    }

    // Eliminación de Gauss con pivoteo parcial. Devuelve el vector
    // solución; si una fila queda sin pivote (circuito degenerado),
    // esa incógnita queda en 0 en vez de romper la app.
    fun resolverGauss(matriz: Array<DoubleArray>, tam: Int): DoubleArray {
        val a = Array(tam) { matriz[it].copyOf() }
        val x = DoubleArray(tam)
        for (col in 0 until tam) {
            var pivote = col
            var mejor = abs(a[col][col])
            for (fila in col + 1 until tam) {
                if (abs(a[fila][col]) > mejor) {
                    mejor = abs(a[fila][col])
                    pivote = fila
                }
            }
            if (mejor < 1e-12) continue
            if (pivote != col) {
                val tmp = a[col]
                a[col] = a[pivote]
                a[pivote] = tmp
            }
            for (fila in col + 1 until tam) {
                val factor = a[fila][col] / a[col][col]
                if (factor == 0.0) continue
                for (k in col..tam) a[fila][k] -= factor * a[col][k]
            }
        }
        for (fila in tam - 1 downTo 0) {
            if (abs(a[fila][fila]) < 1e-12) {
                x[fila] = 0.0
                continue
            }
            var suma = a[fila][tam]
            for (k in fila + 1 until tam) suma -= a[fila][k] * x[k]
            x[fila] = suma / a[fila][fila]
        }
        return x
    }
}
