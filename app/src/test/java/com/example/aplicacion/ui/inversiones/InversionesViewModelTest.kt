package com.example.aplicacion.ui.inversiones

import androidx.lifecycle.SavedStateHandle
import com.example.aplicacion.domain.inversiones.Inversion
import com.example.aplicacion.domain.inversiones.InversionesRepository
import com.example.aplicacion.domain.inversiones.TipoActivo
import com.example.aplicacion.domain.inversiones.Valoracion
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class InversionesViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val hoy = LocalDate.of(2026, 5, 10)

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun guardaInversionConValoracionInicialYActualYActualizaLaLista() = runTest(dispatcher) {
        val repoFalso = FakeInversionesRepository()
        val viewModel = InversionesViewModel(repoFalso, SavedStateHandle()) { hoy }

        viewModel.cargarSiHaceFalta("uid-1")
        advanceUntilIdle()

        viewModel.cambiarNombre("ETF S&P 500")
        viewModel.cambiarTipo(TipoActivo.FONDOS)
        viewModel.cambiarFechaCompra(LocalDate.of(2026, 4, 1))
        viewModel.cambiarImporteCompra("2000,00")
        viewModel.cambiarIncluirValoracionActual(true)
        viewModel.cambiarImporteActual("2150,50")
        viewModel.cambiarFechaActual(hoy)

        viewModel.guardar("uid-1")
        advanceUntilIdle()

        val estado = viewModel.estado.value
        assertNotNull(estado.confirmada)
        assertEquals("ETF S&P 500", estado.confirmada?.nombre)
        assertEquals(2, estado.confirmada?.valoraciones?.size)
        assertEquals(215050L, estado.confirmada?.valorActualCentimos)
        assertFalse(estado.confirmada?.descontarEfectivo ?: true)
        assertEquals("", estado.formulario.nombre)
        assertNull(estado.formulario.tipo)
        assertTrue(estado.carga is CargaInversiones.Cargada)
        assertEquals(1, (estado.carga as CargaInversiones.Cargada).inversiones.size)
    }

    @Test
    fun limpiaElTickerSiSeCambiaDeAccionesAOtroTipo() = runTest(dispatcher) {
        val viewModel = InversionesViewModel(FakeInversionesRepository(), SavedStateHandle()) { hoy }
        viewModel.cargarSiHaceFalta("uid-1")
        advanceUntilIdle()

        viewModel.cambiarTipo(TipoActivo.ACCIONES)
        viewModel.cambiarTicker("MSFT")
        assertEquals("MSFT", viewModel.estado.value.formulario.ticker)

        viewModel.cambiarTipo(TipoActivo.ORO)
        assertEquals("", viewModel.estado.value.formulario.ticker)
    }

    @Test
    fun muestraErroresDeValidacionSinLlamarAlRepositorioCuandoFaltanDatos() = runTest(dispatcher) {
        val repoFalso = FakeInversionesRepository()
        val viewModel = InversionesViewModel(repoFalso, SavedStateHandle()) { hoy }
        viewModel.cargarSiHaceFalta("uid-1")
        advanceUntilIdle()

        viewModel.guardar("uid-1")
        advanceUntilIdle()

        val formulario = viewModel.estado.value.formulario
        assertNotNull(formulario.errorNombre)
        assertNotNull(formulario.errorTipo)
        assertNotNull(formulario.errorImporteCompra)
        assertEquals(0, repoFalso.creadas.size)
    }

    private class FakeInversionesRepository : InversionesRepository {
        val creadas = mutableListOf<Inversion>()

        override suspend fun cargar(uid: String): List<Inversion> = creadas.toList()

        override suspend fun crear(uid: String, inversion: Inversion): Inversion {
            val existente = creadas.find { it.id == inversion.id }
            if (existente != null) return existente
            val normalizada = inversion.copy(
                valoraciones = inversion.valoraciones.sortedWith(compareBy<Valoracion> { it.fecha }.thenBy { it.id })
            )
            creadas.add(normalizada)
            return normalizada
        }
    }
}
