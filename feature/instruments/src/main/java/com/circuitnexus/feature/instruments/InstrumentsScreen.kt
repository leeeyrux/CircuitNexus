package com.circuitnexus.feature.instruments

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.circuitnexus.core.strings.R as StringsR
import com.circuitnexus.core.ui.components.CircuitCard
import com.circuitnexus.core.ui.theme.CircuitColors
import org.koin.compose.viewmodel.koinViewModel

// Pantalla de instrumentos (pestaña Instrumentos, Fase 4): ya no es
// una demo. Las dos tarjetas abren el último circuito con el
// instrumento puesto (multímetro con las sondas, u osciloscopio), y
// la lista abre cualquier circuito en la mesa normal.
// Todos los textos vienen de core:strings (stringResource).
@Composable
fun InstrumentsScreen(
    onAbrirMesa: (Long, Boolean, Boolean) -> Unit,
    viewModel: InstrumentsViewModel = koinViewModel()
) {
    val circuitos by viewModel.circuitos.collectAsStateWithLifecycle()
    val ultimo = circuitos.firstOrNull()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 20.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = stringResource(StringsR.string.instruments_title),
            color = CircuitColors.OnSurface,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = stringResource(StringsR.string.inst_subtitle),
            color = CircuitColors.OnSurfaceVariant,
            fontSize = 14.sp
        )

        if (ultimo == null) {
            Text(
                text = stringResource(StringsR.string.inst_no_circuits),
                color = CircuitColors.OnSurfaceVariant,
                fontSize = 14.sp
            )
        } else {
            Text(
                text = stringResource(
                    StringsR.string.inst_last_circuit,
                    ultimo.nombre
                ),
                color = CircuitColors.OnSurface,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            CircuitCard(
                title = stringResource(StringsR.string.instruments_multimeter),
                icon = Icons.Filled.Speed
            ) {
                Text(
                    text = stringResource(StringsR.string.inst_multimeter_desc),
                    color = CircuitColors.OnSurfaceVariant,
                    fontSize = 14.sp
                )
                Button(onClick = { onAbrirMesa(ultimo.id, true, false) }) {
                    Text(stringResource(StringsR.string.inst_open))
                }
            }
            CircuitCard(
                title = stringResource(StringsR.string.inst_oscilloscope_title)
            ) {
                Text(
                    text = stringResource(StringsR.string.inst_oscilloscope_desc),
                    color = CircuitColors.OnSurfaceVariant,
                    fontSize = 14.sp
                )
                Button(onClick = { onAbrirMesa(ultimo.id, false, true) }) {
                    Text(stringResource(StringsR.string.inst_open))
                }
            }
        }

        if (circuitos.isNotEmpty()) {
            Text(
                text = stringResource(StringsR.string.inst_your_circuits),
                color = CircuitColors.OnSurface,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            for (circuito in circuitos) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onAbrirMesa(circuito.id, false, false) }
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = circuito.nombre,
                        color = CircuitColors.OnSurface,
                        fontSize = 16.sp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
