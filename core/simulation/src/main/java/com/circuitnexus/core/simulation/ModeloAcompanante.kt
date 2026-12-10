package com.circuitnexus.core.simulation

// Modelo acompañante para un capacitor futuro (Fase 3 lo deja
// listo, sin inventar ninguna pieza: el capacitor NO está en la
// paleta todavía).
//
// Un capacitor no se resuelve como una resistencia fija: su
// corriente depende de cómo cambia su voltaje con el tiempo. El
// método del trapecio lo convierte, en cada paso de tiempo, en una
// conductancia equivalente en paralelo con una fuente de corriente
// equivalente, que el MNA ya sabe estampar como una rama más:
//
//   G  = 2 * C / dt
//   Ieq = -(G * vAnterior + iAnterior)
//
// donde vAnterior e iAnterior son el voltaje y la corriente del
// capacitor en el paso anterior, y dt es el paso de tiempo en
// segundos. La corriente en el paso nuevo es entonces
// I = G * (vNuevo - vAnterior) - iAnterior... en forma de rama:
// I = G * vNuevo + Ieq, con la corriente saliendo del pin "a"
// hacia el pin "b" cuando es positiva.
//
// Cuando llegue la pieza del capacitor, el motor solo tendrá que
// guardar vAnterior e iAnterior por pieza y estampar esta rama en
// cada paso de 50 ms, igual que hace hoy con la resistencia.
object ModeloAcompanante {

    // Una rama equivalente lista para estampar en el MNA.
    data class RamaAcompanante(
        val conductanciaSiemens: Double,
        val corrienteEquivalenteAmperios: Double
    )

    // Paso del trapecio para un capacitor.
    // capacitanciaFaradios: C en faradios (por ejemplo, 0.0001 = 100 µF).
    // pasoSegundos: dt en segundos (la mesa avanza de 50 ms en 50 ms).
    // voltajeAnteriorVoltios / corrienteAnteriorAmperios: el estado
    // del capacitor en el paso anterior.
    fun capacitor(
        capacitanciaFaradios: Double,
        pasoSegundos: Double,
        voltajeAnteriorVoltios: Double,
        corrienteAnteriorAmperios: Double
    ): RamaAcompanante {
        val g = 2.0 * capacitanciaFaradios / pasoSegundos
        val ieq = -(g * voltajeAnteriorVoltios + corrienteAnteriorAmperios)
        return RamaAcompanante(
            conductanciaSiemens = g,
            corrienteEquivalenteAmperios = ieq
        )
    }
}
