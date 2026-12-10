package com.circuitnexus.feature.workbench

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.circuitnexus.core.data.model.CircuitModel
import com.circuitnexus.core.data.model.ComponenteData
import com.circuitnexus.core.data.model.TiposPieza
import com.circuitnexus.core.ui.theme.CircuitColors

// Todo el dibujo de la mesa (cuadrícula, cables, piezas, pines).
// Sin estado: recibe posiciones ya calculadas y dibuja.

// Un valor bonito: 330 y no 330.0; 1.5 y no 1.5000001.
fun formatearValor(valor: Float): String {
    val entero = valor.toInt()
    return if (valor == entero.toFloat()) entero.toString()
    else String.format("%.1f", valor)
}

// Una resistencia bonita: 330 Ω, 1 kΩ, 2,2 MΩ, 1 GΩ (con coma
// decimal como los demás valores de la app). Las unidades vienen de
// core:strings y se pasan como parámetros, porque esto no es un
// Composable y no puede leer recursos.
fun formatearResistencia(
    valor: Float,
    unidadOhm: String,
    unidadKiloohm: String,
    unidadMegaohm: String,
    unidadGigaohm: String
): String {
    return when {
        valor < 1000f -> "${formatearValor(valor)} $unidadOhm"
        valor < 1000000f -> "${formatearValor(valor / 1000f)} $unidadKiloohm"
        valor < 1000000000f -> "${formatearValor(valor / 1000000f)} $unidadMegaohm"
        else -> "${formatearValor(valor / 1000000000f)} $unidadGigaohm"
    }
}

fun DrawScope.dibujarCuadricula(
    escala: Float,
    desplazamiento: Offset,
    tamano: Size
) {
    val paso = CELDA_MUNDO * escala
    if (paso < 14f) return // muy lejos: la cuadrícula solo ensucia
    val ancho = tamano.width
    val alto = tamano.height
    var x = desplazamiento.x % paso
    if (x > 0) x -= paso
    var columna = ((desplazamiento.x / paso).toInt())
    while (x < ancho) {
        val esMayor = columna % 5 == 0
        drawLine(
            color = if (esMayor) CircuitColors.GridMajor else CircuitColors.GridMinor,
            start = Offset(x, 0f),
            end = Offset(x, alto),
            strokeWidth = 1f
        )
        x += paso
        columna++
    }
    var y = desplazamiento.y % paso
    if (y > 0) y -= paso
    var fila = ((desplazamiento.y / paso).toInt())
    while (y < alto) {
        val esMayor = fila % 5 == 0
        drawLine(
            color = if (esMayor) CircuitColors.GridMajor else CircuitColors.GridMinor,
            start = Offset(0f, y),
            end = Offset(ancho, y),
            strokeWidth = 1f
        )
        y += paso
        fila++
    }
}

// --- Cables ---

