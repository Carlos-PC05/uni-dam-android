package com.example.aplicacion.domain.efectivo

import java.time.LocalDate

// Efectivo al comienzo del día indicado
data class SaldoInicial(
    val centimos: Long,
    val fecha: LocalDate
)
