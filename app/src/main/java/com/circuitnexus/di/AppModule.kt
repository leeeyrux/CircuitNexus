package com.circuitnexus.di

import com.circuitnexus.core.data.di.dataModule
import com.circuitnexus.feature.home.di.homeModule
import com.circuitnexus.feature.instruments.di.instrumentsModule
import com.circuitnexus.feature.settings.di.settingsModule
import com.circuitnexus.feature.workbench.di.workbenchModule
import org.koin.dsl.module

// Módulo raíz de Koin: junta los módulos de cada capa.
// Fase 1: datos (Room + DataStore + repositorio), Home y Ajustes.
// Fase 2: la mesa de trabajo.
// Fase 4: Instrumentos (multímetro y osciloscopio).
val appModule = module {
    includes(dataModule, homeModule, settingsModule, workbenchModule, instrumentsModule)
}
