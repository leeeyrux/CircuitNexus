package com.circuitnexus.feature.instruments.di

import com.circuitnexus.feature.instruments.InstrumentsViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val instrumentsModule = module {
    viewModel { InstrumentsViewModel(get()) }
}
