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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.circuitnexus.core.ui.components.CircuitCard
import com.circuitnexus.core.ui.components.InfoRow
import com.circuitnexus.core.ui.theme.CircuitColors
import com.circuitnexus.core.ui.theme.PillShape
import org.koin.compose.viewmodel.koinViewModel

// Detalle de un circuito: su información y sus acciones.
// La mesa de trabajo real (el canvas) llega en la Fase 2.
@Composable
fun CircuitDetailScreen(
    circuitoId: Long,
    onVolver: () -> Unit,
    viewModel: HomeViewModel = koinViewModel()
) {
    val circuito by viewModel.observar(circuitoId)
        .collectAsStateWithLifecycle(initialValue = null)
    val context = LocalContext.current
    var mostrarConfirmacion by remember { mutableStateOf(false) }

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
                    contentDescription = "Volver",
                    tint = CircuitColors.OnSurface
                )
            }
            Text(
                text = circuito?.nombre ?: "Cargando…",
                color = CircuitColors.OnSurface,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            if (circuito != null) {
                IconButton(onClick = { viewModel.cambiarFavorito(circuito!!) }) {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = if (circuito!!.favorito) "Quitar de favoritos" else "Marcar como favorito",
                        tint = if (circuito!!.favorito) CircuitColors.Amber else CircuitColors.OnSurfaceDisabled
                    )
                }
            }
        }

        val actual = circuito ?: return@Column
        val descripcion = leerDescripcion(actual)
        if (descripcion.isNotBlank()) {
            CircuitCard(title = "De qué trata") {
                Text(
                    text = descripcion,
                    color = CircuitColors.OnSurfaceVariant,
                    fontSize = 14.sp
                )
            }
        }

        CircuitCard(title = "Información") {
            InfoRow("Creado", formatearFecha(actual.creadoEn))
            InfoRow("Modificado", formatearFecha(actual.modificadoEn))
            InfoRow("Piezas", "0")
            InfoRow("Cables", "0")
            InfoRow("Favorito", if (actual.favorito) "Sí" else "No")
        }

        CircuitCard(title = "Acciones") {
            Button(
                onClick = {
                    copiarAlPortapapeles(context, viewModel.codigoDe(actual))
                    Toast.makeText(context, "Código copiado", Toast.LENGTH_SHORT).show()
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
                    text = "Compartir código",
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }
            OutlinedButton(
                onClick = {
                    viewModel.duplicar(actual)
                    Toast.makeText(context, "Copia creada en Mis Circuitos", Toast.LENGTH_SHORT).show()
                    onVolver()
                },
                shape = PillShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Duplicar este circuito")
            }
            TextButton(
                onClick = { mostrarConfirmacion = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Borrar este circuito", color = CircuitColors.Coral)
            }
        }

        CircuitCard(title = "La mesa llega pronto") {
            Text(
                text = "En la Fase 2 podrás abrir este circuito en la mesa y ponerle piezas con el dedo. Por ahora aquí ves su información.",
                color = CircuitColors.OnSurfaceVariant,
                fontSize = 14.sp
            )
        }
    }

    if (mostrarConfirmacion && circuito != null) {
        AlertDialog(
            onDismissRequest = { mostrarConfirmacion = false },
            title = { Text("¿Borrar este circuito?") },
            text = { Text("Se borra para siempre de este teléfono.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        mostrarConfirmacion = false
                        viewModel.borrar(circuito!!)
                        Toast.makeText(context, "Circuito borrado", Toast.LENGTH_SHORT).show()
                        onVolver()
                    }
                ) {
                    Text("Borrar", color = CircuitColors.Coral)
                }
            },
            dismissButton = {
                TextButton(onClick = { mostrarConfirmacion = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

private fun leerDescripcion(circuito: com.circuitnexus.core.data.db.CircuitEntity): String =
    try {
        kotlinx.serialization.json.Json
            .decodeFromString<com.circuitnexus.core.data.model.CircuitModel>(circuito.datosJson)
            .descripcion
    } catch (e: Exception) {
        ""
    }

private fun copiarAlPortapapeles(context: Context, texto: String) {
    val clipboard =
        context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("Circuito CN1", texto))
}
