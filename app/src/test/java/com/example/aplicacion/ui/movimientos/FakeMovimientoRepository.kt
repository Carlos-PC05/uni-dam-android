package com.example.aplicacion.ui.movimientos

import com.example.aplicacion.data.repository.ErrorRemoto
import com.example.aplicacion.data.repository.MovimientoRepository
import com.example.aplicacion.domain.ORDEN_MOVIMIENTOS
import com.example.aplicacion.model.Movimiento
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

// Repositorio en memoria para probar ViewModels de Movimientos e Inicio sin Firebase
class FakeMovimientoRepository : MovimientoRepository {

    private val _cambios = MutableSharedFlow<String>(extraBufferCapacity = 1)
    override val cambios: SharedFlow<String> = _cambios.asSharedFlow()

    val guardados = mutableMapOf<String, MutableList<Movimiento>>()
    var errorCarga: ErrorRemoto? = null
    var errorGuardado: ErrorRemoto? = null

    // Si no es null, el guardado espera hasta que se complete
    var esperaServidor: CompletableDeferred<Unit>? = null

    var llamadasCarga = 0
    var llamadasGuardado = 0

    override suspend fun listar(uid: String): List<Movimiento> {
        llamadasCarga++
        val fallo = errorCarga
        if (fallo != null) {
            throw fallo
        }
        return guardados[uid].orEmpty().sortedWith(ORDEN_MOVIMIENTOS)
    }

    override suspend fun crear(uid: String, movimiento: Movimiento): Movimiento {
        llamadasGuardado++
        val espera = esperaServidor
        if (espera != null) {
            espera.await()
        }
        val fallo = errorGuardado
        if (fallo != null) {
            throw fallo
        }
        val lista = guardados.getOrPut(uid) { mutableListOf() }
        val existente = lista.firstOrNull { it.id == movimiento.id }
        val confirmado = if (existente != null) {
            existente
        } else {
            lista.add(movimiento)
            movimiento
        }
        _cambios.tryEmit(uid)
        return confirmado
    }

    fun agregarDirecto(uid: String, movimiento: Movimiento, notificar: Boolean = false) {
        guardados.getOrPut(uid) { mutableListOf() }.add(movimiento)
        if (notificar) {
            _cambios.tryEmit(uid)
        }
    }
}
