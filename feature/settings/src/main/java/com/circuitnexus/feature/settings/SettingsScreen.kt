package com.circuitnexus.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.circuitnexus.core.ui.components.CircuitCard
import com.circuitnexus.core.ui.components.IosSwitchRow
import com.circuitnexus.core.ui.theme.CircuitColors
import org.koin.compose.viewmodel.koinViewModel

// Ajustes (pestaña Ajustes): los 3 interruptores, guardados en DataStore.
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = koinViewModel()
) {
    val sonidos by viewModel.sonidos.collectAsStateWithLifecycle()
    val vibracion by viewModel.vibracion.collectAsStateWithLifecycle()
    val cuadricula by viewModel.cuadricula.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 20.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Ajustes",
            color = CircuitColors.OnSurface,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )

        CircuitCard(title = "Ajustes") {
            IosSwitchRow(
                "Sonidos",
                "Clics suaves al conectar",
                sonidos,
                onCheckedChange = { viewModel.setSonidos(it) }
            )
            IosSwitchRow(
                "Vibración al conectar",
                "Pequeña vibración al unir pines",
                vibracion,
                onCheckedChange = { viewModel.setVibracion(it) }
            )
            IosSwitchRow(
                "Mostrar cuadrícula",
                "Puntos guía para alinear piezas",
                cuadricula,
                onCheckedChange = { viewModel.setCuadricula(it) }
            )
        }

        CircuitCard(title = "Tus ajustes se guardan solos") {
            Text(
                text = "Lo que cambies aquí se queda guardado en este teléfono, aunque cierres la app.",
                color = CircuitColors.OnSurfaceVariant,
                fontSize = 14.sp
            )
        }
    }
}
