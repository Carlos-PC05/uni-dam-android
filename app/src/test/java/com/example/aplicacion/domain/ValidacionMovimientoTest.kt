package com.example.aplicacion.domain

import com.example.aplicacion.model.CategoriaMovimiento
import java.time.LocalDate
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ValidacionMovimientoTest {

    private val fechaInicial = LocalDate.of(2026, 12, 1)
    private val hoy = LocalDate.of(2026, 12, 6)

    @Test
    fun aceptaImportePositivoConHastaDosDecimales() {
        assertNull(validarImportePositivo("500"))
        assertNull(validarImportePositivo("12,34"))
        assertNull(validarImportePositivo("0.01"))
    }

    @Test
    fun rechazaImporteVacioCeroNegativoOConTresDecimales() {
        assertNotNull(validarImportePositivo(""))
        assertNotNull(validarImportePositivo("   "))
        assertNotNull(validarImportePositivo("0"))
        assertNotNull(validarImportePositivo("0,00"))
        assertNotNull(validarImportePositivo("-10"))
        assertNotNull(validarImportePositivo("10,999"))
    }

    @Test
    fun aceptaFechasEntreSaldoInicialYHoyIncluidos() {
        assertNull(validarFechaMovimiento(fechaInicial, fechaInicial, hoy))
        assertNull(validarFechaMovimiento(LocalDate.of(2026, 12, 3), fechaInicial, hoy))
        assertNull(validarFechaMovimiento(hoy, fechaInicial, hoy))
    }

    @Test
    fun rechazaFechasAnterioresAlSaldoInicialOFuturas() {
        assertNotNull(validarFechaMovimiento(fechaInicial.minusDays(1), fechaInicial, hoy))
        assertNotNull(validarFechaMovimiento(hoy.plusDays(1), fechaInicial, hoy))
    }

    @Test
    fun exigeCategoriaSeleccionada() {
        assertNotNull(validarCategoria(null))
        assertNull(validarCategoria(CategoriaMovimiento.INGRESO))
        assertNull(validarCategoria(CategoriaMovimiento.COMIDA))
    }

    @Test
    fun limitaLaNotaADoscientosCaracteresRecortados() {
        assertNull(validarNota(""))
        assertNull(validarNota("a".repeat(LONGITUD_MAXIMA_NOTA)))
        assertNull(validarNota("  " + "a".repeat(LONGITUD_MAXIMA_NOTA) + "  "))
        assertNotNull(validarNota("a".repeat(LONGITUD_MAXIMA_NOTA + 1)))
    }
}
