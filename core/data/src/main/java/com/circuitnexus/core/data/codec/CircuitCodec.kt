package com.circuitnexus.core.data.codec

import com.circuitnexus.core.data.model.CircuitModel
import com.circuitnexus.core.data.model.CircuitModelVersion
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Base64

// El código no se pudo leer. El codec es Kotlin puro (sin Android) y no
// pone el texto del error: solo dice QUÉ falló (CodecError). El texto
// para mostrarlo vive en core:strings y lo resuelve la pantalla que
// muestra el error (ver codecErrorStringRes en feature/home, Fase 6).
enum class CodecError {
    NO_ES_CODIGO,
    VACIO,
    ILEGIBLE,
    OTRA_VERSION
}

class CircuitCodecException(val error: CodecError) : Exception(error.name)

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
            throw CircuitCodecException(CodecError.NO_ES_CODIGO)
        }
        val base64 = limpio.removePrefix(PREFIJO)
        if (base64.isBlank()) {
            throw CircuitCodecException(CodecError.VACIO)
        }
        val bytes = try {
            Base64.getUrlDecoder().decode(base64)
        } catch (e: IllegalArgumentException) {
            throw CircuitCodecException(CodecError.ILEGIBLE)
        }
        val texto = String(bytes, Charsets.UTF_8)
        val modelo = try {
            json.decodeFromString<CircuitModel>(texto)
        } catch (e: Exception) {
            throw CircuitCodecException(CodecError.ILEGIBLE)
        }
        if (modelo.version != CircuitModelVersion.ACTUAL) {
            throw CircuitCodecException(CodecError.OTRA_VERSION)
        }
        return modelo
    }
}
