package com.circuitnexus.feature.workbench

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.circuitnexus.core.data.model.CircuitModel
import com.circuitnexus.core.data.model.TiposPieza
import com.circuitnexus.core.simulation.AnalisisOnda
import com.circuitnexus.core.strings.R as StringsR
import com.circuitnexus.core.ui.components.InfoRow
import com.circuitnexus.core.ui.components.IosSwitchRow
import com.circuitnexus.core.ui.components.SegmentedPills
import com.circuitnexus.core.ui.theme.CircuitColors
import kotlin.math.abs
import kotlin.math.roundToInt

// El osciloscopio (Fase 4): pantalla completa encima de la mesa, con
// el mismo ViewModel (mismo reloj de simulación, mismo búfer de
// muestras de 10 ms). Dibuja hasta 4 canales a la vez, con base de
// tiempo, disparo por subida y cursores para medir entre dos puntos.
// Las medidas (Vpp, frecuencia, periodo) se calculan sobre todo el
// búfer (4 s), no solo sobre la ventana visible: en una ventana de
// 1 s una onda de 1 Hz solo tiene una subida y la frecuencia saldría 0.
@Composable
fun OsciloscopioScreen(
    viewModel: WorkbenchViewModel,
    onVolver: () -> Unit
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val muestras by viewModel.muestrasOnda.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val modelo = estado.modelo
    BackHandler { onVolver() }

    val etiquetas = EtiquetasPin(
        formatoNombre = stringResource(StringsR.string.mm_pin_name),
        positivo = stringResource(StringsR.string.osc_pin_plus),
        negativo = stringResource(StringsR.string.osc_pin_minus),
        entrada = stringResource(StringsR.string.osc_pin_in),
        salida = stringResource(StringsR.string.osc_pin_out),
        alimentacion = stringResource(StringsR.string.osc_pin_power),
        tierra = stringResource(StringsR.string.osc_pin_ground),
        formatoPin = stringResource(StringsR.string.osc_pin_number)
    )
    val nombres = PartesCatalogo.paleta.associate {
        it.tipo to stringResource(it.nombreRes)
    }
    val coloresCanal = listOf(
        CircuitColors.Emerald,
        CircuitColors.Cyan,
        CircuitColors.Amber,
        CircuitColors.Coral
    )
    val basesTiempoMs = listOf(20, 50, 100, 200)
    val textoMaxCanales = stringResource(StringsR.string.osc_max_channels)
    val textoReproducir = stringResource(StringsR.string.sim_play)
    val textoPausar = stringResource(StringsR.string.sim_pause)

    var baseTiempoMs by remember { mutableIntStateOf(100) }
    var triggerActivo by remember { mutableStateOf(true) }
    var cursoresActivos by remember { mutableStateOf(false) }
    var cursorA by remember { mutableFloatStateOf(0.25f) }
    var cursorB by remember { mutableFloatStateOf(0.75f) }
    var canales by remember { mutableStateOf<List<String>>(emptyList()) }
    var defaultsHechos by remember { mutableStateOf(false) }
    // Canales por defecto al entrar: la salida del 555 (si hay uno)
    // y el positivo de la batería (si hay una).
    LaunchedEffect(modelo) {
        if (!defaultsHechos && modelo != null) {
            canales = canalesPorDefecto(modelo)
            defaultsHechos = true
        }
    }

    // --- Datos: series completas del búfer y ventana visible ---
    // Una muestra cada 10 ms: con 10 divisiones, la ventana tiene
    // tantos muestras como ms por división (100 ms/div = 100
    // muestras = 1 s) y cada división tiene baseTiempoMs / 10.
    val muestrasPorVentana = baseTiempoMs
    val divMuestras = baseTiempoMs / 10
    val tamBuffer = muestras.size
    val seriesCompletas = canales.associateWith { pin ->
        muestras.map { it.voltajesPin[pin] ?: 0.0 }
    }
    val tiemposCompletos = muestras.map { it.tiempoSeg }
    val serie1 = canales.firstOrNull()?.let { seriesCompletas[it] } ?: emptyList()
    val nivelDisparo = if (serie1.isNotEmpty()) {
        (serie1.max() + serie1.min()) / 2.0
    } else {
        0.0
    }
    val disparoIdx = if (triggerActivo) {
        AnalisisOnda.buscarDisparo(serie1, nivelDisparo)
    } else {
        null
    }
    // Ventana: con disparo, el disparo queda a 2 divisiones de la
    // izquierda; sin disparo (o si aún no cabe la ventana), se ven
    // las últimas muestras.
    val (inicioVentana, finVentana) = run {
        val inicioLibre = maxOf(0, tamBuffer - muestrasPorVentana)
        val disparo = disparoIdx
        if (disparo != null) {
            val inicio = disparo - 2 * divMuestras
            if (inicio >= 0 && inicio + muestrasPorVentana <= tamBuffer) {
                inicio to inicio + muestrasPorVentana
            } else {
                inicioLibre to tamBuffer
            }
        } else {
            inicioLibre to tamBuffer
        }
    }
    val disparoColocado = disparoIdx != null &&
        inicioVentana == disparoIdx - 2 * divMuestras
    val seriesVentana = canales.associateWith { pin ->
        val serie = seriesCompletas[pin] ?: emptyList()
        if (serie.isEmpty()) {
            emptyList()
        } else {
            serie.subList(
                inicioVentana.coerceIn(0, serie.size),
                finVentana.coerceIn(0, serie.size)
            )
        }
    }
    // Medidas sobre todo el búfer (ver el comentario de arriba).
    val medidas = if (canales.isNotEmpty() && serie1.size >= 2) {
        AnalisisOnda.medirOnda(serie1, tiemposCompletos)
    } else {
        null
    }
    // Cursores: Δt en la ventana visible, ΔV sobre el canal 1.
    val serieVentana1 = seriesVentana[canales.firstOrNull()] ?: emptyList()
    val deltaTseg = (cursorB - cursorA).toDouble() * (baseTiempoMs * 10 / 1000.0)
    val deltaV = if (cursoresActivos && serieVentana1.size >= 2) {
        abs(valorEn(serieVentana1, cursorB) - valorEn(serieVentana1, cursorA))
    } else {
        null
    }

    // Arrastrar los cursores sobre el lienzo: se mueve el más
    // cercano al dedo. Las posiciones actuales se leen con
    // rememberUpdatedState para que el gesto (que no se reinicia)
    // vea siempre el último valor.
    val cursorAActual by rememberUpdatedState(cursorA)
    val cursorBActual by rememberUpdatedState(cursorB)
    val gestoCursores = if (cursoresActivos) {
        Modifier.pointerInput(Unit) {
            var arrastrado: Int? = null
            detectDragGestures(
                onDragStart = { offset ->
                    val fraccion = (offset.x / size.width).coerceIn(0f, 1f)
                    val dA = abs(fraccion - cursorAActual)
                    val dB = abs(fraccion - cursorBActual)
                    arrastrado = if (dA <= dB) 0 else 1
                },
                onDrag = { cambio, _ ->
                    val cual = arrastrado ?: return@detectDragGestures
                    val fraccion = (cambio.position.x / size.width).coerceIn(0f, 1f)
                    if (cual == 0) cursorA = fraccion else cursorB = fraccion
                },
                onDragEnd = { arrastrado = null },
                onDragCancel = { arrastrado = null }
            )
        }
    } else {
        Modifier
    }

    fun toggleCanal(pin: String) {
        if (pin in canales) {
            canales = canales - pin
        } else if (canales.size >= 4) {
            Toast.makeText(context, textoMaxCanales, Toast.LENGTH_SHORT).show()
        } else {
            canales = canales + pin
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CircuitColors.Background)
    ) {
        // Barra superior: atrás, título y play/pausa.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onVolver) {
                Icon(
                    imageVector = Icons.Filled.ArrowBack,
                    contentDescription = stringResource(StringsR.string.wb_back),
                    tint = CircuitColors.OnSurface
                )
            }
            Text(
                text = stringResource(StringsR.string.osc_title),
                color = CircuitColors.OnSurface,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { viewModel.cambiarSimulacion(!estado.enMarcha) }) {
                Icon(
                    imageVector = if (estado.enMarcha) {
                        Icons.Filled.Pause
                    } else {
                        Icons.Filled.PlayArrow
                    },
                    contentDescription = if (estado.enMarcha) textoPausar else textoReproducir,
                    tint = CircuitColors.OnSurface
                )
            }
        }

        // El lienzo: rejilla de 10 × 8, trazas y cursores.
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = CircuitColors.Surface,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp)
                    .then(gestoCursores)
            ) {
                val ancho = size.width
                val alto = size.height
                for (i in 0..10) {
                    val x = ancho * i / 10f
                    val mayor = i == 5
                    drawLine(
                        color = if (mayor) CircuitColors.GridMajor else CircuitColors.GridMinor,
                        start = Offset(x, 0f),
                        end = Offset(x, alto),
                        strokeWidth = if (mayor) 1.5f else 1f
                    )
                }
                for (j in 0..8) {
                    val y = alto * j / 8f
                    val mayor = j == 4
                    drawLine(
                        color = if (mayor) CircuitColors.GridMajor else CircuitColors.GridMinor,
                        start = Offset(0f, y),
                        end = Offset(ancho, y),
                        strokeWidth = if (mayor) 1.5f else 1f
                    )
                }
                canales.forEachIndexed { indice, pin ->
                    val serie = seriesVentana[pin] ?: return@forEachIndexed
                    if (serie.size < 2) return@forEachIndexed
                    val color = coloresCanal[indice % coloresCanal.size]
                    var minimo = serie.min()
                    var maximo = serie.max()
                    if (maximo - minimo < 0.5) {
                        val medio = (maximo + minimo) / 2.0
                        minimo = medio - 0.25
                        maximo = medio + 0.25
                    }
                    val ruta = Path().apply {
                        serie.forEachIndexed { j, valor ->
                            val x = ancho * j / (serie.size - 1)
                            val y = (alto * (1.0 - (valor - minimo) / (maximo - minimo))).toFloat()
                            if (j == 0) moveTo(x, y) else lineTo(x, y)
                        }
                    }
                    drawPath(
                        path = ruta,
                        color = color,
                        style = Stroke(
                            width = 2.5f,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                    // Nivel de disparo (canal 1): línea discontinua.
                    if (indice == 0 && triggerActivo && disparoColocado) {
                        val yDisparo = (alto * (1.0 - (nivelDisparo - minimo) / (maximo - minimo))).toFloat()
                        drawLine(
                            color = CircuitColors.OnSurfaceVariant,
                            start = Offset(0f, yDisparo),
                            end = Offset(ancho, yDisparo),
                            strokeWidth = 1.5f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                        )
                    }
                }
                if (cursoresActivos) {
                    drawLine(
                        color = Color.White,
                        start = Offset(ancho * cursorA, 0f),
                        end = Offset(ancho * cursorA, alto),
                        strokeWidth = 2f
                    )
                    drawLine(
                        color = Color.White,
                        start = Offset(ancho * cursorB, 0f),
                        end = Offset(ancho * cursorB, alto),
                        strokeWidth = 2f
                    )
                }
            }
        }

        // Controles, con scroll.
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            if (canales.isEmpty()) {
                Text(
                    text = stringResource(StringsR.string.osc_empty),
                    color = CircuitColors.OnSurfaceVariant,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else if (muestras.size < 10) {
                Text(
                    text = stringResource(StringsR.string.osc_no_signal),
                    color = CircuitColors.OnSurfaceVariant,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                if (triggerActivo && disparoIdx == null) {
                    Text(
                        text = stringResource(StringsR.string.osc_trigger_off),
                        color = CircuitColors.Amber,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
                medidas?.let {
                    InfoRow(
                        stringResource(StringsR.string.osc_vpp),
                        "${formatearDecimal(it.vppVoltios)} ${stringResource(StringsR.string.wb_unit_volt)}"
                    )
                    InfoRow(
                        stringResource(StringsR.string.osc_frequency),
                        "${formatearDecimal(it.frecuenciaHz)} ${stringResource(StringsR.string.osc_unit_hz)}"
                    )
                    val textoPeriodo = if (it.periodoSeg >= 1.0) {
                        "${formatearDecimal(it.periodoSeg)} ${stringResource(StringsR.string.osc_unit_second)}"
                    } else {
                        "${(it.periodoSeg * 1000).roundToInt()} ${stringResource(StringsR.string.osc_unit_ms)}"
                    }
                    InfoRow(
                        stringResource(StringsR.string.osc_period),
                        textoPeriodo
                    )
                }
            }

            Text(
                text = stringResource(StringsR.string.osc_timebase),
                color = CircuitColors.OnSurface,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 12.dp, bottom = 8.dp)
            )
            SegmentedPills(
                options = basesTiempoMs.map {
                    stringResource(StringsR.string.osc_timebase_value, it.toString())
                },
                selectedIndex = basesTiempoMs.indexOf(baseTiempoMs),
                onSelect = { baseTiempoMs = basesTiempoMs[it] }
            )

            IosSwitchRow(
                title = stringResource(StringsR.string.osc_trigger),
                subtitle = stringResource(
                    if (triggerActivo) {
                        StringsR.string.osc_trigger_on
                    } else {
                        StringsR.string.osc_trigger_off
                    }
                ),
                checked = triggerActivo,
                onCheckedChange = { triggerActivo = it },
                modifier = Modifier.padding(top = 8.dp)
            )

            IosSwitchRow(
                title = stringResource(StringsR.string.osc_cursors),
                subtitle = stringResource(StringsR.string.osc_cursors_subtitle),
                checked = cursoresActivos,
                onCheckedChange = { cursoresActivos = it }
            )
            if (cursoresActivos) {
                val textoDeltaT = if (deltaTseg >= 1.0) {
                    "${formatearDecimal(deltaTseg)} ${stringResource(StringsR.string.osc_unit_second)}"
                } else {
                    "${(deltaTseg * 1000).roundToInt()} ${stringResource(StringsR.string.osc_unit_ms)}"
                }
                Text(
                    text = stringResource(StringsR.string.osc_delta_time, textoDeltaT),
                    color = CircuitColors.OnSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
                deltaV?.let {
                    Text(
                        text = stringResource(
                            StringsR.string.osc_delta_volt,
                            "${formatearDecimal(it)} ${stringResource(StringsR.string.wb_unit_volt)}"
                        ),
                        color = CircuitColors.OnSurface,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
            }

            Text(
                text = stringResource(StringsR.string.osc_channels),
                color = CircuitColors.OnSurface,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
            )
            val pines = modelo?.componentes?.flatMap { pieza ->
                val def = PartesCatalogo.porTipo(pieza.tipo) ?: return@flatMap emptyList()
                def.pines.map { pin -> "${pieza.id}:${pin.clave}" }
            } ?: emptyList()
            for (pin in pines) {
                val pieza = modelo?.componentes?.firstOrNull { it.id == parteDePin(pin) }
                    ?: continue
                val seleccionado = pin in canales
                val colorCanal = if (seleccionado) {
                    coloresCanal[canales.indexOf(pin) % coloresCanal.size]
                } else {
                    null
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { toggleCanal(pin) },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = seleccionado,
                        onCheckedChange = { toggleCanal(pin) }
                    )
                    Text(
                        text = nombrePin(
                            pieza.tipo,
                            claveDePin(pin),
                            nombres[pieza.tipo] ?: pieza.tipo,
                            etiquetas
                        ),
                        color = CircuitColors.OnSurface,
                        fontSize = 14.sp,
                        modifier = Modifier.weight(1f)
                    )
                    if (colorCanal != null) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .background(colorCanal, CircleShape)
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

// Canales por defecto: la salida del 555 (pin 3) y el positivo de
// la batería (pin b), si existen.
private fun canalesPorDefecto(modelo: CircuitModel): List<String> {
    val canales = mutableListOf<String>()
    modelo.componentes.firstOrNull { it.tipo == TiposPieza.CEREBRO }?.let {
        canales += "${it.id}:3"
    }
    modelo.componentes.firstOrNull { it.tipo == TiposPieza.BATERIA }?.let {
        canales += "${it.id}:b"
    }
    return canales
}

// El valor de una serie en una fracción (0..1) del lienzo,
// interpolado entre las dos muestras vecinas.
private fun valorEn(serie: List<Double>, fraccion: Float): Double {
    if (serie.isEmpty()) return 0.0
    if (serie.size == 1) return serie[0]
    val pos = fraccion.toDouble() * (serie.size - 1)
    val i = pos.toInt().coerceIn(0, serie.size - 2)
    val t = pos - i
    return serie[i] * (1.0 - t) + serie[i + 1] * t
}

// Un decimal con coma (2,0 y no 2.0): así se leen los valores aquí.
private fun formatearDecimal(valor: Double): String =
    String.format("%.1f", valor).replace('.', ',')
