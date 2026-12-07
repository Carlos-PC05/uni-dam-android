package com.example.aplicacion.ui.inicio

import com.example.aplicacion.data.repository.ErrorRemoto
import com.example.aplicacion.domain.efectivo.SaldoInicial
import com.example.aplicacion.ui.auth.MainDispatcherRule
import java.time.LocalDate
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class InicioViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val hoy = LocalDate.of(2026, 12, 3)
    private val repositorio = FakeSaldoRepository()
    private val efectivo = FakeEfectivoRepository()
    private val viewModel = InicioViewModel(repositorio, efectivo) { hoy }

    private fun cargarSinSaldo() {
        viewModel.cargarSiHaceFalta("ana")
    }

    @Test
    fun sinSaldoGuardadoMuestraElFormulario() = runTest {
        cargarSinSaldo()
        advanceUntilIdle()

        val estado = viewModel.estado.value
        assertTrue(estado is InicioUiState.Formulario)
    }

    @Test
    fun conSaldoGuardadoLoMuestraTrasReiniciar() = runTest {
        val saldo = SaldoInicial(150000, hoy.minusDays(3))
        repositorio.guardados["ana"] = saldo

        viewModel.cargarSiHaceFalta("ana")
        advanceUntilIdle()

        assertEquals(InicioUiState.Cargado(saldo), viewModel.estado.value)
    }

    @Test
    fun falloAlConsultarNoOfreceElFormularioYPermiteReintentar() = runTest {
        repositorio.errorCarga = ErrorRemoto("No hay conexión.")
        viewModel.cargarSiHaceFalta("ana")
        advanceUntilIdle()

        assertEquals(InicioUiState.ErrorCarga("No hay conexión."), viewModel.estado.value)
        viewModel.guardar("ana")
        assertEquals(0, repositorio.llamadasGuardado)
        assertEquals(InicioUiState.ErrorCarga("No hay conexión."), viewModel.estado.value)

        repositorio.errorCarga = null
        viewModel.reintentar("ana")
        advanceUntilIdle()

        assertTrue(viewModel.estado.value is InicioUiState.Formulario)
    }

    @Test
    fun guardaImportesPositivosNegativosYCeroConFechaActual() = runTest {
        val casos = listOf(
            Triple("1500,25", false, 150025L),
            Triple("30,50", true, -3050L),
            Triple("0", true, 0L)
        )
        for ((texto, negativo, centimos) in casos) {
            val repo = FakeSaldoRepository()
            val vm = InicioViewModel(repo, FakeEfectivoRepository()) { hoy }
            vm.cargarSiHaceFalta("ana")
            advanceUntilIdle()

            vm.cambiarSigno(negativo)
            vm.cambiarImporte(texto)
            vm.guardar("ana")
            advanceUntilIdle()

            val esperado = SaldoInicial(centimos, hoy)
            assertEquals(InicioUiState.Cargado(esperado), vm.estado.value)
            assertEquals(esperado, repo.guardados["ana"])
        }
    }

    @Test
    fun escribirSignoMenosEnElCampoSincronizaElSelectorNegativo() = runTest {
        cargarSinSaldo()
        advanceUntilIdle()

        viewModel.cambiarImporte("-30,50")
        val formulario = viewModel.estado.value as InicioUiState.Formulario
        assertTrue(formulario.negativo)
        assertEquals("30,50", formulario.importe)

        viewModel.guardar("ana")
        advanceUntilIdle()

        val esperado = SaldoInicial(-3050L, hoy)
        assertEquals(InicioUiState.Cargado(esperado), viewModel.estado.value)
        assertEquals(esperado, repositorio.guardados["ana"])
    }

    @Test
    fun rechazaImporteNoValidoSinGuardar() = runTest {
        cargarSinSaldo()
        advanceUntilIdle()

        for (invalido in listOf("10,999", "--30")) {
            viewModel.cambiarImporte(invalido)
            viewModel.guardar("ana")

            val formulario = viewModel.estado.value as InicioUiState.Formulario
            assertNotNull(formulario.errorImporte)
            assertEquals(0, repositorio.llamadasGuardado)
        }
    }

    @Test
    fun falloAlGuardarConservaElFormulario() = runTest {
        cargarSinSaldo()
        advanceUntilIdle()
        repositorio.errorGuardado = ErrorRemoto("No hay conexión.")

        viewModel.cambiarSigno(true)
        viewModel.cambiarImporte("250")
        viewModel.guardar("ana")
        advanceUntilIdle()

        val formulario = viewModel.estado.value as InicioUiState.Formulario
        assertEquals("No hay conexión.", formulario.errorGuardado)
        assertEquals("250", formulario.importe)
        assertTrue(formulario.negativo)
        assertFalse(formulario.guardando)
    }

    @Test
    fun recargarConElMismoUidNoBorraElFormularioTrasFalloDeGuardado() = runTest {
        cargarSinSaldo()
        advanceUntilIdle()
        repositorio.errorGuardado = ErrorRemoto("No hay conexión.")

        viewModel.cambiarSigno(true)
        viewModel.cambiarImporte("250")
        viewModel.guardar("ana")
        advanceUntilIdle()

        repositorio.errorCarga = ErrorRemoto("Sin red al rotar")
        viewModel.cargarSiHaceFalta("ana")
        advanceUntilIdle()

        assertEquals(1, repositorio.llamadasCarga)
        val formulario = viewModel.estado.value as InicioUiState.Formulario
        assertEquals("250", formulario.importe)
        assertTrue(formulario.negativo)
        assertEquals("No hay conexión.", formulario.errorGuardado)
    }

    @Test
    fun recargarMientrasGuardaNoInterfiereConElGuardado() = runTest {
        cargarSinSaldo()
        advanceUntilIdle()
        val servidor = CompletableDeferred<Unit>()
        repositorio.esperaServidor = servidor

        viewModel.cambiarImporte("100")
        viewModel.guardar("ana")
        viewModel.cargarSiHaceFalta("ana")

        assertEquals(1, repositorio.llamadasCarga)
        val mientrasGuarda = viewModel.estado.value as InicioUiState.Formulario
        assertTrue(mientrasGuarda.guardando)

        servidor.complete(Unit)
        advanceUntilIdle()

        assertEquals(InicioUiState.Cargado(SaldoInicial(10000L, hoy)), viewModel.estado.value)
    }

    @Test
    fun cambiarDeUsuarioRecargaElSaldoDelNuevoUsuario() = runTest {
        val saldoAna = SaldoInicial(50000L, hoy.minusDays(2))
        val saldoBeto = SaldoInicial(12000L, hoy.minusDays(1))
        repositorio.guardados["ana"] = saldoAna
        repositorio.guardados["beto"] = saldoBeto

        viewModel.cargarSiHaceFalta("ana")
        advanceUntilIdle()
        assertEquals(InicioUiState.Cargado(saldoAna), viewModel.estado.value)

        viewModel.cargarSiHaceFalta("beto")
        advanceUntilIdle()
        assertEquals(InicioUiState.Cargado(saldoBeto), viewModel.estado.value)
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

        val formulario = viewModel.estado.value as InicioUiState.Formulario
        assertTrue(formulario.guardando)
        assertEquals(1, repositorio.llamadasGuardado)

        servidor.complete(Unit)
        advanceUntilIdle()

        val cargado = viewModel.estado.value as InicioUiState.Cargado
        assertEquals(10000L, cargado.saldo.centimos)
    }

    @Test
    fun siOtroDispositivoYaLoGuardoMuestraElConfirmado() = runTest {
        cargarSinSaldo()
        advanceUntilIdle()
        val otro = SaldoInicial(99900, hoy.minusDays(10))
        repositorio.guardados["ana"] = otro

        viewModel.cambiarImporte("5")
        viewModel.guardar("ana")
        advanceUntilIdle()

        assertEquals(InicioUiState.Cargado(otro), viewModel.estado.value)
    }
}
