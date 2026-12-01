package com.example.aplicacion.model

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DineroTest {

    @Test
    fun parseaImportesConHastaDosDecimales() {
        assertEquals(100000L, parsearCentimos("1000"))
        assertEquals(100050L, parsearCentimos("1000,5"))
        assertEquals(100055L, parsearCentimos("1000.55"))
        assertEquals(0L, parsearCentimos("0"))
        assertEquals(-2010L, parsearCentimos("-20,1"))
        assertEquals(1L, parsearCentimos(" 0,01 "))
    }

    @Test
    fun rechazaImportesMalEscritos() {
        assertNull(parsearCentimos(""))
        assertNull(parsearCentimos("abc"))
        assertNull(parsearCentimos("10,123"))
        assertNull(parsearCentimos("1.000,50"))
        assertNull(parsearCentimos("+5"))
        assertNull(parsearCentimos("5,"))
        assertNull(parsearCentimos("99999999999999999999"))
    }

    @Test
    fun formateaEnEurosAlEstiloEspanol() {
        assertEquals("1.234,50 €", formatearEuros(123450))
        assertEquals("0,00 €", formatearEuros(0))
        assertEquals("-0,05 €", formatearEuros(-5))
    }

    @Test
    fun formateaLaFechaComoDiaMesAnio() {
        assertEquals("05/03/2026", formatearFecha(LocalDate.of(2026, 3, 5)))
    }
}
