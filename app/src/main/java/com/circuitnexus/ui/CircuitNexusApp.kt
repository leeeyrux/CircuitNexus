package com.circuitnexus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.circuitnexus.core.strings.R as StringsR
import com.circuitnexus.core.ui.components.GlassBar
import com.circuitnexus.core.ui.components.GlassTab
import com.circuitnexus.core.ui.components.SparkleButton
import com.circuitnexus.core.ui.theme.CircuitColors
import com.circuitnexus.feature.home.CircuitDetailScreen
import com.circuitnexus.feature.home.ExamplesScreen
import com.circuitnexus.feature.home.HomeScreen
import com.circuitnexus.feature.workbench.WorkbenchScreen
import com.circuitnexus.feature.instruments.InstrumentsScreen
import com.circuitnexus.feature.learn.LearnDemoScreen
import com.circuitnexus.feature.settings.SettingsScreen
import kotlinx.serialization.Serializable

// Rutas con tipos (Navigation Compose 2.10.2).
@Serializable
object RutaMesa

@Serializable
data class RutaMesaTrabajo(
    val circuitoId: Long,
    val sonda: Boolean = false,
    val osciloscopio: Boolean = false
)

@Serializable
data class RutaDetalle(val circuitoId: Long)

@Serializable
object RutaEjemplos

@Serializable
object RutaInstrumentos

@Serializable
object RutaAprender

@Serializable
object RutaAjustes

// Mapa de pestañas:
// Mesa = Mis Circuitos (el Home real, Fase 1).
// Circuitos = galería de ejemplos (tocar uno lo copia a Mis Circuitos).
// Instrumentos = multímetro y osciloscopio (Fase 4).
// Aprender = tarjeta de demostración (contenido real en Fase 5).
// Ajustes = los 3 interruptores, guardados en DataStore.
@Composable
fun CircuitNexusApp() {
    val navController = rememberNavController()
    val entradaActual by navController.currentBackStackEntryAsState()
    val destino = entradaActual?.destination

    val indiceSeleccionado = when {
        destino?.hasRoute(RutaMesa::class) == true ||
            destino?.hasRoute(RutaMesaTrabajo::class) == true ||
            destino?.hasRoute(RutaDetalle::class) == true -> 0
        destino?.hasRoute(RutaEjemplos::class) == true -> 1
        destino?.hasRoute(RutaInstrumentos::class) == true -> 2
        destino?.hasRoute(RutaAprender::class) == true -> 3
        destino?.hasRoute(RutaAjustes::class) == true -> 4
        else -> 0
    }

    // En la mesa de trabajo no hay barra de pestañas ni botón de
    // chispa: es a pantalla completa y la paleta ocupa abajo.
    val enMesaTrabajo = destino?.hasRoute(RutaMesaTrabajo::class) == true

    val tabs = listOf(
        GlassTab(stringResource(StringsR.string.tab_mesa), Icons.Filled.GridView),
        GlassTab(stringResource(StringsR.string.tab_circuitos), Icons.Filled.Folder),
        GlassTab(stringResource(StringsR.string.tab_instrumentos), Icons.Filled.Speed),
        GlassTab(stringResource(StringsR.string.tab_aprender), Icons.Filled.School),
        GlassTab(stringResource(StringsR.string.tab_ajustes), Icons.Filled.Settings)
    )

    fun irA(ruta: Any) {
        navController.navigate(ruta) {
            popUpTo(navController.graph.startDestinationId) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CircuitColors.Background)
    ) {
        NavHost(
            navController = navController,
            startDestination = RutaMesa,
            // Baja TODO el contenido debajo de la barra de estado del sistema
            // (en Android 15+ la app dibuja de borde a borde y el título quedaba
            // tapado por la barra, como vio Urieel en todas las secciones).
            // Las pantallas conservan su padding(top = 20.dp) como aire extra.
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            composable<RutaMesa> {
                HomeScreen(
                    onAbrirMesa = { id ->
                        navController.navigate(RutaMesaTrabajo(id))
                    }
                )
            }
            composable<RutaMesaTrabajo> { entrada ->
                val ruta = entrada.toRoute<RutaMesaTrabajo>()
                WorkbenchScreen(
                    circuitoId = ruta.circuitoId,
                    onVolver = { navController.navigateUp() },
                    onIrADetalle = {
                        navController.navigate(RutaDetalle(ruta.circuitoId))
                    },
                    onIrAMesa = {
                        navController.popBackStack(RutaMesa, inclusive = false)
                    },
                    sondaInicial = ruta.sonda,
                    osciloscopioInicial = ruta.osciloscopio
                )
            }
            composable<RutaDetalle> { entrada ->
                val ruta = entrada.toRoute<RutaDetalle>()
                CircuitDetailScreen(
                    circuitoId = ruta.circuitoId,
                    onVolver = { navController.navigateUp() },
                    // El detalle solo se abre desde la mesa: volver es
                    // regresar a la mesa que quedó debajo.
                    onAbrirMesa = { navController.navigateUp() }
                )
            }
            composable<RutaEjemplos> {
                ExamplesScreen(
                    onAbrirMesa = { id ->
                        navController.navigate(RutaMesaTrabajo(id))
                    }
                )
            }
            composable<RutaInstrumentos> {
                InstrumentsScreen(
                    onAbrirMesa = { id, sonda, osciloscopio ->
                        navController.navigate(
                            RutaMesaTrabajo(id, sonda, osciloscopio)
                        )
                    }
                )
            }
            composable<RutaAprender> {
                LearnDemoScreen()
            }
            composable<RutaAjustes> {
                SettingsScreen()
            }
        }

        if (!enMesaTrabajo) {
            SparkleButton(
                onClick = { /* TODO Fase 6: asistente */ },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = 100.dp)
            )

            GlassBar(
                tabs = tabs,
                selectedIndex = indiceSeleccionado,
                onSelect = { indice ->
                    when (indice) {
                        0 -> irA(RutaMesa)
                        1 -> irA(RutaEjemplos)
                        2 -> irA(RutaInstrumentos)
                        3 -> irA(RutaAprender)
                        4 -> irA(RutaAjustes)
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp)
            )
        }
    }
}
