package com.example.aplicacion.domain.efectivo

import com.example.aplicacion.domain.inversiones.Inversion
import java.math.BigInteger

data class ResumenPatrimonio(
    val efectivo: BigInteger,
    val inversiones: BigInteger,
    val deuda: BigInteger,
    val patrimonioNeto: BigInteger
)

/**
 * Suma la valoración más reciente de cada inversión (o su importe de compra si aún no tiene
 * valoraciones posteriores), sin sumar ambos a la vez. Si no hay inversiones, devuelve cero.
 */
fun valorTotalInversiones(inversiones: List<Inversion>): BigInteger {
    var total = BigInteger.ZERO
    for (inversion in inversiones) {
        total += inversion.valorActualCentimos.toBigInteger()
    }
    return total
}

/**
 * Calcula el patrimonio neto actual: efectivo + inversiones - deuda.
 * Admite valores negativos cuando las deudas superan los activos.
 */
fun calcularPatrimonioNeto(
    efectivo: BigInteger,
    inversiones: BigInteger,
    deudaCentimos: Long
): BigInteger {
    return efectivo + inversiones - deudaCentimos.toBigInteger()
}

fun resumirPatrimonio(
    efectivo: BigInteger,
    inversiones: List<Inversion>,
    deudaCentimos: Long
): ResumenPatrimonio {
    val totalInversiones = valorTotalInversiones(inversiones)
    val deuda = deudaCentimos.toBigInteger()
    val neto = calcularPatrimonioNeto(efectivo, totalInversiones, deudaCentimos)
    return ResumenPatrimonio(
        efectivo = efectivo,
        inversiones = totalInversiones,
        deuda = deuda,
        patrimonioNeto = neto
    )
}