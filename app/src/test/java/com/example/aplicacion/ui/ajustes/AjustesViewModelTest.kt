package com.example.aplicacion.ui.ajustes

import com.example.aplicacion.domain.recordatorio.HoraRecordatorio
import com.example.aplicacion.ui.auth.MainDispatcherRule
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AjustesViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repositorio = FakeRecordatorioRepository()
    private val viewModel = AjustesViewModel(repositorio)

    @Test
    fun empiezaDesactivadoYConLaHoraPredeterminada() = runTest {
        viewModel.cargar("ana")
        advanceUntilIdle()

        assertFalse(viewModel.estado.value.cargando)
        assertFalse(viewModel.estado.value.activo)
        assertEquals(HoraRecordatorio(20, 0), viewModel.estado.value.hora)
        assertNull(viewModel.estado.value.error)
    }

    @Test
    fun activarGuardaLaHoraElegida() = runTest {
        viewModel.cargar("ana")
        advanceUntilIdle()
        viewModel.cambiarHora("ana", 8, 30)
        advanceUntilIdle()

        viewModel.activar("ana")
        advanceUntilIdle()

        assertTrue(viewModel.estado.value.activo)
        assertEquals(HoraRecordatorio(8, 30), viewModel.estado.value.hora)
        assertEquals(listOf("ana" to HoraRecordatorio(8, 30)), repositorio.activaciones)
    }

    @Test
    fun cambiarLaHoraConElRecordatorioActivoLoMantieneActivado() = runTest {
        viewModel.cargar("ana")
        advanceUntilIdle()
        viewModel.activar("ana")
        advanceUntilIdle()

        viewModel.cambiarHora("ana", 21, 15)
        advanceUntilIdle()

        assertTrue(viewModel.estado.value.activo)
        assertEquals(HoraRecordatorio(21, 15), viewModel.estado.value.hora)
        assertEquals(listOf("ana" to HoraRecordatorio(21, 15)), repositorio.cambiosHora)
    }

    @Test
    fun desactivarConservaLaHoraElegida() = runTest {
        viewModel.cargar("ana")
        advanceUntilIdle()
        viewModel.cambiarHora("ana", 7, 45)
        advanceUntilIdle()
        viewModel.activar("ana")
        advanceUntilIdle()

        viewModel.desactivar("ana")
        advanceUntilIdle()

        assertFalse(viewModel.estado.value.activo)
        assertEquals(HoraRecordatorio(7, 45), viewModel.estado.value.hora)
        assertEquals(listOf("ana"), repositorio.desactivaciones)
    }

    @Test
    fun cadaUsuarioTieneSuPropiaConfiguracion() = runTest {
        repositorio.activar("ana", HoraRecordatorio(8, 0))

        viewModel.cargar("ana")
        advanceUntilIdle()
        assertTrue(viewModel.estado.value.activo)
        assertEquals(HoraRecordatorio(8, 0), viewModel.estado.value.hora)

        viewModel.cargar("beto")
        advanceUntilIdle()
        assertFalse(viewModel.estado.value.activo)
        assertEquals(HoraRecordatorio(20, 0), viewModel.estado.value.hora)
    }

    @Test
    fun siWorkManagerFallaAlActivarElInterruptorSigueApagado() = runTest {
        viewModel.cargar("ana")
        advanceUntilIdle()
        repositorio.falloAlActivar = true

        viewModel.activar("ana")
        advanceUntilIdle()

        assertFalse(viewModel.estado.value.activo)
        assertNotNull(viewModel.estado.value.error)
        assertFalse(repositorio.cargar("ana").activo)
    }

    @Test
    fun siFallaLaReprogramacionSeConservaLaHoraAnterior() = runTest {
        viewModel.cargar("ana")
        advanceUntilIdle()
        viewModel.activar("ana")
        advanceUntilIdle()
        repositorio.falloAlGuardarHora = true

        viewModel.cambiarHora("ana", 21, 15)
        advanceUntilIdle()

        assertEquals(HoraRecordatorio(20, 0), viewModel.estado.value.hora)
        assertNotNull(viewModel.estado.value.error)
        assertTrue(repositorio.cargar("ana").activo)
    }
}
