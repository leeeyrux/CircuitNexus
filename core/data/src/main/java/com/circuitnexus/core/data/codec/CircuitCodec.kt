package com.circuitnexus.core.data.codec

import com.circuitnexus.core.data.model.CircuitModel
import com.circuitnexus.core.data.model.CircuitModelVersion
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Base64

// El código no se pudo leer (vacío, sin prefijo, base64 roto, JSON roto
// o versión que no es la actual). El mensaje es para mostrarlo tal cual.
class CircuitCodecException(mensaje: String) : Exception(mensaje)

// Código CN1: para compartir un circuito, como los códigos HN2 de HyperNexus.
// Formato: "CN1:" + base64 (URL, sin relleno) del JSON del modelo.
// Sin cuentas ni nube: quien pega el código recibe el circuito entero.
object CircuitCodec {
    const val PREFIJO = "CN1:"

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(modelo: CircuitModel): String {
        val texto = json.encodeToString(modelo.copy(version = CircuitModelVersion.ACTUAL))
        val base64 = Base64.getUrlEncoder().withoutPadding()
            .encodeToString(texto.toByteArray(Charsets.UTF_8))
        return PREFIJO + base64
    }

    fun decode(codigo: String): CircuitModel {
        val limpio = codigo.trim()
        if (!limpio.startsWith(PREFIJO)) {
            throw CircuitCodecException("Ese código no es un código de Circuit Nexus")
        }
        val base64 = limpio.removePrefix(PREFIJO)
        if (base64.isBlank()) {
            throw CircuitCodecException("Ese código está vacío")
        }
        val bytes = try {
            Base64.getUrlDecoder().decode(base64)
        } catch (e: IllegalArgumentException) {
            throw CircuitCodecException("Ese código no se puede leer")
        }
        val texto = String(bytes, Charsets.UTF_8)
        val modelo = try {
            json.decodeFromString<CircuitModel>(texto)
        } catch (e: Exception) {
            throw CircuitCodecException("Ese código no se puede leer")
        }
        if (modelo.version != CircuitModelVersion.ACTUAL) {
            throw CircuitCodecException("Ese código es de otra versión de Circuit Nexus")
        }
        return modelo
    }
}
