package com.example.aplicacion.model

import java.math.BigInteger
import java.time.LocalDate

/** Efectivo en euros al comienzo de una fecha de calendario, con precisión de céntimos. */
data class InitialBalance(val cents: Long, val date: LocalDate, val revision: String? = null)

/** El ajuste acumulado afecta al efectivo, mientras que el flujo solo usa movimientos. */
fun InitialBalance.cashCents(movements: Iterable<Movement>, adjustments: BigInteger): BigInteger =
    BigInteger.valueOf(cents) + movements.cashFlow().net + adjustments
