package com.circuitnexus.feature.workbench

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.ln
import kotlin.math.pow
import com.circuitnexus.core.data.model.ComponenteData
import com.circuitnexus.core.strings.R as StringsR
import com.circuitnexus.core.ui.components.CircuitCard
import com.circuitnexus.core.ui.components.InfoRow
import com.circuitnexus.core.ui.components.IosSwitchRow
import com.circuitnexus.core.ui.components.SegmentedPills
import com.circuitnexus.core.ui.theme.CircuitColors
import com.circuitnexus.core.ui.theme.PillShape
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

// La mesa de trabajo: el canvas donde se arma el circuito con el dedo.
// Arriba: volver, nombre, deshacer/rehacer y menú. En medio: el canvas
// con la cuadrícula. Abajo: el panel de ajustes de la pieza elegida
// y la paleta de piezas. La barra inferior de pestañas se esconde
// aquí (la mesa es a pantalla completa); volver regresa a Home.
@Composable
fun WorkbenchScreen(
    circuitoId: Long,
    onVolver: () -> Unit,
    onIrADetalle: () -> Unit,
    onIrAMesa: () -> Unit,
    sondaInicial: Boolean = false,
    osciloscopioInicial: Boolean = false,
    viewModel: WorkbenchViewModel = koinViewModel { parametersOf(circuitoId) }
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var menuAbierto by remember { mutableStateOf(false) }
    var confirmarBorrado by remember { mutableStateOf(false) }
    var mostrarOsciloscopio by remember { mutableStateOf(false) }
    // Apertura desde la pestaña Instrumentos: la sonda o el
    // osciloscopio se prenden una sola vez al entrar a la mesa.
    var aperturaInicialHecha by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!aperturaInicialHecha) {
            aperturaInicialHecha = true
            if (sondaInicial) viewModel.cambiarSonda(true)
            if (osciloscopioInicial) mostrarOsciloscopio = true
        }
    }

    // Textos de los Toasts, resueltos arriba en composición: los
    // onClick solo usan el String ya resuelto, nunca context.getString
    // (lint LocalContextGetResourceValueCall lo marca en un Composable).
    val textoCodigoCopiado = stringResource(StringsR.string.home_toast_code_copied)
    val textoDuplicado = stringResource(StringsR.string.detail_toast_duplicated)
    val textoBorrado = stringResource(StringsR.string.home_toast_deleted)
    val etiquetaPortapapeles = stringResource(StringsR.string.home_clipboard_label)
    val textoReproducir = stringResource(StringsR.string.sim_play)
    val textoPausar = stringResource(StringsR.string.sim_pause)
    val textoPeligro = stringResource(StringsR.string.sim_danger_led)
    val textoSondaOn = stringResource(StringsR.string.mm_probe_on)
    val textoSondaOff = stringResource(StringsR.string.mm_probe_off)

    // Aviso de peligro: texto visible + Toast cuando aparece (no
    // bloquea nada: el LED sigue ahí, solo se marca en rojo).
    val hayPeligro = estado.simulacion?.hayPeligro == true
    LaunchedEffect(hayPeligro) {
        if (hayPeligro) {
            Toast.makeText(context, textoPeligro, Toast.LENGTH_LONG).show()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.aviso.collect { texto ->
            Toast.makeText(context, texto, Toast.LENGTH_SHORT).show()
        }
    }

    // El botón atrás del sistema también guarda antes de salir.
    BackHandler { viewModel.guardarAlSalir(onVolver) }

    val modelo = estado.modelo
    val seleccionada = modelo?.componentes?.firstOrNull { it.id == estado.seleccionId }
    val defSeleccionada = seleccionada?.let { PartesCatalogo.porTipo(it.tipo) }

    // Nombres y valores que se dibujan en el canvas (resueltos aquí,
    // porque el dibujo no conoce los textos).
    val nombres = PartesCatalogo.paleta.associate {
        it.tipo to stringResource(it.nombreRes)
    }
    val valoresTexto = modelo?.componentes?.associate { parte ->
        val def = PartesCatalogo.porTipo(parte.tipo)
        parte.id to textoValorParte(parte, def)
    } ?: emptyMap()

    // Osciloscopio (Fase 4): pantalla completa encima de la mesa,
    // con el mismo ViewModel (mismo reloj, mismo búfer de muestras).
    // Atrás cierra el osciloscopio y vuelve a la mesa.
    if (mostrarOsciloscopio) {
        OsciloscopioScreen(
            viewModel = viewModel,
            onVolver = { mostrarOsciloscopio = false }
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CircuitColors.Background)
    ) {
        // Barra superior.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { viewModel.guardarAlSalir(onVolver) }) {
                Icon(
                    imageVector = Icons.Filled.ArrowBack,
                    contentDescription = stringResource(StringsR.string.wb_back),
                    tint = CircuitColors.OnSurface
                )
            }
            Text(
                text = if (estado.cargando) {
                    stringResource(StringsR.string.detail_loading)
                } else {
                    estado.nombre
                },
                color = CircuitColors.OnSurface,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = { viewModel.deshacer() },
                enabled = estado.puedeDeshacer
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Undo,
                    contentDescription = stringResource(StringsR.string.wb_undo),
                    tint = if (estado.puedeDeshacer) {
                        CircuitColors.OnSurface
                    } else {
                        CircuitColors.OnSurfaceDisabled
                    }
                )
            }
            IconButton(
                onClick = { viewModel.rehacer() },
                enabled = estado.puedeRehacer
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Redo,
                    contentDescription = stringResource(StringsR.string.wb_redo),
                    tint = if (estado.puedeRehacer) {
                        CircuitColors.OnSurface
                    } else {
                        CircuitColors.OnSurfaceDisabled
                    }
                )
            }
            // Simulación: play/pausa. En marcha el motor avanza de
            // 50 ms en 50 ms (el 555 alterna y las partículas se
            // mueven); en pausa todo se congela.
            IconButton(onClick = { viewModel.cambiarSimulacion(!estado.enMarcha) }) {
                Icon(
                    imageVector = if (estado.enMarcha) {
                        Icons.Filled.Pause
                    } else {
                        Icons.Filled.PlayArrow
                    },
                    contentDescription = if (estado.enMarcha) textoPausar else textoReproducir,
                    tint = if (estado.enMarcha) {
                        CircuitColors.Emerald
                    } else {
                        CircuitColors.OnSurface
                    }
                )
            }
            // Multímetro (Fase 4): modo sonda. Con la sonda puesta,
            // tocar mide en vez de seleccionar o conectar.
            IconButton(onClick = { viewModel.cambiarSonda(!estado.sondaActiva) }) {
                Icon(
                    imageVector = Icons.Filled.Speed,
                    contentDescription = if (estado.sondaActiva) textoSondaOff else textoSondaOn,
                    tint = if (estado.sondaActiva) {
                        CircuitColors.Emerald
                    } else {
                        CircuitColors.OnSurface
                    }
                )
            }
            Box {
                IconButton(onClick = { menuAbierto = true }) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = stringResource(StringsR.string.home_more_actions),
                        tint = CircuitColors.OnSurfaceVariant
                    )
                }
                DropdownMenu(
                    expanded = menuAbierto,
                    onDismissRequest = { menuAbierto = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(StringsR.string.wb_menu_share)) },
                        onClick = {
                            menuAbierto = false
                            viewModel.codigoParaCompartir { codigo ->
                                if (codigo.isNotBlank()) {
                                    copiarAlPortapapeles(context, etiquetaPortapapeles, codigo)
                                    Toast.makeText(
                                        context,
                                        textoCodigoCopiado,
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(StringsR.string.wb_menu_duplicate)) },
                        onClick = {
                            menuAbierto = false
                            viewModel.duplicar {
                                Toast.makeText(
                                    context,
                                    textoDuplicado,
                                    Toast.LENGTH_SHORT
                                ).show()
                                onIrAMesa()
                            }
                        }
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                stringResource(
                                    if (estado.favorito) {
                                        StringsR.string.wb_menu_favorite_remove
                                    } else {
                                        StringsR.string.wb_menu_favorite_add
                                    }
                                )
                            )
                        },
                        onClick = {
                            menuAbierto = false
                            viewModel.cambiarFavorito()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(StringsR.string.wb_menu_info)) },
                        onClick = {
                            menuAbierto = false
                            onIrADetalle()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(StringsR.string.wb_menu_delete)) },
                        onClick = {
                            menuAbierto = false
                            confirmarBorrado = true
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(StringsR.string.wb_menu_oscilloscope)) },
                        onClick = {
                            menuAbierto = false
                            mostrarOsciloscopio = true
                        }
                    )
                }
            }
        }

        // Aviso de peligro (LED directo sin resistencia): texto
        // visible sin jerga; el LED además se marca en rojo en el canvas.
        if (hayPeligro) {
            Text(
                text = textoPeligro,
                color = CircuitColors.Coral,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }

        // Pista: qué hacer ahora (vacía, o un pin esperando pareja).
        val pista = when {
            estado.cargando -> null
            estado.sondaActiva -> when {
                estado.sondaModo == ModoSonda.CORRIENTE && estado.sondaRoja == null ->
                    stringResource(StringsR.string.mm_current_guide)
                estado.sondaModo == ModoSonda.CORRIENTE && estado.sondaNegra == null ->
                    stringResource(StringsR.string.mm_current_one_probe)
                estado.sondaModo == ModoSonda.CORRIENTE && estado.errorCortocircuito ->
                    stringResource(StringsR.string.mm_short_hint)
                estado.sondaRoja == null ->
                    stringResource(StringsR.string.mm_hint_voltage)
                estado.sondaNegra == null ->
                    stringResource(StringsR.string.mm_falta_sonda)
                else -> null
            }
            modelo?.componentes.isNullOrEmpty() ->
                stringResource(StringsR.string.wb_hint_empty)
            estado.pinPendienteId != null ->
                stringResource(StringsR.string.wb_hint_connect)
            estado.seleccionId != null ->
                stringResource(StringsR.string.wb_hint_drag)
            else -> null
        }
        if (pista != null) {
            Text(
                text = pista,
                color = if (estado.pinPendienteId != null) {
                    CircuitColors.Amber
                } else {
                    CircuitColors.OnSurfaceVariant
                },
                fontSize = 13.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }

        // El canvas.
        val textMeasurer = rememberTextMeasurer()
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { viewModel.onTamanoCanvas(it.size) }
                    .pointerInput(Unit) { gestosMesa(viewModel) }
            ) {
                if (estado.mostrarCuadricula) {
                    dibujarCuadricula(estado.escala, estado.desplazamiento, size)
                }
                if (modelo != null) {
                    dibujarCables(
                        modelo = modelo,
                        escala = estado.escala,
                        desplazamiento = estado.desplazamiento,
                        corrientes = estado.simulacion?.cables
                            ?.mapValues { it.value.corrienteAmperios } ?: emptyMap(),
                        enMarcha = estado.enMarcha,
                        tiempoMs = (estado.tiempoSimulacionSeg * 1000).toLong()
                    )
                    dibujarPiezas(
                        modelo = modelo,
                        nombres = nombres,
                        valoresTexto = valoresTexto,
                        seleccionId = estado.seleccionId,
                        pinPendienteId = estado.pinPendienteId,
                        escala = estado.escala,
                        desplazamiento = estado.desplazamiento,
                        textMeasurer = textMeasurer,
                        ledsEncendidos = estado.simulacion?.ledsEncendidos ?: emptySet(),
                        ledsPeligro = estado.simulacion?.peligroLedIds ?: emptySet()
                    )
                    // Multímetro (Fase 4): las sondas y el cable del
                    // aparato encima de las piezas.
                    if (estado.sondaActiva) {
                        val puenteValido = estado.sondaModo == ModoSonda.CORRIENTE &&
                            estado.medicion != null && !estado.errorCortocircuito
                        dibujarSondas(
                            modelo = modelo,
                            escala = estado.escala,
                            desplazamiento = estado.desplazamiento,
                            sondaRoja = estado.sondaRoja,
                            sondaNegra = estado.sondaNegra,
                            errorCortocircuito = estado.errorCortocircuito,
                            puenteValido = puenteValido,
                            corrientePuenteAmperios =
                                estado.medicion?.corrienteAmperios ?: 0.0,
                            enMarcha = estado.enMarcha,
                            tiempoMs = (estado.tiempoSimulacionSeg * 1000).toLong()
                        )
                    }
                }
            }

            // Botones de zoom, al borde derecho.
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                BotonZoom(texto = "+", descripcion = stringResource(StringsR.string.wb_zoom_in)) {
                    viewModel.acercar()
                }
                BotonZoom(texto = "-", descripcion = stringResource(StringsR.string.wb_zoom_out)) {
                    viewModel.alejar()
                }
                Surface(
                    shape = PillShape,
                    color = CircuitColors.Surface,
                    modifier = Modifier.clickable { viewModel.centrarContenido() }
                ) {
                    Text(
                        text = stringResource(StringsR.string.wb_fit),
                        color = CircuitColors.OnSurface,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }

        // Multímetro (Fase 4): con la sonda puesta, el panel de
        // ajustes deja paso a la tarjeta de medición.
        if (estado.sondaActiva) {
            PanelMultimetro(
                estado = estado,
                viewModel = viewModel
            )
        } else if (seleccionada != null && defSeleccionada != null) {
            // Panel rápido de la pieza elegida, con sus valores en
            // vivo (voltaje, corriente y potencia reales, sin jerga),
            // en dos líneas para que nunca se solape aunque los
            // números crezcan (120 V, 59 A, 7080 W).
            val medido = estado.simulacion?.piezas?.get(seleccionada.id)
            val textoMedicion = medido?.let {
                stringResource(
                    StringsR.string.sim_live_value,
                    formatearDecimal(it.voltajeVoltios),
                    formatearCorriente(
                        it.corrienteAmperios,
                        stringResource(StringsR.string.wb_unit_nanoamp),
                        stringResource(StringsR.string.wb_unit_microamp),
                        stringResource(StringsR.string.wb_unit_milliamp),
                        stringResource(StringsR.string.wb_unit_amp)
                    )
                )
            }
            val textoPotencia = medido?.let {
                stringResource(
                    StringsR.string.sim_live_power,
                    formatearPotencia(
                        it.voltajeVoltios * it.corrienteAmperios,
                        stringResource(StringsR.string.wb_unit_nanowatt),
                        stringResource(StringsR.string.wb_unit_microwatt),
                        stringResource(StringsR.string.wb_unit_milliwatt),
                        stringResource(StringsR.string.wb_unit_watt)
                    )
                )
            }
            PanelAjustes(
                parte = seleccionada,
                def = defSeleccionada,
                viewModel = viewModel,
                textoMedicion = textoMedicion,
                textoPotencia = textoPotencia
            )
        }

        // Paleta inferior de piezas.
        PaletaPiezas(onElegir = { viewModel.agregarPieza(it) })
    }

    if (confirmarBorrado) {
        AlertDialog(
            onDismissRequest = { confirmarBorrado = false },
            title = { Text(stringResource(StringsR.string.detail_delete_title)) },
            text = { Text(stringResource(StringsR.string.detail_delete_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmarBorrado = false
                        viewModel.borrarCircuito {
                            Toast.makeText(
                                context,
                                textoBorrado,
                                Toast.LENGTH_SHORT
                            ).show()
                            onIrAMesa()
                        }
                    }
                ) {
                    Text(
                        stringResource(StringsR.string.detail_delete_confirm),
                        color = CircuitColors.Coral
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmarBorrado = false }) {
                    Text(stringResource(StringsR.string.detail_delete_cancel))
                }
            }
        )
    }
}

