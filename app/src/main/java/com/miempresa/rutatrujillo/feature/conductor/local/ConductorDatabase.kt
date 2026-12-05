package com.miempresa.rutatrujillo.feature.conductor.local

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ConductorDatabase private constructor(context: Context) :
    SQLiteOpenHelper(context.applicationContext, "conductor_database", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS posiciones_pendientes (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                turnoId INTEGER NOT NULL,
                lat REAL NOT NULL,
                lng REAL NOT NULL,
                velocidadKmh REAL,
                rumboGrados INTEGER,
                precisionM REAL,
                registradoEn TEXT NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS posiciones_pendientes")
        onCreate(db)
    }

    private val daoImpl = object : PosicionesDao {
        override suspend fun insertar(posicion: PosicionPendiente): Long = withContext(Dispatchers.IO) {
            val values = ContentValues().apply {
                put("turnoId", posicion.turnoId)
                put("lat", posicion.lat)
                put("lng", posicion.lng)
                if (posicion.velocidadKmh != null) put("velocidadKmh", posicion.velocidadKmh) else putNull("velocidadKmh")
                if (posicion.rumboGrados != null) put("rumboGrados", posicion.rumboGrados) else putNull("rumboGrados")
                if (posicion.precisionM != null) put("precisionM", posicion.precisionM) else putNull("precisionM")
                put("registradoEn", posicion.registradoEn)
            }
            writableDatabase.insertWithOnConflict(
                "posiciones_pendientes",
                null,
                values,
                SQLiteDatabase.CONFLICT_REPLACE
            )
        }

        override suspend fun getPendientesPorTurno(turnoId: Int): List<PosicionPendiente> = withContext(Dispatchers.IO) {
            val result = mutableListOf<PosicionPendiente>()
            readableDatabase.rawQuery(
                "SELECT id, turnoId, lat, lng, velocidadKmh, rumboGrados, precisionM, registradoEn FROM posiciones_pendientes WHERE turnoId = ? ORDER BY id ASC LIMIT 50",
                arrayOf(turnoId.toString())
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    result.add(
                        PosicionPendiente(
                            id = cursor.getLong(0),
                            turnoId = cursor.getInt(1),
                            lat = cursor.getDouble(2),
                            lng = cursor.getDouble(3),
                            velocidadKmh = if (cursor.isNull(4)) null else cursor.getFloat(4),
                            rumboGrados = if (cursor.isNull(5)) null else cursor.getInt(5),
                            precisionM = if (cursor.isNull(6)) null else cursor.getFloat(6),
                            registradoEn = cursor.getString(7) ?: ""
                        )
                    )
                }
            }
            result
        }

        override suspend fun borrarPorIds(ids: List<Long>) = withContext(Dispatchers.IO) {
            if (ids.isEmpty()) return@withContext
            val placeholders = ids.joinToString(",") { "?" }
            val args = ids.map { it.toString() }.toTypedArray()
            writableDatabase.delete("posiciones_pendientes", "id IN ($placeholders)", args)
            Unit
        }

        override suspend fun getCantidadPendientes(turnoId: Int): Int = withContext(Dispatchers.IO) {
            readableDatabase.rawQuery(
                "SELECT COUNT(*) FROM posiciones_pendientes WHERE turnoId = ?",
                arrayOf(turnoId.toString())
            ).use { cursor ->
                if (cursor.moveToFirst()) cursor.getInt(0) else 0
            }
        }

        override suspend fun borrarPorTurno(turnoId: Int) = withContext(Dispatchers.IO) {
            writableDatabase.delete("posiciones_pendientes", "turnoId = ?", arrayOf(turnoId.toString()))
            Unit
        }
    }

    fun posicionesDao(): PosicionesDao = daoImpl

    companion object {
        @Volatile
        private var INSTANCE: ConductorDatabase? = null

        fun getInstance(context: Context): ConductorDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = ConductorDatabase(context)
                INSTANCE = instance
                instance
            }
        }
    }
}
