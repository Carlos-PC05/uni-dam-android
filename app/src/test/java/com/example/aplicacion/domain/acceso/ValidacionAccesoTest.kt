package com.example.aplicacion.domain.acceso

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ValidacionAccesoTest {

    @Test
    fun nombreVacioOSoloEspaciosEsInvalido() {
        assertNotNull(validarNombre(""))
        assertNotNull(validarNombre("   "))
        assertNull(validarNombre("Ana López"))
    }

    @Test
    fun nombreDeMasDeCienCaracteresEsInvalido() {
        assertNull(validarNombre("a".repeat(100)))
        assertNotNull(validarNombre("a".repeat(101)))
    }

    @Test
    fun correoNecesitaFormatoValido() {
        assertNotNull(validarCorreo(""))
        assertNotNull(validarCorreo("ana"))
        assertNotNull(validarCorreo("ana@correo"))
        assertNotNull(validarCorreo("ana @correo.com"))
        assertNull(validarCorreo("ana@correo.com"))
        assertNull(validarCorreo("  ana@correo.com  "))
    }

    @Test
    fun contrasenaNuevaNecesitaSeisCaracteres() {
        assertNotNull(validarContrasenaNueva(""))
        assertNotNull(validarContrasenaNueva("12345"))
        assertNull(validarContrasenaNueva("123456"))
    }

    @Test
    fun contrasenaDeLoginSoloNoPuedeEstarVacia() {
        assertNotNull(validarContrasenaLogin(""))
        assertNull(validarContrasenaLogin("1"))
    }

    @Test
    fun lasContrasenasTienenQueCoincidir() {
        assertNotNull(validarRepeticion("123456", ""))
        assertEquals("Las contraseñas no coinciden.", validarRepeticion("123456", "123457"))
        assertNull(validarRepeticion("123456", "123456"))
    }
}
