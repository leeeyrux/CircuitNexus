package com.circuitnexus.feature.workbench.di

import com.circuitnexus.feature.workbench.WorkbenchViewModel
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val workbenchModule = module {
    viewModel { (circuitoId: Long) ->
        WorkbenchViewModel(circuitoId, get(), get(), androidContext())
    }
}
