package com.example.aplicacion.model

/** Categorías fijas de un movimiento cotidiano; solo [INGRESO] suma al efectivo. */
enum class CategoriaMovimiento(
    val codigo: String,
    val etiqueta: String,
    val esIngreso: Boolean
) {
    INGRESO("INGRESO", "Ingreso", true),
    OCIO("OCIO", "Ocio", false),
    VIVIENDA("VIVIENDA", "Vivienda", false),
    COMIDA("COMIDA", "Comida", false),
    TRANSPORTE("TRANSPORTE", "Transporte", false),
    SALUD("SALUD", "Salud", false),
    OTROS("OTROS", "Otros", false);

    companion object {
        private val porCodigo = entries.associateBy { it.codigo }

        /** Devuelve la categoría correspondiente a [codigo], o null si no existe. */
        fun desdeCodigo(codigo: String): CategoriaMovimiento? = porCodigo[codigo]
    }
}
