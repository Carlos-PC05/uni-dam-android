package com.example.aplicacion.domain

import com.example.aplicacion.model.Movimiento
import com.example.aplicacion.model.ResumenMensual
import com.example.aplicacion.model.SaldoInicial
import java.time.YearMonth

/** Orden estándar de movimientos: fecha más reciente primero y, en empate, creación más reciente. */
val ORDEN_MOVIMIENTOS: Comparator<Movimiento> = compareByDescending<Movimiento> { it.fecha }
    .thenByDescending { it.creadoEn }
    .thenBy { it.id }

/** Calcula el efectivo actual sumando ingresos y restando gastos al saldo inicial. */
fun calcularEfectivo(saldoInicial: SaldoInicial, movimientos: List<Movimiento>): Long {
    val variacion = movimientos.sumOf { movimiento ->
        if (movimiento.categoria.esIngreso) movimiento.centimos else -movimiento.centimos
    }
    return saldoInicial.centimos + variacion
}

/** Calcula ingresos, gastos y flujo de caja cotidiano de [mes]; devuelve ceros si no hay datos. */
fun calcularResumenMensual(mes: YearMonth, movimientos: List<Movimiento>): ResumenMensual {
    var ingresos = 0L
    var gastos = 0L
    for (movimiento in movimientos) {
        if (YearMonth.from(movimiento.fecha) == mes) {
            if (movimiento.categoria.esIngreso) {
                ingresos += movimiento.centimos
            } else {
                gastos += movimiento.centimos
            }
        }
    }
    return ResumenMensual(
        mes = mes,
        ingresosCentimos = ingresos,
        gastosCentimos = gastos
    )
}

/** Filtra los movimientos pertenecientes a [mes] ordenados de más reciente a más antiguo. */
fun filtrarMovimientosDelMes(mes: YearMonth, movimientos: List<Movimiento>): List<Movimiento> {
    return movimientos
        .filter { YearMonth.from(it.fecha) == mes }
        .sortedWith(ORDEN_MOVIMIENTOS)
}

/** Acota [mes] al intervalo cerrado [[mesMinimo], [mesMaximo]]. */
fun limitarMes(mes: YearMonth, mesMinimo: YearMonth, mesMaximo: YearMonth): YearMonth {
    val minimo = minOf(mesMinimo, mesMaximo)
    return when {
        mes.isBefore(minimo) -> minimo
        mes.isAfter(mesMaximo) -> mesMaximo
        else -> mes
    }
}
