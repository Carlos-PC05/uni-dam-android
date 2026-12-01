package com.example.aplicacion.ui.inicio

import java.time.LocalDate
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ValidacionSaldoTest {

    private val hoy = LocalDate.of(2026, 12, 1)

    @Test
    fun importeVacioOMalEscritoEsInvalido() {
        assertNotNull(validarImporte(""))
        assertNotNull(validarImporte("  "))
        assertNotNull(validarImporte("12,345"))
        assertNull(validarImporte("-12,34"))
    }

    @Test
    fun laFechaPuedeSerHoyOAnteriorPeroNoFutura() {
        assertNull(validarFechaInicial(hoy, hoy))
        assertNull(validarFechaInicial(hoy.minusYears(2), hoy))
        assertNotNull(validarFechaInicial(hoy.plusDays(1), hoy))
    }
}
