package com.example.aplicacion.data.repository

import com.example.aplicacion.domain.efectivo.Movimiento
import com.example.aplicacion.domain.efectivo.SaldoInicial

/** Saldo, movimientos y suma de ajustes de una misma versión del efectivo: juntos siempre cuadran. */
data class EfectivoConfirmado(
    val saldo: SaldoInicial,
    val movimientos: List<Movimiento>,
    val ajustes: Long
)

interface EfectivoRepository {

    // Suma de todos los ajustes guardados, en céntimos; 0 si nunca se ha ajustado
    suspend fun cargarAjustes(uid: String): Long

    /**
     * Guarda como ajuste la diferencia entre [real] y el efectivo calculado justo antes de guardar.
     * Devuelve los datos con los que se confirmó, para que la pantalla muestre exactamente [real].
     * Reintentar con el mismo [idIntento] no lo aplica dos veces.
     */
    suspend fun ajustar(uid: String, real: Long, idIntento: String): EfectivoConfirmado
}
