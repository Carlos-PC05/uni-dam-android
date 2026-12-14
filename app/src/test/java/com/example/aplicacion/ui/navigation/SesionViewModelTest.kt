package com.example.aplicacion.ui.navigation

import com.example.aplicacion.data.repository.AuthError
import com.example.aplicacion.domain.acceso.Usuario
import com.example.aplicacion.ui.ajustes.FakeRecordatorioRepository
import com.example.aplicacion.ui.auth.FakeAuthRepository
import com.example.aplicacion.ui.auth.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SesionViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repositorio = FakeAuthRepository()
    private val recordatorio = FakeRecordatorioRepository()
    private val ana = Usuario("uid-1", "Ana López", "ana@correo.com")

    @Test
    fun sinSesionAbiertaPideIniciarSesion() = runTest {
        val viewModel = SesionViewModel(repositorio, recordatorio)
        advanceUntilIdle()

        assertEquals(EstadoSesion.SinSesion, viewModel.estado.value)
    }

    @Test
    fun conSesionAbiertaEntraDirectamente() = runTest {
        repositorio.usuarioConectado = ana

        val viewModel = SesionViewModel(repositorio, recordatorio)
        advanceUntilIdle()

        assertEquals(EstadoSesion.Conectado(ana), viewModel.estado.value)
    }

    @Test
    fun falloDeRedMuestraErrorYPermiteReintentar() = runTest {
        repositorio.usuarioConectado = ana
        repositorio.error = AuthError("No hay conexión.")

        val viewModel = SesionViewModel(repositorio, recordatorio)
        advanceUntilIdle()
        assertEquals(EstadoSesion.Error("No hay conexión."), viewModel.estado.value)

        repositorio.error = null
        viewModel.comprobar()
        advanceUntilIdle()
        assertEquals(EstadoSesion.Conectado(ana), viewModel.estado.value)
    }

    @Test
    fun desdeElErrorSePuedeVolverAlLogin() = runTest {
        repositorio.usuarioConectado = ana
        repositorio.error = AuthError("Tu sesión ya no es válida. Vuelve a iniciar sesión.")
        val viewModel = SesionViewModel(repositorio, recordatorio)
        advanceUntilIdle()

        viewModel.salir()
        advanceUntilIdle()

        assertTrue(repositorio.sesionCerrada)
        assertEquals(EstadoSesion.SinSesion, viewModel.estado.value)
        assertEquals(1, recordatorio.cancelacionesTotales)
        assertTrue(recordatorio.cancelaciones.isEmpty())
    }

    @Test
    fun cerrarSesionYEntrarConOtraCuentaNoConservaLaAnterior() = runTest {
        repositorio.usuarioConectado = ana
        val viewModel = SesionViewModel(repositorio, recordatorio)
        advanceUntilIdle()
        assertEquals(EstadoSesion.Conectado(ana), viewModel.estado.value)

        viewModel.salir()
        advanceUntilIdle()

        assertTrue(repositorio.sesionCerrada)
        assertEquals(EstadoSesion.SinSesion, viewModel.estado.value)

        val beto = Usuario("uid-2", "Beto Ruiz", "beto@correo.com")
        viewModel.entrar(beto)

        assertEquals(EstadoSesion.Conectado(beto), viewModel.estado.value)
    }

    @Test
    fun entrarTrasElLoginMuestraLaPartePrivada() = runTest {
        val viewModel = SesionViewModel(repositorio, recordatorio)
        advanceUntilIdle()

        viewModel.entrar(ana)

        assertEquals(EstadoSesion.Conectado(ana), viewModel.estado.value)
    }

    @Test
    fun cerrarSesionCancelaElRecordatorioDeLaCuentaActual() = runTest {
        repositorio.usuarioConectado = ana
        val viewModel = SesionViewModel(repositorio, recordatorio)
        advanceUntilIdle()

        viewModel.salir()
        advanceUntilIdle()

        assertEquals(listOf("uid-1"), recordatorio.cancelaciones)
        assertEquals(0, recordatorio.cancelacionesTotales)
        assertFalse(recordatorio.cargar("uid-1").activo)
        assertTrue(repositorio.sesionCerrada)
        assertEquals(EstadoSesion.SinSesion, viewModel.estado.value)
    }

    @Test
    fun firebaseConservaLaSesionMientrasEsperaLaLimpiezaDelRecordatorio() = runTest {
        repositorio.usuarioConectado = ana
        val limpieza = CompletableDeferred<Unit>()
        recordatorio.antesDeCerrarSesion = { limpieza.await() }
        val viewModel = SesionViewModel(repositorio, recordatorio)
        advanceUntilIdle()

        viewModel.salir()
        advanceUntilIdle()

        assertFalse(repositorio.sesionCerrada)
        assertEquals(EstadoSesion.Conectado(ana), viewModel.estado.value)

        limpieza.complete(Unit)
        advanceUntilIdle()

        assertTrue(repositorio.sesionCerrada)
        assertEquals(EstadoSesion.SinSesion, viewModel.estado.value)
    }
}
