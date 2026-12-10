package com.circuitnexus.core.simulation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

// Tests del motor de simulación (Fase 3): corren en la JVM, sin teléfono.
// Los números son la ley de Ohm: 9 V con un LED de 2 V y 330 Ω dan
// (9 - 2) / 330 = unos 21 mA (el modelo del LED añade 2 Ω en serie
// cuando está encendido, así que sale unos 21,1 mA).
class MotorSimulacionTest {

    private fun bateria(id: String = "bat", voltios: Double = 9.0) =
        PiezaSim(id, TIPO_BATERIA, voltios)

    private fun resistencia(id: String = "res", ohmios: Double = 330.0) =
        PiezaSim(id, TIPO_RESISTENCIA, ohmios)

    private fun led(id: String = "led") = PiezaSim(id, TIPO_LED, 0.0)

    private fun interruptor(id: String = "sw", cerrado: Boolean = true) =
        PiezaSim(id, TIPO_INTERRUPTOR, if (cerrado) 1.0 else 0.0)

    private fun cerebro(id: String = "c555", hz: Double = 1.0) =
        PiezaSim(id, TIPO_555, hz)

    private fun cable(id: String, desde: String, hasta: String) =
        CableSim(id, desde, hasta)

    // Batería → resistencia → LED → batería (el circuito en serie
    // de los ejemplos, sin 555).
    private fun serie(resistenciaOhmios: Double = 330.0): CircuitoSim {
        val piezas = listOf(bateria(), resistencia(ohmios = resistenciaOhmios), led())
        val cables = listOf(
            cable("w1", "bat:b", "res:a"),
            cable("w2", "res:b", "led:a"),
            cable("w3", "led:b", "bat:a")
        )
        return CircuitoSim(piezas, cables)
    }

    @Test
    fun `serie con ley de Ohm da unos 21 mA`() {
        val resultado = MotorSimulacion.simular(serie(), 0.0)
        val ledRes = resultado.piezas.getValue("led")
        assertTrue("el LED debe prender", ledRes.encendido)
        assertEquals(2.0, ledRes.voltajeVoltios, 0.1)
        assertEquals(0.021, ledRes.corrienteAmperios, 0.001)
        assertEquals(9.0, resultado.piezas.getValue("bat").voltajeVoltios, 0.01)
        assertEquals(0.021, resultado.piezas.getValue("res").corrienteAmperios, 0.002)
        // La misma corriente pasa por los tres cables (serie).
        for (id in listOf("w1", "w2", "w3")) {
            assertEquals(0.021, abs(resultado.cables.getValue(id).corrienteAmperios), 0.002)
        }
        // Y va en el sentido convencional: de la batería al LED.
        assertTrue(resultado.cables.getValue("w1").corrienteAmperios > 0)
        assertFalse(resultado.hayPeligro)
    }

    @Test
    fun `LED con resistencia de 1k prende con unos 7 mA y sin peligro`() {
        val resultado = MotorSimulacion.simular(serie(1000.0), 0.0)
        val ledRes = resultado.piezas.getValue("led")
        assertTrue(ledRes.encendido)
        assertEquals(0.007, ledRes.corrienteAmperios, 0.001)
        assertFalse(resultado.hayPeligro)
    }

    @Test
    fun `LED directo a la bateria avisa peligro`() {
        val piezas = listOf(bateria(), led())
        val cables = listOf(
            cable("w1", "bat:b", "led:a"),
            cable("w2", "led:b", "bat:a")
        )
        val resultado = MotorSimulacion.simular(CircuitoSim(piezas, cables), 0.0)
        val ledRes = resultado.piezas.getValue("led")
        assertTrue(ledRes.encendido)
        assertTrue("la corriente directa debe pasar de 30 mA", ledRes.corrienteAmperios > 0.030)
        assertTrue(resultado.peligroLedIds.contains("led"))
        assertTrue(resultado.hayPeligro)
    }

    @Test
    fun `interruptor abierto corta la corriente a cero`() {
        val piezas = listOf(bateria(), interruptor(cerrado = false), resistencia(), led())
        val cables = listOf(
            cable("w1", "bat:b", "sw:a"),
            cable("w2", "sw:b", "res:a"),
            cable("w3", "res:b", "led:a"),
            cable("w4", "led:b", "bat:a")
        )
        val resultado = MotorSimulacion.simular(CircuitoSim(piezas, cables), 0.0)
        assertEquals(0.0, resultado.piezas.getValue("led").corrienteAmperios, 0.0001)
        assertFalse(resultado.piezas.getValue("led").encendido)
        assertEquals(0.0, resultado.piezas.getValue("res").corrienteAmperios, 0.0001)
    }

