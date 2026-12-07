package com.example.aplicacion.domain.efectivo

import java.time.LocalDate

enum class CategoriaMovimiento(val nombre: String) {
    INGRESO("Ingreso"),
    OCIO("Ocio"),
    VIVIENDA("Vivienda"),
    COMIDA("Comida"),
    TRANSPORTE("Transporte"),
    SALUD("Salud"),
    OTROS("Otros");

    val esIngreso: Boolean get() = this == INGRESO
}

data class Movimiento(
    val id: String,
    val centimos: Long,
    val fecha: LocalDate,
    val categoria: CategoriaMovimiento,
    val nota: String? = null
)
