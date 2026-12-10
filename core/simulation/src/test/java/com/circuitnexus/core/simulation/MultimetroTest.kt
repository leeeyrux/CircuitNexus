package com.circuitnexus.core.simulation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// Tests del multímetro (Fase 4): corren en la JVM, sin teléfono.
// El multímetro tiene dos modos: Voltaje (en paralelo, dos pines
// cualesquiera) y Corriente (en serie: el usuario quita un cable y
// el multímetro puentea su hueco con un cable virtual).
class MultimetroTest {

    private fun bateria(id: String = "bat", voltios: Double = 9.0) =
        PiezaSim(id, TIPO_BATERIA, voltios)

    private fun resistencia(id: String = "res", ohmios: Double = 330.0) =
        PiezaSim(id, TIPO_RESISTENCIA, ohmios)

    private fun led(id: String = "led") = PiezaSim(id, TIPO_LED, 0.0)

    private fun cable(id: String, desde: String, hasta: String) =
        CableSim(id, desde, hasta)

    // Batería → resistencia → LED → batería (el circuito en serie
    // de los ejemplos, sin 555).
    private fun serie(): CircuitoSim {
        val piezas = listOf(bateria(), resistencia(), led())
        val cables = listOf(
            cable("w1", "bat:b", "res:a"),
            cable("w2", "res:b", "led:a"),
            cable("w3", "led:b", "bat:a")
        )
        return CircuitoSim(piezas, cables)
    }

    // Lo mismo, pero con el cable w2 quitado (el hueco que el
    // multímetro puentea en modo Corriente): quedan libres "res:b"
    // (de donde salía el cable) y "led:a" (a donde llegaba).
    private fun serieConHueco(): CircuitoSim {
        val piezas = listOf(bateria(), resistencia(), led())
        val cables = listOf(
            cable("w1", "bat:b", "res:a"),
            cable("w3", "led:b", "bat:a"),
            CableSim(ID_CABLE_MULTIMETRO, "res:b", "led:a")
        )
        return CircuitoSim(piezas, cables)
    }

    @Test
    fun `hueco en serie con 330 ohmios y LED lee 21 mA`() {
        val resultado = MotorSimulacion.simular(serieConHueco(), 0.0)
        val medicion = Multimetro.medirCorrientePuente(resultado)
        assertNotNull(medicion)
        assertEquals(0.021, medicion!!.corrienteAmperios!!, 0.001)
        assertTrue(medicion.continuidad)
        // El puente cierra la rama: el LED prende con sus 21 mA.
        assertEquals(0.021, resultado.piezas.getValue("led").corrienteAmperios, 0.001)
    }

    @Test
    fun `sin puente no hay lectura de corriente`() {
        val resultado = MotorSimulacion.simular(serie(), 0.0)
        assertNull(Multimetro.medirCorrientePuente(resultado))
    }

    @Test
    fun `sondas en paralelo sobre la bateria estan conectadas (cortocircuito en modo Corriente)`() {
        val circuito = serie()
        // Hay camino por el circuito entre los dos terminales: poner
        // ahí las sondas en modo Corriente es un cortocircuito.
        assertTrue(Multimetro.conectados(circuito, "bat:b", "bat:a"))
    }

    @Test
    fun `sondas a los dos lados de una resistencia estan conectadas (cortocircuito en modo Corriente)`() {
        val circuito = serie()
        // La propia resistencia une sus dos pines: el multímetro en
        // paralelo la cruza.
        assertTrue(Multimetro.conectados(circuito, "res:a", "res:b"))
    }

    @Test
    fun `los dos pines del hueco no estan conectados (serie valida)`() {
        val piezas = listOf(bateria(), resistencia(), led())
        val cables = listOf(
            cable("w1", "bat:b", "res:a"),
            cable("w3", "led:b", "bat:a")
        )
        val circuito = CircuitoSim(piezas, cables)
        // Sin el cable w2 no hay camino entre "res:b" y "led:a": el
        // multímetro puede puentear ahí en serie.
        assertFalse(Multimetro.conectados(circuito, "res:b", "led:a"))
    }

    @Test
    fun `modo voltaje en paralelo sobre la bateria lee 9 V sin error`() {
        val circuito = serie()
        val resultado = MotorSimulacion.simular(circuito, 0.0)
        val medicion = Multimetro.medirVoltaje(resultado, "bat:b", "bat:a", circuito)
        assertNotNull(medicion)
        assertEquals(9.0, medicion!!.voltajeVoltios, 0.01)
        assertTrue(medicion.continuidad)
        // En modo Voltaje el paralelo está bien: la misma pareja que
        // en modo Corriente sería un cortocircuito aquí solo dice que
        // los puntos están conectados.
    }

    @Test
    fun `sondas en los dos pines de la resistencia leen su voltaje, su corriente y su valor`() {
        val circuito = serie()
        val resultado = MotorSimulacion.simular(circuito, 0.0)
        val medicion = Multimetro.medirVoltaje(resultado, "res:a", "res:b", circuito)
        assertNotNull(medicion)
        // La resistencia se lleva 7 V (9 − 2 del LED) y 21 mA.
        assertEquals(7.0, medicion!!.voltajeVoltios, 0.1)
        assertEquals(0.021, medicion.corrienteAmperios!!, 0.001)
        assertEquals(330.0, medicion.resistenciaOhmios!!, 0.01)
    }

    @Test
    fun `RMS de una cuadrada de 0 a 9 V es 4,5 V y de una fija es 0`() {
        val cuadrada = List(100) { if (it % 2 == 0) 0.0 else 9.0 }
        assertEquals(4.5, Multimetro.rmsAlterna(cuadrada), 0.01)
        assertEquals(0.0, Multimetro.rmsAlterna(List(50) { 9.0 }), 0.0001)
    }
}
