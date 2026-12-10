package com.circuitnexus.feature.home

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.circuitnexus.core.data.codec.EjemploDef
import com.circuitnexus.core.data.codec.EjemplosCircuitos
import com.circuitnexus.core.data.codec.PlantillasCircuito
import com.circuitnexus.core.data.db.CircuitEntity
import com.circuitnexus.core.data.db.CircuitRepository
import com.circuitnexus.core.data.model.CircuitModel
import com.circuitnexus.core.strings.R as StringsR
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

// "Mis Circuitos": la lista, la búsqueda y las acciones de cada circuito.
// Los nombres que se crean aquí (circuito nuevo, copia, ejemplos) se
// resuelven con getString(): ningún texto de usuario vive en el ViewModel.
class HomeViewModel(
    private val repository: CircuitRepository,
    private val context: Context
) : ViewModel() {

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
            // Los ejemplos se siembran con su plantilla: al abrirlos la
            // mesa ya trae las piezas puestas (Fase 2).
            val modelos = EjemplosCircuitos.ejemplos.map {
                val nombre = context.getString(it.nombreRes)
                val descripcion = context.getString(it.descripcionRes)
                PlantillasCircuito.modeloPara(it.id, nombre, descripcion)
                    ?: CircuitModel(nombre = nombre, descripcion = descripcion)
            }
            repository.sembrarEjemplosSiVacio(modelos)
        }
    }

    fun onBusquedaCambiada(texto: String) {
        _busqueda.value = texto
    }

    fun observar(id: Long): Flow<CircuitEntity?> = repository.observar(id)

    // Crea un circuito vacío y devuelve su id: Home lo abre en la mesa.
    fun crearCircuito(onCreado: (Long) -> Unit) {
        viewModelScope.launch {
            val total = repository.contar()
            val id = repository.crear(
                nombre = context.getString(StringsR.string.home_new_circuit_name, total + 1)
            )
            onCreado(id)
        }
    }

    fun duplicar(circuito: CircuitEntity) {
        viewModelScope.launch {
            repository.duplicar(
                circuito,
                context.getString(StringsR.string.home_copy_name_prefix, circuito.nombre)
            )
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

    // Copia de un ejemplo de la galería a "Mis Circuitos", con su
    // plantilla (piezas ya puestas). Devuelve el id para abrirlo en
    // la mesa directamente.
    fun usarEjemplo(ejemplo: EjemploDef, onCreado: (Long) -> Unit) {
        viewModelScope.launch {
            val nombre = context.getString(ejemplo.nombreRes)
            val descripcion = context.getString(ejemplo.descripcionRes)
            val modelo = PlantillasCircuito.modeloPara(ejemplo.id, nombre, descripcion)
                ?: CircuitModel(nombre = nombre, descripcion = descripcion)
            val id = repository.crearDesdeModelo(modelo)
            onCreado(id)
        }
    }

    // El código CN1: de un circuito (puro, sin base de datos).
    fun codigoDe(circuito: CircuitEntity): String =
        repository.codigoParaCompartir(circuito)
}
