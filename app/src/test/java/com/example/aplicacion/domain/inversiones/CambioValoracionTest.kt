package com.example.aplicacion.domain.inversiones

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class CambioValoracionTest {
    private val hoy = LocalDate.of(2026, 12, 12)
    private val compra = hoy.minusDays(3)
    private val inicial = valor(compra, 40_000L)
    private val ultima = valor(hoy, 45_000L)
    private val inversion = Inversion("id", "Fondo", TipoActivo.FONDOS, compra, 40_000L,
        valoraciones = listOf(inicial, ultima))

    @Test
    fun `añadir exige fecha libre entre la compra y hoy y admite cero`() {
        assertNull(CambioValoracion(null, valor(hoy.minusDays(1), 0)).error(inversion, hoy))
        for (dia in listOf(compra.minusDays(1), compra, hoy, hoy.plusDays(1))) {
            assertNotNull(CambioValoracion(null, valor(dia, 0)).error(inversion, hoy))
        }
        assertNotNull(CambioValoracion(null, valor(hoy.minusDays(1), -1)).error(inversion, hoy))
    }

    @Test
    fun `la inicial permite corregir el importe y protege su fecha y su existencia`() {
        assertNull(CambioValoracion(inicial, valor(compra, 0)).error(inversion, hoy))
        assertNotNull(CambioValoracion(inicial, null).error(inversion, hoy))
        assertNotNull(CambioValoracion(inicial, valor(compra.plusDays(1), 0)).error(inversion, hoy))
    }

    @Test
    fun `al quitar la ultima se recupera el valor anterior y se detecta una edición concurrente`() {
        val cambio = CambioValoracion(ultima, null)
        assertNull(cambio.error(inversion, hoy))
        assertEquals(40_000L, cambio.aplicar(inversion).valorActualCentimos)
        val otraEdicion = inversion.copy(valoraciones = listOf(inicial, ultima.copy(centimos = 0)))
        assertNotNull(cambio.error(otraEdicion, hoy))
    }

    private fun valor(dia: LocalDate, centimos: Long) =
        Valoracion(dia.toEpochDay().toString(), dia, centimos)
}