fun DrawScope.dibujarCable(
    puntos: List<Offset>,
    color: Color,
    ancho: Float = 5f
) {
    if (puntos.size < 2) return
    val ruta = Path().apply {
        moveTo(puntos[0].x, puntos[0].y)
        for (i in 1 until puntos.size) lineTo(puntos[i].x, puntos[i].y)
    }
    drawPath(
        path = ruta,
        color = color,
        style = Stroke(width = ancho, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

// Dibuja todos los cables del modelo (en pantalla). Cada cable lleva
// el color de su lado: rojo si está del lado positivo, azul si es de
// retorno/negativo, verde esmeralda si no tiene lado claro. Encima,
// si la simulación está en marcha y pasa corriente por el cable,
// viajan puntitos de energía por su polilínea, en el sentido
// convencional (+ a −) y a una velocidad proporcional a la corriente
// real por ese cable. `corrientes` trae la corriente con signo de
// cada cable (positiva = de "desde" a "hasta"); `tiempoMs` es el
// reloj de la simulación, que en pausa se congela y con él las
// partículas.
fun DrawScope.dibujarCables(
    modelo: CircuitModel,
    escala: Float,
    desplazamiento: Offset,
    corrientes: Map<String, Double> = emptyMap(),
    enMarcha: Boolean = true,
    tiempoMs: Long = 0L
) {
    val pines = posicionesPines(modelo)
    val direcciones = direccionesPines(modelo)
    val obstaculos = rectangulosPiezas(modelo)
    val (distPos, distNeg) = distanciasPolaridad(modelo)
    for (cable in modelo.cables) {
        val puntosMundo = puntosCableModelo(cable, pines, direcciones, obstaculos) ?: continue
        val puntosPantalla = puntosMundo.map { mundoAPantalla(it, escala, desplazamiento) }
        val color = when (colorCable(cable, distPos, distNeg)) {
            ColorCable.POSITIVO -> CircuitColors.WirePositive
            ColorCable.NEGATIVO -> CircuitColors.WireNegative
            ColorCable.NEUTRO -> CircuitColors.Emerald
        }
        dibujarCable(puntosPantalla, color)
        val corriente = corrientes[cable.id] ?: 0.0
        if (enMarcha && abs(corriente) > 0.0005) {
            dibujarParticulas(puntosPantalla, corriente, tiempoMs)
        }
    }
}

// Puntitos de energía por un cable, estilo PROTO: pequeños y
// densos (uno cada 90 px), moviéndose por la polilínea a una
// velocidad proporcional a la corriente (unos 21 mA dan unos
// 250 px/s: el cable se recorre en 2-3 s). Si la corriente es
// negativa, la polilínea se recorre al revés. Bien visibles sobre
// el negro: halo cian + núcleo blanco.
fun DrawScope.dibujarParticulas(
    puntos: List<Offset>,
    corrienteAmperios: Double,
    tiempoMs: Long
) {
    if (puntos.size < 2) return
    val recorrido = if (corrienteAmperios >= 0.0) puntos else puntos.asReversed()
    val largo = largoRuta(recorrido)
    if (largo < 10f) return
    val velocidad = 120f + min(abs(corrienteAmperios).toFloat() * 6000f, 600f)
    val separacion = 90f
    val avance = (tiempoMs / 1000f * velocidad) % separacion
    var distancia = avance
    while (distancia < largo) {
        val pos = puntoEnPolilinea(recorrido, distancia)
        drawCircle(
            color = CircuitColors.Cyan.copy(alpha = 0.45f),
            radius = 12f,
            center = pos
        )
        drawCircle(
            color = androidx.compose.ui.graphics.Color.White,
            radius = 6f,
            center = pos
        )
        distancia += separacion
    }
}

// Las sondas del multímetro (Fase 4): la banana roja en un pin y
// la negra en otro, con el cable del multímetro entre ellas (y el
// cuerpo del aparato en el medio). En modo Corriente con el puente
// válido el cable lleva la corriente de la rama: viajan partículas
// por él como por un cable normal. Si hay error de cortocircuito,
// el cable se pinta en rojo. En modo Voltaje el cable es gris: las
// sondas casi no dejan pasar corriente.
fun DrawScope.dibujarSondas(
    modelo: CircuitModel,
    escala: Float,
    desplazamiento: Offset,
    sondaRoja: String?,
    sondaNegra: String?,
    errorCortocircuito: Boolean,
    puenteValido: Boolean,
    corrientePuenteAmperios: Double = 0.0,
    enMarcha: Boolean = true,
    tiempoMs: Long = 0L
) {
    val posiciones = posicionesPines(modelo)
    val posRoja = sondaRoja?.let { posiciones[it] }
        ?.let { mundoAPantalla(it, escala, desplazamiento) }
    val posNegra = sondaNegra?.let { posiciones[it] }
        ?.let { mundoAPantalla(it, escala, desplazamiento) }
    if (posRoja != null && posNegra != null) {
        val colorCable = when {
            errorCortocircuito -> CircuitColors.Coral
            puenteValido -> CircuitColors.Emerald
            else -> CircuitColors.OnSurfaceVariant
        }
        drawLine(
            color = colorCable,
            start = posRoja,
            end = posNegra,
            strokeWidth = 3f
        )
        // Cuerpo del multímetro en el medio del cable.
        val centro = Offset(
            (posRoja.x + posNegra.x) / 2f,
            (posRoja.y + posNegra.y) / 2f
        )
        drawCircle(color = CircuitColors.SurfaceAlt, radius = 17f, center = centro)
        drawCircle(
            color = CircuitColors.Cyan,
            radius = 17f,
            center = centro,
            style = Stroke(width = 2.5f)
        )
        drawCircle(color = CircuitColors.Cyan, radius = 5f, center = centro)
        if (puenteValido && enMarcha && abs(corrientePuenteAmperios) > 0.0005) {
            dibujarParticulas(
                listOf(posRoja, posNegra),
                corrientePuenteAmperios,
                tiempoMs
            )
        }
    }
    // Banana roja: roja con aro blanco. Banana negra: gris oscura
    // con aro blanco (negra pura no se vería sobre el negro).
    posRoja?.let {
        drawCircle(color = CircuitColors.WirePositive, radius = 13f, center = it)
        drawCircle(
            color = androidx.compose.ui.graphics.Color.White,
            radius = 13f,
            center = it,
            style = Stroke(width = 2f)
        )
    }
    posNegra?.let {
        drawCircle(color = Color(0xFF4A4A4A), radius = 13f, center = it)
        drawCircle(
            color = androidx.compose.ui.graphics.Color.White,
            radius = 13f,
            center = it,
            style = Stroke(width = 2f)
        )
    }
}

// El punto de una polilínea a una distancia del inicio (caminando
// sus tramos rectos).
fun puntoEnPolilinea(puntos: List<Offset>, distancia: Float): Offset {
    var queda = distancia.coerceIn(0f, largoRuta(puntos))
    for (i in 0 until puntos.size - 1) {
        val tramo = hypot(puntos[i + 1].x - puntos[i].x, puntos[i + 1].y - puntos[i].y)
        if (queda <= tramo || i == puntos.size - 2) {
            val t = if (tramo > 0f) (queda / tramo).coerceIn(0f, 1f) else 0f
            return Offset(
                puntos[i].x + (puntos[i + 1].x - puntos[i].x) * t,
                puntos[i].y + (puntos[i + 1].y - puntos[i].y) * t
            )
        }
        queda -= tramo
    }
    return puntos.last()
}

// --- Símbolos de piezas (reutilizados por la mesa y por la paleta) ---

// Dibuja el símbolo de una pieza centrado en `centro`, dentro de un
// cuadrado de lado `tamano` (píxeles de pantalla).
fun DrawScope.dibujarSimbolo(
    tipo: String,
    centro: Offset,
    tamano: Float,
    color: Color,
    valor: Float,
    colorLed: Color,
    textMeasurer: TextMeasurer
) {
    val s = tamano
    val trazo = Stroke(width = 3f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    when (tipo) {
        "bateria" -> {
            // Dos barras: larga (+) y corta (−).
            drawLine(
                color = CircuitColors.Battery,
                start = Offset(centro.x - s * 0.16f, centro.y - s * 0.32f),
                end = Offset(centro.x - s * 0.16f, centro.y + s * 0.32f),
                strokeWidth = s * 0.09f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = CircuitColors.Battery,
                start = Offset(centro.x + s * 0.16f, centro.y - s * 0.16f),
                end = Offset(centro.x + s * 0.16f, centro.y + s * 0.16f),
                strokeWidth = s * 0.09f,
                cap = StrokeCap.Round
            )
        }
        "resistencia" -> {
            val ruta = Path()
            val xs = listOf(-0.5f, -0.34f, -0.17f, 0f, 0.17f, 0.34f, 0.5f)
            val ys = listOf(0f, -0.22f, 0.22f, -0.22f, 0.22f, -0.22f, 0f)
            xs.forEachIndexed { i, fx ->
                val p = Offset(centro.x + fx * s, centro.y + ys[i] * s)
                if (i == 0) ruta.moveTo(p.x, p.y) else ruta.lineTo(p.x, p.y)
            }
            drawPath(path = ruta, color = CircuitColors.Resistor, style = trazo)
        }
        "led" -> {
            val ruta = Path().apply {
                moveTo(centro.x, centro.y - s * 0.26f)
                lineTo(centro.x - s * 0.26f, centro.y + s * 0.16f)
                lineTo(centro.x + s * 0.26f, centro.y + s * 0.16f)
                close()
            }
            drawPath(path = ruta, color = colorLed, style = trazo)
            drawLine(
                color = colorLed,
                start = Offset(centro.x - s * 0.28f, centro.y + s * 0.30f),
                end = Offset(centro.x + s * 0.28f, centro.y + s * 0.30f),
                strokeWidth = 3f,
                cap = StrokeCap.Round
            )
            // Dos flechitas de luz.
            drawLine(
                color = colorLed,
                start = Offset(centro.x + s * 0.30f, centro.y - s * 0.05f),
                end = Offset(centro.x + s * 0.42f, centro.y - s * 0.20f),
                strokeWidth = 2.5f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = colorLed,
                start = Offset(centro.x + s * 0.16f, centro.y - s * 0.14f),
                end = Offset(centro.x + s * 0.28f, centro.y - s * 0.29f),
                strokeWidth = 2.5f,
                cap = StrokeCap.Round
            )
        }
        "interruptor" -> {
            val cerrado = valor >= 1f
            val izq = Offset(centro.x - s * 0.30f, centro.y)
            val der = Offset(centro.x + s * 0.30f, centro.y)
            drawCircle(
                color = CircuitColors.Button,
                radius = 4f,
                center = izq
            )
            drawCircle(
                color = CircuitColors.Button,
                radius = 4f,
                center = der
            )
            val fin = if (cerrado) der else Offset(centro.x + s * 0.08f, centro.y - s * 0.28f)
            drawLine(
                color = if (cerrado) CircuitColors.Emerald else CircuitColors.Button,
                start = izq,
                end = fin,
                strokeWidth = 3.5f,
                cap = StrokeCap.Round
            )
        }
        "555" -> {
            val estilo = TextStyle(
                color = CircuitColors.OnSurface,
                fontSize = (s * 0.30f).sp,
                fontWeight = FontWeight.Bold
            )
            dibujarTextoCentrado(textMeasurer, "555", centro, estilo)
        }
    }
}

// Texto centrado en un punto.
fun DrawScope.dibujarTextoCentrado(
    textMeasurer: TextMeasurer,
    texto: String,
    centro: Offset,
    estilo: TextStyle
) {
    val medida = textMeasurer.measure(texto, estilo)
    drawText(
        textMeasurer = textMeasurer,
        text = texto,
        topLeft = Offset(
            centro.x - medida.size.width / 2f,
            centro.y - medida.size.height / 2f
        ),
        style = estilo
    )
}

// --- Una pieza completa en la mesa ---

fun DrawScope.dibujarPieza(
    parte: ComponenteData,
    def: ParteDef,
    nombre: String,
    valorTexto: String,
    seleccionada: Boolean,
    pinPendienteId: String?,
    escala: Float,
    desplazamiento: Offset,
    textMeasurer: TextMeasurer,
    ledEncendido: Boolean = false,
    ledPeligro: Boolean = false
) {
    val origenMundo = Offset(celdasAMundo(parte.x), celdasAMundo(parte.y))
    val origen = mundoAPantalla(origenMundo, escala, desplazamiento)
    val anchoPx = celdasAMundo(anchoRotado(def, parte.rotacion)) * escala
    val altoPx = celdasAMundo(altoRotado(def, parte.rotacion)) * escala
    val centro = Offset(origen.x + anchoPx / 2f, origen.y + altoPx / 2f)

    // Cuerpo. El LED en peligro lleva el borde en rojo (además del
    // aviso de texto de la pantalla); el LED encendido brilla con un
    // halo de su color antes de dibujar el símbolo.
    val colorBorde = when {
        ledPeligro -> CircuitColors.Coral
        seleccionada -> CircuitColors.Emerald
        else -> CircuitColors.Outline
    }
    drawRoundRect(
        color = CircuitColors.Surface,
        topLeft = origen,
        size = Size(anchoPx, altoPx),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(14f, 14f)
    )
    drawRoundRect(
        color = colorBorde,
        topLeft = origen,
        size = Size(anchoPx, altoPx),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(14f, 14f),
        style = Stroke(width = if (seleccionada || ledPeligro) 3f else 1.5f)
    )
    if (parte.tipo == TiposPieza.LED && ledEncendido) {
        val colorLed = PartesCatalogo.coloresLed.getOrElse(parte.color) {
            PartesCatalogo.coloresLed[0]
        }
        drawCircle(
            color = colorLed.copy(alpha = 0.30f),
            radius = min(anchoPx, altoPx) * 0.75f,
            center = centro
        )
    }

    // Símbolo.
    val colorLed = PartesCatalogo.coloresLed.getOrElse(parte.color) {
        PartesCatalogo.coloresLed[0]
    }
    dibujarSimbolo(
        tipo = parte.tipo,
        centro = centro,
        tamano = minOf(anchoPx, altoPx) * 0.62f,
        color = CircuitColors.OnSurface,
        valor = parte.valor,
        colorLed = colorLed,
        textMeasurer = textMeasurer
    )

    // Nombre y valor debajo de la pieza.
    val estiloNombre = TextStyle(
        color = CircuitColors.OnSurface,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold
    )
    val estiloValor = TextStyle(
        color = CircuitColors.OnSurfaceVariant,
        fontSize = 11.sp
    )
    val nombreMedida = textMeasurer.measure(nombre, estiloNombre)
    val valorMedida = textMeasurer.measure(valorTexto, estiloValor)
    val etiquetaY = origen.y + altoPx + 4f
    drawText(
        textMeasurer = textMeasurer,
        text = nombre,
        topLeft = Offset(centro.x - nombreMedida.size.width / 2f, etiquetaY),
        style = estiloNombre
    )
    drawText(
        textMeasurer = textMeasurer,
        text = valorTexto,
        topLeft = Offset(
            centro.x - valorMedida.size.width / 2f,
            etiquetaY + nombreMedida.size.height + 1f
        ),
        style = estiloValor
    )

    // Pines. El pin + de la batería va en rojo y el − en azul (como
    // en PROTO); los demás pines, en verde. El pin pendiente de
    // conectar se marca en ámbar.
    for (pin in def.pines) {
        val posMundo = posicionPinMundo(parte, def, pin)
        val pos = mundoAPantalla(posMundo, escala, desplazamiento)
        val id = idPin(parte.id, pin.clave)
        val pendiente = id == pinPendienteId
        val colorPin = when {
            pendiente -> CircuitColors.Amber
            parte.tipo == TiposPieza.BATERIA && pin.clave == PartesCatalogo.PIN_BATERIA_POSITIVO -> CircuitColors.WirePositive
            parte.tipo == TiposPieza.BATERIA && pin.clave == PartesCatalogo.PIN_BATERIA_NEGATIVO -> CircuitColors.WireNegative
            else -> CircuitColors.ComponentPin
        }
        drawCircle(
            color = colorPin,
            radius = if (pendiente) 11f else 8f,
            center = pos
        )
        drawCircle(
            color = CircuitColors.Background,
            radius = if (pendiente) 11f else 8f,
            center = pos,
            style = Stroke(width = 2f)
        )
        drawCircle(
            color = colorPin,
            radius = 4f,
            center = pos
        )
    }
}

// Dibuja todas las piezas del modelo (en pantalla).
fun DrawScope.dibujarPiezas(
    modelo: CircuitModel,
    nombres: Map<String, String>,
    valoresTexto: Map<String, String>,
    seleccionId: String?,
    pinPendienteId: String?,
    escala: Float,
    desplazamiento: Offset,
    textMeasurer: TextMeasurer,
    ledsEncendidos: Set<String> = emptySet(),
    ledsPeligro: Set<String> = emptySet()
) {
    for (parte in modelo.componentes) {
        val def = PartesCatalogo.porTipo(parte.tipo) ?: continue
        dibujarPieza(
            parte = parte,
            def = def,
            nombre = nombres[parte.tipo] ?: parte.tipo,
            valorTexto = valoresTexto[parte.id] ?: "",
            seleccionada = parte.id == seleccionId,
            pinPendienteId = pinPendienteId,
            escala = escala,
            desplazamiento = desplazamiento,
            textMeasurer = textMeasurer,
            ledEncendido = parte.id in ledsEncendidos,
            ledPeligro = parte.id in ledsPeligro
        )
    }
}
