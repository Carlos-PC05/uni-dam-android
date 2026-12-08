package com.example.aplicacion.domain.efectivo

import java.math.BigInteger
import java.time.LocalDate
import java.time.YearMonth

const val LIMITE_NOTA_MOVIMIENTO = 500

fun fechaMovimientoValida(fecha: LocalDate, saldo: SaldoInicial, hoy: LocalDate): Boolean {
    return fecha in saldo.fecha..hoy
}

/** Movimientos del mes y, si se indica, de la categoría; los más recientes primero. */
fun filtrarMovimientos(
    movimientos: List<Movimiento>,
    mes: YearMonth,
    categoria: CategoriaMovimiento?
): List<Movimiento> {
    return movimientos
        .filter { YearMonth.from(it.fecha) == mes && (categoria == null || it.categoria == categoria) }
        .sortedByDescending { it.fecha }
}

data class ResumenEfectivo(
    val efectivo: BigInteger,
    val ingresos: BigInteger,
    val gastos: BigInteger
) {
    val flujo: BigInteger get() = ingresos - gastos
}

/**
 * [ajustes] y [descuentos] (compras de inversiones descontadas) solo cambian el efectivo:
 * ingresos, gastos y flujo dependen únicamente de los movimientos.
 */
fun resumirEfectivo(
    saldo: SaldoInicial,
    movimientos: List<Movimiento>,
    mes: YearMonth,
    ajustes: Long = 0,
    descuentos: Long = 0
): ResumenEfectivo {
    var efectivo = saldo.centimos.toBigInteger() + ajustes.toBigInteger() - descuentos.toBigInteger()
    var ingresos = BigInteger.ZERO
    var gastos = BigInteger.ZERO
    for (movimiento in movimientos) {
        val importe = movimiento.centimos.toBigInteger()
        val ingreso = movimiento.categoria.esIngreso
        efectivo += if (ingreso) importe else -importe
        if (YearMonth.from(movimiento.fecha) == mes) {
            if (ingreso) ingresos += importe else gastos += importe
        }
    }
    return ResumenEfectivo(efectivo, ingresos, gastos)
}
