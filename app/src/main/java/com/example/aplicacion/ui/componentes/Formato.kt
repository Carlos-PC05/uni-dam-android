package com.example.aplicacion.ui.componentes

import java.math.BigDecimal
import java.math.BigInteger
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ESPANOL = Locale.forLanguageTag("es-ES")
private val FORMATO_FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy")

/** Formatea una cantidad en céntimos como euros en formato español ("1.234,50 €"). */
fun formatearEuros(centimos: Long): String {
    return formatearEuros(centimos.toBigInteger())
}

fun formatearEuros(centimos: BigInteger): String {
    val euros = BigDecimal(centimos, 2)
    return String.format(ESPANOL, "%,.2f €", euros)
}

fun formatearEurosConSigno(centimos: BigInteger): String {
    val euros = formatearEuros(centimos)
    return if (centimos.signum() > 0) "+$euros" else euros
}

/** Formatea una fecha de calendario como dd/MM/yyyy. */
fun formatearFecha(fecha: LocalDate): String {
    return fecha.format(FORMATO_FECHA)
}
