package com.example.aplicacion.domain.efectivo

import java.math.BigDecimal

// IMPORTES EN CÉNTIMOS

private val FORMATO_IMPORTE = Regex("^-?[0-9]+([.,][0-9]{1,2})?$")

/** Convierte un texto decimal ("1234,5") a céntimos, o null si no tiene un formato válido. */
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

/** Texto editable para un importe en céntimos (1234 -> "12,34"); [parsearCentimos] lo devuelve igual. */
fun textoImporte(centimos: Long): String {
    return BigDecimal.valueOf(centimos, 2).toPlainString().replace('.', ',')
}
