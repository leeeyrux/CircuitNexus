package com.circuitnexus.core.data

import com.circuitnexus.core.data.codec.CircuitCodec
import com.circuitnexus.core.data.codec.CircuitCodecException
import com.circuitnexus.core.data.model.CableData
import com.circuitnexus.core.data.model.CircuitModel
import com.circuitnexus.core.data.model.ComponenteData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

// Tests del codec CN1: (corren en la JVM, sin teléfono).
class CircuitCodecTest {

    private val modelo = CircuitModel(
        nombre = "LED que parpadea",
        descripcion = "Un LED que se enciende y se apaga solo.",
        componentes = listOf(ComponenteData(id = "c1", tipo = "Cerebro de Pulsos", x = 10f, y = 20f)),
        cables = listOf(CableData(id = "w1", desde = "c1.pin1", hasta = "c1.pin2"))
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
}
