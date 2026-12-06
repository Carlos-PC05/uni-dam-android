package com.example.aplicacion.model

import java.time.LocalDate

/** Registro cotidiano de ingreso o gasto con importe positivo en céntimos. */
data class Movimiento(
    val id: String,
    val centimos: Long,
    val fecha: LocalDate,
    val categoria: CategoriaMovimiento,
    val nota: String,
    val creadoEn: Long
)
