package com.example.aplicacion.ui.estadisticas

import com.example.aplicacion.data.repository.ErrorRemoto
import com.example.aplicacion.data.repository.MovimientosRepository
import com.example.aplicacion.domain.efectivo.CategoriaMovimiento
import com.example.aplicacion.domain.efectivo.Movimiento
import com.example.aplicacion.domain.inversiones.CambioValoracion
import com.example.aplicacion.domain.inversiones.Inversion
import com.example.aplicacion.domain.inversiones.InversionesRepository
import com.example.aplicacion.domain.inversiones.TipoActivo
import com.example.aplicacion.domain.inversiones.Valoracion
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
    private var inversiones = listOf<Inversion>()
    private var error: ErrorRemoto? = null
    private var errorInversiones: ErrorRemoto? = null
    private var cargas = 0
    private var cargasInversiones = 0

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

    private val inversionesRepositorio = object : InversionesRepository {
        override suspend fun cargar(uid: String): List<Inversion> {
            cargasInversiones++
            errorInversiones?.let { throw it }
            return inversiones
        }

        override suspend fun crear(uid: String, inversion: Inversion) =
            error("No se usa en Estadísticas")

        override suspend fun actualizar(uid: String, inversion: Inversion, idOperacion: String) =
            error("No se usa en Estadísticas")

        override suspend fun cambiarValoracion(
            uid: String,
            inversionId: String,
            cambio: CambioValoracion,
            idOperacion: String
        ) = error("No se usa en Estadísticas")

        override suspend fun eliminar(uid: String, inversion: Inversion, idOperacion: String) =
            error("No se usa en Estadísticas")
    }

    private val viewModel = EstadisticasViewModel(repositorio, inversionesRepositorio) { hoy }

    private fun inversion(
        id: String,
        fechaCompra: LocalDate,
        importeCompraCentimos: Long,
        valoraciones: List<Pair<LocalDate, Long>> = emptyList()
    ) = Inversion(
        id = id,
        nombre = id,
        tipo = TipoActivo.ACCIONES,
        fechaCompra = fechaCompra,
        importeCompraCentimos = importeCompraCentimos,
        valoraciones = valoraciones.mapIndexed { indice, (fecha, centimos) ->
            Valoracion("$id-$indice", fecha, centimos)
        }
    )

    private fun EstadisticasUiState.resumenCargado() =
        (movimientos as? CargaEstadisticas.Cargada)?.datos

    private fun EstadisticasUiState.evolucionCargada() =
        (inversiones as? CargaEstadisticas.Cargada)?.datos

    @Test
    fun cargaLosMovimientosYLaEvolucionDeInversiones() = runTest {
        movimientos = listOf(
            Movimiento("nomina", 100_000, hoy, CategoriaMovimiento.INGRESO),
            Movimiento("cena", 3_000, hoy, CategoriaMovimiento.COMIDA)
        )
        val compra = LocalDate.of(2026, 1, 10)
        inversiones = listOf(
            inversion(
                id = "acciones",
                fechaCompra = compra,
                importeCompraCentimos = 100_000,
                valoraciones = listOf(
                    compra to 100_000,
                    LocalDate.of(2026, 3, 15) to 110_000
                )
            )
        )

        viewModel.cargar("ana")

        val estado = viewModel.estado.value
        val resumen = checkNotNull(estado.resumenCargado())
        val evolucion = checkNotNull(estado.evolucionCargada())
        assertEquals(YearMonth.of(2026, 12), resumen.mes)
        assertEquals(3_000L.toBigInteger(), resumen.totalGastos)
        assertEquals(1, resumen.gastosPorCategoria.size)
        assertEquals(12, resumen.serieMensual.size)
        assertEquals(YearMonth.of(2026, 1), evolucion.first().mes)
        assertEquals(100_000L.toBigInteger(), evolucion.first().centimos)
        assertEquals(110_000L.toBigInteger(), evolucion.last().centimos)
        assertEquals(1, cargas)
        assertEquals(1, cargasInversiones)
    }

    @Test
    fun unErrorDeMovimientosNoOcultaLasInversionesYPermiteReintentar() = runTest {
        error = ErrorRemoto("Sin conexión")
        viewModel.cargar("ana")

        val conError = viewModel.estado.value
        assertEquals(CargaEstadisticas.Error("Sin conexión"), conError.movimientos)
        assertTrue(conError.inversiones is CargaEstadisticas.Cargada)

        error = null
        movimientos = listOf(Movimiento("cena", 3_000, hoy, CategoriaMovimiento.COMIDA))
        viewModel.reintentarMovimientos("ana")

        val recuperado = viewModel.estado.value
        assertEquals(3_000L.toBigInteger(), checkNotNull(recuperado.resumenCargado()).totalGastos)
        assertTrue(recuperado.inversiones is CargaEstadisticas.Cargada)
        assertEquals(2, cargas)
        assertEquals(1, cargasInversiones)
    }

    @Test
    fun unErrorDeInversionesNoOcultaLosMovimientosYPermiteReintentar() = runTest {
        movimientos = listOf(Movimiento("cena", 3_000, hoy, CategoriaMovimiento.COMIDA))
        errorInversiones = ErrorRemoto("No se pudieron cargar las inversiones")
        viewModel.cargar("ana")

        val conError = viewModel.estado.value
        assertEquals(3_000L.toBigInteger(), checkNotNull(conError.resumenCargado()).totalGastos)
        assertEquals(
            CargaEstadisticas.Error("No se pudieron cargar las inversiones"),
            conError.inversiones
        )

        errorInversiones = null
        inversiones = listOf(
            inversion(
                id = "acciones",
                fechaCompra = LocalDate.of(2026, 1, 10),
                importeCompraCentimos = 100_000
            )
        )
        viewModel.reintentarInversiones("ana")

        val recuperado = viewModel.estado.value
        assertEquals(3_000L.toBigInteger(), checkNotNull(recuperado.resumenCargado()).totalGastos)
        val evolucion = checkNotNull(recuperado.evolucionCargada())
        assertEquals(YearMonth.of(2026, 1), evolucion.first().mes)
        assertEquals(100_000L.toBigInteger(), evolucion.last().centimos)
        assertEquals(1, cargas)
        assertEquals(2, cargasInversiones)
    }

    @Test
    fun cambiarDeMesRecalculaSinVolverAConsultarElServidor() = runTest {
        movimientos = listOf(
            Movimiento("noviembre", 2_000, LocalDate.of(2026, 11, 20), CategoriaMovimiento.OCIO),
            Movimiento("diciembre", 3_000, hoy, CategoriaMovimiento.COMIDA)
        )
        viewModel.cargar("ana")
        val evolucionAntes = checkNotNull(viewModel.estado.value.evolucionCargada())

        viewModel.cambiarMes(YearMonth.of(2026, 11))

        val estado = viewModel.estado.value
        val resumen = checkNotNull(estado.resumenCargado())
        assertEquals(YearMonth.of(2026, 11), resumen.mes)
        assertEquals(2_000L.toBigInteger(), resumen.totalGastos)
        assertEquals(evolucionAntes, estado.evolucionCargada())
        assertEquals(1, cargas)
        assertEquals(1, cargasInversiones)
    }

    @Test
    fun cambiarDeUsuarioVuelveAlMesActualYRecargaLaEvolucion() = runTest {
        movimientos = listOf(Movimiento("gasto", 1_000, hoy, CategoriaMovimiento.COMIDA))
        inversiones = listOf(
            inversion(
                id = "ana",
                fechaCompra = LocalDate.of(2026, 1, 10),
                importeCompraCentimos = 100_000
            )
        )
        viewModel.cargar("ana")
        viewModel.cambiarMes(YearMonth.of(2026, 11))
        assertTrue(viewModel.estado.value.resumenCargado() != null)

        inversiones = listOf(
            inversion(
                id = "luis",
                fechaCompra = LocalDate.of(2026, 2, 10),
                importeCompraCentimos = 200_000
            )
        )
        viewModel.cargar("luis")

        val estado = viewModel.estado.value
        assertEquals(YearMonth.of(2026, 12), checkNotNull(estado.resumenCargado()).mes)
        val evolucion = checkNotNull(estado.evolucionCargada())
        assertEquals(YearMonth.of(2026, 2), evolucion.first().mes)
        assertEquals(200_000L.toBigInteger(), evolucion.first().centimos)
        assertEquals(2, cargas)
        assertEquals(2, cargasInversiones)
    }
}
