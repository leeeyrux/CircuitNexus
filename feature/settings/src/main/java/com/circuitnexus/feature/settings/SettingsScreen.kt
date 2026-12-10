package com.circuitnexus.feature.settings

import android.widget.Toast
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.circuitnexus.core.strings.R as StringsR
import com.circuitnexus.core.ui.components.CircuitCard
import com.circuitnexus.core.ui.components.InfoRow
import com.circuitnexus.core.ui.components.IosSwitchRow
import com.circuitnexus.core.ui.theme.CircuitColors
import org.koin.compose.viewmodel.koinViewModel

// Ajustes (pestaña Ajustes): los 3 interruptores, guardados en DataStore,
// y la fila de idioma. Todos los textos vienen de core:strings.
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = koinViewModel()
) {
    val sonidos by viewModel.sonidos.collectAsStateWithLifecycle()
    val vibracion by viewModel.vibracion.collectAsStateWithLifecycle()
    val cuadricula by viewModel.cuadricula.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // El texto del aviso se lee aquí, en composición (stringResource es
    // consciente de la configuración); dentro del onClick solo se usa
    // el String ya resuelto. Leer el texto con el contexto dentro del
    // Composable es error de lint (LocalContextGetResourceValueCall).
    val textoIdiomaPronto = stringResource(StringsR.string.settings_language_soon)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 20.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = stringResource(StringsR.string.settings_title),
            color = CircuitColors.OnSurface,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )

        CircuitCard(title = stringResource(StringsR.string.settings_title)) {
            IosSwitchRow(
                stringResource(StringsR.string.settings_sounds),
                stringResource(StringsR.string.settings_sounds_subtitle),
                sonidos,
                onCheckedChange = { viewModel.setSonidos(it) }
            )
            IosSwitchRow(
                stringResource(StringsR.string.settings_vibration),
                stringResource(StringsR.string.settings_vibration_subtitle),
                vibracion,
                onCheckedChange = { viewModel.setVibracion(it) }
            )
            IosSwitchRow(
                stringResource(StringsR.string.settings_grid),
                stringResource(StringsR.string.settings_grid_subtitle),
                cuadricula,
                onCheckedChange = { viewModel.setCuadricula(it) }
            )
        }

        CircuitCard(title = stringResource(StringsR.string.settings_saved_title)) {
            Text(
                text = stringResource(StringsR.string.settings_saved_body),
                color = CircuitColors.OnSurfaceVariant,
                fontSize = 14.sp
            )
        }

        // Idioma: el selector vive en Ajustes (decisión 9 dic 2026).
        // Por ahora solo existe el español: al tocar la fila avisa que
        // vendrán más idiomas. Las traducciones (EN/PT/FR) llegan después
        // como values-en/, values-pt/ y values-fr/ en core:strings.
        CircuitCard(title = stringResource(StringsR.string.settings_language)) {
            InfoRow(
                label = stringResource(StringsR.string.settings_language_current_label),
                value = stringResource(StringsR.string.settings_language_current),
                modifier = Modifier.clickable {
                    Toast.makeText(
                        context,
                        textoIdiomaPronto,
                        Toast.LENGTH_SHORT
                    ).show()
                }
            )
        }
    }
}
