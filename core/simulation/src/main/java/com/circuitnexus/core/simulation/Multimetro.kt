package com.circuitnexus.core.simulation

import kotlin.math.abs
import kotlin.math.sqrt

// Multímetro (Fase 4): Kotlin puro. Dada una simulación ya resuelta,
// lee lo que mediría un multímetro real.
//
// Dos modos, como el aparato de verdad:
// - Voltaje: las dos sondas (roja y negra) en dos pines cualesquiera
//   (en paralelo) y la lectura es la diferencia de voltaje entre
//   ellos. Si los dos pines son los de una misma pieza de 2 pines,
//   también trae su corriente y su resistencia.
// - Corriente: se mide EN SERIE, abriendo el circuito. El usuario
//   quita el cable donde quiere medir y pone la banana roja en el
//   pin de donde salía el cable y la negra en el pin a donde
//   llegaba. El multímetro puentea ese hueco (un conductor ideal en
//   la simulación) y la corriente que muestra es la de esa rama.
//   Si las dos sondas caen en dos pines que YA están conectados por
//   el circuito (los dos lados de la batería, los dos lados de una
//   pieza...), el multímetro queda en paralelo y es un
//   cortocircuito: `conectados` lo detecta y la pantalla avisa, sin
//   romper la simulación (el puente no se mete en el motor).
//
// El voltaje alterno (RMS) se calcula aparte a partir de las
// muestras del osciloscopio.
data class Medicion(
    val voltajeVoltios: Double,
    val corrienteAmperios: Double?,
    val resistenciaOhmios: Double?,
    val continuidad: Boolean
)

// Id del cable virtual con el que el multímetro puentea el hueco en
// modo Corriente: no existe en el modelo guardado, solo en la
// entrada que se le pasa al motor.
const val ID_CABLE_MULTIMETRO = "multimetro"

object Multimetro {

    // Mide entre dos pines (modo Voltaje): V(roja) − V(negra). El
    // signo dice la polaridad: negativo si la negra está a más
    // voltaje que la roja, como en un multímetro de verdad.
    fun medirVoltaje(
        resultado: ResultadoSim,
        pinRoja: String,
        pinNegra: String,
        circuito: CircuitoSim
    ): Medicion? {
        val vRoja = resultado.voltajesPin[pinRoja] ?: return null
        val vNegra = resultado.voltajesPin[pinNegra] ?: return null
        val pieza = piezaEntrePines(circuito, pinRoja, pinNegra)
        val corriente = pieza?.let { resultado.piezas[it.id]?.corrienteAmperios }
        val resistencia = pieza?.takeIf { it.tipo == TIPO_RESISTENCIA }?.valor
        return Medicion(
            voltajeVoltios = vRoja - vNegra,
            corrienteAmperios = corriente,
            resistenciaOhmios = resistencia,
            continuidad = conectados(circuito, pinRoja, pinNegra)
        )
    }

    // Mide la corriente del puente del multímetro (modo Corriente):
    // el cable virtual que une los dos pines del hueco. El voltaje
    // es 0: un conductor ideal no tiene caída. La continuidad es
    // verdadera por definición: el multímetro cierra el hueco.
    fun medirCorrientePuente(resultado: ResultadoSim): Medicion? {
        val cable = resultado.cables[ID_CABLE_MULTIMETRO] ?: return null
        return Medicion(
            voltajeVoltios = 0.0,
            corrienteAmperios = abs(cable.corrienteAmperios),
            resistenciaOhmios = null,
            continuidad = true
        )
    }

    // RMS de la parte alterna de una señal: raíz de la media de
    // (muestra − media)². Una señal fija da 0; una cuadrada de 0 a 9 V
    // (mitad del tiempo arriba) da 4,5 V.
    fun rmsAlterna(muestras: List<Double>): Double {
        if (muestras.isEmpty()) return 0.0
        val media = muestras.sum() / muestras.size
        var suma = 0.0
        for (v in muestras) {
            val d = v - media
            suma += d * d
        }
        return sqrt(suma / muestras.size)
    }

    // ¿Hay camino entre estos dos pines por cables y piezas que
    // conducen? Los cables unen pines; las piezas de 2 pines (menos
    // la batería) también conducen por dentro. La batería NO se
    // atraviesa (sus dos terminales no son el mismo punto) y el 555
    // tampoco (su interior no es un cable). Un hueco de un cable
    // quitado NO tiene camino: ahí el multímetro puede puentear en
    // serie. Dos pines unidos por el circuito SÍ lo tienen: poner
    // ahí las sondas en modo Corriente es un cortocircuito.
    fun conectados(circuito: CircuitoSim, pinA: String, pinB: String): Boolean {
        if (pinA == pinB) return true
        val adyacencia = adyacencia(circuito)
        val visitados = mutableSetOf<String>()
        val cola = ArrayDeque<String>()
        cola.addLast(pinA)
        visitados += pinA
        while (cola.isNotEmpty()) {
            val actual = cola.removeFirst()
            if (actual == pinB) return true
            for (vecino in adyacencia[actual].orEmpty()) {
                if (vecino !in visitados) {
                    visitados += vecino
                    cola.addLast(vecino)
                }
            }
        }
        return false
    }

    // La pieza de 2 pines cuyos dos pines son estos, o null.
    private fun piezaEntrePines(
        circuito: CircuitoSim,
        pinA: String,
        pinB: String
    ): PiezaSim? {
        val piezaId = parteDePin(pinA)
        if (piezaId != parteDePin(pinB)) return null
        val pieza = circuito.piezas.firstOrNull { it.id == piezaId } ?: return null
        if (pinesDe(pieza.tipo).size != 2) return null
        val claves = setOf(claveDePin(pinA), claveDePin(pinB))
        if (claves != setOf("a", "b")) return null
        return pieza
    }

    // Grafo de pines unidos: cables + interior de las piezas de
    // 2 pines (menos la batería). La batería y el 555 no se
    // atraviesan.
    private fun adyacencia(circuito: CircuitoSim): Map<String, Set<String>> {
        val adyacencia = mutableMapOf<String, MutableSet<String>>()
        fun unir(a: String, b: String) {
            adyacencia.getOrPut(a) { mutableSetOf() } += b
            adyacencia.getOrPut(b) { mutableSetOf() } += a
        }
        for (cable in circuito.cables) unir(cable.desde, cable.hasta)
        for (pieza in circuito.piezas) {
            if (pieza.tipo == TIPO_BATERIA) continue
            if (pinesDe(pieza.tipo).size != 2) continue
            unir("${pieza.id}:a", "${pieza.id}:b")
        }
        return adyacencia
    }

    private fun parteDePin(idPin: String): String = idPin.substringBefore(":")
    private fun claveDePin(idPin: String): String = idPin.substringAfter(":")
}
