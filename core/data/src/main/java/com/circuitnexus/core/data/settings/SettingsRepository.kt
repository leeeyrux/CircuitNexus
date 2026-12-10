package com.circuitnexus.core.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

// Los ajustes viven en DataStore (archivo "ajustes").
// Si el archivo se corrompe, se vuelve a los valores de siempre.
val Context.ajustesDataStore: DataStore<Preferences> by preferencesDataStore(name = "ajustes")

class SettingsRepository(private val dataStore: DataStore<Preferences>) {

    val sonidos: Flow<Boolean> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { it[KEY_SONIDOS] ?: true }

    val vibracion: Flow<Boolean> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { it[KEY_VIBRACION] ?: true }

    val cuadricula: Flow<Boolean> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { it[KEY_CUADRICULA] ?: false }

    suspend fun setSonidos(valor: Boolean) {
        dataStore.edit { it[KEY_SONIDOS] = valor }
    }

    suspend fun setVibracion(valor: Boolean) {
        dataStore.edit { it[KEY_VIBRACION] = valor }
    }

    suspend fun setCuadricula(valor: Boolean) {
        dataStore.edit { it[KEY_CUADRICULA] = valor }
    }

    private companion object {
        val KEY_SONIDOS = booleanPreferencesKey("sonidos")
        val KEY_VIBRACION = booleanPreferencesKey("vibracion")
        val KEY_CUADRICULA = booleanPreferencesKey("cuadricula")
    }
}
