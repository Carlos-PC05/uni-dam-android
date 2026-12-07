package com.example.aplicacion.domain.efectivo

import java.math.BigInteger

// AJUSTES DE EFECTIVO
// Se guarda la suma de todos los ajustes: cuentan en el efectivo, nunca en ingresos ni gastos.

/**
 * Suma de ajustes tras indicar el efectivo [real]: la anterior más la diferencia entre el real y el
 * [calculado] justo antes de guardar. Devuelve null si el total no cabe en un Long (lo que guarda Firestore).
 *
 * Ejemplo: sin ajustes previos, calculado 900 € y real 850 € → −50 €.
 */
fun totalAjustesTras(real: Long, calculado: BigInteger, ajustesPrevios: Long): Long? {
    val total = ajustesPrevios.toBigInteger() + real.toBigInteger() - calculado
    return if (total.bitLength() < Long.SIZE_BITS) total.toLong() else null
}
