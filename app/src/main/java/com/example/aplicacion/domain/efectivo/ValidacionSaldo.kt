package com.example.aplicacion.domain.efectivo

fun validarImporte(texto: String): String? {
    if (texto.isBlank()) {
        return "Escribe el importe."
    }
    if (parsearCentimos(texto) == null) {
        return "Importe no válido: usa como mucho dos decimales y sin puntos de miles."
    }
    return null
}
