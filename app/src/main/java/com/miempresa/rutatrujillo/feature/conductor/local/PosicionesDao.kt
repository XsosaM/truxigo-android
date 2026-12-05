package com.miempresa.rutatrujillo.feature.conductor.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface PosicionesDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertar(posicion: PosicionPendiente): Long

    @Query("SELECT * FROM posiciones_pendientes WHERE turnoId = :turnoId ORDER BY id ASC LIMIT 50")
    suspend fun getPendientesPorTurno(turnoId: Int): List<PosicionPendiente>

    @Query("DELETE FROM posiciones_pendientes WHERE id IN (:ids)")
    suspend fun borrarPorIds(ids: List<Long>)

    @Query("SELECT COUNT(*) FROM posiciones_pendientes WHERE turnoId = :turnoId")
    suspend fun getCantidadPendientes(turnoId: Int): Int

    @Query("DELETE FROM posiciones_pendientes WHERE turnoId = :turnoId")
    suspend fun borrarPorTurno(turnoId: Int)
}
