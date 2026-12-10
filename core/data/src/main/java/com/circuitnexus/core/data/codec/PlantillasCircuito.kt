package com.circuitnexus.core.data.codec

import com.circuitnexus.core.data.model.CableData
import com.circuitnexus.core.data.model.CircuitModel
import com.circuitnexus.core.data.model.ComponenteData
import com.circuitnexus.core.data.model.TiposPieza
import java.util.UUID

// Las plantillas de los 3 ejemplos: las piezas ya colocadas y los
// cables ya conectados, para que al abrir un ejemplo la mesa no esté
// vacía. Las posiciones son en celdas de la cuadrícula (esquina
// superior izquierda de la pieza). Los pines se nombran "piezaId:pin":
// las piezas de 2 pines usan "a" (izquierda) y "b" (derecha); el
// Cerebro de Pulsos (555) usa sus números de pin reales, 1-8.
//
// OJO: son plantillas para empezar, no circuitos simulados de verdad:
// la simulación real (que el LED prenda, que el 555 parpadee) es la
// Fase 3. Aquí lo que importa es que la mesa se sienta viva al abrir.
object PlantillasCircuito {

    // Ids de ejemplo que reconoce la app (los mismos de EjemplosCircuitos).
    const val LED_PARPADEA = "led-parpadea"
    const val ALARMA_555 = "alarma-555"
    const val SEMAFORO = "semaforo"

    // El modelo completo de una plantilla, con piezas y cables y su
    // ejemploId. Cada llamada genera ids nuevos: dos copias del mismo
    // ejemplo no se pisan entre sí. Null si el id no es una plantilla.
    fun modeloPara(ejemploId: String, nombre: String, descripcion: String): CircuitModel? {
        val (componentes, cables) = when (ejemploId) {
            LED_PARPADEA -> ledParpadea()
            ALARMA_555 -> alarma555()
            SEMAFORO -> semaforo()
            else -> return null
        }
        return CircuitModel(
            nombre = nombre,
            descripcion = descripcion,
            componentes = componentes,
            cables = cables,
            ejemploId = ejemploId
        )
    }

    // LED que parpadea: batería → Cerebro de Pulsos → resistencia → LED.
    // El 555 es el que hace parpadear (su velocidad se ajusta en la mesa).
    // Cuadrícula limpia: fila de arriba con batería, resistencia y LED;
    // el 555 abajo a la izquierda; el cable de vuelta corre por abajo
    // de todo (carril de retorno), sin cruzar piezas.
    private fun ledParpadea(): Pair<List<ComponenteData>, List<CableData>> {
        val bateria = nueva(TiposPieza.BATERIA, 0f, 0f, valor = 9f)
        val cerebro = nueva(TiposPieza.CEREBRO, 3f, 2f, valor = 1f)
        val resistencia = nueva(TiposPieza.RESISTENCIA, 6f, 0f, valor = 330f)
        val led = nueva(TiposPieza.LED, 9f, 0f, color = 0)
        val cables = listOf(
            cable(bateria, "b", cerebro, "8"),
            cable(bateria, "a", cerebro, "1"),
            cable(cerebro, "3", resistencia, "a"),
            cable(resistencia, "b", led, "a"),
            cable(led, "b", bateria, "a")
        )
        return listOf(bateria, cerebro, resistencia, led) to cables
    }

    // Alarma con 555: la puerta es el interruptor; al cerrarlo suena
    // (aquí lo marca el LED) con el Cerebro de Pulsos.
    // Misma cuadrícula que el LED: fila de arriba con batería,
    // interruptor, resistencia y LED; el 555 abajo; el cable de
    // vuelta corre por abajo de todo.
    private fun alarma555(): Pair<List<ComponenteData>, List<CableData>> {
        val bateria = nueva(TiposPieza.BATERIA, 0f, 0f, valor = 9f)
        val interruptor = nueva(TiposPieza.INTERRUPTOR, 3f, 0f, valor = 0f)
        val cerebro = nueva(TiposPieza.CEREBRO, 5f, 2f, valor = 2f)
        val resistencia = nueva(TiposPieza.RESISTENCIA, 8f, 0f, valor = 330f)
        val led = nueva(TiposPieza.LED, 11f, 0f, color = 0)
        val cables = listOf(
            cable(bateria, "b", interruptor, "a"),
            cable(interruptor, "b", cerebro, "8"),
            cable(bateria, "a", cerebro, "1"),
            cable(cerebro, "3", resistencia, "a"),
            cable(resistencia, "b", led, "a"),
            cable(led, "b", bateria, "a")
        )
        return listOf(bateria, interruptor, cerebro, resistencia, led) to cables
    }

    // Semáforo: un Cerebro de Pulsos reparte a tres luces (roja, ámbar
    // y verde), cada una con su resistencia.
    // Cuadrícula limpia: batería arriba a la izquierda, 555 abajo de
    // ella, y tres filas (una por luz) con resistencia + LED; cada
    // cable de vuelta baja por su propio carril hasta la batería, sin
    // cruzar piezas ni otros cables.
    private fun semaforo(): Pair<List<ComponenteData>, List<CableData>> {
        val bateria = nueva(TiposPieza.BATERIA, 0f, 0f, valor = 9f)
        val cerebro = nueva(TiposPieza.CEREBRO, 3f, 2f, valor = 1f)
        val rRojo = nueva(TiposPieza.RESISTENCIA, 7f, 0f, valor = 330f)
        val ledRojo = nueva(TiposPieza.LED, 10f, 0f, color = 0)
        val rAmbar = nueva(TiposPieza.RESISTENCIA, 7f, 3f, valor = 330f)
        val ledAmbar = nueva(TiposPieza.LED, 10f, 3f, color = 3)
        val rVerde = nueva(TiposPieza.RESISTENCIA, 7f, 6f, valor = 330f)
        val ledVerde = nueva(TiposPieza.LED, 10f, 6f, color = 1)
        val cables = listOf(
            cable(bateria, "b", cerebro, "8"),
            cable(bateria, "a", cerebro, "1"),
            cable(cerebro, "3", rRojo, "a"),
            cable(rRojo, "b", ledRojo, "a"),
            cable(ledRojo, "b", bateria, "a"),
            cable(cerebro, "3", rAmbar, "a"),
            cable(rAmbar, "b", ledAmbar, "a"),
            cable(ledAmbar, "b", bateria, "a"),
            cable(cerebro, "3", rVerde, "a"),
            cable(rVerde, "b", ledVerde, "a"),
            cable(ledVerde, "b", bateria, "a")
        )
        return listOf(bateria, cerebro, rRojo, ledRojo, rAmbar, ledAmbar, rVerde, ledVerde) to cables
    }

    private fun nueva(
        tipo: String,
        x: Float,
        y: Float,
        valor: Float = 0f,
        color: Int = 0
    ): ComponenteData = ComponenteData(
        id = UUID.randomUUID().toString(),
        tipo = tipo,
        x = x,
        y = y,
        valor = valor,
        color = color
    )

    private fun cable(
        desde: ComponenteData,
        pinDesde: String,
        hasta: ComponenteData,
        pinHasta: String
    ): CableData = CableData(
        id = UUID.randomUUID().toString(),
        desde = "${desde.id}:$pinDesde",
        hasta = "${hasta.id}:$pinHasta"
    )
}
