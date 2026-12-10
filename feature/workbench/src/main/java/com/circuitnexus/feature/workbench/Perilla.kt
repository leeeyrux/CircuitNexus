package com.circuitnexus.feature.workbench

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.circuitnexus.core.ui.theme.CircuitColors
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

// Perilla circular arrastrable, estilo PROTO: se gira con el dedo
// alrededor del círculo y cambia el valor de forma fina y continua
// (nada de saltos de 1,5 en 1,5). El recorrido es de 270°: empieza
// abajo a la izquierda (mínimo) y termina abajo a la derecha
// (máximo), con un hueco de 90° abajo donde no pasa nada.
//
// Es genérica: trabaja con una fracción de 0 a 1 y quien la usa
// convierte esa fracción a su valor (lineal para voltaje y Hz,
// logarítmica para la resistencia). El valor grande va en el centro.
@Composable
fun Perilla(
    fraccion: Float,
    onFraccionChange: (Float) -> Unit,
    onCambioTerminado: () -> Unit,
    textoValor: String,
    modifier: Modifier = Modifier
) {
    val densidad = LocalDensity.current
    val trazoPx = with(densidad) { 10.dp.toPx() }
    val radioPuntoPx = with(densidad) { 8.dp.toPx() }
    val fraccionSegura = fraccion.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .size(128.dp)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDrag = { cambio, _ ->
                        val centro = Offset(size.width / 2f, size.height / 2f)
                        val dx = cambio.position.x - centro.x
                        val dy = cambio.position.y - centro.y
                        // Muy cerca del centro el ángulo no dice
                        // nada: se ignora ese movimiento.
                        if (hypot(dx, dy) < 8f) return@detectDragGestures
                        // Ángulo del dedo (0° = derecha, sentido
                        // horario porque la Y va hacia abajo).
                        var angulo = Math.toDegrees(
                            atan2(dy.toDouble(), dx.toDouble())
                        )
                        if (angulo < 0) angulo += 360.0
                        // El recorrido empieza a 135° (abajo a la
                        // izquierda) y cubre 270°.
                        val recorrido = (angulo - 135.0 + 360.0) % 360.0
                        // En el hueco de abajo (90°) no se cambia nada.
                        if (recorrido > 270.0) return@detectDragGestures
                        onFraccionChange((recorrido / 270.0).toFloat())
                        cambio.consume()
                    },
                    onDragEnd = { onCambioTerminado() },
                    onDragCancel = { onCambioTerminado() }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centro = Offset(size.width / 2f, size.height / 2f)
            val radio = size.minDimension / 2f - trazoPx
            val esquina = Offset(centro.x - radio, centro.y - radio)
            val tamanoArco = Size(radio * 2f, radio * 2f)
            // Anillo de fondo (todo el recorrido).
            drawArc(
                color = CircuitColors.SurfaceAlt,
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = esquina,
                size = tamanoArco,
                style = Stroke(width = trazoPx, cap = StrokeCap.Round)
            )
            // Arco activo (hasta el valor actual).
            drawArc(
                color = CircuitColors.Emerald,
                startAngle = 135f,
                sweepAngle = fraccionSegura * 270f,
                useCenter = false,
                topLeft = esquina,
                size = tamanoArco,
                style = Stroke(width = trazoPx, cap = StrokeCap.Round)
            )
            // Punto indicador en el extremo del arco activo.
            val anguloPunto = Math.toRadians(135.0 + fraccionSegura * 270.0)
            val punto = Offset(
                centro.x + radio * cos(anguloPunto).toFloat(),
                centro.y + radio * sin(anguloPunto).toFloat()
            )
            drawCircle(
                color = CircuitColors.Emerald,
                radius = radioPuntoPx,
                center = punto
            )
            drawCircle(
                color = Color.White,
                radius = radioPuntoPx * 0.45f,
                center = punto
            )
        }
        Text(
            text = textoValor,
            color = CircuitColors.OnSurface,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}
