package com.miempresa.rutatrujillo.feature.conductor.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.miempresa.rutatrujillo.feature.conductor.data.PosicionesRepository

class EnviarPendientesWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val turnoId = inputData.getInt("turnoId", -1)
        if (turnoId == -1) return Result.failure()

        return try {
            val repo = PosicionesRepository(applicationContext)
            repo.enviarPendientes(turnoId)
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }
}
