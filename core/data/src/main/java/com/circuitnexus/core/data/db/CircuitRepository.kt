package com.circuitnexus.core.data.db

import com.circuitnexus.core.data.codec.CircuitCodec
import com.circuitnexus.core.data.model.CircuitModel
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

// La única puerta de entrada a los circuitos guardados.
// Las pantallas nunca hablan con el DAO directamente.
class CircuitRepository(private val dao: CircuitDao) {

    val circuitos: Flow<List<CircuitEntity>> = dao.getAll()

    fun buscar(texto: String): Flow<List<CircuitEntity>> = dao.search(texto)

    fun observar(id: Long): Flow<CircuitEntity?> = dao.getByIdFlow(id)

    suspend fun obtener(id: Long): CircuitEntity? = dao.getById(id)

    suspend fun contar(): Int = dao.count()

    suspend fun crear(nombre: String, descripcion: String = ""): Long =
        crearDesdeModelo(CircuitModel(nombre = nombre, descripcion = descripcion))

    suspend fun crearDesdeModelo(modelo: CircuitModel): Long {
        val ahora = System.currentTimeMillis()
        return dao.insert(
            CircuitEntity(
                nombre = modelo.nombre,
                creadoEn = ahora,
                modificadoEn = ahora,
                datosJson = Json.encodeToString(modelo)
            )
        )
    }

    // El nombre de la copia lo pone quien llama (ya resuelto en el idioma
    // de la app): el repositorio no pone textos de usuario.
    suspend fun duplicar(circuito: CircuitEntity, nombreCopia: String): Long {
        val modelo = leerModelo(circuito).copy(nombre = nombreCopia)
        val ahora = System.currentTimeMillis()
        return dao.insert(
            CircuitEntity(
                nombre = modelo.nombre,
                creadoEn = ahora,
                modificadoEn = ahora,
                datosJson = Json.encodeToString(modelo)
            )
        )
    }

    suspend fun borrar(circuito: CircuitEntity) {
        dao.delete(circuito)
    }

    // Autoguardado de la mesa (Fase 2): guarda el modelo entero del
    // circuito (piezas y cables) y marca cuándo se modificó.
    suspend fun guardarModelo(id: Long, modelo: CircuitModel) {
        val actual = dao.getById(id) ?: return
        dao.update(
            actual.copy(
                datosJson = Json.encodeToString(modelo),
                modificadoEn = System.currentTimeMillis()
            )
        )
    }

    suspend fun cambiarFavorito(circuito: CircuitEntity) {
        dao.update(
            circuito.copy(
                favorito = !circuito.favorito,
                modificadoEn = System.currentTimeMillis()
            )
        )
    }

    // La primera vez que se abre la app, la mesa no está vacía:
    // aparecen los 3 ejemplos para tocar y aprender. Los modelos ya
    // vienen resueltos en el idioma de la app (los resuelve el ViewModel).
    suspend fun sembrarEjemplosSiVacio(modelos: List<CircuitModel>) {
        if (dao.count() == 0) {
            modelos.forEach { crearDesdeModelo(it) }
        }
    }

    // El código CN1: para compartir este circuito (copiar y pegar).
    fun codigoParaCompartir(circuito: CircuitEntity): String =
        CircuitCodec.encode(leerModelo(circuito))

    fun leerModelo(circuito: CircuitEntity): CircuitModel =
        Json.decodeFromString(circuito.datosJson)
}
