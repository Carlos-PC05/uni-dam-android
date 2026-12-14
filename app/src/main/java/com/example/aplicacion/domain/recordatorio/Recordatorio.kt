package com.example.aplicacion.domain.recordatorio

import java.time.LocalTime
import java.time.ZonedDateTime

/** Hora local a la que se intenta recordar el registro de movimientos. */
data class HoraRecordatorio(val hora: Int, val minuto: Int) {
    init {
        require(hora in 0..23) { "La hora debe estar entre 0 y 23." }
        require(minuto in 0..59) { "Los minutos deben estar entre 0 y 59." }
    }

    fun formatear(): String = "%02d:%02d".format(hora, minuto)

    companion object {
        val PREDETERMINADA = HoraRecordatorio(20, 0)
    }
}

/** Preferencia local del recordatorio. Nunca se sincroniza entre dispositivos. */
data class ConfiguracionRecordatorio(
    val activo: Boolean = false,
    val hora: HoraRecordatorio = HoraRecordatorio.PREDETERMINADA
)

/**
 * Próxima vez que corresponde recordar, en la zona horaria de [ahora].
 * Si la hora elegida ya pasó o es exactamente la actual, se programa para mañana.
 */
fun proximoRecordatorio(hora: HoraRecordatorio, ahora: ZonedDateTime): ZonedDateTime {
    val fecha = ahora.toLocalDate()
    val horaLocal = LocalTime.of(hora.hora, hora.minuto)
    val hoy = fecha.atTime(horaLocal).atZone(ahora.zone)
    return if (hoy.isAfter(ahora)) hoy else fecha.plusDays(1).atTime(horaLocal).atZone(ahora.zone)
}
