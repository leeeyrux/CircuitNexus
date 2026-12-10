package com.circuitnexus

import android.app.Application
import com.circuitnexus.di.appModule
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin

class CircuitNexusApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidLogger()
            androidContext(this@CircuitNexusApplication)
            modules(appModule)
        }
    }
}
