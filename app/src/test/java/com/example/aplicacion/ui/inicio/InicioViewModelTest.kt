package com.example.aplicacion.ui.inicio

import com.example.aplicacion.data.repository.ErrorRemoto
import com.example.aplicacion.model.SaldoInicial
import com.example.aplicacion.ui.auth.MainDispatcherRule
import java.time.LocalDate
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

class InicioViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repositorio = FakeSaldoRepository()
    private val viewModel = InicioViewModel(repositorio)
    private val hoy = LocalDate.now()

    private fun cargarSinSaldo() {
        viewModel.cargar("ana")
    }

    @Test
    fun sinSaldoGuardadoMuestraElFormulario() = runTest {
        cargarSinSaldo()
        advanceUntilIdle()

        val estado = viewModel.estado.value
        assertFalse(estado.cargando)
        assertNull(estado.errorCarga)
        assertNull(estado.saldo)
    }

    @Test
    fun conSaldoGuardadoLoMuestraTrasReiniciar() = runTest {
        val saldo = SaldoInicial(150000, hoy.minusDays(3))
        repositorio.guardado = saldo

        viewModel.cargar("ana")
        advanceUntilIdle()

        assertEquals(saldo, viewModel.estado.value.saldo)
    }

    @Test
    fun falloAlConsultarNoOfreceElFormularioYPermiteReintentar() = runTest {
        repositorio.errorCarga = ErrorRemoto("No hay conexión.")
        viewModel.cargar("ana")
        advanceUntilIdle()

        assertEquals("No hay conexión.", viewModel.estado.value.errorCarga)
        viewModel.guardar("ana")
        assertEquals(0, repositorio.llamadasGuardado)

        repositorio.errorCarga = null
        viewModel.cargar("ana")
        advanceUntilIdle()

        assertNull(viewModel.estado.value.errorCarga)
        assertFalse(viewModel.estado.value.cargando)
    }

    @Test
    fun guardaImportesPositivosNegativosYCero() = runTest {
        val casos = mapOf("1500,25" to 150025L, "-30" to -3000L, "0" to 0L)
        for ((texto, centimos) in casos) {
            val repo = FakeSaldoRepository()
            val vm = InicioViewModel(repo)
            vm.cargar("ana")
            advanceUntilIdle()

            vm.cambiarImporte(texto)
            vm.cambiarFecha(hoy)
            vm.guardar("ana")
            advanceUntilIdle()

            assertEquals(SaldoInicial(centimos, hoy), vm.estado.value.saldo)
            assertEquals(SaldoInicial(centimos, hoy), repo.guardado)
        }
    }

    @Test
    fun rechazaImporteNoValidoYFechaFuturaSinGuardar() = runTest {
        cargarSinSaldo()
        advanceUntilIdle()

        viewModel.cambiarImporte("10,999")
        viewModel.cambiarFecha(hoy.plusDays(1))
        viewModel.guardar("ana")

        val estado = viewModel.estado.value
        assertNotNull(estado.errorImporte)
        assertNotNull(estado.errorFecha)
        assertEquals(0, repositorio.llamadasGuardado)
    }

    @Test
    fun falloAlGuardarConservaElFormulario() = runTest {
        cargarSinSaldo()
        advanceUntilIdle()
        repositorio.errorGuardado = ErrorRemoto("No hay conexión.")

        viewModel.cambiarImporte("250")
        viewModel.cambiarFecha(hoy.minusDays(1))
        viewModel.guardar("ana")
        advanceUntilIdle()

        val estado = viewModel.estado.value
        assertEquals("No hay conexión.", estado.errorGuardado)
        assertEquals("250", estado.importe)
        assertEquals(hoy.minusDays(1), estado.fecha)
        assertNull(estado.saldo)
        assertFalse(estado.guardando)
    }

    @Test
    fun pulsarDosVecesSoloGuardaUnaVez() = runTest {
        cargarSinSaldo()
        advanceUntilIdle()
        val servidor = CompletableDeferred<Unit>()
        repositorio.esperaServidor = servidor

        viewModel.cambiarImporte("100")
        viewModel.guardar("ana")
        viewModel.guardar("ana")

        assertTrue(viewModel.estado.value.guardando)
        assertNull(viewModel.estado.value.saldo)
        assertEquals(1, repositorio.llamadasGuardado)

        servidor.complete(Unit)
        advanceUntilIdle()

        assertEquals(10000L, viewModel.estado.value.saldo?.centimos)
    }

    @Test
    fun siOtroDispositivoYaLoGuardoMuestraElConfirmado() = runTest {
        cargarSinSaldo()
        advanceUntilIdle()
        val otro = SaldoInicial(99900, hoy.minusDays(10))
        repositorio.guardado = otro

        viewModel.cambiarImporte("5")
        viewModel.guardar("ana")
        advanceUntilIdle()

        assertEquals(otro, viewModel.estado.value.saldo)
    }
}
