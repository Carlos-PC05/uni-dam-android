package com.example.aplicacion.ui.inicio

import com.example.aplicacion.data.repository.DeudaRepository
import com.example.aplicacion.data.repository.ErrorRemoto
import kotlinx.coroutines.CompletableDeferred

class FakeDeudaRepository : DeudaRepository {
    val guardados = mutableMapOf<String, Long>()
    var errorCarga: ErrorRemoto? = null
    var errorGuardado: ErrorRemoto? = null
    var esperaServidor: CompletableDeferred<Unit>? = null
    var llamadasGuardado = 0
        private set

    override suspend fun cargar(uid: String): Long {
        errorCarga?.let { throw it }
        return guardados[uid] ?: 0L
    }

    override suspend fun guardar(uid: String, centimos: Long): Long {
        llamadasGuardado++
        esperaServidor?.await()
        errorGuardado?.let { throw it }
        guardados[uid] = centimos
        return centimos
    }
}