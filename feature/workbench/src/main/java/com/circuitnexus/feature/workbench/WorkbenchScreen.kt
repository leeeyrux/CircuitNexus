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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.circuitnexus.core.data.model.ComponenteData
import com.circuitnexus.core.strings.R as StringsR
import com.circuitnexus.core.ui.components.CircuitCard
import com.circuitnexus.core.ui.components.IosSwitchRow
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
    viewModel: WorkbenchViewModel = koinViewModel { parametersOf(circuitoId) }
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var menuAbierto by remember { mutableStateOf(false) }
    var confirmarBorrado by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.aviso.collect { resId ->
            Toast.makeText(context, context.getString(resId), Toast.LENGTH_SHORT).show()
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
                                    copiarAlPortapapeles(context, codigo)
                                    Toast.makeText(
                                        context,
                                        context.getString(StringsR.string.home_toast_code_copied),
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
                                    context.getString(StringsR.string.detail_toast_duplicated),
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
                }
            }
        }

        // Pista: qué hacer ahora (vacía, o un pin esperando pareja).
        val pista = when {
            estado.cargando -> null
            modelo?.componentes.isNullOrEmpty() ->
                stringResource(StringsR.string.wb_hint_empty)
            estado.pinPendienteId != null ->
                stringResource(StringsR.string.wb_hint_connect)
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
                    .pointerInput(Unit) {
                        while (true) {
                            detectTransformGestures { centroide, pan, zoom, _ ->
                                viewModel.gestoTransformar(centroide, pan, zoom)
                            }
                            viewModel.gestoTerminado()
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { viewModel.tocar(it) },
                            onLongPress = { viewModel.pulsacionLarga(it) }
                        )
                    }
            ) {
                if (estado.mostrarCuadricula) {
                    dibujarCuadricula(estado.escala, estado.desplazamiento, size)
                }
                if (modelo != null) {
                    dibujarCables(modelo, estado.escala, estado.desplazamiento)
                    dibujarPiezas(
                        modelo = modelo,
                        nombres = nombres,
                        valoresTexto = valoresTexto,
                        seleccionId = estado.seleccionId,
                        pinPendienteId = estado.pinPendienteId,
                        escala = estado.escala,
                        desplazamiento = estado.desplazamiento,
                        textMeasurer = textMeasurer
                    )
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

        // Panel rápido de la pieza elegida.
        if (seleccionada != null && defSeleccionada != null) {
            PanelAjustes(
                parte = seleccionada,
                def = defSeleccionada,
                viewModel = viewModel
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
                                context.getString(StringsR.string.home_toast_deleted),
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
        TipoAjuste.DESLIZADOR -> {
            val unidad = stringResource(def.unidadRes)
            "${formatearValor(parte.valor)} $unidad"
        }
    }
}

// Panel rápido: el ajuste principal de la pieza elegida, sin jerga.
@Composable
private fun PanelAjustes(
    parte: ComponenteData,
    def: ParteDef,
    viewModel: WorkbenchViewModel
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
        when (def.ajuste) {
            TipoAjuste.DESLIZADOR -> {
                val unidad = stringResource(def.unidadRes)
                Text(
                    text = "${formatearValor(parte.valor)} $unidad",
                    color = CircuitColors.Emerald,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Slider(
                    value = parte.valor,
                    onValueChange = { viewModel.ajustarValor(it) },
                    onValueChangeFinished = { viewModel.terminarAjuste() },
                    valueRange = def.valorMin..def.valorMax,
                    colors = SliderDefaults.colors(
                        thumbColor = CircuitColors.Emerald,
                        activeTrackColor = CircuitColors.Emerald,
                        inactiveTrackColor = CircuitColors.SurfaceAlt
                    )
                )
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

private fun copiarAlPortapapeles(context: Context, texto: String) {
    val clipboard =
        context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(
        ClipData.newPlainText(
            context.getString(StringsR.string.home_clipboard_label),
            texto
        )
    )
}
