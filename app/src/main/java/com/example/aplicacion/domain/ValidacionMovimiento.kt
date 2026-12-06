package com.example.aplicacion.domain

import com.example.aplicacion.model.CategoriaMovimiento
import java.time.LocalDate

const val LONGITUD_MAXIMA_NOTA = 200

/** Valida que el texto sea un importe positivo con hasta dos decimales. */
fun validarImportePositivo(texto: String): String? {
    if (texto.isBlank()) {
        return "Escribe el importe."
    }
    val centimos = parsearCentimos(texto)
        ?: return "Importe no válido: usa como mucho dos decimales y sin puntos de miles."
    if (centimos <= 0L) {
        return "El importe debe ser mayor que cero."
    }
    return null
}

/** Valida que [fecha] esté comprendida entre [fechaSaldoInicial] y [hoy], ambas incluidas. */
fun validarFechaMovimiento(
    fecha: LocalDate,
    fechaSaldoInicial: LocalDate,
    hoy: LocalDate
): String? {
    if (fecha.isBefore(fechaSaldoInicial)) {
        return "La fecha no puede ser anterior al saldo inicial."
    }
    if (fecha.isAfter(hoy)) {
        return "La fecha no puede ser futura."
    }
    return null
}

/** Valida que se haya elegido una categoría. */
fun validarCategoria(categoria: CategoriaMovimiento?): String? {
    if (categoria == null) {
        return "Elige una categoría."
    }
    return null
}

/** Valida que la nota no supere [LONGITUD_MAXIMA_NOTA] caracteres tras recortar espacios. */
fun validarNota(nota: String): String? {
    if (nota.trim().length > LONGITUD_MAXIMA_NOTA) {
        return "La nota no puede superar los $LONGITUD_MAXIMA_NOTA caracteres."
    }
    return null
}
