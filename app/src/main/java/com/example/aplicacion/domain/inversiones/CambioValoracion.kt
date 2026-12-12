package com.example.aplicacion.domain.inversiones

import java.time.LocalDate

/** La valoración original permite detectar modificaciones concurrentes en la misma fecha. */
data class CambioValoracion(val original: Valoracion?, val nueva: Valoracion?) {
    init {
        require(original != null || nueva != null)
    }

    fun error(inversion: Inversion, hoy: LocalDate): String? {
        val vigente = original?.let { anterior ->
            inversion.valoraciones.find { it.fecha == anterior.fecha }
        }
        return when {
            original != vigente ->
                "La valoración ha cambiado. Cierra el formulario y vuelve a abrirlo."
            original?.fecha == inversion.fechaCompra && nueva?.fecha != inversion.fechaCompra ->
                "La valoración inicial debe conservar la fecha de compra."
            nueva == null -> null
            nueva.centimos < 0 -> "Introduce un valor igual o superior a cero."
            nueva.fecha.isBefore(inversion.fechaCompra) || nueva.fecha.isAfter(hoy) ->
                "Elige una fecha entre la compra y hoy."
            nueva.fecha != original?.fecha && inversion.valoraciones.any { it.fecha == nueva.fecha } ->
                "Ya existe una valoración para esa fecha."
            else -> null
        }
    }

    fun aplicar(inversion: Inversion): Inversion = inversion.copy(
        valoraciones = (inversion.valoraciones.filterNot { it.fecha == original?.fecha } +
            listOfNotNull(nueva)).sortedBy { it.fecha }
    )
}
