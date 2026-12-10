package com.circuitnexus.core.data.db

import androidx.room3.Dao
import androidx.room3.Delete
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CircuitDao {
    @Query("SELECT * FROM circuitos ORDER BY modificadoEn DESC")
    fun getAll(): Flow<List<CircuitEntity>>

    @Query("SELECT * FROM circuitos WHERE favorito = 1 ORDER BY modificadoEn DESC")
    fun getFavoritos(): Flow<List<CircuitEntity>>

    @Query(
        "SELECT * FROM circuitos " +
            "WHERE nombre LIKE '%' || :texto || '%' " +
            "ORDER BY modificadoEn DESC"
    )
    fun search(texto: String): Flow<List<CircuitEntity>>

    @Query("SELECT * FROM circuitos WHERE id = :id")
    suspend fun getById(id: Long): CircuitEntity?

    @Query("SELECT * FROM circuitos WHERE id = :id")
    fun getByIdFlow(id: Long): Flow<CircuitEntity?>

    @Query("SELECT COUNT(*) FROM circuitos")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(circuit: CircuitEntity): Long

    @Update
    suspend fun update(circuit: CircuitEntity)

    @Delete
    suspend fun delete(circuit: CircuitEntity)
}
