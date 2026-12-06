package com.example.aplicacion.ui.inicio

import com.example.aplicacion.data.repository.ErrorRemoto
import com.example.aplicacion.data.repository.SaldoRepository
import com.example.aplicacion.model.SaldoInicial
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

// Repositorio en memoria para probar ViewModels sin Firebase
class FakeSaldoRepository : SaldoRepository {

    private val _cambios = MutableSharedFlow<String>(extraBufferCapacity = 1)
    override val cambios: SharedFlow<String> = _cambios.asSharedFlow()

    val guardados = mutableMapOf<String, SaldoInicial>()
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
        return guardados[uid]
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
        val existente = guardados[uid]
        val confirmado = if (existente != null) {
            existente
        } else {
            guardados[uid] = saldo
            saldo
        }
        _cambios.tryEmit(uid)
        return confirmado
    }
}
