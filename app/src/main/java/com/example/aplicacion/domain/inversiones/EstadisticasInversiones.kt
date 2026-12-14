package com.example.aplicacion.domain.inversiones

import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode
import java.time.LocalDate
import java.time.YearMonth

/** Distribución del valor actual de las inversiones por tipo de activo. */
data class ValorPorTipo(
    val tipo: TipoActivo,
    val centimos: BigInteger,
    val porcentaje: BigDecimal
)

/** Valor total de las inversiones al cierre de un mes. */
data class MesValorInversiones(
    val mes: YearMonth,
    val centimos: BigInteger
)

data class ResumenInversiones(
    val totalCentimos: BigInteger,
    val distribucionPorTipo: List<ValorPorTipo>,
    val evolucionMensual: List<MesValorInversiones>
)

/**
 * Distribución actual por tipo: suma la última valoración guardada de cada
 * inversión (si no hay, el importe de compra), igual que el listado y la ficha.
 *
 * No se recorta por el día local: el listado tampoco lo hace y, con otra zona
 * horaria, la distribución podría mostrar un importe distinto al de la ficha.
 * La evolución mensual sí aplica el corte en hoy porque cada mes tiene su cierre.
 *
 * Si el total es cero no se calculan porcentajes: devuelve una lista vacía para
 * que la interfaz muestre un estado sin distribución y nunca divida por cero.
 */
fun calcularDistribucionInversiones(
    inversiones: List<Inversion>
): List<ValorPorTipo> {
    var total = BigInteger.ZERO
    val porTipo = mutableMapOf<TipoActivo, BigInteger>()

    for (inversion in inversiones) {
        val valor = inversion.valorActualCentimos.toBigInteger()
        total += valor
        porTipo[inversion.tipo] = (porTipo[inversion.tipo] ?: BigInteger.ZERO) + valor
    }

    if (total.signum() == 0) return emptyList()

    return porTipo
        .map { (tipo, centimos) ->
            ValorPorTipo(
                tipo = tipo,
                centimos = centimos,
                porcentaje = centimos.toBigDecimal()
                    .multiply(BigDecimal(100))
                    .divide(total.toBigDecimal(), 1, RoundingMode.HALF_UP)
            )
        }
        .sortedWith(compareByDescending<ValorPorTipo> { it.centimos }.thenBy { it.tipo.ordinal })
}

/**
 * Evolución mensual desde el primer mes de compra hasta [hoy]. Cada mes usa la
 * última valoración conocida al cierre; antes de la compra la inversión aporta
 * cero y el mes actual se corta en [hoy].
 */
fun calcularEvolucionInversiones(
    inversiones: List<Inversion>,
    hoy: LocalDate
): List<MesValorInversiones> {
    val vigentes = inversiones.filter { !it.fechaCompra.isAfter(hoy) }
    if (vigentes.isEmpty()) return emptyList()

    val primerMes = vigentes.minOf { YearMonth.from(it.fechaCompra) }
    val mesActual = YearMonth.from(hoy)
    val serie = mutableListOf<MesValorInversiones>()
    var mes = primerMes

    while (!mes.isAfter(mesActual)) {
        val finMes = if (mes == mesActual) hoy else mes.atEndOfMonth()
        var total = BigInteger.ZERO
        for (inversion in vigentes) {
            if (inversion.fechaCompra.isAfter(finMes)) continue
            total += valorConocidoCentimos(inversion, finMes).toBigInteger()
        }
        serie += MesValorInversiones(mes, total)
        mes = mes.plusMonths(1)
    }
    return serie
}

fun calcularResumenInversiones(
    inversiones: List<Inversion>,
    hoy: LocalDate
): ResumenInversiones {
    val distribucion = calcularDistribucionInversiones(inversiones)
    val total = distribucion.fold(BigInteger.ZERO) { acumulado, valor -> acumulado + valor.centimos }
    return ResumenInversiones(
        totalCentimos = total,
        distribucionPorTipo = distribucion,
        evolucionMensual = calcularEvolucionInversiones(inversiones, hoy)
    )
}

/** Última valoración conocida hasta [hasta], sin contar las anteriores a la compra. */
private fun valorConocidoCentimos(inversion: Inversion, hasta: LocalDate): Long =
    inversion.valoraciones
        .filter { !it.fecha.isBefore(inversion.fechaCompra) && !it.fecha.isAfter(hasta) }
        .maxByOrNull { it.fecha }
        ?.centimos
        ?: inversion.importeCompraCentimos
