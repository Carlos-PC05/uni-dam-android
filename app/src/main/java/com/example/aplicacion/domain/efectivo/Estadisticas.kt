package com.example.aplicacion.domain.efectivo

import java.math.BigInteger
import java.time.LocalDate
import java.time.YearMonth

const val MESES_SERIE_ESTADISTICAS = 12

/** Gasto acumulado de una categoría en el mes seleccionado. */
data class GastoPorCategoria(
    val categoria: CategoriaMovimiento,
    val centimos: BigInteger
)

/** Ingresos y gastos cotidianos de un mes de la serie histórica. */
data class MesEstadisticas(
    val mes: YearMonth,
    val ingresos: BigInteger,
    val gastos: BigInteger
) {
    val flujo: BigInteger get() = ingresos - gastos
}

data class ResumenEstadisticas(
    val mes: YearMonth,
    val gastosPorCategoria: List<GastoPorCategoria>,
    val totalGastos: BigInteger,
    val serieMensual: List<MesEstadisticas>
)

/**
 * Gastos por categoría del [mes] elegido y serie de los doce meses naturales que
 * terminan en el mes de [hoy]. Los ingresos no son gasto.
 *
 * El desglose por categorías suma todos los movimientos del mes elegido, igual
 * que `resumirEfectivo`, para que ambos totales coincidan aunque haya un registro
 * fechado después de [hoy] (por ejemplo, por un cambio de zona horaria). La serie
 * sí descarta las fechas posteriores a [hoy] porque el mes actual está en curso.
 *
 * Solo se usan movimientos cotidianos: inversiones, ajustes de efectivo y deuda
 * se gestionan aparte y no forman parte de este histórico.
 */
fun calcularEstadisticas(
    movimientos: List<Movimiento>,
    mes: YearMonth,
    hoy: LocalDate
): ResumenEstadisticas {
    val mesActual = YearMonth.from(hoy)
    val primerMesSerie = mesActual.minusMonths((MESES_SERIE_ESTADISTICAS - 1).toLong())

    val gastosCategoria = CategoriaMovimiento.entries
        .filterNot { it.esIngreso }
        .associateWith { BigInteger.ZERO }
        .toMutableMap()
    val ingresosSerie = mutableMapOf<YearMonth, BigInteger>()
    val gastosSerie = mutableMapOf<YearMonth, BigInteger>()
    var totalGastos = BigInteger.ZERO

    for (movimiento in movimientos) {
        val importe = movimiento.centimos.toBigInteger()
        val mesMovimiento = YearMonth.from(movimiento.fecha)
        val esIngreso = movimiento.categoria.esIngreso

        if (mesMovimiento == mes && !esIngreso) {
            totalGastos += importe
            gastosCategoria[movimiento.categoria] =
                gastosCategoria.getValue(movimiento.categoria) + importe
        }
        if (!movimiento.fecha.isAfter(hoy) &&
            mesMovimiento >= primerMesSerie &&
            mesMovimiento <= mesActual
        ) {
            val acumulado = if (esIngreso) ingresosSerie else gastosSerie
            acumulado[mesMovimiento] = (acumulado[mesMovimiento] ?: BigInteger.ZERO) + importe
        }
    }

    val gastosPorCategoria = gastosCategoria
        .filterValues { it.signum() > 0 }
        .map { GastoPorCategoria(it.key, it.value) }
        .sortedWith(compareByDescending<GastoPorCategoria> { it.centimos }.thenBy { it.categoria.ordinal })

    val serieMensual = (MESES_SERIE_ESTADISTICAS - 1 downTo 0).map { mesesAtras ->
        val mesSerie = mesActual.minusMonths(mesesAtras.toLong())
        MesEstadisticas(
            mes = mesSerie,
            ingresos = ingresosSerie[mesSerie] ?: BigInteger.ZERO,
            gastos = gastosSerie[mesSerie] ?: BigInteger.ZERO
        )
    }

    return ResumenEstadisticas(mes, gastosPorCategoria, totalGastos, serieMensual)
}
