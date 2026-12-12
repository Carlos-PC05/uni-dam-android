package com.example.aplicacion.ui.inversiones

import androidx.lifecycle.SavedStateHandle
import com.example.aplicacion.data.repository.ErrorRemoto
import com.example.aplicacion.data.repository.InversionNoEncontrada
import com.example.aplicacion.domain.efectivo.SaldoInicial
import com.example.aplicacion.domain.inversiones.Inversion
import com.example.aplicacion.domain.inversiones.CambioValoracion
import com.example.aplicacion.domain.inversiones.InversionesRepository
import com.example.aplicacion.domain.inversiones.MOTIVO_SIN_DESCUENTO
import com.example.aplicacion.domain.inversiones.TipoActivo
import com.example.aplicacion.domain.inversiones.Valoracion
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CorregirInversionViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val hoy = LocalDate.of(2026, 5, 10)
    private val diaSaldo = LocalDate.of(2026, 4, 1)
    private val saldo = SaldoParaDescuento.Disponible(SaldoInicial(centimos = 150_000L, fecha = diaSaldo))

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun inversionBase(
        id: String = "inv-1",
        fechaCompra: LocalDate = LocalDate.of(2026, 4, 10),
        importeCentimos: Long = 40_000L,
        descontarEfectivo: Boolean = true,
        valoracionesExtra: List<Valoracion> = emptyList()
    ): Inversion {
        val inicial = Valoracion(
            id = fechaCompra.toEpochDay().toString(),
            fecha = fechaCompra,
            centimos = importeCentimos
        )
        return Inversion(
            id = id,
            nombre = "ETF MSCI World",
            tipo = TipoActivo.FONDOS,
            fechaCompra = fechaCompra,
            importeCompraCentimos = importeCentimos,
            descontarEfectivo = descontarEfectivo,
            valoraciones = listOf(inicial) + valoracionesExtra
        )
    }

    @Test
    fun corregirImporteDescontadoDe400A500AvisaValoracionInicialYActualizaEfectivo() = runTest(dispatcher) {
        val repo = RepoControlado(mutableListOf(inversionBase(importeCentimos = 40_000L, descontarEfectivo = true)))
        val vm = InversionesViewModel(repo, SavedStateHandle()) { hoy }
        vm.cargarSiHaceFalta("uid-1")
        advanceUntilIdle()

        val original = (vm.estado.value.carga as CargaInversiones.Cargada).inversiones.single()
        vm.empezarEdicion(original)
        assertFalse(vm.estado.value.edicion!!.cambiaValoracionInicial)

        vm.cambiarImporteCompraEdicion("0")
        assertFalse(vm.estado.value.edicion!!.cambiaValoracionInicial)

        vm.cambiarImporteCompraEdicion("500,00")
        assertTrue(vm.estado.value.edicion!!.cambiaValoracionInicial)

        var recargasEfectivo = 0
        vm.guardarEdicion("uid-1", saldo) { recargasEfectivo++ }
        advanceUntilIdle()

        assertNull(vm.estado.value.edicion)
        assertEquals(1, recargasEfectivo)
        assertEquals(50_000L, repo.descuentoAcumulado)
        val actualizada = (vm.estado.value.carga as CargaInversiones.Cargada).inversiones.single()
        assertEquals(50_000L, actualizada.importeCompraCentimos)
        assertEquals(50_000L, actualizada.valoraciones.single().centimos)
    }

    @Test
    fun cambiarInterruptorDescuentoAplicaORevierteElDescuentoEnEfectivo() = runTest(dispatcher) {
        val repo = RepoControlado(mutableListOf(inversionBase(importeCentimos = 40_000L, descontarEfectivo = true)))
        val vm = InversionesViewModel(repo, SavedStateHandle()) { hoy }
        vm.cargarSiHaceFalta("uid-1")
        advanceUntilIdle()

        var recargas = 0
        // Apagar interruptor: revierte los 400 €
        vm.empezarEdicion((vm.estado.value.carga as CargaInversiones.Cargada).inversiones.single())
        vm.cambiarDescontarEfectivoEdicion(false)
        vm.guardarEdicion("uid-1", saldo) { recargas++ }
        advanceUntilIdle()

        assertEquals(0L, repo.descuentoAcumulado)
        assertEquals(1, recargas)

        // Encender interruptor de nuevo: vuelve a aplicar los 400 €
        vm.empezarEdicion((vm.estado.value.carga as CargaInversiones.Cargada).inversiones.single())
        vm.cambiarDescontarEfectivoEdicion(true)
        vm.guardarEdicion("uid-1", saldo) { recargas++ }
        advanceUntilIdle()

        assertEquals(40_000L, repo.descuentoAcumulado)
        assertEquals(2, recargas)
    }

    @Test
    fun rechazaFechasQueDejenValoracionesAnterioresODuplicadasSinEliminarlas() = runTest(dispatcher) {
        val fechaValSecundaria = LocalDate.of(2026, 4, 20)
        val valSecundaria = Valoracion(
            id = fechaValSecundaria.toEpochDay().toString(),
            fecha = fechaValSecundaria,
            centimos = 43_000L
        )
        val inv = inversionBase(
            fechaCompra = LocalDate.of(2026, 4, 10),
            valoracionesExtra = listOf(valSecundaria)
        )
        val repo = RepoControlado(mutableListOf(inv))
        val vm = InversionesViewModel(repo, SavedStateHandle()) { hoy }
        vm.cargarSiHaceFalta("uid-1")
        advanceUntilIdle()

        vm.empezarEdicion(inv)

        // Fecha posterior a una valoración existente
        vm.cambiarFechaCompraEdicion(LocalDate.of(2026, 4, 25))
        vm.guardarEdicion("uid-1", saldo)
        advanceUntilIdle()
        assertNotNull(vm.estado.value.edicion?.formulario?.errorFechaCompra)
        assertEquals(0, repo.llamadasActualizar)

        // Fecha duplicada con una valoración existente
        vm.cambiarFechaCompraEdicion(fechaValSecundaria)
        vm.guardarEdicion("uid-1", saldo)
        advanceUntilIdle()
        assertNotNull(vm.estado.value.edicion?.formulario?.errorFechaCompra)
        assertEquals(0, repo.llamadasActualizar)

        // Las dos valoraciones siguen intactas
        val enLista = (vm.estado.value.carga as CargaInversiones.Cargada).inversiones.single()
        assertEquals(2, enLista.valoraciones.size)
    }

    @Test
    fun rechazaDescuentoSiNuevaFechaEsAnteriorAlSaldoInicial() = runTest(dispatcher) {
        val inv = inversionBase(fechaCompra = LocalDate.of(2026, 4, 10), descontarEfectivo = false)
        val repo = RepoControlado(mutableListOf(inv))
        val vm = InversionesViewModel(repo, SavedStateHandle()) { hoy }
        vm.cargarSiHaceFalta("uid-1")
        advanceUntilIdle()

        vm.empezarEdicion(inv)
        vm.cambiarFechaCompraEdicion(diaSaldo.minusDays(1))
        vm.cambiarDescontarEfectivoEdicion(true)
        vm.guardarEdicion("uid-1", saldo)
        advanceUntilIdle()

        assertEquals(MOTIVO_SIN_DESCUENTO, vm.estado.value.edicion?.formulario?.errorDescuento)
        assertEquals(0, repo.llamadasActualizar)
    }

    @Test
    fun eliminarRevierteDescuentoUnaSolaVezInclusoTrasReintentoPorFalloRemoto() = runTest(dispatcher) {
        val inv = inversionBase(id = "inv-del", importeCentimos = 40_000L, descontarEfectivo = true)
        val repo = RepoControlado(mutableListOf(inv), fallarSiguienteEliminacion = true)
        val vm = InversionesViewModel(repo, SavedStateHandle()) { hoy }
        vm.cargarSiHaceFalta("uid-1")
        advanceUntilIdle()

        var recargas = 0
        // Primer intento falla tras haber aplicado en segundo plano o antes de confirmar
        vm.eliminar("uid-1", "inv-del") { recargas++ }
        advanceUntilIdle()
        assertTrue(vm.estado.value.eliminacion is EliminacionInversion.Fallida)

        // Reintento usa el mismo idOperacion y revierte el descuento exactamente una vez
        vm.eliminar("uid-1", "inv-del") { recargas++ }
        advanceUntilIdle()

        assertTrue(vm.estado.value.eliminacion is EliminacionInversion.Hecha)
        assertEquals(0L, repo.descuentoAcumulado)
        assertEquals(1, recargas)
        assertTrue((vm.estado.value.carga as CargaInversiones.Cargada).inversiones.isEmpty())
    }

    @Test
    fun retiraInversionSiYaNoExisteEnServidorAlGuardarEdicion() = runTest(dispatcher) {
        val inv = inversionBase(id = "inv-remota")
        val repo = RepoControlado(mutableListOf(inv), simularNoEncontradaAlActualizar = true)
        val vm = InversionesViewModel(repo, SavedStateHandle()) { hoy }
        vm.cargarSiHaceFalta("uid-1")
        advanceUntilIdle()

        vm.empezarEdicion(inv)
        vm.cambiarNombreEdicion("Nuevo nombre")
        vm.guardarEdicion("uid-1", saldo)
        advanceUntilIdle()

        assertNull(vm.estado.value.edicion)
        assertEquals("inv-remota", vm.estado.value.retirada)
        assertTrue((vm.estado.value.carga as CargaInversiones.Cargada).inversiones.isEmpty())
    }

    private class RepoControlado(
        private val items: MutableList<Inversion>,
        private var fallarSiguienteEliminacion: Boolean = false,
        private val simularNoEncontradaAlActualizar: Boolean = false
    ) : InversionesRepository {
        override suspend fun cambiarValoracion(uid: String, inversionId: String, cambio: CambioValoracion, idOperacion: String): Inversion =
            error("Esta prueba no modifica valoraciones")

        var descuentoAcumulado: Long = items.filter { it.descontarEfectivo }.sumOf { it.importeCompraCentimos }
        var llamadasActualizar = 0
        private val operacionesAplicadas = mutableSetOf<String>()

        override suspend fun cargar(uid: String): List<Inversion> = items.toList()

        override suspend fun crear(uid: String, inversion: Inversion): Inversion {
            items.add(inversion)
            if (inversion.descontarEfectivo) descuentoAcumulado += inversion.importeCompraCentimos
            return inversion
        }

        override suspend fun actualizar(uid: String, inversion: Inversion, idOperacion: String): Inversion {
            llamadasActualizar++
            if (simularNoEncontradaAlActualizar) throw InversionNoEncontrada()
            if (!operacionesAplicadas.add(idOperacion)) return items.first { it.id == inversion.id }

            val idx = items.indexOfFirst { it.id == inversion.id }
            val anterior = items[idx]
            val delta = (if (inversion.descontarEfectivo) inversion.importeCompraCentimos else 0L) -
                (if (anterior.descontarEfectivo) anterior.importeCompraCentimos else 0L)
            descuentoAcumulado += delta

            val diaAnterior = anterior.fechaCompra.toEpochDay()
            val diaNuevo = inversion.fechaCompra.toEpochDay()
            val valoraciones = inversion.valoraciones
                .filterNot { it.fecha.toEpochDay() == diaAnterior || it.fecha.toEpochDay() == diaNuevo } +
                Valoracion(diaNuevo.toString(), inversion.fechaCompra, inversion.importeCompraCentimos)

            val confirmada = inversion.copy(valoraciones = valoraciones.sortedBy { it.fecha })
            items[idx] = confirmada
            return confirmada
        }

        override suspend fun eliminar(uid: String, inversion: Inversion, idOperacion: String) {
            if (fallarSiguienteEliminacion) {
                fallarSiguienteEliminacion = false
                throw ErrorRemoto("Error de red temporal.")
            }
            if (!operacionesAplicadas.add(idOperacion)) return
            val borrada = items.find { it.id == inversion.id } ?: return
            if (borrada.descontarEfectivo) descuentoAcumulado -= borrada.importeCompraCentimos
            items.removeAll { it.id == inversion.id }
        }
    }

    @Test
    fun editarMientrasSeGuardaUnAltaConservaAmbasEnLaListaVigente() = runTest {
        val primera = inversionBase(id = "inv-1").copy(nombre = "ETF Original", descontarEfectivo = false)
        val segunda = inversionBase(id = "inv-2").copy(nombre = "Bono Nuevo", descontarEfectivo = false)
        val bloqueoCrear = CompletableDeferred<Unit>()
        val bloqueoEditar = CompletableDeferred<Unit>()
        val repo = object : InversionesRepository {
            override suspend fun cambiarValoracion(uid: String, inversionId: String, cambio: CambioValoracion, idOperacion: String): Inversion =
                error("Esta prueba no modifica valoraciones")

            override suspend fun cargar(uid: String) = listOf(primera)
            override suspend fun crear(uid: String, inversion: Inversion): Inversion {
                bloqueoCrear.await()
                return segunda
            }
            override suspend fun actualizar(uid: String, inversion: Inversion, idOperacion: String): Inversion {
                bloqueoEditar.await()
                return inversion
            }
            override suspend fun eliminar(uid: String, inversion: Inversion, idOperacion: String) = Unit
        }
        val vm = InversionesViewModel(repo, SavedStateHandle()) { hoy }
        vm.cargarSiHaceFalta("ana")
        advanceUntilIdle()

        // Lanzar alta de segunda inversión
        vm.cambiarNombre("Bono Nuevo")
        vm.cambiarTipo(TipoActivo.FONDOS)
        vm.cambiarImporteCompra("200")
        vm.guardar("ana")

        // Mientras el alta sigue en curso, abrir y guardar edición de la primera
        vm.empezarEdicion(primera)
        vm.cambiarNombreEdicion("ETF Editado")
        vm.guardarEdicion("ana")

        // Confirmar primero el alta y después la edición
        bloqueoCrear.complete(Unit)
        advanceUntilIdle()
        bloqueoEditar.complete(Unit)
        advanceUntilIdle()

        val cargada = vm.estado.value.carga as CargaInversiones.Cargada
        assertEquals(listOf("inv-1", "inv-2"), cargada.inversiones.map { it.id })
        assertEquals("ETF Editado", cargada.inversiones.first { it.id == "inv-1" }.nombre)
    }

    @Test
    fun eliminarMientrasSeGuardaUnAltaConservaElAltaConfirmada() = runTest {
        val primera = inversionBase(id = "inv-1").copy(nombre = "ETF Original", descontarEfectivo = false)
        val segunda = inversionBase(id = "inv-2").copy(nombre = "Bono Nuevo", descontarEfectivo = false)
        val bloqueoCrear = CompletableDeferred<Unit>()
        val bloqueoEliminar = CompletableDeferred<Unit>()
        val repo = object : InversionesRepository {
            override suspend fun cambiarValoracion(uid: String, inversionId: String, cambio: CambioValoracion, idOperacion: String): Inversion =
                error("Esta prueba no modifica valoraciones")

            override suspend fun cargar(uid: String) = listOf(primera)
            override suspend fun crear(uid: String, inversion: Inversion): Inversion {
                bloqueoCrear.await()
                return segunda
            }
            override suspend fun actualizar(uid: String, inversion: Inversion, idOperacion: String) = inversion
            override suspend fun eliminar(uid: String, inversion: Inversion, idOperacion: String) {
                bloqueoEliminar.await()
            }
        }
        val vm = InversionesViewModel(repo, SavedStateHandle()) { hoy }
        vm.cargarSiHaceFalta("ana")
        advanceUntilIdle()

        // Lanzar alta de segunda inversión
        vm.cambiarNombre("Bono Nuevo")
        vm.cambiarTipo(TipoActivo.FONDOS)
        vm.cambiarImporteCompra("200")
        vm.guardar("ana")

        // Mientras el alta está en curso, eliminar la primera
        vm.eliminar("ana", "inv-1")

        // Confirmar primero el alta y luego el borrado
        bloqueoCrear.complete(Unit)
        advanceUntilIdle()
        bloqueoEliminar.complete(Unit)
        advanceUntilIdle()

        val cargada = vm.estado.value.carga as CargaInversiones.Cargada
        assertEquals(listOf("inv-2"), cargada.inversiones.map { it.id })
    }

    @Test
    fun reintentarEdicionSinCambioDeEfectivoTrasErrorDeRedReutilizaIdOperacionSinPisado() = runTest {
        val original = inversionBase(id = "inv-1").copy(nombre = "ETF Original", descontarEfectivo = false)
        var fallarPrimeraVez = true
        val idsOperacionRecibidos = mutableListOf<String>()
        val repo = object : InversionesRepository {
            override suspend fun cambiarValoracion(uid: String, inversionId: String, cambio: CambioValoracion, idOperacion: String): Inversion =
                error("Esta prueba no modifica valoraciones")

            override suspend fun cargar(uid: String) = listOf(original)
            override suspend fun crear(uid: String, inversion: Inversion) = inversion
            override suspend fun actualizar(uid: String, inversion: Inversion, idOperacion: String): Inversion {
                idsOperacionRecibidos.add(idOperacion)
                if (fallarPrimeraVez) {
                    fallarPrimeraVez = false
                    // El servidor confirmó el cambio pero se perdió la respuesta en red
                    throw ErrorRemoto("Se perdió la conexión al confirmar.")
                }
                // En el reintento con el mismo idOperacion, el servidor devuelve el estado ya confirmado
                return inversion
            }
            override suspend fun eliminar(uid: String, inversion: Inversion, idOperacion: String) = Unit
        }
        val vm = InversionesViewModel(repo, SavedStateHandle()) { hoy }
        vm.cargarSiHaceFalta("ana")
        advanceUntilIdle()

        vm.empezarEdicion(original)
        vm.cambiarNombreEdicion("ETF Corregido")
        vm.guardarEdicion("ana")
        advanceUntilIdle()

        // Primer intento falló por red pero mantiene el mismo idOperacion
        assertEquals(1, idsOperacionRecibidos.size)
        assertEquals("Se perdió la conexión al confirmar.", vm.estado.value.edicion?.formulario?.errorGuardado)

        // Reintentar sin tocar los campos reutiliza exactamente el mismo idOperacion
        vm.guardarEdicion("ana")
        advanceUntilIdle()

        assertEquals(2, idsOperacionRecibidos.size)
        assertEquals(idsOperacionRecibidos[0], idsOperacionRecibidos[1])
        assertEquals(null, vm.estado.value.edicion)
        assertEquals("ETF Corregido", vm.estado.value.actualizada?.nombre)
    }
}