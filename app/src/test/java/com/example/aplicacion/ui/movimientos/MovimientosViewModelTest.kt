package com.example.aplicacion.ui.movimientos

import androidx.lifecycle.SavedStateHandle
import com.example.aplicacion.data.repository.ErrorRemoto
import com.example.aplicacion.data.repository.MovimientoNoEncontrado
import com.example.aplicacion.data.repository.MovimientosRepository
import com.example.aplicacion.domain.efectivo.CategoriaMovimiento
import com.example.aplicacion.domain.efectivo.Movimiento
import com.example.aplicacion.domain.efectivo.SaldoInicial
import com.example.aplicacion.domain.efectivo.resumirEfectivo
import com.example.aplicacion.ui.auth.MainDispatcherRule
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
            actualizaciones += movimiento
            pausa?.await()
            if (fallarRemoto) throw ErrorRemoto("Sin conexión")
            if (movimiento.id !in almacenados) throw MovimientoNoEncontrado()
            almacenados[movimiento.id] = movimiento
            return movimiento
        }

        override suspend fun eliminar(uid: String, id: String) {
            eliminaciones += id
            pausa?.await()
            if (fallarRemoto) throw ErrorRemoto("Sin conexión")
            almacenados.remove(id)
        }
    }
    private val actualizaciones = mutableListOf<Movimiento>()
    private val eliminaciones = mutableListOf<String>()
    private var fallarRemoto = false
    // Si no es null, editar y eliminar esperan a que se complete (petición en curso)
    private var pausa: CompletableDeferred<Unit>? = null
    private val cena = Movimiento("cena", 3_000, hoy, CategoriaMovimiento.COMIDA, "Cena")
    private val nomina = Movimiento("nomina", 150_000, hoy.minusDays(1), CategoriaMovimiento.INGRESO)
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

    // EDICIÓN

    @Test
    fun editarSustituyeElMovimientoUnaVezYElResumenNoLoDuplica() = runTest {
        cargarConMovimientos()
        viewModel.empezarEdicion(cena)
        assertEquals(FormularioMovimiento(hoy, "30,00", CategoriaMovimiento.COMIDA, "Cena"), edicion().formulario)

        viewModel.cambiarImporteEdicion("50")
        viewModel.cambiarNotaEdicion("  ")
        viewModel.guardarEdicion("ana", saldo)

        val editado = cena.copy(centimos = 5_000, nota = null)
        assertEquals(listOf(editado), actualizaciones)
        assertEquals(listOf(editado, nomina), listado())
        assertNull(viewModel.estado.value.edicion)
        assertEquals(editado, viewModel.estado.value.actualizado)

        // Inicio calcula con la misma lista: el gasto cuenta 50 €, no 30 € + 50 €
        val resumen = resumirEfectivo(saldo, listado(), YearMonth.from(hoy))
        assertEquals(5_000L.toBigInteger(), resumen.gastos)
        assertEquals((100_000L + 150_000L - 5_000L).toBigInteger(), resumen.efectivo)
    }

    @Test
    fun mientrasSeGuardaUnaEdicionNoSeRepiteNiSePuedeEliminar() = runTest {
        cargarConMovimientos()
        val respuesta = CompletableDeferred<Unit>()
        pausa = respuesta
        viewModel.empezarEdicion(cena)
        viewModel.cambiarImporteEdicion("40")

        viewModel.guardarEdicion("ana", saldo)
        viewModel.guardarEdicion("ana", saldo)
        viewModel.cambiarImporteEdicion("1")
        viewModel.eliminar("ana", cena.id)
        assertTrue(edicion().formulario.guardando)
        assertEquals("40", edicion().formulario.importe)
        assertEquals(1, actualizaciones.size)
        assertTrue(eliminaciones.isEmpty())

        respuesta.complete(Unit)
        assertEquals(4_000L, listado().first { it.id == cena.id }.centimos)
        assertEquals(2, listado().size)
    }

    @Test
    fun editarAplicaLasMismasValidacionesQueCrear() = runTest {
        cargarConMovimientos()
        viewModel.empezarEdicion(cena)

        for (importe in listOf("", "0", "-1", "12,345", "abc")) {
            viewModel.cambiarImporteEdicion(importe)
            viewModel.guardarEdicion("ana", saldo)
            assertEquals("Introduce un importe positivo con hasta dos decimales.", edicion().formulario.errorImporte)
        }
        viewModel.cambiarImporteEdicion("10")
        for (fecha in listOf(saldo.fecha.minusDays(1), hoy.plusDays(1))) {
            viewModel.cambiarFechaEdicion(fecha)
            viewModel.guardarEdicion("ana", saldo)
            assertEquals("Elige una fecha entre el saldo inicial y hoy.", edicion().formulario.errorFecha)
        }
        viewModel.cambiarFechaEdicion(saldo.fecha)
        viewModel.cambiarNotaEdicion("a".repeat(501))
        viewModel.guardarEdicion("ana", saldo)
        assertEquals("La nota admite hasta 500 caracteres.", edicion().formulario.errorNota)

        assertTrue(actualizaciones.isEmpty())
        assertEquals(listOf(cena, nomina), listado())

        // Los límites inclusivos sí se aceptan
        viewModel.cambiarNotaEdicion("a".repeat(500))
        viewModel.guardarEdicion("ana", saldo)
        assertEquals(saldo.fecha, listado().first { it.id == cena.id }.fecha)
    }

    @Test
    fun unErrorRemotoAlEditarConservaElFormularioYNoAnunciaExito() = runTest {
        cargarConMovimientos()
        fallarRemoto = true
        viewModel.empezarEdicion(cena)
        viewModel.cambiarImporteEdicion("45,5")
        viewModel.cambiarCategoriaEdicion(CategoriaMovimiento.OCIO)
        viewModel.guardarEdicion("ana", saldo)

        val formulario = edicion().formulario
        assertEquals("Sin conexión", formulario.errorGuardado)
        assertEquals("45,5", formulario.importe)
        assertEquals(CategoriaMovimiento.OCIO, formulario.categoria)
        assertFalse(formulario.guardando)
        assertNull(viewModel.estado.value.actualizado)
        assertEquals(listOf(cena, nomina), listado())

        fallarRemoto = false
        viewModel.guardarEdicion("ana", saldo)
        assertEquals(cena.copy(centimos = 4_550, categoria = CategoriaMovimiento.OCIO), listado().first())
    }

    @Test
    fun editarUnMovimientoBorradoEnOtroDispositivoLoRetiraDeLaLista() = runTest {
        cargarConMovimientos()
        viewModel.empezarEdicion(cena)
        viewModel.cambiarImporteEdicion("40")
        almacenados.remove(cena.id) // Otro dispositivo lo borra
        viewModel.guardarEdicion("ana", saldo)

        assertEquals(listOf(nomina), listado())
        assertNull(viewModel.estado.value.edicion)
        assertNull(viewModel.estado.value.actualizado)
        assertEquals(cena.id, viewModel.estado.value.retirado)
        // El gasto deja de contar en Inicio
        assertEquals(0L.toBigInteger(), resumirEfectivo(saldo, listado(), YearMonth.from(hoy)).gastos)
    }

    @Test
    fun cancelarLaEdicionNoGuardaNadaNiTocaElBorradorDeCreacion() = runTest {
        cargarConMovimientos()
        viewModel.cambiarImporte("7")
        viewModel.empezarEdicion(cena)
        viewModel.cambiarImporteEdicion("99")
        viewModel.cancelarEdicion()

        assertNull(viewModel.estado.value.edicion)
        assertTrue(actualizaciones.isEmpty())
        assertEquals(listOf(cena, nomina), listado())
        assertEquals("7", viewModel.estado.value.formulario.importe)
    }

    // BORRADO

    @Test
    fun eliminarQuitaSoloEseMovimiento() = runTest {
        cargarConMovimientos()
        viewModel.eliminar("ana", cena.id)

        assertEquals(listOf(cena.id), eliminaciones)
        assertEquals(listOf(nomina), listado())
        assertEquals(Eliminacion.Hecha(cena.id), viewModel.estado.value.eliminacion)
        val resumen = resumirEfectivo(saldo, listado(), YearMonth.from(hoy))
        assertEquals(0L.toBigInteger(), resumen.gastos)
    }

    @Test
    fun unErrorRemotoAlEliminarConservaElMovimiento() = runTest {
        cargarConMovimientos()
        fallarRemoto = true
        viewModel.eliminar("ana", cena.id)

        assertEquals(Eliminacion.Fallida(cena.id, "Sin conexión"), viewModel.estado.value.eliminacion)
        assertEquals(listOf(cena, nomina), listado())
    }

    @Test
    fun mientrasSeEliminaNoSeRepiteLaPeticion() = runTest {
        cargarConMovimientos()
        val respuesta = CompletableDeferred<Unit>()
        pausa = respuesta
        viewModel.eliminar("ana", cena.id)
        viewModel.eliminar("ana", cena.id)
        viewModel.empezarEdicion(cena)

        assertEquals(Eliminacion.EnCurso(cena.id), viewModel.estado.value.eliminacion)
        assertNull(viewModel.estado.value.edicion)
        assertEquals(1, eliminaciones.size)

        respuesta.complete(Unit)
        assertEquals(listOf(nomina), listado())
    }

    @Test
    fun sustituirMovimientosPoneLaListaConfirmadaSoloParaElMismoUsuario() = runTest {
        cargarConMovimientos()
        val confirmada = listOf(cena.copy(centimos = 2_000))

        viewModel.sustituirMovimientos("beto", emptyList())
        assertEquals(2, listado().size)

        viewModel.sustituirMovimientos("ana", confirmada)
        assertEquals(confirmada, listado())
    }

    private fun cargarConMovimientos() {
        almacenados[cena.id] = cena
        almacenados[nomina.id] = nomina
        viewModel.cargarSiHaceFalta("ana")
    }

    private fun edicion() = checkNotNull(viewModel.estado.value.edicion)

    private fun listado() = (viewModel.estado.value.carga as CargaMovimientos.Cargada).movimientos
}
