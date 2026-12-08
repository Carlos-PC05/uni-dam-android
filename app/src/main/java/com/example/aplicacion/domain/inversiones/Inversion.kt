package com.example.aplicacion.domain.inversiones

import com.example.aplicacion.domain.efectivo.parsearCentimos
import java.time.LocalDate

enum class TipoActivo(val nombre: String, val admiteTicker: Boolean = false) {
    ACCIONES("Acciones", admiteTicker = true),
    FONDOS("Fondos"),
    ORO("Oro"),
    INMUEBLES("Inmuebles"),
    OTROS("Otros")
}

data class Valoracion(
    val id: String,
    val fecha: LocalDate,
    val centimos: Long
)

data class Inversion(
    val id: String,
    val nombre: String,
    val tipo: TipoActivo,
    val fechaCompra: LocalDate,
    val importeCompraCentimos: Long,
    val ticker: String? = null,
    val descontarEfectivo: Boolean = false,
    val valoraciones: List<Valoracion> = emptyList()
) {
    val ultimaValoracion: Valoracion?
        get() = valoraciones.maxByOrNull { it.fecha }

    val valorActualCentimos: Long
        get() = ultimaValoracion?.centimos ?: importeCompraCentimos
}

const val LIMITE_NOMBRE_INVERSION = 80
const val LIMITE_TICKER_INVERSION = 15

fun normalizarTicker(tipo: TipoActivo?, ticker: String): String? {
    if (tipo != TipoActivo.ACCIONES) return null
    val limpio = ticker.trim().uppercase()
    return limpio.ifEmpty { null }
}

sealed interface ResultadoValidacionInversion {
    data class Valida(
        val nombre: String,
        val tipo: TipoActivo,
        val fechaCompra: LocalDate,
        val importeCompraCentimos: Long,
        val ticker: String?,
        val valoracionActual: Pair<LocalDate, Long>?
    ) : ResultadoValidacionInversion

    data class Invalida(
        val errorNombre: String? = null,
        val errorTipo: String? = null,
        val errorFechaCompra: String? = null,
        val errorImporteCompra: String? = null,
        val errorTicker: String? = null,
        val errorImporteActual: String? = null,
        val errorFechaActual: String? = null
    ) : ResultadoValidacionInversion
}

sealed interface ResultadoValidacionEdicion {
    data class Valida(
        val nombre: String,
        val tipo: TipoActivo,
        val fechaCompra: LocalDate,
        val importeCompraCentimos: Long,
        val ticker: String?
    ) : ResultadoValidacionEdicion

    data class Invalida(
        val errorNombre: String? = null,
        val errorTipo: String? = null,
        val errorFechaCompra: String? = null,
        val errorImporteCompra: String? = null,
        val errorTicker: String? = null
    ) : ResultadoValidacionEdicion
}

fun validarNuevaInversion(
    nombre: String,
    tipo: TipoActivo?,
    fechaCompra: LocalDate,
    importeCompraTexto: String,
    ticker: String,
    incluirValoracionActual: Boolean,
    importeActualTexto: String,
    fechaActual: LocalDate,
    hoy: LocalDate = LocalDate.now()
): ResultadoValidacionInversion {
    val nombreLimpio = nombre.trim()
    val errorNombre = when {
        nombreLimpio.isEmpty() -> "Introduce un nombre para la inversión."
        nombreLimpio.length > LIMITE_NOMBRE_INVERSION -> "El nombre admite hasta $LIMITE_NOMBRE_INVERSION caracteres."
        else -> null
    }
    val errorTipo = if (tipo == null) "Elige un tipo de activo." else null
    val errorFechaCompra = if (fechaCompra.isAfter(hoy)) "La fecha de compra no puede ser futura." else null
    val importeCompraCentimos = parsearCentimos(importeCompraTexto)?.takeIf { it > 0L }
    val errorImporteCompra = if (importeCompraCentimos == null) {
        "Introduce un importe positivo con hasta dos decimales."
    } else null

    val tickerNormalizado = normalizarTicker(tipo, ticker)
    val errorTicker = when {
        tipo != TipoActivo.ACCIONES && ticker.trim().isNotEmpty() ->
            "El ticker solo está disponible para Acciones."
        tickerNormalizado != null && tickerNormalizado.length > LIMITE_TICKER_INVERSION ->
            "El ticker admite hasta $LIMITE_TICKER_INVERSION caracteres."
        else -> null
    }

    var errorImporteActual: String? = null
    var errorFechaActual: String? = null
    var valoracionActual: Pair<LocalDate, Long>? = null

    if (incluirValoracionActual) {
        val centimosActual = parsearCentimos(importeActualTexto)?.takeIf { it >= 0L }
        if (centimosActual == null) {
            errorImporteActual = "Introduce un valor actual no negativo con hasta dos decimales."
        }
        when {
            fechaActual.isBefore(fechaCompra) || fechaActual.isAfter(hoy) -> {
                errorFechaActual = "Elige una fecha entre la compra y hoy."
            }
            fechaActual == fechaCompra -> {
                errorFechaActual = "La compra ya registra la valoración de esta fecha. Elige una fecha posterior o deja la valoración de compra."
            }
        }
        if (errorImporteActual == null && errorFechaActual == null && centimosActual != null) {
            valoracionActual = fechaActual to centimosActual
        }
    }

    val hayErrores = listOf(
        errorNombre,
        errorTipo,
        errorFechaCompra,
        errorImporteCompra,
        errorTicker,
        errorImporteActual,
        errorFechaActual
    ).any { it != null }

    return if (hayErrores) {
        ResultadoValidacionInversion.Invalida(
            errorNombre = errorNombre,
            errorTipo = errorTipo,
            errorFechaCompra = errorFechaCompra,
            errorImporteCompra = errorImporteCompra,
            errorTicker = errorTicker,
            errorImporteActual = errorImporteActual,
            errorFechaActual = errorFechaActual
        )
    } else {
        ResultadoValidacionInversion.Valida(
            nombre = nombreLimpio,
            tipo = checkNotNull(tipo),
            fechaCompra = fechaCompra,
            importeCompraCentimos = checkNotNull(importeCompraCentimos),
            ticker = tickerNormalizado,
            valoracionActual = valoracionActual
        )
    }
}

