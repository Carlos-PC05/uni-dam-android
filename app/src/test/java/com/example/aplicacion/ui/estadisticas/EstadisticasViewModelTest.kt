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

        val estado = viewModel.estado.value as EstadisticasUiState.Cargada
        assertEquals(YearMonth.of(2026, 12), estado.resumen.mes)
        assertEquals(3_000L.toBigInteger(), estado.resumen.totalGastos)
        assertEquals(1, estado.resumen.gastosPorCategoria.size)
        assertEquals(12, estado.resumen.serieMensual.size)
        assertEquals(YearMonth.of(2026, 1), estado.evolucionInversiones.first().mes)
        assertEquals(100_000L.toBigInteger(), estado.evolucionInversiones.first().centimos)
        assertEquals(110_000L.toBigInteger(), estado.evolucionInversiones.last().centimos)
        assertEquals(1, cargas)
        assertEquals(1, cargasInversiones)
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
    fun unErrorAlCargarInversionesTambienSeMuestra() = runTest {
        errorInversiones = ErrorRemoto("No se pudieron cargar las inversiones")
        viewModel.cargar("ana")

        assertEquals(
            EstadisticasUiState.Error("No se pudieron cargar las inversiones"),
            viewModel.estado.value
        )
    }

    @Test
    fun cambiarDeMesRecalculaSinVolverAConsultarElServidor() = runTest {
        movimientos = listOf(
            Movimiento("noviembre", 2_000, LocalDate.of(2026, 11, 20), CategoriaMovimiento.OCIO),
            Movimiento("diciembre", 3_000, hoy, CategoriaMovimiento.COMIDA)
        )
        viewModel.cargar("ana")
        val evolucionAntes = (viewModel.estado.value as EstadisticasUiState.Cargada)
            .evolucionInversiones

        viewModel.cambiarMes(YearMonth.of(2026, 11))

        val estado = viewModel.estado.value as EstadisticasUiState.Cargada
        assertEquals(YearMonth.of(2026, 11), estado.resumen.mes)
        assertEquals(2_000L.toBigInteger(), estado.resumen.totalGastos)
        assertEquals(evolucionAntes, estado.evolucionInversiones)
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
        assertTrue(viewModel.estado.value is EstadisticasUiState.Cargada)

        inversiones = listOf(
            inversion(
                id = "luis",
                fechaCompra = LocalDate.of(2026, 2, 10),
                importeCompraCentimos = 200_000
            )
        )
        viewModel.cargar("luis")

        val estado = viewModel.estado.value as EstadisticasUiState.Cargada
        assertEquals(YearMonth.of(2026, 12), estado.resumen.mes)
        assertEquals(YearMonth.of(2026, 2), estado.evolucionInversiones.first().mes)
        assertEquals(200_000L.toBigInteger(), estado.evolucionInversiones.first().centimos)
        assertEquals(2, cargas)
        assertEquals(2, cargasInversiones)
    }
}
