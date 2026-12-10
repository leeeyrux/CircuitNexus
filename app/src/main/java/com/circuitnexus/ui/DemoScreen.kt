package com.circuitnexus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.circuitnexus.core.ui.components.CircuitCard
import com.circuitnexus.core.ui.components.GlassBar
import com.circuitnexus.core.ui.components.GlassTab
import com.circuitnexus.core.ui.components.InfoRow
import com.circuitnexus.core.ui.components.IosSwitchRow
import com.circuitnexus.core.ui.components.SegmentedPills
import com.circuitnexus.core.ui.components.SparkleButton
import com.circuitnexus.core.ui.theme.CircuitColors

// Pantalla de demostración de la Fase 0.
// Prueba el sistema de diseño completo (tarjetas, switches iOS, píldoras,
// barra flotante). Se reemplaza en Fase 1 por el Home real.
@Composable
fun DemoScreen() {
    var selectedTab by remember { mutableIntStateOf(0) }

    val tabs = listOf(
        GlassTab("Mesa", Icons.Filled.GridView),
        GlassTab("Circuitos", Icons.Filled.Folder),
        GlassTab("Instrumentos", Icons.Filled.Speed),
        GlassTab("Aprender", Icons.Filled.School),
        GlassTab("Ajustes", Icons.Filled.Settings)
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CircuitColors.Background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 20.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Circuit Nexus",
                color = CircuitColors.OnSurface,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
            Text(
                text = "Fase 0 — cimientos",
                color = CircuitColors.OnSurfaceVariant,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )

            when (selectedTab) {
                0 -> MesaDemo()
                1 -> CircuitosDemo()
                2 -> InstrumentosDemo()
                3 -> AprenderDemo()
                4 -> AjustesDemo()
            }
        }

        SparkleButton(
            onClick = { /* TODO Fase 6: asistente */ },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 100.dp)
        )

        GlassBar(
            tabs = tabs,
            selectedIndex = selectedTab,
            onSelect = { selectedTab = it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
        )
    }
}

@Composable
private fun MesaDemo() {
    var vista by remember { mutableIntStateOf(0) }
    CircuitCard(title = "Mi primer circuito", icon = Icons.Filled.GridView) {
        InfoRow("Piezas", "0")
        InfoRow("Cables", "0")
        InfoRow("Estado", "Vacío — toca + para empezar")
    }
    CircuitCard(title = "Vista", icon = null) {
        SegmentedPills(
            options = listOf("Mesa", "Protoboard"),
            selectedIndex = vista,
            onSelect = { vista = it }
        )
    }
}

@Composable
private fun CircuitosDemo() {
    CircuitCard(title = "Mis circuitos", icon = Icons.Filled.Folder) {
        InfoRow("LED que parpadea", "Ejemplo")
        InfoRow("Alarma con 555", "Ejemplo")
        InfoRow("Semáforo", "Ejemplo")
    }
}

@Composable
private fun InstrumentosDemo() {
    var enVivo by remember { mutableStateOf(true) }
    var hold by remember { mutableStateOf(false) }
    var modo by remember { mutableIntStateOf(0) }
    CircuitCard(title = "Multímetro", icon = Icons.Filled.Speed) {
        IosSwitchRow("Medición en vivo", "Voltaje y corriente al instante", enVivo, onCheckedChange = { enVivo = it })
        IosSwitchRow("HOLD", "Congela la lectura", hold, onCheckedChange = { hold = it })
    }
    CircuitCard(title = "Modo", icon = null) {
        SegmentedPills(
            options = listOf("DC", "AC"),
            selectedIndex = modo,
            onSelect = { modo = it }
        )
    }
}

@Composable
private fun AprenderDemo() {
    CircuitCard(title = "Aprender", icon = Icons.Filled.School) {
        InfoRow("Qué es un circuito", "Lección 1")
        InfoRow("La ley de Ohm", "Lección 2")
    }
}

@Composable
private fun AjustesDemo() {
    var sonidos by remember { mutableStateOf(true) }
    var vibracion by remember { mutableStateOf(true) }
    var cuadricula by remember { mutableStateOf(false) }
    CircuitCard(title = "Ajustes", icon = Icons.Filled.Settings) {
        IosSwitchRow("Sonidos", "Clics suaves al conectar", sonidos, onCheckedChange = { sonidos = it })
        IosSwitchRow("Vibración al conectar", "Pequeña vibración al unir pines", vibracion, onCheckedChange = { vibracion = it })
        IosSwitchRow("Mostrar cuadrícula", "Puntos guía para alinear piezas", cuadricula, onCheckedChange = { cuadricula = it })
    }
}
