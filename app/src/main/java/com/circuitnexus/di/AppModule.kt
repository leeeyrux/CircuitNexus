package com.circuitnexus.di

import com.circuitnexus.core.data.di.dataModule
import com.circuitnexus.feature.home.di.homeModule
import com.circuitnexus.feature.settings.di.settingsModule
import org.koin.dsl.module

// Módulo raíz de Koin: junta los módulos de cada capa.
// Fase 1: datos (Room + DataStore + repositorio), Home y Ajustes.
val appModule = module {
    includes(dataModule, homeModule, settingsModule)
}
