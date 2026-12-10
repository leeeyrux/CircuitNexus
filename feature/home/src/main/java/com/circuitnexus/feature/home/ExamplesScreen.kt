package com.circuitnexus.feature.home

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.circuitnexus.core.data.codec.EjemplosCircuitos
import com.circuitnexus.core.strings.R as StringsR
import com.circuitnexus.core.ui.components.CircuitCard
import com.circuitnexus.core.ui.theme.CircuitColors
import com.circuitnexus.core.ui.theme.PillShape
import org.koin.compose.viewmodel.koinViewModel

// Galería de ejemplos (pestaña Circuitos): los 3 circuitos de ejemplo.
// Tocar "Usar este ejemplo" lo copia a "Mis Circuitos" y lo abre en
// la mesa, con sus piezas ya puestas.
// Los nombres y descripciones vienen de core:strings (EjemploDef apunta
// a la clave; la pantalla la resuelve con stringResource).
@Composable
fun ExamplesScreen(
    onAbrirMesa: (Long) -> Unit,
    viewModel: HomeViewModel = koinViewModel()
) {
    val context = LocalContext.current
    val textoEjemploGuardado = stringResource(StringsR.string.home_toast_example_saved)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .padding(top = 20.dp)
    ) {
        Text(
            text = stringResource(StringsR.string.examples_title),
            color = CircuitColors.OnSurface,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(StringsR.string.examples_subtitle),
            color = CircuitColors.OnSurfaceVariant,
            fontSize = 13.sp
        )
        Spacer(Modifier.height(16.dp))

        LazyColumn(
            contentPadding = PaddingValues(bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(
                items = EjemplosCircuitos.ejemplos,
                key = { it.id },
                contentType = { "ejemplo" }
            ) { ejemplo ->
                CircuitCard(title = stringResource(ejemplo.nombreRes)) {
                    Text(
                        text = stringResource(ejemplo.descripcionRes),
                        color = CircuitColors.OnSurfaceVariant,
                        fontSize = 14.sp
                    )
                    Button(
                        onClick = {
                            viewModel.usarEjemplo(ejemplo) { id ->
                                Toast.makeText(
                                    context,
                                    textoEjemploGuardado,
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
                        Text(
                            text = stringResource(StringsR.string.examples_use),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}
