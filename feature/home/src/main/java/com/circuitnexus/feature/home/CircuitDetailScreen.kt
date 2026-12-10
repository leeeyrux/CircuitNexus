package com.circuitnexus.feature.home

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.circuitnexus.core.strings.R as StringsR
import com.circuitnexus.core.ui.components.CircuitCard
import com.circuitnexus.core.ui.components.InfoRow
import com.circuitnexus.core.ui.theme.CircuitColors
import com.circuitnexus.core.ui.theme.PillShape
import org.koin.compose.viewmodel.koinViewModel

// Detalle de un circuito: su información y sus acciones. Se llega
// desde el menú de la mesa de trabajo; "Abrir en la mesa" vuelve a
// ella. Todos los textos vienen de core:strings (stringResource).
@Composable
fun CircuitDetailScreen(
    circuitoId: Long,
    onVolver: () -> Unit,
    onAbrirMesa: () -> Unit,
    viewModel: HomeViewModel = koinViewModel()
) {
    val circuito by viewModel.observar(circuitoId)
        .collectAsStateWithLifecycle(initialValue = null)
    val context = LocalContext.current
    var mostrarConfirmacion by remember { mutableStateOf(false) }
    // Textos de los Toasts, resueltos arriba en composición (ver
    // WorkbenchScreen: context.getString en un Composable lo marca lint).
    val textoCodigoCopiado = stringResource(StringsR.string.home_toast_code_copied)
    val textoDuplicado = stringResource(StringsR.string.detail_toast_duplicated)
    val textoBorrado = stringResource(StringsR.string.home_toast_deleted)
    val etiquetaPortapapeles = stringResource(StringsR.string.home_clipboard_label)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 20.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onVolver) {
                Icon(
                    imageVector = Icons.Filled.ArrowBack,
                    contentDescription = stringResource(StringsR.string.detail_back),
                    tint = CircuitColors.OnSurface
                )
            }
            Text(
                text = circuito?.nombre ?: stringResource(StringsR.string.detail_loading),
                color = CircuitColors.OnSurface,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            if (circuito != null) {
                IconButton(onClick = { viewModel.cambiarFavorito(circuito!!) }) {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = if (circuito!!.favorito) {
                            stringResource(StringsR.string.home_favorite_remove)
                        } else {
                            stringResource(StringsR.string.home_favorite_add)
                        },
                        tint = if (circuito!!.favorito) CircuitColors.Amber else CircuitColors.OnSurfaceDisabled
                    )
                }
            }
        }

        val actual = circuito ?: return@Column
        val modelo = leerModelo(actual)
        val descripcion = modelo?.descripcion ?: ""
        if (descripcion.isNotBlank()) {
            CircuitCard(title = stringResource(StringsR.string.detail_about_title)) {
                Text(
                    text = descripcion,
                    color = CircuitColors.OnSurfaceVariant,
                    fontSize = 14.sp
                )
            }
        }

        CircuitCard(title = stringResource(StringsR.string.detail_info_title)) {
            InfoRow(
                stringResource(StringsR.string.detail_info_created),
                formatearFecha(actual.creadoEn)
            )
            InfoRow(
                stringResource(StringsR.string.detail_info_modified),
                formatearFecha(actual.modificadoEn)
            )
            InfoRow(
                stringResource(StringsR.string.detail_info_parts),
                (modelo?.componentes?.size ?: 0).toString()
            )
            InfoRow(
                stringResource(StringsR.string.detail_info_wires),
                (modelo?.cables?.size ?: 0).toString()
            )
            InfoRow(
                stringResource(StringsR.string.detail_info_favorite),
                if (actual.favorito) {
                    stringResource(StringsR.string.detail_yes)
                } else {
                    stringResource(StringsR.string.detail_no)
                }
            )
        }

        CircuitCard(title = stringResource(StringsR.string.detail_actions_title)) {
            Button(
                onClick = {
                    copiarAlPortapapeles(context, etiquetaPortapapeles, viewModel.codigoDe(actual))
                    Toast.makeText(
                        context,
                        textoCodigoCopiado,
                        Toast.LENGTH_SHORT
                    ).show()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = CircuitColors.Emerald,
                    contentColor = CircuitColors.EmeraldOn
                ),
                shape = PillShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.Share, contentDescription = null)
                Text(
                    text = stringResource(StringsR.string.detail_share_code),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }
            OutlinedButton(
                onClick = {
                    viewModel.duplicar(actual)
                    Toast.makeText(
                        context,
                        textoDuplicado,
                        Toast.LENGTH_SHORT
                    ).show()
                    onVolver()
                },
                shape = PillShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(StringsR.string.detail_duplicate))
            }
            TextButton(
                onClick = { mostrarConfirmacion = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    stringResource(StringsR.string.detail_delete),
                    color = CircuitColors.Coral
                )
            }
        }

        Button(
            onClick = onAbrirMesa,
            colors = ButtonDefaults.buttonColors(
                containerColor = CircuitColors.Emerald,
                contentColor = CircuitColors.EmeraldOn
            ),
            shape = PillShape,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = stringResource(StringsR.string.detail_open_workbench),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }
    }

    if (mostrarConfirmacion && circuito != null) {
        AlertDialog(
            onDismissRequest = { mostrarConfirmacion = false },
            title = { Text(stringResource(StringsR.string.detail_delete_title)) },
            text = { Text(stringResource(StringsR.string.detail_delete_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        mostrarConfirmacion = false
                        viewModel.borrar(circuito!!)
                        Toast.makeText(
                            context,
                            textoBorrado,
                            Toast.LENGTH_SHORT
                        ).show()
                        onVolver()
                    }
                ) {
                    Text(
                        stringResource(StringsR.string.detail_delete_confirm),
                        color = CircuitColors.Coral
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { mostrarConfirmacion = false }) {
                    Text(stringResource(StringsR.string.detail_delete_cancel))
                }
            }
        )
    }
}

// El modelo entero del circuito (para su descripción y sus conteos).
// Si el JSON no se puede leer, null y la pantalla no se rompe.
private fun leerModelo(
    circuito: com.circuitnexus.core.data.db.CircuitEntity
): com.circuitnexus.core.data.model.CircuitModel? =
    try {
        kotlinx.serialization.json.Json
            .decodeFromString<com.circuitnexus.core.data.model.CircuitModel>(circuito.datosJson)
    } catch (e: Exception) {
        null
    }

private fun copiarAlPortapapeles(context: Context, etiqueta: String, texto: String) {
    val clipboard =
        context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(etiqueta, texto))
}
