package com.circuitnexus.core.data.db

import androidx.room3.Entity
import androidx.room3.PrimaryKey

// Un circuito guardado. `datosJson` es el modelo (CircuitModel) en JSON;
// el código CN1: para compartir se genera a partir de ese modelo.
@Entity(tableName = "circuitos")
data class CircuitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nombre: String,
    val creadoEn: Long,
    val modificadoEn: Long,
    val favorito: Boolean = false,
    val datosJson: String
)
