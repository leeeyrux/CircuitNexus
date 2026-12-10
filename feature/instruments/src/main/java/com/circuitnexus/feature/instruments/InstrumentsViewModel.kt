package com.circuitnexus.feature.instruments

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.circuitnexus.core.data.db.CircuitEntity
import com.circuitnexus.core.data.db.CircuitRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

// Instrumentos (Fase 4): la lista de circuitos para abrirlos con el
// multímetro o el osciloscopio. Sin circuitos no hay nada que medir.
// La lista viene ordenada por último modificado: el primero es el
// último circuito tocado.
class InstrumentsViewModel(
    repository: CircuitRepository
) : ViewModel() {
    val circuitos: StateFlow<List<CircuitEntity>> = repository.circuitos
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
}
