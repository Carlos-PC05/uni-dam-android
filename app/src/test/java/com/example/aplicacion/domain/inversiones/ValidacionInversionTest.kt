package com.example.aplicacion.domain.inversiones

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ValidacionInversionTest {

    private val hoy = LocalDate.of(2026, 5, 10)

    @Test
    fun aceptaInversionValidaSinValoracionActualAdicional() {
        val resultado = validarNuevaInversion(
            nombre = "  Fondo Indexado Mundial  ",
            tipo = TipoActivo.FONDOS,
            fechaCompra = LocalDate.of(2026, 5, 1),
            importeCompraTexto = "1250,50",
            ticker = "",
            incluirValoracionActual = false,
            importeActualTexto = "",
            fechaActual = hoy,
            hoy = hoy
        )

        assertTrue(resultado is ResultadoValidacionInversion.Valida)
        val valida = resultado as ResultadoValidacionInversion.Valida
        assertEquals("Fondo Indexado Mundial", valida.nombre)
        assertEquals(TipoActivo.FONDOS, valida.tipo)
        assertEquals(125050L, valida.importeCompraCentimos)
        assertNull(valida.ticker)
        assertNull(valida.valoracionActual)
    }

    @Test
    fun normalizaTickerEnMayusculasParaAcciones() {
        val fechaCompra = LocalDate.of(2026, 5, 1)
        val resultado = validarNuevaInversion(
            nombre = "Apple",
            tipo = TipoActivo.ACCIONES,
            fechaCompra = fechaCompra,
            importeCompraTexto = "500.00",
            ticker = " aapl ",
            incluirValoracionActual = true,
            importeActualTexto = "540,25",
            fechaActual = hoy,
            hoy = hoy
        )

        assertTrue(resultado is ResultadoValidacionInversion.Valida)
        val valida = resultado as ResultadoValidacionInversion.Valida
        assertEquals("AAPL", valida.ticker)
        assertEquals(hoy to 54025L, valida.valoracionActual)
    }

    @Test
    fun rechazaTickerCuandoElTipoNoEsAcciones() {
        val resultado = validarNuevaInversion(
            nombre = "Lingote",
            tipo = TipoActivo.ORO,
            fechaCompra = hoy,
            importeCompraTexto = "1000",
            ticker = "GLD",
            incluirValoracionActual = false,
            importeActualTexto = "",
            fechaActual = hoy,
            hoy = hoy
        )

        assertTrue(resultado is ResultadoValidacionInversion.Invalida)
        val invalida = resultado as ResultadoValidacionInversion.Invalida
        assertEquals("El ticker solo está disponible para Acciones.", invalida.errorTicker)
    }

    @Test
    fun rechazaFechaCompraFuturaEImporteCero() {
        val resultado = validarNuevaInversion(
            nombre = "",
            tipo = null,
            fechaCompra = hoy.plusDays(1),
            importeCompraTexto = "0",
            ticker = "",
            incluirValoracionActual = false,
            importeActualTexto = "",
            fechaActual = hoy,
            hoy = hoy
        )

        assertTrue(resultado is ResultadoValidacionInversion.Invalida)
        val invalida = resultado as ResultadoValidacionInversion.Invalida
        assertNotNull(invalida.errorNombre)
        assertNotNull(invalida.errorTipo)
        assertNotNull(invalida.errorFechaCompra)
        assertEquals("Introduce un importe positivo con hasta dos decimales.", invalida.errorImporteCompra)
    }

    @Test
    fun rechazaValoracionActualAnteriorALaCompraMismaFechaONegativa() {
        val fechaCompra = LocalDate.of(2026, 5, 5)
        val resultadoAnterior = validarNuevaInversion(
            nombre = "Piso Centro",
            tipo = TipoActivo.INMUEBLES,
            fechaCompra = fechaCompra,
            importeCompraTexto = "150000",
            ticker = "",
            incluirValoracionActual = true,
            importeActualTexto = "-10",
            fechaActual = fechaCompra.minusDays(1),
            hoy = hoy
        )

        assertTrue(resultadoAnterior is ResultadoValidacionInversion.Invalida)
        val invalidaAnterior = resultadoAnterior as ResultadoValidacionInversion.Invalida
        assertEquals("Introduce un valor actual no negativo con hasta dos decimales.", invalidaAnterior.errorImporteActual)
        assertEquals("Elige una fecha entre la compra y hoy.", invalidaAnterior.errorFechaActual)

        val resultadoMismoDia = validarNuevaInversion(
            nombre = "Piso Centro",
            tipo = TipoActivo.INMUEBLES,
            fechaCompra = fechaCompra,
            importeCompraTexto = "150000",
            ticker = "",
            incluirValoracionActual = true,
            importeActualTexto = "155000",
            fechaActual = fechaCompra,
            hoy = hoy
        )

        assertTrue(resultadoMismoDia is ResultadoValidacionInversion.Invalida)
        val invalidaMismoDia = resultadoMismoDia as ResultadoValidacionInversion.Invalida
        assertNotNull(invalidaMismoDia.errorFechaActual)
    }
}
