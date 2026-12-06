package com.example.aplicacion.ui.movimientos

import com.example.aplicacion.data.repository.ErrorRemoto
import com.example.aplicacion.model.CategoriaMovimiento
import com.example.aplicacion.model.Movimiento
import com.example.aplicacion.model.SaldoInicial
import com.example.aplicacion.ui.auth.MainDispatcherRule
import com.example.aplicacion.ui.inicio.FakeSaldoRepository
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MovimientosViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val hoy = LocalDate.of(2026, 12, 6)
    private val saldoRepository = FakeSaldoRepository()
    private val movimientoRepository = FakeMovimientoRepository()
    private val viewModel by lazy { MovimientosViewModel(saldoRepository, movimientoRepository) { hoy } }

    @Test
    fun sinSaldoInicialMuestraAvisoYSeActualizaAlCrearlo() = runTest {
        viewModel.cargarSiHaceFalta("ana")
        advanceUntilIdle()

        assertEquals(MovimientosUiState.SinSaldoInicial, viewModel.estado.value)

        saldoRepository.crear("ana", SaldoInicial(100_000L, hoy))
        advanceUntilIdle()

        val cargado = viewModel.estado.value as MovimientosUiState.Cargado
        assertTrue(cargado.movimientosDelMes.isEmpty())
    }

    @Test
    fun listaMovimientosDelMesActualOrdenadosPorFechaYCreadoEnDescendente() = runTest {
        saldoRepository.guardados["ana"] = SaldoInicial(100_000L, LocalDate.of(2026, 11, 1))
        val mNov = Movimiento("m0", 1_000L, LocalDate.of(2026, 11, 20), CategoriaMovimiento.OCIO, "", 50L)
        val mDic1 = Movimiento("m1", 2_000L, LocalDate.of(2026, 12, 2), CategoriaMovimiento.COMIDA, "", 10L)
        val mDic2A = Movimiento("m2", 3_000L, LocalDate.of(2026, 12, 5), CategoriaMovimiento.INGRESO, "", 20L)
        val mDic2B = Movimiento("m3", 4_000L, LocalDate.of(2026, 12, 5), CategoriaMovimiento.SALUD, "", 30L)
        movimientoRepository.agregarDirecto("ana", mNov)
        movimientoRepository.agregarDirecto("ana", mDic1)
        movimientoRepository.agregarDirecto("ana", mDic2A)
        movimientoRepository.agregarDirecto("ana", mDic2B)

        viewModel.cargarSiHaceFalta("ana")
        advanceUntilIdle()

        val cargado = viewModel.estado.value as MovimientosUiState.Cargado
        assertEquals(YearMonth.of(2026, 12), cargado.mesSeleccionado)
        assertEquals(listOf(mDic2B, mDic2A, mDic1), cargado.movimientosDelMes)
    }

    @Test
    fun cambiaDeMesAcotadoAlRangoSaldoInicialYHoy() = runTest {
        saldoRepository.guardados["ana"] = SaldoInicial(10_000L, LocalDate.of(2026, 11, 10))
        val mNov = Movimiento("m0", 1_000L, LocalDate.of(2026, 11, 20), CategoriaMovimiento.TRANSPORTE, "", 1L)
        movimientoRepository.agregarDirecto("ana", mNov)

        viewModel.cargarSiHaceFalta("ana")
        advanceUntilIdle()

        viewModel.mesSiguiente()
        assertEquals(YearMonth.of(2026, 12), (viewModel.estado.value as MovimientosUiState.Cargado).mesSeleccionado)

        viewModel.mesAnterior()
        val noviembre = viewModel.estado.value as MovimientosUiState.Cargado
        assertEquals(YearMonth.of(2026, 11), noviembre.mesSeleccionado)
        assertEquals(listOf(mNov), noviembre.movimientosDelMes)

        viewModel.mesAnterior()
        assertEquals(YearMonth.of(2026, 11), (viewModel.estado.value as MovimientosUiState.Cargado).mesSeleccionado)
    }

    @Test
    fun alCrearMovimientoEnOtroMesSePosicionaEnEseMesYRefrescaLaLista() = runTest {
        saldoRepository.guardados["ana"] = SaldoInicial(100_000L, LocalDate.of(2026, 11, 1))
        viewModel.cargarSiHaceFalta("ana")
        advanceUntilIdle()

        val nuevo = Movimiento("m1", 50_000L, LocalDate.of(2026, 11, 15), CategoriaMovimiento.INGRESO, "Extra", 100L)
        movimientoRepository.crear("ana", nuevo)
        viewModel.seleccionarMes(YearMonth.of(2026, 11))
        advanceUntilIdle()

        val cargado = viewModel.estado.value as MovimientosUiState.Cargado
        assertEquals(YearMonth.of(2026, 11), cargado.mesSeleccionado)
        assertEquals(listOf(nuevo), cargado.movimientosDelMes)
    }

    @Test
    fun falloAlCargarMuestraErrorYPermiteReintentar() = runTest {
        saldoRepository.guardados["ana"] = SaldoInicial(10_000L, hoy)
        movimientoRepository.errorCarga = ErrorRemoto("Sin conexión.")

        viewModel.cargarSiHaceFalta("ana")
        advanceUntilIdle()

        assertEquals(MovimientosUiState.ErrorCarga("Sin conexión."), viewModel.estado.value)

        movimientoRepository.errorCarga = null
        viewModel.reintentar("ana")
        advanceUntilIdle()

        assertTrue(viewModel.estado.value is MovimientosUiState.Cargado)
    }

    @Test
    fun cambiarDeUsuarioRecargaSusPropiosMovimientos() = runTest {
        saldoRepository.guardados["ana"] = SaldoInicial(10_000L, hoy)
        saldoRepository.guardados["beto"] = SaldoInicial(20_000L, hoy)
        val mAna = Movimiento("a1", 500L, hoy, CategoriaMovimiento.COMIDA, "", 1L)
        val mBeto = Movimiento("b1", 900L, hoy, CategoriaMovimiento.OCIO, "", 2L)
        movimientoRepository.agregarDirecto("ana", mAna)
        movimientoRepository.agregarDirecto("beto", mBeto)

        viewModel.cargarSiHaceFalta("ana")
        advanceUntilIdle()
        assertEquals(listOf(mAna), (viewModel.estado.value as MovimientosUiState.Cargado).movimientosDelMes)

        viewModel.cargarSiHaceFalta("beto")
        advanceUntilIdle()
        assertEquals(listOf(mBeto), (viewModel.estado.value as MovimientosUiState.Cargado).movimientosDelMes)
    }
}
