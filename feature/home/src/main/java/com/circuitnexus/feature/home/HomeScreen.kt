package com.circuitnexus.feature.home

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.circuitnexus.core.data.db.CircuitEntity
import com.circuitnexus.core.strings.R as StringsR
import com.circuitnexus.core.ui.components.CircuitCard
import com.circuitnexus.core.ui.theme.CardShape
import com.circuitnexus.core.ui.theme.CircuitColors
import com.circuitnexus.core.ui.theme.PillShape
import org.koin.compose.viewmodel.koinViewModel

// "Mis Circuitos": la pantalla principal (pestaña Mesa).
// Lista con búsqueda, estrella de favorito y menú por circuito.
// Tocar un circuito lo abre en la mesa de trabajo (Fase 2).
// Todos los textos vienen de core:strings (stringResource).
@Composable
fun HomeScreen(
    onAbrirMesa: (Long) -> Unit,
    viewModel: HomeViewModel = koinViewModel()
) {
    val circuitos by viewModel.circuitos.collectAsStateWithLifecycle()
    val busqueda by viewModel.busqueda.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // Textos de los Toasts, resueltos arriba en composición (ver
    // WorkbenchScreen: context.getString en un Composable lo marca lint).
    val textoCreado = stringResource(StringsR.string.home_toast_created)
    val textoDuplicado = stringResource(StringsR.string.home_toast_duplicated)
    val textoCodigoCopiado = stringResource(StringsR.string.home_toast_code_copied)
    val textoBorrado = stringResource(StringsR.string.home_toast_deleted)
    val etiquetaPortapapeles = stringResource(StringsR.string.home_clipboard_label)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .padding(top = 20.dp)
    ) {
        Text(
            text = stringResource(StringsR.string.home_title),
            color = CircuitColors.OnSurface,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(StringsR.string.home_subtitle),
            color = CircuitColors.OnSurfaceVariant,
            fontSize = 13.sp
        )
        Spacer(Modifier.height(16.dp))

        TextField(
            value = busqueda,
            onValueChange = viewModel::onBusquedaCambiada,
            placeholder = { Text(stringResource(StringsR.string.home_search_hint)) },
            leadingIcon = {
                Icon(Icons.Filled.Search, contentDescription = null)
            },
            singleLine = true,
            shape = PillShape,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = CircuitColors.Surface,
                unfocusedContainerColor = CircuitColors.Surface,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                focusedTextColor = CircuitColors.OnSurface,
                unfocusedTextColor = CircuitColors.OnSurface,
                cursorColor = CircuitColors.Emerald,
                focusedPlaceholderColor = CircuitColors.OnSurfaceVariant,
                unfocusedPlaceholderColor = CircuitColors.OnSurfaceVariant,
                focusedLeadingIconColor = CircuitColors.OnSurfaceVariant,
                unfocusedLeadingIconColor = CircuitColors.OnSurfaceVariant
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(16.dp))

        Button(
            onClick = {
                viewModel.crearCircuito { id ->
                    Toast.makeText(
                        context,
                        textoCreado,
                        Toast.LENGTH_SHORT
                    ).show()
                    onAbrirMesa(id)
                }
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = CircuitColors.Emerald,
                contentColor = CircuitColors.EmeraldOn
            ),
            shape = PillShape,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Text(
                text = stringResource(StringsR.string.home_new_circuit),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }
        Spacer(Modifier.height(16.dp))

        if (circuitos.isEmpty()) {
            CircuitCard(title = stringResource(StringsR.string.home_empty_title)) {
                Text(
                    text = if (busqueda.isBlank()) {
                        stringResource(StringsR.string.home_empty_no_circuits)
                    } else {
                        stringResource(StringsR.string.home_empty_no_results)
                    },
                    color = CircuitColors.OnSurfaceVariant,
                    fontSize = 14.sp
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 110.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(
                    items = circuitos,
                    key = { it.id },
                    contentType = { "circuito" }
                ) { circuito ->
                    CircuitoFila(
                        circuito = circuito,
                        onAbrir = { onAbrirMesa(circuito.id) },
                        onFavorito = { viewModel.cambiarFavorito(circuito) },
                        onDuplicar = {
                            viewModel.duplicar(circuito)
                            Toast.makeText(
                                context,
                                textoDuplicado,
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        onCompartir = {
                            copiarAlPortapapeles(context, etiquetaPortapapeles, viewModel.codigoDe(circuito))
                            Toast.makeText(
                                context,
                                textoCodigoCopiado,
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        onBorrar = {
                            viewModel.borrar(circuito)
                            Toast.makeText(
                                context,
                                textoBorrado,
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun CircuitoFila(
    circuito: CircuitEntity,
    onAbrir: () -> Unit,
    onFavorito: () -> Unit,
    onDuplicar: () -> Unit,
    onCompartir: () -> Unit,
    onBorrar: () -> Unit
) {
    var menuAbierto by remember { mutableStateOf(false) }

    Surface(
        shape = CardShape,
        color = CircuitColors.Surface,
        border = BorderStroke(1.dp, CircuitColors.Outline),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onAbrir() }
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = circuito.nombre,
                    color = CircuitColors.OnSurface,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                val descripcion = leerDescripcion(circuito)
                if (descripcion.isNotBlank()) {
                    Text(
                        text = descripcion,
                        color = CircuitColors.OnSurfaceVariant,
                        fontSize = 12.sp
                    )
                }
                Text(
                    text = formatearFecha(circuito.modificadoEn),
                    color = CircuitColors.OnSurfaceVariant,
                    fontSize = 11.sp
                )
            }
            IconButton(onClick = onFavorito) {
                Icon(
                    imageVector = Icons.Filled.Star,
                    contentDescription = if (circuito.favorito) {
                        stringResource(StringsR.string.home_favorite_remove)
                    } else {
                        stringResource(StringsR.string.home_favorite_add)
                    },
                    tint = if (circuito.favorito) CircuitColors.Amber else CircuitColors.OnSurfaceDisabled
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
                        text = { Text(stringResource(StringsR.string.home_menu_duplicate)) },
                        onClick = {
                            menuAbierto = false
                            onDuplicar()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(StringsR.string.home_menu_share_code)) },
                        leadingIcon = {
                            Icon(Icons.Filled.Share, contentDescription = null)
                        },
                        onClick = {
                            menuAbierto = false
                            onCompartir()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(StringsR.string.home_menu_delete)) },
                        leadingIcon = {
                            Icon(Icons.Filled.Delete, contentDescription = null)
                        },
                        onClick = {
                            menuAbierto = false
                            onBorrar()
                        }
                    )
                }
            }
        }
    }
}

// La descripción vive dentro del JSON del modelo; si no se puede leer,
// la fila se muestra sin descripción (no se rompe la lista).
private fun leerDescripcion(circuito: CircuitEntity): String =
    try {
        kotlinx.serialization.json.Json
            .decodeFromString<com.circuitnexus.core.data.model.CircuitModel>(circuito.datosJson)
            .descripcion
    } catch (e: Exception) {
        ""
    }

private fun copiarAlPortapapeles(context: Context, etiqueta: String, texto: String) {
    val clipboard =
        context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(etiqueta, texto))
}
