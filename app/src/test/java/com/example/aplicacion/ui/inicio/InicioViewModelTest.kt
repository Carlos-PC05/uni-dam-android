package com.example.aplicacion.ui.inicio

import com.example.aplicacion.data.repository.ErrorRemoto
import com.example.aplicacion.model.CategoriaMovimiento
import com.example.aplicacion.model.Movimiento
import com.example.aplicacion.model.ResumenMensual
import com.example.aplicacion.model.SaldoInicial
import com.example.aplicacion.ui.auth.MainDispatcherRule
import com.example.aplicacion.ui.movimientos.FakeMovimientoRepository
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class InicioViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val hoy = LocalDate.of(2026, 12, 3)
    private val repositorio = FakeSaldoRepository()
    private val movimientos = FakeMovimientoRepository()
    private val viewModel by lazy { InicioViewModel(repositorio, movimientos) { hoy } }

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

        val cargado = viewModel.estado.value as InicioUiState.Cargado
        assertEquals(saldo, cargado.saldo)
        assertEquals(150000L, cargado.efectivoCentimos)
        assertEquals(YearMonth.of(2026, 12), cargado.mesSeleccionado)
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
            val movRepo = FakeMovimientoRepository()
            val vm = InicioViewModel(repo, movRepo) { hoy }
            vm.cargarSiHaceFalta("ana")
            advanceUntilIdle()

            vm.cambiarSigno(negativo)
            vm.cambiarImporte(texto)
            vm.guardar("ana")
            advanceUntilIdle()

            val esperado = SaldoInicial(centimos, hoy)
            val cargado = vm.estado.value as InicioUiState.Cargado
            assertEquals(esperado, cargado.saldo)
            assertEquals(centimos, cargado.efectivoCentimos)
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
        val cargado = viewModel.estado.value as InicioUiState.Cargado
        assertEquals(esperado, cargado.saldo)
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

        val cargado = viewModel.estado.value as InicioUiState.Cargado
        assertEquals(SaldoInicial(10000L, hoy), cargado.saldo)
    }

    @Test
    fun cambiarDeUsuarioRecargaElSaldoDelNuevoUsuario() = runTest {
        val saldoAna = SaldoInicial(50000L, hoy.minusDays(2))
        val saldoBeto = SaldoInicial(12000L, hoy.minusDays(1))
        repositorio.guardados["ana"] = saldoAna
        repositorio.guardados["beto"] = saldoBeto

        viewModel.cargarSiHaceFalta("ana")
        advanceUntilIdle()
        assertEquals(saldoAna, (viewModel.estado.value as InicioUiState.Cargado).saldo)

        viewModel.cargarSiHaceFalta("beto")
        advanceUntilIdle()
        assertEquals(saldoBeto, (viewModel.estado.value as InicioUiState.Cargado).saldo)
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

        val cargado = viewModel.estado.value as InicioUiState.Cargado
        assertEquals(otro, cargado.saldo)
    }

    @Test
    fun calculaEfectivoYResumenMensualConMovimientos() = runTest {
        repositorio.guardados["ana"] = SaldoInicial(100_000L, LocalDate.of(2026, 12, 1))
        movimientos.agregarDirecto(
            "ana",
            Movimiento("m1", 50_000L, LocalDate.of(2026, 12, 2), CategoriaMovimiento.INGRESO, "", 1L)
        )
        movimientos.agregarDirecto(
            "ana",
            Movimiento("m2", 20_000L, LocalDate.of(2026, 12, 3), CategoriaMovimiento.COMIDA, "", 2L)
        )

        viewModel.cargarSiHaceFalta("ana")
        advanceUntilIdle()

        val cargado = viewModel.estado.value as InicioUiState.Cargado
        assertEquals(130_000L, cargado.efectivoCentimos)
        assertEquals(
            ResumenMensual(YearMonth.of(2026, 12), 50_000L, 20_000L),
            cargado.resumenMensual
        )
        assertEquals(30_000L, cargado.resumenMensual.flujoCajaCentimos)
    }

    @Test
    fun permiteCambiarDeMesAcotadoYMesVacioMuestraCeros() = runTest {
        repositorio.guardados["ana"] = SaldoInicial(50_000L, LocalDate.of(2026, 10, 5))
        movimientos.agregarDirecto(
            "ana",
            Movimiento("m1", 10_000L, LocalDate.of(2026, 10, 10), CategoriaMovimiento.OCIO, "", 1L)
        )

        viewModel.cargarSiHaceFalta("ana")
        advanceUntilIdle()

        viewModel.mesSiguiente()
        assertEquals(YearMonth.of(2026, 12), (viewModel.estado.value as InicioUiState.Cargado).mesSeleccionado)

        viewModel.mesAnterior()
        val noviembre = viewModel.estado.value as InicioUiState.Cargado
        assertEquals(YearMonth.of(2026, 11), noviembre.mesSeleccionado)
        assertEquals(0L, noviembre.resumenMensual.ingresosCentimos)
        assertEquals(0L, noviembre.resumenMensual.gastosCentimos)
        assertEquals(0L, noviembre.resumenMensual.flujoCajaCentimos)

        viewModel.mesAnterior()
        val octubre = viewModel.estado.value as InicioUiState.Cargado
        assertEquals(YearMonth.of(2026, 10), octubre.mesSeleccionado)
        assertEquals(10_000L, octubre.resumenMensual.gastosCentimos)

        viewModel.mesAnterior()
        assertEquals(YearMonth.of(2026, 10), (viewModel.estado.value as InicioUiState.Cargado).mesSeleccionado)
    }

    @Test
    fun refrescaEfectivoYResumenTrasNuevoMovimientoConservandoElMesSeleccionado() = runTest {
        repositorio.guardados["ana"] = SaldoInicial(100_000L, LocalDate.of(2026, 11, 1))
        viewModel.cargarSiHaceFalta("ana")
        advanceUntilIdle()

        viewModel.mesAnterior()
        assertEquals(YearMonth.of(2026, 11), (viewModel.estado.value as InicioUiState.Cargado).mesSeleccionado)

        movimientos.crear(
            "ana",
            Movimiento("m1", 25_000L, LocalDate.of(2026, 11, 15), CategoriaMovimiento.INGRESO, "", 1L)
        )
        advanceUntilIdle()

        val cargado = viewModel.estado.value as InicioUiState.Cargado
        assertEquals(YearMonth.of(2026, 11), cargado.mesSeleccionado)
        assertEquals(125_000L, cargado.efectivoCentimos)
        assertEquals(25_000L, cargado.resumenMensual.ingresosCentimos)
    }

    @Test
    fun falloAlListarMovimientosMuestraErrorYPermiteReintentar() = runTest {
        repositorio.guardados["ana"] = SaldoInicial(10_000L, hoy)
        movimientos.errorCarga = ErrorRemoto("Sin conexión.")

        viewModel.cargarSiHaceFalta("ana")
        advanceUntilIdle()

        assertEquals(InicioUiState.ErrorCarga("Sin conexión."), viewModel.estado.value)

        movimientos.errorCarga = null
        viewModel.reintentar("ana")
        advanceUntilIdle()

        assertTrue(viewModel.estado.value is InicioUiState.Cargado)
    }
}