@Composable
private fun BotonZoom(texto: String, descripcion: String, onClick: () -> Unit) {
    Surface(
        shape = CircleShape,
        color = CircuitColors.Surface,
        modifier = Modifier
            .size(44.dp)
            .clickable { onClick() }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = texto,
                color = CircuitColors.OnSurface,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

// El valor que se ve debajo de cada pieza en el canvas.
@Composable
private fun textoValorParte(parte: ComponenteData, def: ParteDef?): String {
    if (def == null) return ""
    return when (def.ajuste) {
        TipoAjuste.COLOR -> stringResource(
            PartesCatalogo.coloresLedNombreRes.getOrElse(parte.color) { 0 }
        )
        TipoAjuste.INTERRUPTOR -> stringResource(
            if (parte.valor >= 1f) {
                StringsR.string.wb_setting_switch
            } else {
                StringsR.string.wb_switch_off
            }
        )
        TipoAjuste.PERILLA -> {
            textoValorPerilla(parte, def)
        }
    }
}

// Panel rápido: el ajuste principal de la pieza elegida, sin jerga.
@Composable
private fun PanelAjustes(
    parte: ComponenteData,
    def: ParteDef,
    viewModel: WorkbenchViewModel,
    textoMedicion: String? = null,
    textoPotencia: String? = null
) {
    CircuitCard(
        title = stringResource(def.nombreRes),
        modifier = Modifier.padding(horizontal = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(def.ajusteNombreRes),
                color = CircuitColors.OnSurface,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { viewModel.rotarSeleccionada() }) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = stringResource(StringsR.string.wb_rotate),
                    tint = CircuitColors.OnSurface
                )
            }
            IconButton(onClick = { viewModel.borrarSeleccionada() }) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = stringResource(StringsR.string.wb_delete_part),
                    tint = CircuitColors.Coral
                )
            }
        }
        // Valores en vivo en dos líneas con su espacio: la primera
        // lleva voltaje y corriente y la segunda la potencia. Así
        // nunca se solapa aunque los números crezcan (120 V, 59 A,
        // 7080 W) o cambien de largo al parpadear.
        if (textoMedicion != null) {
            Text(
                text = textoMedicion,
                color = CircuitColors.Emerald,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
        if (textoPotencia != null) {
            Text(
                text = textoPotencia,
                color = CircuitColors.Emerald,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
        when (def.ajuste) {
            TipoAjuste.PERILLA -> {
                // La perilla, centrada: gira con el dedo y cambia el
                // valor fino y continuo (5,0 V sí se alcanza; la
                // resistencia va en escala logarítmica y llega a
                // 10 kΩ). Al soltar, el valor queda guardado.
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Perilla(
                        fraccion = fraccionDeValor(def, parte.valor),
                        onFraccionChange = { fraccion ->
                            viewModel.ajustarValor(valorDeFraccion(def, fraccion))
                        },
                        onCambioTerminado = { viewModel.terminarAjuste() },
                        textoValor = textoValorPerilla(parte, def)
                    )
                }
            }
            TipoAjuste.COLOR -> {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(vertical = 4.dp)
                ) {
                    PartesCatalogo.coloresLed.forEachIndexed { indice, color ->
                        val elegido = parte.color == indice
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(color, CircleShape)
                                .border(
                                    width = if (elegido) 3.dp else 1.dp,
                                    color = if (elegido) {
                                        CircuitColors.OnSurface
                                    } else {
                                        CircuitColors.Outline
                                    },
                                    shape = CircleShape
                                )
                                .clickable { viewModel.ajustarColor(indice) }
                        )
                    }
                }
                Text(
                    text = stringResource(
                        PartesCatalogo.coloresLedNombreRes.getOrElse(parte.color) { 0 }
                    ),
                    color = CircuitColors.OnSurfaceVariant,
                    fontSize = 13.sp
                )
            }
            TipoAjuste.INTERRUPTOR -> {
                IosSwitchRow(
                    title = stringResource(StringsR.string.wb_setting_switch),
                    subtitle = stringResource(StringsR.string.wb_setting_switch_subtitle),
                    checked = parte.valor >= 1f,
                    onCheckedChange = { viewModel.cambiarInterruptor(it) }
                )
            }
        }
    }
    Spacer(Modifier.height(8.dp))
}

