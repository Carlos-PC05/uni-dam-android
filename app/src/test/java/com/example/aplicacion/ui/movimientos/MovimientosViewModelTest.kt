package com.example.aplicacion.ui.movimientos

import androidx.lifecycle.SavedStateHandle
import com.example.aplicacion.data.repository.ErrorRemoto
import com.example.aplicacion.data.repository.MovimientosRepository
import com.example.aplicacion.domain.efectivo.CategoriaMovimiento
import com.example.aplicacion.domain.efectivo.Movimiento
import com.example.aplicacion.domain.efectivo.SaldoInicial
import com.example.aplicacion.ui.auth.MainDispatcherRule
import java.time.LocalDate
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class MovimientosViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val hoy = LocalDate.of(2026, 12, 6)
    private val saldo = SaldoInicial(100_000, hoy.minusDays(2))
    private val almacenados = mutableMapOf<String, Movimiento>()
    private val peticiones = mutableListOf<Movimiento>()
    private val confirmacion = CompletableDeferred<Unit>()
    private var perderRespuesta = false
    private val repositorio = object : MovimientosRepository {
        override suspend fun cargar(uid: String) = almacenados.values.toList()

        override suspend fun crear(uid: String, movimiento: Movimiento): Movimiento {
            peticiones += movimiento
            val guardado = almacenados.getOrPut(movimiento.id) { movimiento }
            confirmacion.await()
            if (perderRespuesta) throw ErrorRemoto("Sin conexión")
            return guardado
        }

        override suspend fun actualizar(uid: String, movimiento: Movimiento): Movimiento {
            if (movimiento.id !in almacenados) throw ErrorRemoto("No existe")
            almacenados[movimiento.id] = movimiento
            return movimiento
        }

        override suspend fun eliminar(uid: String, id: String) {
            almacenados.remove(id)
        }
    }
    private val estadoGuardado = SavedStateHandle()
    private val viewModel = MovimientosViewModel(repositorio, estadoGuardado) { hoy }

    @Test
    fun unGuardadoPendienteNoActualizaElListadoYElReintentoUsaElMismoId() = runTest {
        perderRespuesta = true
        viewModel.cargarSiHaceFalta("ana")
        viewModel.cambiarImporte("12,34")
        viewModel.cambiarCategoria(CategoriaMovimiento.INGRESO)
        viewModel.cambiarNota("Nómina")

        viewModel.guardar("ana", saldo)
        viewModel.guardar("ana", saldo)
        assertEquals(1, peticiones.size)
        assertTrue(listado().isEmpty())
        assertTrue(viewModel.estado.value.formulario.guardando)

        confirmacion.complete(Unit)
        assertEquals("Sin conexión", viewModel.estado.value.formulario.errorGuardado)
        assertEquals("12,34", viewModel.estado.value.formulario.importe)
        assertEquals("Nómina", viewModel.estado.value.formulario.nota)
        assertTrue(listado().isEmpty())

        perderRespuesta = false
        viewModel.guardar("ana", saldo)
        assertEquals(listOf(peticiones.first(), peticiones.first()), peticiones)
        assertEquals(1, almacenados.size)
        assertEquals(1_234L, listado().single().centimos)
    }

    @Test
    fun validaCentesimasYCualquierFechaEntreElSaldoYHoyInclusive() = runTest {
        viewModel.cargarSiHaceFalta("ana")
        viewModel.cambiarCategoria(CategoriaMovimiento.COMIDA)
        confirmacion.complete(Unit)

        for (importe in listOf("0", "-1", "12,345", "92233720368547758,08")) {
            viewModel.cambiarImporte(importe)
            viewModel.guardar("ana", saldo)
            assertNotNull(viewModel.estado.value.formulario.errorImporte)
        }
        viewModel.cambiarImporte("0,01")
        for (fecha in listOf(saldo.fecha.minusDays(1), hoy.plusDays(1))) {
            viewModel.cambiarFecha(fecha)
            viewModel.guardar("ana", saldo)
            assertNotNull(viewModel.estado.value.formulario.errorFecha)
        }
        assertTrue(peticiones.isEmpty())

        for (fecha in listOf(saldo.fecha, hoy)) {
            viewModel.cambiarImporte("0,01")
            viewModel.cambiarCategoria(CategoriaMovimiento.COMIDA)
            viewModel.cambiarFecha(fecha)
            viewModel.guardar("ana", saldo)
        }
        assertEquals(setOf(saldo.fecha, hoy), listado().map { it.fecha }.toSet())
        assertTrue(listado().all { it.centimos == 1L })
    }

    @Test
    fun elReintentoTrasRestaurarElViewModelRecuperaElFormularioYElId() = runTest {
        confirmacion.complete(Unit)
        perderRespuesta = true
        viewModel.cargarSiHaceFalta("ana")
        viewModel.cambiarImporte("12,34")
        viewModel.cambiarCategoria(CategoriaMovimiento.OCIO)
        viewModel.cambiarFecha(saldo.fecha)
        viewModel.cambiarNota("Cine")
        viewModel.guardar("ana", saldo)

        val restaurado = MovimientosViewModel(repositorio, estadoGuardado) { hoy }
        restaurado.cargarSiHaceFalta("ana")
        assertEquals("Cine", restaurado.estado.value.formulario.nota)
        perderRespuesta = false
        restaurado.guardar("ana", saldo)

        assertEquals(listOf(peticiones.first(), peticiones.first()), peticiones)
        assertEquals(1, almacenados.size)
    }

    @Test
    fun otraCuentaNoRecuperaElBorrador() = runTest {
        viewModel.cargarSiHaceFalta("ana")
        viewModel.cambiarImporte("12,34")
        viewModel.cambiarNota("Cine")

        val restaurado = MovimientosViewModel(repositorio, estadoGuardado) { hoy }
        restaurado.cargarSiHaceFalta("beto")

        assertEquals(FormularioMovimiento(hoy), restaurado.estado.value.formulario)
    }

    private fun listado() = (viewModel.estado.value.carga as CargaMovimientos.Cargada).movimientos
}
