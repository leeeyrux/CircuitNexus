package com.circuitnexus.core.data.db

import androidx.room3.Database
import androidx.room3.RoomDatabase

// Base de datos local (Room 3.0.3). Una sola tabla por ahora: circuitos.
// exportSchema = false: no se guardan los esquemas JSON en el proyecto.
@Database(entities = [CircuitEntity::class], version = 1, exportSchema = false)
abstract class CircuitDatabase : RoomDatabase() {
    abstract fun circuitDao(): CircuitDao
}
