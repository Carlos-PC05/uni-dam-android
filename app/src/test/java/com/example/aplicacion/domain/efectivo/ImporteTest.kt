package com.example.aplicacion.domain.efectivo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ImporteTest {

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
        assertNull(parsearCentimos("--30"))
        assertNull(parsearCentimos("99999999999999999999"))
    }

    @Test
    fun elTextoEditableVuelveAlMismoImporte() {
        assertEquals("12,34", textoImporte(1_234))
        assertEquals("0,01", textoImporte(1))
        assertEquals("30,00", textoImporte(3_000))
        for (centimos in listOf(1L, 99L, 3_000L, 123_456_789L, Long.MAX_VALUE)) {
            assertEquals(centimos, parsearCentimos(textoImporte(centimos)))
        }
    }
}
