package com.example.aplicacion.ui.auth

import com.example.aplicacion.data.repository.AuthError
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

class LoginViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repositorio = FakeAuthRepository()
    private val viewModel = LoginViewModel(repositorio)

    @Test
    fun camposVaciosMuestranErroresSinLlamarAFirebase() {
        viewModel.entrar()

        val estado = viewModel.estado.value
        assertNotNull(estado.errorCorreo)
        assertNotNull(estado.errorContrasena)
        assertEquals(0, repositorio.llamadasLogin)
    }

    @Test
    fun loginCorrectoDevuelveElUsuarioConElCorreoSinEspacios() = runTest {
        viewModel.cambiarCorreo("  ana@correo.com ")
        viewModel.cambiarContrasena("123456")

        viewModel.entrar()
        advanceUntilIdle()

        val estado = viewModel.estado.value
        assertEquals("ana@correo.com", repositorio.ultimoCorreo)
        assertEquals("ana@correo.com", estado.usuario?.correo)
        assertFalse(estado.cargando)
    }

    @Test
    fun credencialesIncorrectasConservanElFormulario() = runTest {
        repositorio.error = AuthError("Correo o contraseña incorrectos.")
        viewModel.cambiarCorreo("ana@correo.com")
        viewModel.cambiarContrasena("mala")

        viewModel.entrar()
        advanceUntilIdle()

        val estado = viewModel.estado.value
        assertEquals("Correo o contraseña incorrectos.", estado.mensajeError)
        assertEquals("ana@correo.com", estado.correo)
        assertEquals("mala", estado.contrasena)
        assertNull(estado.usuario)
        assertFalse(estado.cargando)
    }

    @Test
    fun noEntraHastaQueRespondeElServidorNiRepiteLaPeticion() = runTest {
        val servidor = CompletableDeferred<Unit>()
        repositorio.esperaServidor = servidor
        viewModel.cambiarCorreo("ana@correo.com")
        viewModel.cambiarContrasena("123456")

        viewModel.entrar()
        viewModel.entrar()

        assertTrue(viewModel.estado.value.cargando)
        assertNull(viewModel.estado.value.usuario)
        assertEquals(1, repositorio.llamadasLogin)

        servidor.complete(Unit)
        advanceUntilIdle()

        assertNotNull(viewModel.estado.value.usuario)
        assertFalse(viewModel.estado.value.cargando)
    }

    @Test
    fun recuperarContrasenaSinCorreoValidoNoLlamaAFirebase() {
        viewModel.cambiarCorreo("ana@")

        viewModel.recuperarContrasena()

        assertNotNull(viewModel.estado.value.errorCorreo)
        assertEquals(0, repositorio.llamadasRecuperacion)
    }

    @Test
    fun recuperarContrasenaMuestraElAvisoSinRevelarSiExisteLaCuenta() = runTest {
        viewModel.cambiarCorreo(" ana@correo.com ")

        viewModel.recuperarContrasena()
        advanceUntilIdle()

        assertEquals("ana@correo.com", repositorio.ultimoCorreo)
        assertEquals(AVISO_RECUPERACION, viewModel.estado.value.avisoRecuperacion)
        assertFalse(viewModel.estado.value.cargando)
    }

    @Test
    fun falloAlRecuperarMuestraElErrorYConservaElFormulario() = runTest {
        repositorio.error = AuthError("No hay conexión.")
        viewModel.cambiarCorreo("ana@correo.com")
        viewModel.cambiarContrasena("123456")

        viewModel.recuperarContrasena()
        advanceUntilIdle()

        val estado = viewModel.estado.value
        assertEquals("No hay conexión.", estado.mensajeError)
        assertNull(estado.avisoRecuperacion)
        assertEquals("ana@correo.com", estado.correo)
        assertEquals("123456", estado.contrasena)
        assertNull(estado.usuario)
    }

    @Test
    fun repetirLaRecuperacionLimpiaElAvisoAnterior() = runTest {
        viewModel.cambiarCorreo("ana@correo.com")
        viewModel.recuperarContrasena()
        advanceUntilIdle()
        assertEquals(AVISO_RECUPERACION, viewModel.estado.value.avisoRecuperacion)

        val servidor = CompletableDeferred<Unit>()
        repositorio.esperaServidor = servidor
        viewModel.recuperarContrasena()

        assertNull(viewModel.estado.value.avisoRecuperacion)
        assertTrue(viewModel.estado.value.cargando)

        servidor.complete(Unit)
        advanceUntilIdle()
        assertEquals(AVISO_RECUPERACION, viewModel.estado.value.avisoRecuperacion)
        assertEquals(2, repositorio.llamadasRecuperacion)
    }

    @Test
    fun escribirBorraElMensajeDeError() = runTest {
        repositorio.error = AuthError("No hay conexión.")
        viewModel.cambiarCorreo("ana@correo.com")
        viewModel.cambiarContrasena("123456")
        viewModel.entrar()
        advanceUntilIdle()

        viewModel.cambiarContrasena("1234567")

        assertNull(viewModel.estado.value.mensajeError)
    }
}
