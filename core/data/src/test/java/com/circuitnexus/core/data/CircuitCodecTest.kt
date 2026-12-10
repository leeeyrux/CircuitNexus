package com.circuitnexus.core.data

import com.circuitnexus.core.data.codec.CircuitCodec
import com.circuitnexus.core.data.codec.CircuitCodecException
import com.circuitnexus.core.data.codec.PlantillasCircuito
import com.circuitnexus.core.data.model.CableData
import com.circuitnexus.core.data.model.CircuitModel
import com.circuitnexus.core.data.model.ComponenteData
import com.circuitnexus.core.data.model.TiposPieza
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

// Tests del codec CN1: (corren en la JVM, sin teléfono).
class CircuitCodecTest {

    private val modelo = CircuitModel(
        nombre = "LED que parpadea",
        descripcion = "Un LED que se enciende y se apaga solo.",
        componentes = listOf(
            ComponenteData(
                id = "c1", tipo = TiposPieza.CEREBRO, x = 10f, y = 20f,
                rotacion = 90, valor = 2f, color = 1
            )
        ),
        cables = listOf(CableData(id = "w1", desde = "c1:3", hasta = "c1:1")),
        ejemploId = "led-parpadea"
    )

    @Test
    fun `codificar y decodificar devuelve el mismo circuito`() {
        val codigo = CircuitCodec.encode(modelo)
        assertTrue(codigo.startsWith("CN1:"))
        assertEquals(modelo, CircuitCodec.decode(codigo))
    }

    @Test
    fun `decodificar ignora espacios alrededor del codigo`() {
        val codigo = CircuitCodec.encode(modelo)
        assertEquals(modelo, CircuitCodec.decode("  $codigo\n"))
    }

    @Test
    fun `un circuito vacio tambien hace la vuelta`() {
        val vacio = CircuitModel(nombre = "Mi circuito 1")
        assertEquals(vacio, CircuitCodec.decode(CircuitCodec.encode(vacio)))
    }

    @Test
    fun `codigo vacio se rechaza`() {
        assertThrows(CircuitCodecException::class.java) {
            CircuitCodec.decode("")
        }
    }

    @Test
    fun `codigo sin el prefijo CN1 se rechaza`() {
        assertThrows(CircuitCodecException::class.java) {
            CircuitCodec.decode("hola, esto no es un codigo")
        }
    }

    @Test
    fun `codigo con otro prefijo se rechaza`() {
        assertThrows(CircuitCodecException::class.java) {
            CircuitCodec.decode("CN2:AAAA")
        }
    }

    @Test
    fun `codigo con base64 roto se rechaza`() {
        assertThrows(CircuitCodecException::class.java) {
            CircuitCodec.decode("CN1:!!!esto-no-es-base64!!!")
        }
    }

    @Test
    fun `codigo con JSON roto se rechaza`() {
        val base64 = java.util.Base64.getUrlEncoder().withoutPadding()
            .encodeToString("{esto no es json".toByteArray(Charsets.UTF_8))
        assertThrows(CircuitCodecException::class.java) {
            CircuitCodec.decode("CN1:$base64")
        }
    }

    @Test
    fun `codigo de otra version se rechaza`() {
        val jsonVersion2 = """{"version":2,"nombre":"Viejo","descripcion":""}"""
        val base64 = java.util.Base64.getUrlEncoder().withoutPadding()
            .encodeToString(jsonVersion2.toByteArray(Charsets.UTF_8))
        assertThrows(CircuitCodecException::class.java) {
            CircuitCodec.decode("CN1:$base64")
        }
    }

    @Test
    fun `un JSON viejo sin los campos nuevos se lee con los valores por defecto`() {
        // Así eran los modelos de la Fase 1: sin rotacion, valor, color
        // ni ejemploId. El codec los lee y pone los valores de siempre.
        val jsonViejo = """{"version":1,"nombre":"Viejo","descripcion":"","componentes":[{"id":"c1","tipo":"555","x":3,"y":0}],"cables":[]}"""
        val base64 = java.util.Base64.getUrlEncoder().withoutPadding()
            .encodeToString(jsonViejo.toByteArray(Charsets.UTF_8))
        val leido = CircuitCodec.decode("CN1:$base64")
        assertEquals(0, leido.componentes[0].rotacion)
        assertEquals(0f, leido.componentes[0].valor)
        assertEquals(0, leido.componentes[0].color)
        assertEquals(null, leido.ejemploId)
    }
}

// Tests de las plantillas (Fase 2): cada ejemplo trae piezas y cables
// que se conectan entre sí, sin pines sueltos.
class PlantillasCircuitoTest {

    @Test
    fun `las tres plantillas existen y traen piezas`() {
        for (id in listOf("led-parpadea", "alarma-555", "semaforo")) {
            val modelo = PlantillasCircuito.modeloPara(id, "Prueba", "")
            assertNotNull("falta la plantilla $id", modelo)
            assertTrue(modelo!!.componentes.size >= 2)
            assertTrue(modelo.cables.isNotEmpty())
            assertEquals(id, modelo.ejemploId)
        }
    }

    @Test
    fun `todos los cables de cada plantilla llegan a piezas que existen`() {
        for (id in listOf("led-parpadea", "alarma-555", "semaforo")) {
            val modelo = PlantillasCircuito.modeloPara(id, "Prueba", "")!!
            val piezas = modelo.componentes.map { it.id }.toSet()
            for (cable in modelo.cables) {
                val desdeId = cable.desde.substringBefore(":")
                val hastaId = cable.hasta.substringBefore(":")
                assertTrue("cable suelto en $id: ${cable.desde}", desdeId in piezas)
                assertTrue("cable suelto en $id: ${cable.hasta}", hastaId in piezas)
                assertTrue(cable.desde.contains(":"))
                assertTrue(cable.hasta.contains(":"))
            }
        }
    }

    @Test
    fun `cada plantilla hace la vuelta por el codec CN1`() {
        for (id in listOf("led-parpadea", "alarma-555", "semaforo")) {
            val modelo = PlantillasCircuito.modeloPara(id, "Prueba", "")!!
            assertEquals(modelo, CircuitCodec.decode(CircuitCodec.encode(modelo)))
        }
    }

    @Test
    fun `un id que no es plantilla devuelve null`() {
        assertEquals(null, PlantillasCircuito.modeloPara("no-existe", "X", ""))
    }
}
