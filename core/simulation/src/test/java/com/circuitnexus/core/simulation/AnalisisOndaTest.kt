package com.circuitnexus.core.simulation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// Tests del análisis de ondas (Fase 4): Vpp, frecuencia, periodo y
// disparo de una onda cuadrada simulada a 1 Hz y a 10 Hz, muestreada
// cada 10 ms como hace el osciloscopio.
class AnalisisOndaTest {

    // Onda cuadrada de 0 a 9 V a una frecuencia, muestreada cada 10 ms.
    private fun cuadrada(hz: Double, segundos: Double): Pair<List<Double>, List<Double>> {
        val muestras = mutableListOf<Double>()
        val tiempos = mutableListOf<Double>()
        var t = 0.0
        while (t < segundos) {
            val fase = (t * hz) % 1.0
            muestras += if (fase < 0.5) 9.0 else 0.0
            tiempos += t
            t += 0.01
        }
        return muestras to tiempos
    }

    @Test
    fun `cuadrada a 1 Hz mide Vpp 9 V y frecuencia 1 Hz`() {
        val (muestras, tiempos) = cuadrada(1.0, 4.0)
        val medidas = AnalisisOnda.medirOnda(muestras, tiempos)
        assertEquals(9.0, medidas.vppVoltios, 0.01)
        assertEquals(1.0, medidas.frecuenciaHz, 0.05)
        assertEquals(1.0, medidas.periodoSeg, 0.05)
    }

    @Test
    fun `cuadrada a 10 Hz mide Vpp 9 V y frecuencia 10 Hz`() {
        val (muestras, tiempos) = cuadrada(10.0, 4.0)
        val medidas = AnalisisOnda.medirOnda(muestras, tiempos)
        assertEquals(9.0, medidas.vppVoltios, 0.01)
        assertEquals(10.0, medidas.frecuenciaHz, 0.5)
        assertEquals(0.1, medidas.periodoSeg, 0.01)
    }

    @Test
    fun `el disparo encuentra la ultima subida por el nivel medio`() {
        val (muestras, _) = cuadrada(1.0, 4.0)
        val disparo = AnalisisOnda.buscarDisparo(muestras, 4.5)
        assertTrue(disparo != null)
        // La última subida de una cuadrada de 1 Hz en 4 s está en el
        // segundo 3 (índice 300).
        assertTrue(disparo == 300)
    }

    @Test
    fun `una senal fija no tiene frecuencia ni disparo`() {
        val fijas = List(400) { 9.0 }
        val tiempos = List(400) { it * 0.01 }
        val medidas = AnalisisOnda.medirOnda(fijas, tiempos)
        assertEquals(0.0, medidas.vppVoltios, 0.001)
        assertEquals(0.0, medidas.frecuenciaHz, 0.001)
        assertNull(AnalisisOnda.buscarDisparo(fijas, 4.5))
    }
}
