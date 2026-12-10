package com.example.aplicacion.ui.inicio

import com.example.aplicacion.data.repository.EfectivoConfirmado
import com.example.aplicacion.data.repository.EfectivoRepository
import com.example.aplicacion.data.repository.ErrorRemoto
import com.example.aplicacion.data.repository.TotalesEfectivo
import com.example.aplicacion.domain.efectivo.Movimiento
import com.example.aplicacion.domain.efectivo.SaldoInicial
import com.example.aplicacion.domain.efectivo.resumirEfectivo
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.CompletableDeferred

// Efectivo del "servidor" en memoria: saldo, movimientos y ajustes pueden cambiar desde otro dispositivo
class FakeEfectivoRepository : EfectivoRepository {

    var saldo = SaldoInicial(0, LocalDate.of(2026, 1, 1))
    var movimientos = listOf<Movimiento>()
    var ajustes = 0L
    var descuentos = 0L
    var errorAjuste: ErrorRemoto? = null
    var errorTotales: ErrorRemoto? = null
    var esperaServidor: CompletableDeferred<Unit>? = null
    // Si es true, el ajuste se guarda pero la respuesta no llega (como una pérdida de red)
    var perderRespuesta = false

    val intentos = mutableListOf<String>()
    // Como los comprobantes de Firestore: se recuerdan todos los ids aplicados
    private val comprobantes = mutableSetOf<String>()

    // Efectivo que calcula el servidor con sus datos actuales, en céntimos
    val efectivo: Long get() = resumirEfectivo(saldo, movimientos, YearMonth.now(), ajustes, descuentos).efectivo.toLong()

    override suspend fun cargarTotales(uid: String): TotalesEfectivo {
        esperaServidor?.await()
        errorTotales?.let { throw it }
        return TotalesEfectivo(ajustes, descuentos)
    }

    override suspend fun ajustar(uid: String, real: Long, idIntento: String): EfectivoConfirmado {
        intentos += idIntento
        esperaServidor?.await()
        errorAjuste?.let { throw it }
        if (comprobantes.add(idIntento)) {
            ajustes += real - efectivo
        }
        if (perderRespuesta) throw ErrorRemoto("Sin conexión")
        return EfectivoConfirmado(saldo, movimientos, ajustes, descuentos)
    }
}
