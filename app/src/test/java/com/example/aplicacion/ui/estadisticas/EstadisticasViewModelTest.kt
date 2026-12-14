package com.example.aplicacion.ui.estadisticas

import com.example.aplicacion.data.repository.ErrorRemoto
import com.example.aplicacion.data.repository.MovimientosRepository
import com.example.aplicacion.domain.efectivo.CategoriaMovimiento
import com.example.aplicacion.domain.efectivo.Movimiento
import com.example.aplicacion.ui.auth.MainDispatcherRule
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class EstadisticasViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val hoy = LocalDate.of(2026, 12, 6)
    private var movimientos = listOf<Movimiento>()
    private var error: ErrorRemoto? = null
    private var cargas = 0

    private val repositorio = object : MovimientosRepository {
        override suspend fun cargar(uid: String): List<Movimiento> {
            cargas++
            error?.let { throw it }
            return movimientos
        }

        override suspend fun crear(uid: String, movimiento: Movimiento) =
            error("No se usa en Estadísticas")

        override suspend fun actualizar(uid: String, movimiento: Movimiento) =
            error("No se usa en Estadísticas")

        override suspend fun eliminar(uid: String, id: String) = error("No se usa en Estadísticas")
    }

    private val viewModel = EstadisticasViewModel(repositorio) { hoy }

    @Test
    fun cargaLosMovimientosYCalculaElMesActual() = runTest {
        movimientos = listOf(
            Movimiento("nomina", 100_000, hoy, CategoriaMovimiento.INGRESO),
            Movimiento("cena", 3_000, hoy, CategoriaMovimiento.COMIDA)
        )

        viewModel.cargar("ana")

        val estado = viewModel.estado.value as EstadisticasUiState.Cargada
        assertEquals(YearMonth.of(2026, 12), estado.resumen.mes)
        assertEquals(3_000L.toBigInteger(), estado.resumen.totalGastos)
        assertEquals(1, estado.resumen.gastosPorCategoria.size)
        assertEquals(12, estado.resumen.serieMensual.size)
        assertEquals(1, cargas)
    }

    @Test
    fun unErrorRemotoSeMuestraYPermiteReintentar() = runTest {
        error = ErrorRemoto("Sin conexión")
        viewModel.cargar("ana")
        assertEquals(EstadisticasUiState.Error("Sin conexión"), viewModel.estado.value)

        error = null
        movimientos = listOf(Movimiento("cena", 3_000, hoy, CategoriaMovimiento.COMIDA))
        viewModel.reintentar("ana")

        val estado = viewModel.estado.value as EstadisticasUiState.Cargada
        assertEquals(3_000L.toBigInteger(), estado.resumen.totalGastos)
        assertEquals(2, cargas)
    }

    @Test
    fun cambiarDeMesRecalculaSinVolverAConsultarElServidor() = runTest {
        movimientos = listOf(
            Movimiento("noviembre", 2_000, LocalDate.of(2026, 11, 20), CategoriaMovimiento.OCIO),
            Movimiento("diciembre", 3_000, hoy, CategoriaMovimiento.COMIDA)
        )
        viewModel.cargar("ana")

        viewModel.cambiarMes(YearMonth.of(2026, 11))

        val estado = viewModel.estado.value as EstadisticasUiState.Cargada
        assertEquals(YearMonth.of(2026, 11), estado.resumen.mes)
        assertEquals(2_000L.toBigInteger(), estado.resumen.totalGastos)
        assertEquals(1, cargas)
    }

    @Test
    fun cambiarDeUsuarioVuelveAlMesActualYRecarga() = runTest {
        movimientos = listOf(Movimiento("gasto", 1_000, hoy, CategoriaMovimiento.COMIDA))
        viewModel.cargar("ana")
        viewModel.cambiarMes(YearMonth.of(2026, 11))
        assertTrue(viewModel.estado.value is EstadisticasUiState.Cargada)

        viewModel.cargar("luis")

        val estado = viewModel.estado.value as EstadisticasUiState.Cargada
        assertEquals(YearMonth.of(2026, 12), estado.resumen.mes)
        assertEquals(2, cargas)
    }
}
