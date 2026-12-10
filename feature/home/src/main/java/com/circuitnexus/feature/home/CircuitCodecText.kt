package com.circuitnexus.feature.home

import com.circuitnexus.core.data.codec.CodecError
import com.circuitnexus.core.strings.R as StringsR

// El mensaje de un error de código CN1: en el idioma de la app.
// Se usa cuando llegue el flujo de pegar un código (Fase 6); el codec
// (Kotlin puro) solo dice QUÉ falló, no el texto.
fun codecErrorStringRes(error: CodecError): Int = when (error) {
    CodecError.NO_ES_CODIGO -> StringsR.string.codec_not_a_code
    CodecError.VACIO -> StringsR.string.codec_empty
    CodecError.ILEGIBLE -> StringsR.string.codec_unreadable
    CodecError.OTRA_VERSION -> StringsR.string.codec_wrong_version
}
