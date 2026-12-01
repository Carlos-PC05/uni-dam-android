package com.example.aplicacion.ui.inicio

import com.example.aplicacion.model.parsearCentimos
import java.time.LocalDate

fun validarImporte(texto: String): String? {
    if (texto.isBlank()) {
        return "Escribe el importe."
    }
    if (parsearCentimos(texto) == null) {
        return "Importe no válido: usa como mucho dos decimales y sin puntos de miles."
    }
    return null
}

fun validarFechaInicial(fecha: LocalDate, hoy: LocalDate): String? {
    if (fecha.isAfter(hoy)) {
        return "La fecha no puede ser posterior a hoy."
    }
    return null
}
