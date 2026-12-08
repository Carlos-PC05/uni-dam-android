package com.example.aplicacion.data.repository

import com.example.aplicacion.domain.efectivo.Movimiento
import com.example.aplicacion.domain.efectivo.SaldoInicial

/** Totales guardados del efectivo, en céntimos: no salen de los movimientos ni del saldo. */
data class TotalesEfectivo(val ajustes: Long = 0, val descuentos: Long = 0)

/** Saldo, movimientos y totales de una misma versión del efectivo: juntos siempre cuadran. */
data class EfectivoConfirmado(
    val saldo: SaldoInicial,
    val movimientos: List<Movimiento>,
    val ajustes: Long,
    val descuentos: Long = 0
)

interface EfectivoRepository {

    // Suma de ajustes y de compras descontadas; ceros si nunca se han guardado
    suspend fun cargarTotales(uid: String): TotalesEfectivo

    /**
     * Guarda como ajuste la diferencia entre [real] y el efectivo calculado justo antes de guardar.
     * Devuelve los datos con los que se confirmó, para que la pantalla muestre exactamente [real].
     * Reintentar con el mismo [idIntento] no lo aplica dos veces.
     */
    suspend fun ajustar(uid: String, real: Long, idIntento: String): EfectivoConfirmado
}