    @Test
    fun `interruptor cerrado deja pasar la corriente`() {
        val piezas = listOf(bateria(), interruptor(cerrado = true), resistencia(), led())
        val cables = listOf(
            cable("w1", "bat:b", "sw:a"),
            cable("w2", "sw:b", "res:a"),
            cable("w3", "res:b", "led:a"),
            cable("w4", "led:b", "bat:a")
        )
        val resultado = MotorSimulacion.simular(CircuitoSim(piezas, cables), 0.0)
        assertTrue(resultado.piezas.getValue("led").encendido)
        assertEquals(0.021, resultado.piezas.getValue("led").corrienteAmperios, 0.002)
    }

    // Plantilla "LED que parpadea": batería → 555 → resistencia → LED.
    private fun con555(): CircuitoSim {
        val piezas = listOf(bateria(), cerebro(hz = 1.0), resistencia(), led())
        val cables = listOf(
            cable("w1", "bat:b", "c555:8"),
            cable("w2", "bat:a", "c555:1"),
            cable("w3", "c555:3", "res:a"),
            cable("w4", "res:b", "led:a"),
            cable("w5", "led:b", "bat:a")
        )
        return CircuitoSim(piezas, cables)
    }

    @Test
    fun `el 555 alterna la salida a su frecuencia y el LED parpadea`() {
        // t = 0 s: la salida está arriba, el LED prende.
        val arriba = MotorSimulacion.simular(con555(), 0.0)
        assertTrue(arriba.piezas.getValue("led").encendido)
        assertEquals(0.021, arriba.piezas.getValue("led").corrienteAmperios, 0.002)
        // La corriente sale de la batería y pasa por el 555.
        assertEquals(0.021, arriba.piezas.getValue("bat").corrienteAmperios, 0.002)
        assertEquals(9.0, arriba.piezas.getValue("c555").voltajeVoltios, 0.1)
        // t = 0,75 s (1 Hz): la salida está abajo, el LED se apaga.
        val abajo = MotorSimulacion.simular(con555(), 0.75)
        assertFalse(abajo.piezas.getValue("led").encendido)
        assertEquals(0.0, abajo.piezas.getValue("led").corrienteAmperios, 0.0001)
        // t = 1 s: empieza otro ciclo y vuelve a prender.
        val otraVez = MotorSimulacion.simular(con555(), 1.0)
        assertTrue(otraVez.piezas.getValue("led").encendido)
    }

    @Test
    fun `el 555 sin alimentacion no mueve la salida`() {
        // Interruptor abierto entre la batería y el pin 8: el 555 no
        // tiene Vcc y su salida se queda en 0.
        val piezas = listOf(bateria(), interruptor(cerrado = false), cerebro(hz = 1.0), resistencia(), led())
        val cables = listOf(
            cable("w1", "bat:b", "sw:a"),
            cable("w2", "sw:b", "c555:8"),
            cable("w3", "bat:a", "c555:1"),
            cable("w4", "c555:3", "res:a"),
            cable("w5", "res:b", "led:a"),
            cable("w6", "led:b", "bat:a")
        )
        val resultado = MotorSimulacion.simular(CircuitoSim(piezas, cables), 0.0)
        assertFalse(resultado.piezas.getValue("led").encendido)
        assertEquals(0.0, resultado.piezas.getValue("led").corrienteAmperios, 0.0001)
    }

    @Test
    fun `semaforo reparte la corriente en tres ramas iguales`() {
        val piezas = mutableListOf<PiezaSim>()
        piezas += bateria()
        piezas += cerebro(hz = 1.0)
        val cables = mutableListOf(
            cable("w1", "bat:b", "c555:8"),
            cable("w2", "bat:a", "c555:1")
        )
        for ((i, sufijo) in listOf("R", "A", "V").withIndex()) {
            piezas += resistencia(id = "r$sufijo")
            piezas += led(id = "led$sufijo")
            cables += cable("w3$sufijo", "c555:3", "r$sufijo:a")
            cables += cable("w4$sufijo", "r$sufijo:b", "led$sufijo:a")
            cables += cable("w5$sufijo", "led$sufijo:b", "bat:a")
        }
        val resultado = MotorSimulacion.simular(CircuitoSim(piezas, cables), 0.0)
        for (sufijo in listOf("R", "A", "V")) {
            assertTrue(resultado.piezas.getValue("led$sufijo").encendido)
            assertEquals(0.021, resultado.piezas.getValue("led$sufijo").corrienteAmperios, 0.002)
        }
        // La batería alimenta las tres ramas juntas: unos 63 mA.
        assertEquals(0.063, resultado.piezas.getValue("bat").corrienteAmperios, 0.003)
    }

