package com.circuitnexus.core.simulation

// Análisis de una onda (Fase 4): Kotlin puro. A partir de las
// muestras de voltaje de un canal (tiempos en segundos), calcula
// lo que mide un osciloscopio: Vpp, frecuencia y periodo. También
// busca el disparo (flanco de subida que cruza un nivel).
data class MedidasOnda(
    val vppVoltios: Double,
    val frecuenciaHz: Double,
    val periodoSeg: Double
)

object AnalisisOnda {

    // Último índice i (i > 0) donde la señal cruza el nivel hacia
    // arriba (muestras[i-1] < nivel <= muestras[i]). Null si no hay
    // ningún cruce: la señal no sube por ese nivel.
    fun buscarDisparo(muestras: List<Double>, nivel: Double): Int? {
        var ultimo: Int? = null
        for (i in 1 until muestras.size) {
            if (muestras[i - 1] < nivel && muestras[i] >= nivel) ultimo = i
        }
        return ultimo
    }

    // Medidas de la onda: Vpp = máximo − mínimo; el periodo es el
    // tiempo medio entre dos subidas seguidas por el nivel medio
    // ((máx + mín) / 2); la frecuencia es 1 / periodo. Sin dos
    // subidas no hay periodo ni frecuencia (0).
    fun medirOnda(muestras: List<Double>, tiemposSeg: List<Double>): MedidasOnda {
        if (muestras.isEmpty() || muestras.size != tiemposSeg.size) {
            return MedidasOnda(0.0, 0.0, 0.0)
        }
        val maximo = muestras.max()
        val minimo = muestras.min()
        val vpp = maximo - minimo
        if (vpp <= 0.0) return MedidasOnda(0.0, 0.0, 0.0)
        val nivelMedio = (maximo + minimo) / 2.0
        // Tiempos de subida por el nivel medio, interpolados entre
        // las dos muestras que lo cruzan.
        val subidas = mutableListOf<Double>()
        for (i in 1 until muestras.size) {
            val anterior = muestras[i - 1]
            val actual = muestras[i]
            if (anterior < nivelMedio && actual >= nivelMedio) {
                val fraccion = (nivelMedio - anterior) / (actual - anterior)
                subidas += tiemposSeg[i - 1] + fraccion * (tiemposSeg[i] - tiemposSeg[i - 1])
            }
        }
        if (subidas.size < 2) return MedidasOnda(vpp, 0.0, 0.0)
        var sumaPeriodos = 0.0
        for (i in 1 until subidas.size) sumaPeriodos += subidas[i] - subidas[i - 1]
        val periodo = sumaPeriodos / (subidas.size - 1)
        val frecuencia = if (periodo > 0.0) 1.0 / periodo else 0.0
        return MedidasOnda(vpp, frecuencia, periodo)
    }
}
