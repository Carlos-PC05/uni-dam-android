package com.example.aplicacion.domain.efectivo

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ValidacionSaldoTest {

    @Test
    fun importeVacioOMalEscritoEsInvalido() {
        assertNotNull(validarImporte(""))
        assertNotNull(validarImporte("  "))
        assertNotNull(validarImporte("12,345"))
        assertNotNull(validarImporte("--30"))
        assertNull(validarImporte("-12,34"))
        assertNull(validarImporte("0"))
    }
}
