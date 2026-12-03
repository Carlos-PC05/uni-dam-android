package com.example.aplicacion.ui.componentes

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class FormatoTest {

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
