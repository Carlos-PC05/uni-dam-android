package com.example.aplicacion.ui.componentes

import java.time.LocalDate
import java.time.YearMonth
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
    fun formateaImporteDeMovimientoConSignoExplicito() {
        assertEquals("+500,00 €", formatearImporteConSigno(50_000L, esIngreso = true))
        assertEquals("-200,00 €", formatearImporteConSigno(20_000L, esIngreso = false))
    }

    @Test
    fun formateaFlujoDeCajaConSignoPositivoNegativoYCero() {
        assertEquals("+300,00 €", formatearFlujoEuros(30_000L))
        assertEquals("0,00 €", formatearFlujoEuros(0L))
        assertEquals("-50,00 €", formatearFlujoEuros(-5_000L))
    }

    @Test
    fun formateaLaFechaComoDiaMesAnio() {
        assertEquals("05/03/2026", formatearFecha(LocalDate.of(2026, 3, 5)))
    }

    @Test
    fun formateaElMesEnEspanolConMayusculaInicial() {
        assertEquals("Diciembre 2026", formatearMes(YearMonth.of(2026, 12)))
    }
}
