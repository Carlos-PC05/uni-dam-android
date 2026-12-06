package com.example.aplicacion.ui.movimientos

import com.example.aplicacion.data.repository.ErrorRemoto
import com.example.aplicacion.model.CategoriaMovimiento
import com.example.aplicacion.model.SaldoInicial
import com.example.aplicacion.ui.auth.MainDispatcherRule
import com.example.aplicacion.ui.inicio.FakeSaldoRepository
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NuevoMovimientoViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val fechaInicial = LocalDate.of(2026, 11, 15)
    private val hoy = LocalDate.of(2026, 12, 6)
    private val saldoRepository = FakeSaldoRepository()
    private val movimientoRepository = FakeMovimientoRepository()
    private var contadorIds = 0

    private fun crearViewModel(): NuevoMovimientoViewModel {
        return NuevoMovimientoViewModel(
            saldoRepository = saldoRepository,
            movimientoRepository = movimientoRepository,
            hoy = { hoy },
            ahoraMillis = { 123456L },
            generarId = {
                contadorIds++
                "mov-$contadorIds"
            }
        )
    }

    @Test
    fun sinSaldoInicialInformaSinFormulario() = runTest {
        val vm = crearViewModel()
        vm.cargarSiHaceFalta("ana")
        advanceUntilIdle()

        assertEquals(NuevoMovimientoUiState.SinSaldoInicial, vm.estado.value)
    }

    @Test
    fun rechazaImporteNoPositivoSinCategoriaFechaFueraDeRangoYNotaLarga() = runTest {
        saldoRepository.guardados["ana"] = SaldoInicial(100_000L, fechaInicial)
        val vm = crearViewModel()
        vm.cargarSiHaceFalta("ana")
        advanceUntilIdle()

        vm.cambiarImporte("0")
        vm.cambiarFecha(fechaInicial.minusDays(1))
        vm.cambiarNota("a".repeat(201))
        vm.guardar("ana")

        val formulario = vm.estado.value as NuevoMovimientoUiState.Formulario
        assertNotNull(formulario.errorImporte)
        assertNotNull(formulario.errorFecha)
        assertNotNull(formulario.errorCategoria)
        assertNotNull(formulario.errorNota)
        assertEquals(0, movimientoRepository.llamadasGuardado)
    }

    @Test
    fun guardaMovimientoValidoEnLimitesDeFechaYEmiteMesConfirmado() = runTest {
        saldoRepository.guardados["ana"] = SaldoInicial(100_000L, fechaInicial)
        val vm = crearViewModel()
        vm.cargarSiHaceFalta("ana")
        advanceUntilIdle()

        var mesEmitido: YearMonth? = null
        val colector = launch { mesEmitido = vm.guardado.first() }

        vm.cambiarImporte("500,25")
        vm.seleccionarCategoria(CategoriaMovimiento.INGRESO)
        vm.cambiarFecha(fechaInicial)
        vm.cambiarNota("  Nómina de noviembre  ")
        vm.guardar("ana")
        advanceUntilIdle()
        colector.join()

        assertEquals(YearMonth.of(2026, 11), mesEmitido)
        val guardados = movimientoRepository.guardados["ana"].orEmpty()
        assertEquals(1, guardados.size)
        assertEquals("mov-1", guardados.first().id)
        assertEquals(50_025L, guardados.first().centimos)
        assertEquals(fechaInicial, guardados.first().fecha)
        assertEquals(CategoriaMovimiento.INGRESO, guardados.first().categoria)
        assertEquals("Nómina de noviembre", guardados.first().nota)
    }

    @Test
    fun pulsarDosVecesSoloGuardaUnaVez() = runTest {
        saldoRepository.guardados["ana"] = SaldoInicial(100_000L, fechaInicial)
        val vm = crearViewModel()
        vm.cargarSiHaceFalta("ana")
        advanceUntilIdle()

        val servidor = CompletableDeferred<Unit>()
        movimientoRepository.esperaServidor = servidor

        vm.cambiarImporte("200")
        vm.seleccionarCategoria(CategoriaMovimiento.COMIDA)
        vm.guardar("ana")
        vm.guardar("ana")

        val mientrasGuarda = vm.estado.value as NuevoMovimientoUiState.Formulario
        assertTrue(mientrasGuarda.guardando)
        assertEquals(1, movimientoRepository.llamadasGuardado)

        servidor.complete(Unit)
        advanceUntilIdle()

        assertEquals(1, movimientoRepository.guardados["ana"].orEmpty().size)
    }

    @Test
    fun falloAlGuardarConservaElFormularioYReutilizaElMismoIdAlReintentar() = runTest {
        saldoRepository.guardados["ana"] = SaldoInicial(100_000L, fechaInicial)
        val vm = crearViewModel()
        vm.cargarSiHaceFalta("ana")
        advanceUntilIdle()

        movimientoRepository.errorGuardado = ErrorRemoto("No hay conexión.")
        vm.cambiarImporte("35,50")
        vm.seleccionarCategoria(CategoriaMovimiento.TRANSPORTE)
        vm.cambiarNota("Metro")
        vm.guardar("ana")
        advanceUntilIdle()

        val trasError = vm.estado.value as NuevoMovimientoUiState.Formulario
        assertEquals("No hay conexión.", trasError.errorGuardado)
        assertEquals("35,50", trasError.importe)
        assertEquals(CategoriaMovimiento.TRANSPORTE, trasError.categoria)
        assertEquals("Metro", trasError.nota)
        assertEquals("mov-1", trasError.idMovimiento)
        assertFalse(trasError.guardando)

        // Rotar o recomponer con el mismo uid no regenera el id ni borra el formulario
        vm.cargarSiHaceFalta("ana")
        advanceUntilIdle()
        assertEquals("mov-1", (vm.estado.value as NuevoMovimientoUiState.Formulario).idMovimiento)

        movimientoRepository.errorGuardado = null
        vm.guardar("ana")
        advanceUntilIdle()

        val lista = movimientoRepository.guardados["ana"].orEmpty()
        assertEquals(1, lista.size)
        assertEquals("mov-1", lista.first().id)
        assertNull((vm.estado.value as NuevoMovimientoUiState.Formulario).errorGuardado)
    }
}
