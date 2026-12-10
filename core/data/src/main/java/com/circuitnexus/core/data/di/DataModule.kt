package com.circuitnexus.core.data.di

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import com.circuitnexus.core.data.db.CircuitDatabase
import com.circuitnexus.core.data.db.CircuitRepository
import com.circuitnexus.core.data.settings.SettingsRepository
import com.circuitnexus.core.data.settings.ajustesDataStore
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

// Módulo de datos: base de datos, ajustes y repositorio.
// Room 3.0.3 exige un driver SQLite explícito (AndroidSQLiteDriver).
val dataModule = module {
    single {
        Room.databaseBuilder<CircuitDatabase>(
            androidContext(),
            "circuit-nexus.db"
        )
            .setDriver(AndroidSQLiteDriver())
            .build()
    }
    single { get<CircuitDatabase>().circuitDao() }
    single { CircuitRepository(get()) }
    single<DataStore<Preferences>> { androidContext().ajustesDataStore }
    single { SettingsRepository(get()) }
}
