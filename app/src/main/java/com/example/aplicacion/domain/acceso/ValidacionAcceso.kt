package com.example.aplicacion.domain.acceso

const val LONGITUD_MAXIMA_NOMBRE = 100
const val LONGITUD_MINIMA_CONTRASENA = 6

private val FORMATO_CORREO = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")

// Cada función devuelve el mensaje de error o null si el valor es válido

fun validarNombre(nombre: String): String? {
    val limpio = nombre.trim()
    if (limpio.isEmpty()) {
        return "Escribe tu nombre completo."
    }
    if (limpio.length > LONGITUD_MAXIMA_NOMBRE) {
        return "El nombre no puede tener más de $LONGITUD_MAXIMA_NOMBRE caracteres."
    }
    return null
}

fun validarCorreo(correo: String): String? {
    val limpio = correo.trim()
    if (limpio.isEmpty()) {
        return "Escribe tu correo."
    }
    if (!FORMATO_CORREO.matches(limpio)) {
        return "El correo no es válido."
    }
    return null
}

fun validarContrasenaLogin(contrasena: String): String? {
    if (contrasena.isEmpty()) {
        return "Escribe tu contraseña."
    }
    return null
}

fun validarContrasenaNueva(contrasena: String): String? {
    if (contrasena.isEmpty()) {
        return "Escribe una contraseña."
    }
    if (contrasena.length < LONGITUD_MINIMA_CONTRASENA) {
        return "La contraseña debe tener al menos $LONGITUD_MINIMA_CONTRASENA caracteres."
    }
    return null
}

fun validarRepeticion(contrasena: String, repetida: String): String? {
    if (repetida.isEmpty()) {
        return "Repite la contraseña."
    }
    if (repetida != contrasena) {
        return "Las contraseñas no coinciden."
    }
    return null
}
