package com.example.aplicacion.ui.componentes

import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

private val ESPANOL = Locale.forLanguageTag("es-ES")
private val FORMATO_FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy")
private val FORMATO_MES = DateTimeFormatter.ofPattern("LLLL yyyy", ESPANOL)

/** Formatea una cantidad en céntimos como euros en formato español ("1.234,50 €"). */
fun formatearEuros(centimos: Long): String {
    val euros = BigDecimal.valueOf(centimos, 2)
    return String.format(ESPANOL, "%,.2f €", euros)
}

/** Formatea un importe positivo de movimiento con signo explícito ("+500,00 €" o "-200,00 €"). */
fun formatearImporteConSigno(centimos: Long, esIngreso: Boolean): String {
    val absoluto = abs(centimos)
    return if (esIngreso) {
        "+${formatearEuros(absoluto)}"
    } else {
        formatearEuros(-absoluto)
    }
}

/** Formatea un flujo de caja añadiendo '+' explícito cuando es positivo. */
fun formatearFlujoEuros(centimos: Long): String {
    return if (centimos > 0L) {
        "+${formatearEuros(centimos)}"
    } else {
        formatearEuros(centimos)
    }
}

/** Formatea una fecha de calendario como dd/MM/yyyy. */
fun formatearFecha(fecha: LocalDate): String {
    return fecha.format(FORMATO_FECHA)
}

/** Formatea un mes natural como "Diciembre 2026". */
fun formatearMes(mes: YearMonth): String {
    val texto = mes.atDay(1).format(FORMATO_MES)
    return texto.replaceFirstChar { it.titlecase(ESPANOL) }
}
