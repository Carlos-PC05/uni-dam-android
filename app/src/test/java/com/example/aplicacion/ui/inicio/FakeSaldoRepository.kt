package com.example.aplicacion.ui.inicio

import com.example.aplicacion.data.repository.ErrorRemoto
import com.example.aplicacion.data.repository.SaldoRepository
import com.example.aplicacion.model.SaldoInicial
import kotlinx.coroutines.CompletableDeferred

// Repositorio en memoria para probar el ViewModel sin Firebase
class FakeSaldoRepository : SaldoRepository {

    var guardado: SaldoInicial? = null
    var errorCarga: ErrorRemoto? = null
    var errorGuardado: ErrorRemoto? = null

    // Si no es null, el guardado espera hasta que se complete
    var esperaServidor: CompletableDeferred<Unit>? = null

    var llamadasCarga = 0
    var llamadasGuardado = 0

    override suspend fun cargar(uid: String): SaldoInicial? {
        llamadasCarga++
        val fallo = errorCarga
        if (fallo != null) {
            throw fallo
        }
        return guardado
    }

    override suspend fun crear(uid: String, saldo: SaldoInicial): SaldoInicial {
        llamadasGuardado++
        val espera = esperaServidor
        if (espera != null) {
            espera.await()
        }
        val fallo = errorGuardado
        if (fallo != null) {
            throw fallo
        }
        val existente = guardado
        if (existente != null) {
            return existente
        }
        guardado = saldo
        return saldo
    }
}
