package com.example.aplicacion.ui.inicio

import com.example.aplicacion.data.repository.EfectivoRepository
import com.example.aplicacion.data.repository.ErrorRemoto
import kotlinx.coroutines.CompletableDeferred

// Efectivo en memoria: el calculado se fija desde el test para simular saldo y movimientos
class FakeEfectivoRepository : EfectivoRepository {

    var ajustes = 0L
    // Efectivo calculado sin ajustes (saldo inicial + movimientos), en céntimos
    var calculadoSinAjustes = 0L
    var errorAjuste: ErrorRemoto? = null
    var esperaServidor: CompletableDeferred<Unit>? = null
    // Si es true, el ajuste se guarda pero la respuesta no llega (como una pérdida de red)
    var perderRespuesta = false

    val intentos = mutableListOf<String>()
    private val aplicados = mutableSetOf<String>()

    override suspend fun cargarAjustes(uid: String): Long = ajustes

    override suspend fun ajustar(uid: String, real: Long, idIntento: String): Long {
        intentos += idIntento
        esperaServidor?.await()
        errorAjuste?.let { throw it }
        if (aplicados.add(idIntento)) {
            ajustes += real - (calculadoSinAjustes + ajustes)
        }
        if (perderRespuesta) throw ErrorRemoto("Sin conexión")
        return ajustes
    }
}