// Tarjeta del multímetro (Fase 4): dos modos (Voltaje y Corriente)
// y dos sondas (roja y negra) en los pines. En modo Voltaje la
// lectura es la diferencia entre las sondas; en modo Corriente, la
// corriente del hueco que puentea el multímetro. Si las sondas
// están en paralelo en modo Corriente, la tarjeta muestra el aviso
// de cortocircuito (no un toast que se pierda): la simulación
// sigue, no se rompe nada. Con HOLD la lectura se congela; el
// mínimo y el máximo son del valor principal (voltaje o corriente
// según el modo).
@Composable
private fun PanelMultimetro(
    estado: WorkbenchUiState,
    viewModel: WorkbenchViewModel
) {
    val medicion = estado.medicion
    val rms = if (medicion != null) viewModel.rmsSonda() else null
    val modoCorriente = estado.sondaModo == ModoSonda.CORRIENTE
    val unidadVolt = stringResource(StringsR.string.wb_unit_volt)
    val unidadNanoamp = stringResource(StringsR.string.wb_unit_nanoamp)
    val unidadMicroamp = stringResource(StringsR.string.wb_unit_microamp)
    val unidadMilliamp = stringResource(StringsR.string.wb_unit_milliamp)
    val unidadAmp = stringResource(StringsR.string.wb_unit_amp)
    fun textoCorriente(amperios: Double): String = formatearCorriente(
        amperios, unidadNanoamp, unidadMicroamp, unidadMilliamp, unidadAmp
    )
    fun textoVoltaje(voltios: Double): String =
        "${formatearDecimal(voltios)} $unidadVolt"
    CircuitCard(
        title = stringResource(StringsR.string.mm_title),
        icon = Icons.Filled.Speed,
        modifier = Modifier.padding(horizontal = 12.dp)
    ) {
        // Modo: Voltaje (en paralelo) o Corriente (en serie).
        SegmentedPills(
            options = listOf(
                stringResource(StringsR.string.mm_mode_voltage),
                stringResource(StringsR.string.mm_mode_current)
            ),
            selectedIndex = if (modoCorriente) 1 else 0,
            onSelect = {
                viewModel.cambiarModoSonda(
                    if (it == 1) ModoSonda.CORRIENTE else ModoSonda.VOLTAJE
                )
            }
        )
        Spacer(Modifier.height(8.dp))
        if (estado.errorCortocircuito) {
            estado.sondaNombre?.let { nombre ->
                Text(
                    text = nombre,
                    color = CircuitColors.OnSurface,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
            Text(
                text = stringResource(StringsR.string.mm_short_title),
                color = CircuitColors.Coral,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(StringsR.string.mm_short_body),
                color = CircuitColors.OnSurface,
                fontSize = 14.sp
            )
            Text(
                text = stringResource(StringsR.string.mm_short_reminder),
                color = CircuitColors.OnSurfaceVariant,
                fontSize = 13.sp
            )
            TextButton(onClick = { viewModel.limpiarSondas() }) {
                Text(
                    stringResource(StringsR.string.mm_clear_probes),
                    color = CircuitColors.Cyan,
                    fontSize = 14.sp
                )
            }
        } else if (medicion == null) {
            val textoGuia = when {
                modoCorriente && estado.sondaRoja == null ->
                    stringResource(StringsR.string.mm_current_guide)
                modoCorriente ->
                    stringResource(StringsR.string.mm_current_one_probe)
                estado.sondaRoja == null ->
                    stringResource(StringsR.string.mm_hint_voltage)
                else -> stringResource(StringsR.string.mm_falta_sonda)
            }
            Text(
                text = textoGuia,
                color = CircuitColors.OnSurfaceVariant,
                fontSize = 14.sp
            )
        } else {
            estado.sondaNombre?.let { nombre ->
                Text(
                    text = nombre,
                    color = CircuitColors.OnSurface,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
            // En modo Corriente el voltaje del puente es 0 (un
            // conductor ideal no tiene caída): no se muestra.
            if (!modoCorriente) {
                InfoRow(
                    stringResource(StringsR.string.mm_voltage),
                    textoVoltaje(medicion.voltajeVoltios)
                )
            }
            medicion.corrienteAmperios?.let { amperios ->
                InfoRow(
                    stringResource(StringsR.string.mm_current),
                    textoCorriente(amperios)
                )
            }
            medicion.resistenciaOhmios?.let { ohmios ->
                InfoRow(
                    stringResource(StringsR.string.mm_resistance),
                    formatearResistencia(
                        ohmios.toFloat(),
                        stringResource(StringsR.string.wb_unit_ohm),
                        stringResource(StringsR.string.wb_unit_kiloohm),
                        stringResource(StringsR.string.wb_unit_megaohm),
                        stringResource(StringsR.string.wb_unit_gigaohm)
                    )
                )
            }
            InfoRow(
                stringResource(StringsR.string.mm_continuity),
                stringResource(
                    if (medicion.continuidad) {
                        StringsR.string.mm_continuity_yes
                    } else {
                        StringsR.string.mm_continuity_no
                    }
                ),
                valueColor = if (medicion.continuidad) {
                    CircuitColors.Emerald
                } else {
                    CircuitColors.Coral
                }
            )
            if (rms != null) {
                InfoRow(
                    stringResource(StringsR.string.mm_ac),
                    textoVoltaje(rms)
                )
            }
            val minimo = estado.medicionMin
            val maximo = estado.medicionMax
            if (minimo != null && maximo != null) {
                val textoMin = if (modoCorriente) {
                    textoCorriente(minimo)
                } else {
                    textoVoltaje(minimo)
                }
                val textoMax = if (modoCorriente) {
                    textoCorriente(maximo)
                } else {
                    textoVoltaje(maximo)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    InfoRow(
                        stringResource(StringsR.string.mm_min_max),
                        stringResource(
                            StringsR.string.mm_min_max_value,
                            textoMin,
                            textoMax
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { viewModel.reiniciarMinMax() }) {
                        Text(
                            stringResource(StringsR.string.mm_reset_min_max),
                            color = CircuitColors.OnSurfaceVariant,
                            fontSize = 13.sp
                        )
                    }
                }
            }
            IosSwitchRow(
                title = stringResource(StringsR.string.mm_hold),
                subtitle = stringResource(StringsR.string.mm_hold_subtitle),
                checked = estado.medicionHold,
                onCheckedChange = { viewModel.cambiarHold(it) }
            )
        }
    }
    Spacer(Modifier.height(8.dp))
}

// Un decimal con coma (2,0 y no 2.0): así se leen los valores aquí.
private fun formatearDecimal(valor: Double): String =
    String.format("%.1f", valor).replace('.', ',')

// Amperios a miliamperios, sin decimales si salen enteros (21 mA).
private fun formatearMiliamperios(amperios: Double): String =
    formatearValor((amperios * 1000.0).toFloat()).replace('.', ',')

// Amperios con la unidad que toca: nA, µA, mA o A. Con 1 GΩ la
// corriente es de unos nA y con "0,0 mA" no se vería nada.
private fun formatearCorriente(
    amperios: Double,
    unidadNanoamp: String,
    unidadMicroamp: String,
    unidadMiliamp: String,
    unidadAmp: String
): String {
    val magnitud = kotlin.math.abs(amperios)
    return when {
        magnitud >= 1.0 -> "${formatearDecimal(amperios)} $unidadAmp"
        magnitud >= 0.001 -> "${formatearMiliamperios(amperios)} $unidadMiliamp"
        magnitud >= 0.000001 -> "${formatearMiliamperios(amperios * 1000.0)} $unidadMicroamp"
        else -> "${formatearMiliamperios(amperios * 1000000.0)} $unidadNanoamp"
    }
}

// Vatios con la unidad que toca: nW, µW, mW o W. Las unidades
// vienen de core:strings y se pasan como parámetros.
private fun formatearPotencia(
    vatios: Double,
    unidadNanowatt: String,
    unidadMicrowatt: String,
    unidadMiliwatt: String,
    unidadWatt: String
): String {
    val magnitud = kotlin.math.abs(vatios)
    return when {
        magnitud >= 1.0 -> "${formatearDecimal(vatios)} $unidadWatt"
        magnitud >= 0.001 -> "${formatearMiliamperios(vatios)} $unidadMiliwatt"
        magnitud >= 0.000001 -> "${formatearMiliamperios(vatios * 1000.0)} $unidadMicrowatt"
        else -> "${formatearMiliamperios(vatios * 1000000.0)} $unidadNanowatt"
    }
}

// El valor que muestra la perilla en su centro: la resistencia en
// su formato (330 Ω, 1 kΩ, 1 MΩ, 1 GΩ) y el resto con un decimal
// (5,0 V). Las unidades se leen de core:strings aquí, en composición.
@Composable
private fun textoValorPerilla(parte: ComponenteData, def: ParteDef): String {
    return if (def.escalaLog) {
        formatearResistencia(
            parte.valor,
            stringResource(StringsR.string.wb_unit_ohm),
            stringResource(StringsR.string.wb_unit_kiloohm),
            stringResource(StringsR.string.wb_unit_megaohm),
            stringResource(StringsR.string.wb_unit_gigaohm)
        )
    } else {
        "${formatearDecimal(parte.valor.toDouble())} ${stringResource(def.unidadRes)}"
    }
}

// Fracción de 0 a 1 de la perilla para un valor: lineal (V, Hz) o
// logarítmica (Ω, precisa abajo y llega a 1 GΩ). Con dos tramos
// (batería: 0,1–12 V y 12–120 V), la primera mitad del recorrido
// cubre el tramo fino y la segunda el tramo grueso: 5,0 V queda en
// ~0,21 y 120 V al final.
private fun fraccionDeValor(def: ParteDef, valor: Float): Float {
    return when {
        def.escalaLog -> {
            (ln((valor / def.valorMin).toDouble()) / ln((def.valorMax / def.valorMin).toDouble())).toFloat()
        }
        def.tieneDosTramos() -> {
            if (valor < def.umbralPaso2) {
                0.5f * (valor - def.valorMin) / (def.umbralPaso2 - def.valorMin)
            } else {
                0.5f + 0.5f * (valor - def.umbralPaso2) / (def.valorMax - def.umbralPaso2)
            }
        }
        else -> (valor - def.valorMin) / (def.valorMax - def.valorMin)
    }.coerceIn(0f, 1f)
}

// Valor para una fracción de la perilla (la inversa de arriba).
private fun valorDeFraccion(def: ParteDef, fraccion: Float): Float {
    val f = fraccion.coerceIn(0f, 1f)
    return when {
        def.escalaLog -> {
            (def.valorMin * (def.valorMax / def.valorMin).toDouble().pow(f.toDouble())).toFloat()
        }
        def.tieneDosTramos() -> {
            if (f < 0.5f) {
                def.valorMin + (f / 0.5f) * (def.umbralPaso2 - def.valorMin)
            } else {
                def.umbralPaso2 + ((f - 0.5f) / 0.5f) * (def.valorMax - def.umbralPaso2)
            }
        }
        else -> def.valorMin + f * (def.valorMax - def.valorMin)
    }.coerceIn(def.valorMin, def.valorMax)
}

// La paleta: las 5 piezas al alcance del pulgar. Tocar una la pone
// en el centro de lo que se ve en el canvas.
@Composable
private fun PaletaPiezas(onElegir: (String) -> Unit) {
    val textMeasurer = rememberTextMeasurer()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        for (def in PartesCatalogo.paleta) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clickable { onElegir(def.tipo) }
                    .padding(4.dp)
            ) {
                Canvas(modifier = Modifier.size(44.dp)) {
                    dibujarSimbolo(
                        tipo = def.tipo,
                        centro = center,
                        tamano = size.minDimension * 0.85f,
                        color = CircuitColors.OnSurface,
                        valor = def.valorDefecto,
                        colorLed = PartesCatalogo.coloresLed[0],
                        textMeasurer = textMeasurer
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = stringResource(def.nombreRes),
                    color = CircuitColors.OnSurfaceVariant,
                    fontSize = 11.sp,
                    maxLines = 1
                )
            }
        }
    }
}

private fun copiarAlPortapapeles(context: Context, etiqueta: String, texto: String) {
    val clipboard =
        context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(etiqueta, texto))
}

// Modo de un gesto en la mesa, decidido al apoyar el dedo.
private enum class ModoDetector { PENDIENTE, MOVER, CAMARA }

// Un solo detector para todos los gestos de la mesa. Decide el modo
// en el DOWN (posición inicial: pieza → arrastrar, resto → cámara)
// y luego reparte los deltas; un toque es un gesto que se suelta sin
// haberse movido más allá del slop, y la pulsación larga es quedarse
// quieto el tiempo de pulsación larga. Antes había dos detectores
// peleando (transformar + toques) y el modo se decidía en el primer
// movimiento, con el centroide ya movido fuera de la pieza: por eso
// las piezas se sentían fijas y solo se movía el fondo.
private suspend fun PointerInputScope.gestosMesa(viewModel: WorkbenchViewModel) {
    awaitEachGesture {
        val down = awaitFirstDown()
        val estado = viewModel.estado.value
        val modelo = estado.modelo
        if (modelo == null) {
            // Sin modelo cargado: esperar a que se suelten los dedos.
            var quedan = true
            while (quedan) {
                val evento = awaitPointerEvent()
                quedan = evento.changes.any { it.pressed }
            }
            return@awaitEachGesture
        }
        // Qué hay bajo el dedo al apoyar (antes de que se mueva).
        val mundoDown = pantallaAMundo(down.position, estado.escala, estado.desplazamiento)
        val radioPin = 28f / estado.escala
        val pinDown = pinEnPunto(mundoDown, modelo, radioPin)
        val piezaDown = if (pinDown == null) piezaEnPunto(mundoDown, modelo) else null
        val cableDown = if (pinDown == null && piezaDown == null) {
            cableEnPunto(mundoDown, modelo, 16f / estado.escala)
        } else {
            null
        }

        var modo = ModoDetector.PENDIENTE
        var ultimas = mapOf(down.id to down.position)
        var pulsacionLargaHecha = false
        val inicioMs = System.currentTimeMillis()
        var terminado = false

        while (!terminado) {
            // Esperar el siguiente evento; si aún no se decidió el
            // modo, el tope es el tiempo de pulsación larga para que
            // se dispare aunque el dedo esté quieto.
            val restanteLp = viewConfiguration.longPressTimeoutMillis -
                (System.currentTimeMillis() - inicioMs)
            val evento = if (modo == ModoDetector.PENDIENTE && !pulsacionLargaHecha && restanteLp > 0) {
                withTimeoutOrNull(restanteLp) { awaitPointerEvent() }
            } else {
                awaitPointerEvent()
            }
            if (evento == null) {
                // Pulsación larga sin moverse ni soltar.
                pulsacionLargaHecha = true
                if (cableDown != null) viewModel.pulsacionLarga(down.position)
                continue
            }
            val cambios = evento.changes
            val principal = cambios.firstOrNull { it.id == down.id }
            if (principal == null || !principal.pressed) {
                // Se soltó el dedo principal: fin del gesto.
                when (modo) {
                    ModoDetector.PENDIENTE -> {
                        if (!pulsacionLargaHecha) viewModel.tocar(down.position)
                    }
                    else -> viewModel.gestoTerminado()
                }
                terminado = true
                continue
            }
            val presionados = cambios.filter { it.pressed }
            if (presionados.size > 1) {
                // Pellizco: cámara (zoom + pan). Si se arrastraba una
                // pieza, ese arrastre se termina con snap antes.
                if (modo == ModoDetector.MOVER) viewModel.gestoTerminado()
                modo = ModoDetector.CAMARA
                val actuales = presionados.associate { it.id to it.position }
                val comunes = actuales.keys.intersect(ultimas.keys)
                if (comunes.size >= 2) {
                    val antes = comunes.map { ultimas.getValue(it) }
                    val ahora = comunes.map { actuales.getValue(it) }
                    val centroAntes = promedio(antes)
                    val centroAhora = promedio(ahora)
                    val pan = centroAhora - centroAntes
                    val spanAntes = (antes[1] - antes[0]).getDistance()
                    val spanAhora = (ahora[1] - ahora[0]).getDistance()
                    val zoom = if (spanAntes > 0.001f) spanAhora / spanAntes else 1f
                    viewModel.moverCamara(centroAhora, pan, zoom)
                }
                ultimas = actuales
                continue
            }
            // Un solo dedo.
            if (modo == ModoDetector.PENDIENTE) {
                val distancia = (principal.position - down.position).getDistance()
                if (distancia > viewConfiguration.touchSlop.toFloat()) {
                    if (piezaDown != null) {
                        modo = ModoDetector.MOVER
                        viewModel.iniciarArrastrePieza(piezaDown.id)
                        // El primer delta es el recorrido total desde
                        // el DOWN: la pieza queda pegada al dedo.
                        viewModel.moverPiezaDelta(principal.position - down.position)
                    } else {
                        modo = ModoDetector.CAMARA
                        viewModel.moverCamara(
                            principal.position,
                            principal.position - down.position,
                            1f
                        )
                    }
                    ultimas = mapOf(principal.id to principal.position)
                    continue
                }
                if (!pulsacionLargaHecha &&
                    System.currentTimeMillis() - inicioMs >=
                    viewConfiguration.longPressTimeoutMillis
                ) {
                    pulsacionLargaHecha = true
                    if (cableDown != null) viewModel.pulsacionLarga(down.position)
                }
            } else {
                val anterior = ultimas[principal.id] ?: principal.position
                val delta = principal.position - anterior
                if (modo == ModoDetector.MOVER) {
                    viewModel.moverPiezaDelta(delta)
                } else {
                    viewModel.moverCamara(principal.position, delta, 1f)
                }
                ultimas = mapOf(principal.id to principal.position)
            }
        }
    }
}

// Promedio de varios puntos (centroide de los dedos).
private fun promedio(puntos: List<Offset>): Offset {
    val suma = puntos.fold(Offset.Zero) { acc, p -> acc + p }
    return suma / puntos.size.toFloat()
}
