package com.circuitnexus.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.circuitnexus.core.data.db.CircuitEntity
import com.circuitnexus.core.data.db.CircuitRepository
import com.circuitnexus.core.data.model.CircuitModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

// "Mis Circuitos": la lista, la búsqueda y las acciones de cada circuito.
class HomeViewModel(private val repository: CircuitRepository) : ViewModel() {

    private val _busqueda = MutableStateFlow("")
    val busqueda: StateFlow<String> = _busqueda.asStateFlow()

    // La lista reacciona a la búsqueda: sin texto muestra todo, con texto
    // busca por nombre. keys + contentType en la LazyColumn (ver HomeScreen).
    val circuitos: StateFlow<List<CircuitEntity>> = _busqueda
        .flatMapLatest { texto ->
            if (texto.isBlank()) repository.circuitos else repository.buscar(texto)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            repository.sembrarEjemplosSiVacio()
        }
    }

    fun onBusquedaCambiada(texto: String) {
        _busqueda.value = texto
    }

    fun observar(id: Long): Flow<CircuitEntity?> = repository.observar(id)

    fun crearCircuito() {
        viewModelScope.launch {
            val total = repository.contar()
            repository.crear(nombre = "Mi circuito ${total + 1}")
        }
    }

    fun duplicar(circuito: CircuitEntity) {
        viewModelScope.launch {
            repository.duplicar(circuito)
        }
    }

    fun borrar(circuito: CircuitEntity) {
        viewModelScope.launch {
            repository.borrar(circuito)
        }
    }

    fun cambiarFavorito(circuito: CircuitEntity) {
        viewModelScope.launch {
            repository.cambiarFavorito(circuito)
        }
    }

    // Copia de un ejemplo de la galería a "Mis Circuitos".
    fun usarEjemplo(modelo: CircuitModel) {
        viewModelScope.launch {
            repository.crearDesdeModelo(modelo)
        }
    }

    // El código CN1: de un circuito (puro, sin base de datos).
    fun codigoDe(circuito: CircuitEntity): String =
        repository.codigoParaCompartir(circuito)
}
