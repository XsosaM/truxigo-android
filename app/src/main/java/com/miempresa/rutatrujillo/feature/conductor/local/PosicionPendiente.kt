package com.miempresa.rutatrujillo.feature.conductor.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "posiciones_pendientes")
data class PosicionPendiente(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val turnoId: Int,
    val lat: Double,
    val lng: Double,
    val velocidadKmh: Float?,
    val rumboGrados: Int?,
    val precisionM: Float?,
    val registradoEn: String
)
