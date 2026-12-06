package com.example.aplicacion.domain

import com.example.aplicacion.model.CategoriaMovimiento
import com.example.aplicacion.model.Movimiento
import com.example.aplicacion.model.SaldoInicial
import java.math.BigInteger
import java.time.LocalDate
import java.time.YearMonth

const val LIMITE_NOTA_MOVIMIENTO = 500

fun fechaMovimientoValida(fecha: LocalDate, saldo: SaldoInicial, hoy: LocalDate): Boolean {
    return fecha in saldo.fecha..hoy
}

data class ResumenEfectivo(
    val efectivo: BigInteger,
    val ingresos: BigInteger,
    val gastos: BigInteger
) {
    val flujo: BigInteger get() = ingresos - gastos
}

fun resumirEfectivo(saldo: SaldoInicial, movimientos: List<Movimiento>, mes: YearMonth): ResumenEfectivo {
    var efectivo = saldo.centimos.toBigInteger()
    var ingresos = BigInteger.ZERO
    var gastos = BigInteger.ZERO
    for (movimiento in movimientos) {
        val importe = movimiento.centimos.toBigInteger()
        val ingreso = movimiento.categoria == CategoriaMovimiento.INGRESO
        efectivo += if (ingreso) importe else -importe
        if (YearMonth.from(movimiento.fecha) == mes) {
            if (ingreso) ingresos += importe else gastos += importe
        }
    }
    return ResumenEfectivo(efectivo, ingresos, gastos)
}
