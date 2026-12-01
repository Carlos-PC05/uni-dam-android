package com.example.aplicacion.ui.auth

import com.example.aplicacion.data.repository.CorreoEnUsoError
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class RegistroViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repositorio = FakeAuthRepository()
    private val viewModel = RegistroViewModel(repositorio)

    private fun rellenarFormulario() {
        viewModel.cambiarNombre("  Ana López ")
        viewModel.cambiarCorreo("ana@correo.com")
        viewModel.cambiarContrasena("123456")
        viewModel.cambiarRepetida("123456")
    }

    @Test
    fun formularioInvalidoMuestraTodosLosErrores() {
        viewModel.cambiarNombre("   ")
        viewModel.cambiarCorreo("ana@")
        viewModel.cambiarContrasena("123")
        viewModel.cambiarRepetida("321")

        viewModel.registrar()

        val estado = viewModel.estado.value
        assertNotNull(estado.errorNombre)
        assertNotNull(estado.errorCorreo)
        assertNotNull(estado.errorContrasena)
        assertNotNull(estado.errorRepetida)
        assertEquals(0, repositorio.llamadasRegistro)
    }

    @Test
    fun corregirLaContrasenaBorraElErrorDeRepeticion() {
        rellenarFormulario()
        viewModel.cambiarRepetida("1234567")
        viewModel.registrar()
        assertNotNull(viewModel.estado.value.errorRepetida)

        viewModel.cambiarContrasena("1234567")

        assertNull(viewModel.estado.value.errorRepetida)
    }

    @Test
    fun registroCorrectoGuardaElNombreSinEspacios() = runTest {
        rellenarFormulario()

        viewModel.registrar()
        advanceUntilIdle()

        assertEquals("Ana López", repositorio.ultimoNombre)
        assertEquals("Ana López", viewModel.estado.value.usuario?.nombre)
    }

    @Test
    fun correoDuplicadoMuestraElErrorYConservaElFormulario() = runTest {
        repositorio.error = CorreoEnUsoError()
        rellenarFormulario()

        viewModel.registrar()
        advanceUntilIdle()

        val estado = viewModel.estado.value
        assertEquals("Ya existe una cuenta con ese correo.", estado.mensajeError)
        assertEquals("  Ana López ", estado.nombre)
        assertEquals("ana@correo.com", estado.correo)
        assertEquals("123456", estado.contrasena)
        assertNull(estado.usuario)
    }

    @Test
    fun pulsarDosVecesSoloRegistraUnaVez() = runTest {
        val servidor = CompletableDeferred<Unit>()
        repositorio.esperaServidor = servidor
        rellenarFormulario()

        viewModel.registrar()
        viewModel.registrar()

        assertTrue(viewModel.estado.value.cargando)
        assertNull(viewModel.estado.value.usuario)
        assertEquals(1, repositorio.llamadasRegistro)

        servidor.complete(Unit)
        advanceUntilIdle()

        assertNotNull(viewModel.estado.value.usuario)
        assertFalse(viewModel.estado.value.cargando)
    }
}
