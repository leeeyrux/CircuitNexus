package com.circuitnexus.feature.instruments

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.circuitnexus.core.ui.components.CircuitCard
import com.circuitnexus.core.ui.components.IosSwitchRow
import com.circuitnexus.core.ui.components.SegmentedPills
import com.circuitnexus.core.ui.theme.CircuitColors

// Pantalla de instrumentos (pestaña Instrumentos).
// Fase 1: tarjetas de demostración de Fase 0.
// El multímetro y el osciloscopio de verdad llegan en la Fase 4.
@Composable
fun InstrumentsDemoScreen() {
    var enVivo by remember { mutableStateOf(true) }
    var hold by remember { mutableStateOf(false) }
    var modo by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 20.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Instrumentos",
            color = CircuitColors.OnSurface,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )

        CircuitCard(title = "Multímetro", icon = Icons.Filled.Speed) {
            IosSwitchRow(
                "Medición en vivo",
                "Voltaje y corriente al instante",
                enVivo,
                onCheckedChange = { enVivo = it }
            )
            IosSwitchRow(
                "HOLD",
                "Congela la lectura",
                hold,
                onCheckedChange = { hold = it }
            )
        }
        CircuitCard(title = "Modo", icon = null) {
            SegmentedPills(
                options = listOf("DC", "AC"),
                selectedIndex = modo,
                onSelect = { modo = it }
            )
        }
        CircuitCard(title = "El osciloscopio llega en la Fase 4") {
            Text(
                text = "Aquí verás las señales de tus circuitos, como la onda del Cerebro de Pulsos.",
                color = CircuitColors.OnSurfaceVariant,
                fontSize = 14.sp
            )
        }
    }
}