    @Test
    fun `circuito vacio y circuito sin bateria no se rompen`() {
        val vacio = MotorSimulacion.simular(CircuitoSim(emptyList(), emptyList()), 0.0)
        assertTrue(vacio.piezas.isEmpty())
        assertFalse(vacio.hayPeligro)
        val sinBateria = MotorSimulacion.simular(
            CircuitoSim(listOf(resistencia(), led()), listOf(cable("w1", "res:b", "led:a"))),
            0.0
        )
        assertEquals(0.0, sinBateria.piezas.getValue("led").corrienteAmperios, 0.0001)
        assertFalse(sinBateria.piezas.getValue("led").encendido)
    }

    // Como serie(), pero con el voltaje de la batería a elegir (para
    // los extremos de la Fase 4: 0,1 V y 120 V).
    private fun circuitoSerie(voltios: Double, resistenciaOhmios: Double): CircuitoSim {
        val piezas = listOf(
            bateria(voltios = voltios),
            resistencia(ohmios = resistenciaOhmios),
            led()
        )
        val cables = listOf(
            cable("w1", "bat:b", "res:a"),
            cable("w2", "res:b", "led:a"),
            cable("w3", "led:b", "bat:a")
        )
        return CircuitoSim(piezas, cables)
    }

    @Test
    fun `resistencia de 1 Gohm da unos 5 nA, LED apagado y sin peligro`() {
        val resultado = MotorSimulacion.simular(circuitoSerie(9.0, 1_000_000_000.0), 0.0)
        val ledRes = resultado.piezas.getValue("led")
        // (9 − 2) / 1e9 ≈ 7 nA, pero la conductancia mínima a tierra
        // del motor (1e-9 S, la misma que la de la resistencia de
        // 1 GΩ) se lleva ~2 nA: el LED ve ~5 nA. En cualquier caso,
        // el LED ni se entera.
        assertFalse(ledRes.encendido)
        assertEquals(0.000000005, ledRes.corrienteAmperios, 0.000000002)
        assertFalse(resultado.hayPeligro)
        // Sin NaN ni infinito en ningún número.
        for (pieza in resultado.piezas.values) {
            assertTrue(pieza.corrienteAmperios.isFinite())
            assertTrue(pieza.voltajeVoltios.isFinite())
        }
        for (cable in resultado.cables.values) {
            assertTrue(cable.corrienteAmperios.isFinite())
        }
    }

    @Test
    fun `bateria de 120 V con 330 ohmios pone el LED en peligro`() {
        val resultado = MotorSimulacion.simular(circuitoSerie(120.0, 330.0), 0.0)
        val ledRes = resultado.piezas.getValue("led")
        // (120 − 2) / 332 ≈ 0,355 A: muy por encima de los 30 mA.
        assertTrue(ledRes.encendido)
        assertEquals(0.355, ledRes.corrienteAmperios, 0.01)
        assertTrue(resultado.hayPeligro)
        assertTrue(resultado.peligroLedIds.contains("led"))
    }

    @Test
    fun `bateria de 0,1 V deja el LED apagado con 0 mA`() {
        val resultado = MotorSimulacion.simular(circuitoSerie(0.1, 330.0), 0.0)
        val ledRes = resultado.piezas.getValue("led")
        // 0,1 V no llega a los 2 V del LED: no pasa nada.
        assertFalse(ledRes.encendido)
        assertEquals(0.0, ledRes.corrienteAmperios, 0.0001)
        assertFalse(resultado.hayPeligro)
    }

    @Test
    fun `el modelo acompanante del capacitor da la conductancia del trapecio`() {
        // 100 µF con paso de 50 ms: G = 2 * C / dt = 0,004 S.
        val rama = ModeloAcompanante.capacitor(
            capacitanciaFaradios = 0.0001,
            pasoSegundos = 0.05,
            voltajeAnteriorVoltios = 0.0,
            corrienteAnteriorAmperios = 0.0
        )
        assertEquals(0.004, rama.conductanciaSiemens, 0.000001)
        assertEquals(0.0, rama.corrienteEquivalenteAmperios, 0.000001)
        val cargado = ModeloAcompanante.capacitor(0.0001, 0.05, 5.0, 0.01)
        assertEquals(-(0.004 * 5.0 + 0.01), cargado.corrienteEquivalenteAmperios, 0.000001)
    }
}
