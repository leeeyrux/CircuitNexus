package com.circuitnexus.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.circuitnexus.core.data.settings.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

// Ajustes: los 3 interruptores, guardados de verdad en DataStore.
// Al cerrar y abrir la app, siguen como los dejaste.
class SettingsViewModel(private val repository: SettingsRepository) : ViewModel() {

    val sonidos: StateFlow<Boolean> = repository.sonidos
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val vibracion: StateFlow<Boolean> = repository.vibracion
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val cuadricula: StateFlow<Boolean> = repository.cuadricula
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun setSonidos(valor: Boolean) {
        viewModelScope.launch { repository.setSonidos(valor) }
    }

    fun setVibracion(valor: Boolean) {
        viewModelScope.launch { repository.setVibracion(valor) }
    }

    fun setCuadricula(valor: Boolean) {
        viewModelScope.launch { repository.setCuadricula(valor) }
    }
}
