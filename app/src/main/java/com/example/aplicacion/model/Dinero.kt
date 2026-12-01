package com.example.aplicacion.model

import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

// IMPORTES EN CÉNTIMOS

private val FORMATO_IMPORTE = Regex("^-?[0-9]+([.,][0-9]{1,2})?$")
private val ESPANOL = Locale.forLanguageTag("es-ES")
private val FORMATO_FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy")

// "1234,5" -> 123450; null si no es un importe válido con hasta dos decimales
fun parsearCentimos(texto: String): Long? {
    val limpio = texto.trim()
    if (!FORMATO_IMPORTE.matches(limpio)) {
        return null
    }
    try {
        return BigDecimal(limpio.replace(',', '.')).movePointRight(2).longValueExact()
    } catch (e: ArithmeticException) {
        return null
    }
}

// 123450 -> "1.234,50 €"
fun formatearEuros(centimos: Long): String {
    val euros = BigDecimal.valueOf(centimos, 2)
    return String.format(ESPANOL, "%,.2f €", euros)
}

fun formatearFecha(fecha: LocalDate): String {
    return fecha.format(FORMATO_FECHA)
}