fun validarEdicionInversion(
    nombre: String,
    tipo: TipoActivo?,
    fechaCompra: LocalDate,
    importeCompraTexto: String,
    ticker: String,
    fechaCompraOriginal: LocalDate,
    valoracionesExistentes: List<Valoracion>,
    hoy: LocalDate = LocalDate.now()
): ResultadoValidacionEdicion {
    val nombreLimpio = nombre.trim()
    val errorNombre = when {
        nombreLimpio.isEmpty() -> "Introduce un nombre para la inversión."
        nombreLimpio.length > LIMITE_NOMBRE_INVERSION -> "El nombre admite hasta $LIMITE_NOMBRE_INVERSION caracteres."
        else -> null
    }
    val errorTipo = if (tipo == null) "Elige un tipo de activo." else null

    val valoracionesSecundarias = valoracionesExistentes.filterNot { it.fecha == fechaCompraOriginal }
    val errorFechaCompra = when {
        fechaCompra.isAfter(hoy) -> "La fecha de compra no puede ser futura."
        valoracionesSecundarias.any { it.fecha.isBefore(fechaCompra) } ->
            "Hay valoraciones registradas antes de esta fecha. Elige una fecha igual o anterior a todas las valoraciones."
        valoracionesSecundarias.any { it.fecha == fechaCompra } ->
            "Ya existe una valoración registrada en esa fecha. Elige otra fecha de compra."
        else -> null
    }

    val importeCompraCentimos = parsearCentimos(importeCompraTexto)?.takeIf { it > 0L }
    val errorImporteCompra = if (importeCompraCentimos == null) {
        "Introduce un importe positivo con hasta dos decimales."
    } else null

    val tickerNormalizado = normalizarTicker(tipo, ticker)
    val errorTicker = when {
        tipo != TipoActivo.ACCIONES && ticker.trim().isNotEmpty() ->
            "El ticker solo está disponible para Acciones."
        tickerNormalizado != null && tickerNormalizado.length > LIMITE_TICKER_INVERSION ->
            "El ticker admite hasta $LIMITE_TICKER_INVERSION caracteres."
        else -> null
    }

    val hayErrores = listOf(errorNombre, errorTipo, errorFechaCompra, errorImporteCompra, errorTicker).any { it != null }
    return if (hayErrores) {
        ResultadoValidacionEdicion.Invalida(
            errorNombre = errorNombre,
            errorTipo = errorTipo,
            errorFechaCompra = errorFechaCompra,
            errorImporteCompra = errorImporteCompra,
            errorTicker = errorTicker
        )
    } else {
        ResultadoValidacionEdicion.Valida(
            nombre = nombreLimpio,
            tipo = checkNotNull(tipo),
            fechaCompra = fechaCompra,
            importeCompraCentimos = checkNotNull(importeCompraCentimos),
            ticker = tickerNormalizado
        )
    }
}
