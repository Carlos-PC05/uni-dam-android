package com.example.aplicacion.ui.ajustes

import com.example.aplicacion.domain.recordatorio.HoraRecordatorio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AjustesViewModelTest {

    private val repositorio = FakeRecordatorioRepository()
    private val viewModel = AjustesViewModel(repositorio)

    @Test
    fun empiezaDesactivadoYConLaHoraPredeterminada() {
        viewModel.cargar("ana")

        assertEquals(
            AjustesUiState(activo = false, hora = HoraRecordatorio(20, 0)),
            viewModel.estado.value
        )
    }

    @Test
    fun activarGuardaLaHoraElegida() {
        viewModel.cargar("ana")
        viewModel.cambiarHora("ana", 8, 30)

        viewModel.activar("ana")

        assertTrue(viewModel.estado.value.activo)
        assertEquals(HoraRecordatorio(8, 30), viewModel.estado.value.hora)
        assertEquals(listOf("ana" to HoraRecordatorio(8, 30)), repositorio.activaciones)
    }

    @Test
    fun cambiarLaHoraConElRecordatorioActivoLoMantieneActivado() {
        viewModel.cargar("ana")
        viewModel.activar("ana")

        viewModel.cambiarHora("ana", 21, 15)

        assertTrue(viewModel.estado.value.activo)
        assertEquals(HoraRecordatorio(21, 15), viewModel.estado.value.hora)
        assertEquals(listOf("ana" to HoraRecordatorio(21, 15)), repositorio.cambiosHora)
    }

    @Test
    fun desactivarConservaLaHoraElegida() {
        viewModel.cargar("ana")
        viewModel.cambiarHora("ana", 7, 45)
        viewModel.activar("ana")

        viewModel.desactivar("ana")

        assertFalse(viewModel.estado.value.activo)
        assertEquals(HoraRecordatorio(7, 45), viewModel.estado.value.hora)
        assertEquals(listOf("ana"), repositorio.desactivaciones)
    }

    @Test
    fun cadaUsuarioTieneSuPropiaConfiguracion() {
        repositorio.activar("ana", HoraRecordatorio(8, 0))

        viewModel.cargar("ana")
        assertTrue(viewModel.estado.value.activo)
        assertEquals(HoraRecordatorio(8, 0), viewModel.estado.value.hora)

        viewModel.cargar("beto")
        assertFalse(viewModel.estado.value.activo)
        assertEquals(HoraRecordatorio(20, 0), viewModel.estado.value.hora)
    }
}
