package com.example.aplicacion.domain.recordatorio

import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class RecordatorioTest {

    private val zona = ZoneId.of("Europe/Madrid")

    private fun momento(
        anio: Int,
        mes: Int,
        dia: Int,
        hora: Int,
        minuto: Int
    ): ZonedDateTime = ZonedDateTime.of(anio, mes, dia, hora, minuto, 0, 0, zona)

    @Test
    fun antesDeLaHoraSeProgramaParaHoy() {
        val proximo = proximoRecordatorio(
            HoraRecordatorio(20, 0),
            momento(2026, 12, 13, 19, 59)
        )

        assertEquals(momento(2026, 12, 13, 20, 0), proximo)
    }

    @Test
    fun despuesDeLaHoraSeProgramaParaManana() {
        val proximo = proximoRecordatorio(
            HoraRecordatorio(20, 0),
            momento(2026, 12, 13, 20, 1)
        )

        assertEquals(momento(2026, 12, 14, 20, 0), proximo)
    }

    @Test
    fun exactamenteALaHoraSeProgramaParaManana() {
        val proximo = proximoRecordatorio(
            HoraRecordatorio(20, 0),
            momento(2026, 12, 13, 20, 0)
        )

        assertEquals(momento(2026, 12, 14, 20, 0), proximo)
    }

    @Test
    fun elCambioDeAnioPasaAlDiaSiguiente() {
        val proximo = proximoRecordatorio(
            HoraRecordatorio(8, 30),
            momento(2026, 12, 31, 9, 0)
        )

        assertEquals(momento(2027, 1, 1, 8, 30), proximo)
    }

    @Test
    fun alPasarElSaltoDePrimaveraMananaRecuperaLaHoraElegida() {
        val proximo = proximoRecordatorio(
            HoraRecordatorio(2, 30),
            momento(2026, 3, 29, 4, 0)
        )

        assertEquals(momento(2026, 3, 30, 2, 30), proximo)
    }

    @Test
    fun laHoraSeFormateaSiempreConDosDigitos() {
        assertEquals("08:05", HoraRecordatorio(8, 5).formatear())
        assertEquals("20:00", HoraRecordatorio(20, 0).formatear())
    }

    @Test(expected = IllegalArgumentException::class)
    fun unaHoraFueraDeRangoNoEsValida() {
        HoraRecordatorio(24, 0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun unosMinutosFueraDeRangoNoSonValidos() {
        HoraRecordatorio(20, 60)
    }
}
