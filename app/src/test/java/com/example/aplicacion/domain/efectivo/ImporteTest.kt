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
}
