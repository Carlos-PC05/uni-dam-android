package com.example.aplicacion.ui.inversiones

import androidx.lifecycle.SavedStateHandle
import com.example.aplicacion.data.repository.ConflictoValoracion
import com.example.aplicacion.data.repository.ErrorRemoto
import com.example.aplicacion.data.repository.InversionNoEncontrada
import com.example.aplicacion.domain.efectivo.SaldoInicial
import com.example.aplicacion.domain.inversiones.Inversion
import com.example.aplicacion.domain.inversiones.CambioValoracion
import com.example.aplicacion.domain.inversiones.InversionesRepository
import com.example.aplicacion.domain.inversiones.MOTIVO_SIN_DESCUENTO
import com.example.aplicacion.domain.inversiones.MOTIVO_SIN_SALDO
import com.example.aplicacion.domain.inversiones.TipoActivo
import com.example.aplicacion.domain.inversiones.Valoracion
import java.time.LocalDate
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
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
class InversionesViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val hoy = LocalDate.of(2026, 5, 10)

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun guardaInversionConValoracionInicialYActualYActualizaLaLista() = runTest(dispatcher) {
        val repoFalso = FakeInversionesRepository()
        val viewModel = InversionesViewModel(repoFalso, SavedStateHandle()) { hoy }

        viewModel.cargarSiHaceFalta("uid-1")
        advanceUntilIdle()

        viewModel.cambiarNombre("ETF S&P 500")
        viewModel.cambiarTipo(TipoActivo.FONDOS)
        viewModel.cambiarFechaCompra(LocalDate.of(2026, 4, 1))
        viewModel.cambiarImporteCompra("2000,00")
        viewModel.cambiarIncluirValoracionActual(true)
        viewModel.cambiarImporteActual("2150,50")
        viewModel.cambiarFechaActual(hoy)

        viewModel.guardar("uid-1")
        advanceUntilIdle()

        val estado = viewModel.estado.value
        assertNotNull(estado.confirmada)
        assertEquals("ETF S&P 500", estado.confirmada?.nombre)
        assertEquals(2, estado.confirmada?.valoraciones?.size)
        assertEquals(215050L, estado.confirmada?.valorActualCentimos)
        assertFalse(estado.confirmada?.descontarEfectivo ?: true)
        assertEquals("", estado.formulario.nombre)
        assertNull(estado.formulario.tipo)
        assertTrue(estado.carga is CargaInversiones.Cargada)
        assertEquals(1, (estado.carga as CargaInversiones.Cargada).inversiones.size)
    }

    @Test
    fun conservaElBorradorSiElReintentoDevuelveLaVersionAnteriorGuardadaTrasTimeout() = runTest(dispatcher) {
        val repoFalso = FakeInversionesRepository(simularTimeoutQueGuardaEnSegundoPlano = true)
        val viewModel = InversionesViewModel(repoFalso, SavedStateHandle()) { hoy }

        viewModel.cargarSiHaceFalta("uid-1")
        advanceUntilIdle()

        viewModel.cambiarNombre("ETF S&P 500")
        viewModel.cambiarTipo(TipoActivo.FONDOS)
        viewModel.cambiarFechaCompra(LocalDate.of(2026, 4, 1))
        viewModel.cambiarImporteCompra("2000,00")

        // Primer intento falla por timeout, pero en servidor se acaba guardando
        viewModel.guardar("uid-1")
        advanceUntilIdle()
        assertNotNull(viewModel.estado.value.formulario.errorGuardado)

        // El usuario edita el formulario antes de reintentar
        viewModel.cambiarNombre("ETF MSCI World")
        viewModel.cambiarImporteCompra("2500,00")

        // Al reintentar, el repo devuelve la versión del primer intento con el mismo ID
        viewModel.guardar("uid-1")
        advanceUntilIdle()

        val estado = viewModel.estado.value
        assertEquals("ETF S&P 500", estado.confirmada?.nombre)
        // No se borra el borrador editado y se avisa al usuario
        assertEquals("ETF MSCI World", estado.formulario.nombre)
        assertEquals("2500,00", estado.formulario.importeCompra)
        assertNotNull(estado.formulario.errorGuardado)
    }

    @Test
    fun limpiaElTickerSiSeCambiaDeAccionesAOtroTipo() = runTest(dispatcher) {
        val viewModel = InversionesViewModel(FakeInversionesRepository(), SavedStateHandle()) { hoy }
        viewModel.cargarSiHaceFalta("uid-1")
        advanceUntilIdle()

        viewModel.cambiarTipo(TipoActivo.ACCIONES)
        viewModel.cambiarTicker("MSFT")
        assertEquals("MSFT", viewModel.estado.value.formulario.ticker)

        viewModel.cambiarTipo(TipoActivo.ORO)
        assertEquals("", viewModel.estado.value.formulario.ticker)
    }

    @Test
    fun muestraErroresDeValidacionSinLlamarAlRepositorioCuandoFaltanDatos() = runTest(dispatcher) {
        val repoFalso = FakeInversionesRepository()
        val viewModel = InversionesViewModel(repoFalso, SavedStateHandle()) { hoy }
        viewModel.cargarSiHaceFalta("uid-1")
        advanceUntilIdle()

        viewModel.guardar("uid-1")
        advanceUntilIdle()

        val formulario = viewModel.estado.value.formulario
        assertNotNull(formulario.errorNombre)
        assertNotNull(formulario.errorTipo)
        assertNotNull(formulario.errorImporteCompra)
        assertEquals(0, repoFalso.creadas.size)
    }

    // Saldo inicial de 1.300 € registrado el 1 de abril, ya cargado en Inicio
    private val saldo = SaldoParaDescuento.Disponible(SaldoInicial(130000, LocalDate.of(2026, 4, 1)))

    private fun rellenarCompra(viewModel: InversionesViewModel, fecha: LocalDate) {
        viewModel.cambiarNombre("ETF S&P 500")
        viewModel.cambiarTipo(TipoActivo.FONDOS)
        viewModel.cambiarFechaCompra(fecha)
        viewModel.cambiarImporteCompra("400,00")
    }

    @Test
    fun elInterruptorEmpiezaApagadoYSinTocarloNoSeDescuenta() = runTest(dispatcher) {
        val repoFalso = FakeInversionesRepository()
        val viewModel = InversionesViewModel(repoFalso, SavedStateHandle()) { hoy }
        viewModel.cargarSiHaceFalta("uid-1")
        advanceUntilIdle()
        assertFalse(viewModel.estado.value.formulario.descontarEfectivo)

        var avisos = 0
        rellenarCompra(viewModel, LocalDate.of(2026, 4, 1))
        viewModel.guardar("uid-1", saldo) { avisos++ }
        advanceUntilIdle()

        assertFalse(repoFalso.creadas.single().descontarEfectivo)
        assertEquals(0, avisos)
    }

    @Test
    fun conElInterruptorEncendidoEnviaElDescuentoYAvisaAInicio() = runTest(dispatcher) {
        val repoFalso = FakeInversionesRepository()
        val viewModel = InversionesViewModel(repoFalso, SavedStateHandle()) { hoy }
        viewModel.cargarSiHaceFalta("uid-1")
        advanceUntilIdle()

        var avisos = 0
        // Mismo día que el saldo inicial: se permite
        rellenarCompra(viewModel, LocalDate.of(2026, 4, 1))
        viewModel.cambiarDescontarEfectivo(true)
        viewModel.guardar("uid-1", saldo) { avisos++ }
        advanceUntilIdle()

        val guardada = repoFalso.creadas.single()
        assertTrue(guardada.descontarEfectivo)
        assertEquals(40000L, guardada.importeCompraCentimos)
        assertEquals(1, avisos)
        // Guardada sin cambios: el formulario vuelve a empezar, con el interruptor apagado
        assertFalse(viewModel.estado.value.formulario.descontarEfectivo)
    }

    @Test
    fun rechazaDescontarUnaCompraAnteriorAlSaldoInicialSinLlamarAlRepositorio() = runTest(dispatcher) {
        val repoFalso = FakeInversionesRepository()
        val viewModel = InversionesViewModel(repoFalso, SavedStateHandle()) { hoy }
        viewModel.cargarSiHaceFalta("uid-1")
        advanceUntilIdle()

        rellenarCompra(viewModel, LocalDate.of(2026, 3, 31))
        viewModel.cambiarDescontarEfectivo(true)
        viewModel.guardar("uid-1", saldo)
        advanceUntilIdle()

        assertEquals(MOTIVO_SIN_DESCUENTO, viewModel.estado.value.formulario.errorDescuento)
        assertEquals(0, repoFalso.creadas.size)

        // Cambiar la fecha quita el aviso y entonces sí se guarda
        viewModel.cambiarFechaCompra(LocalDate.of(2026, 4, 2))
        assertNull(viewModel.estado.value.formulario.errorDescuento)
        viewModel.guardar("uid-1", saldo)
        advanceUntilIdle()
        assertTrue(repoFalso.creadas.single().descontarEfectivo)
    }

    @Test
    fun sinSaldoInicialNoSePuedeDescontar() = runTest(dispatcher) {
        val repoFalso = FakeInversionesRepository()
        val viewModel = InversionesViewModel(repoFalso, SavedStateHandle()) { hoy }
        viewModel.cargarSiHaceFalta("uid-1")
        advanceUntilIdle()

        rellenarCompra(viewModel, LocalDate.of(2026, 4, 1))
        viewModel.cambiarDescontarEfectivo(true)
        viewModel.guardar("uid-1", SaldoParaDescuento.SinSaldo)
        advanceUntilIdle()

        assertEquals(MOTIVO_SIN_SALDO, viewModel.estado.value.formulario.errorDescuento)
        assertEquals(0, repoFalso.creadas.size)
    }

    @Test
    fun siFallaLaRespuestaElReintentoNoDescuentaDosVeces() = runTest(dispatcher) {
        val repoFalso = FakeInversionesRepository(simularTimeoutQueGuardaEnSegundoPlano = true)
        val viewModel = InversionesViewModel(repoFalso, SavedStateHandle()) { hoy }
        viewModel.cargarSiHaceFalta("uid-1")
        advanceUntilIdle()

        var avisos = 0
        rellenarCompra(viewModel, LocalDate.of(2026, 4, 1))
        viewModel.cambiarDescontarEfectivo(true)

        // Se guarda en el servidor pero la respuesta no llega: el formulario se conserva
        viewModel.guardar("uid-1", saldo) { avisos++ }
        advanceUntilIdle()
        assertNotNull(viewModel.estado.value.formulario.errorGuardado)
        assertTrue(viewModel.estado.value.formulario.descontarEfectivo)
        assertEquals(0, avisos)

        // El reintento usa el mismo id: no se crea otra compra y se avisa una sola vez
        viewModel.guardar("uid-1", saldo) { avisos++ }
        advanceUntilIdle()
        assertEquals(1, repoFalso.creadas.size)
        assertEquals(1, avisos)
        assertFalse(viewModel.estado.value.formulario.descontarEfectivo)
    }

    @Test
    fun mientrasCargaElSaldoNoSeDescuentaNiSeConfundeConNoTenerSaldo() = runTest(dispatcher) {
        val repoFalso = FakeInversionesRepository()
        val viewModel = InversionesViewModel(repoFalso, SavedStateHandle()) { hoy }
        viewModel.cargarSiHaceFalta("uid-1")
        advanceUntilIdle()

        rellenarCompra(viewModel, LocalDate.of(2026, 4, 1))
        viewModel.cambiarDescontarEfectivo(true)
        viewModel.guardar("uid-1", SaldoParaDescuento.Cargando)
        advanceUntilIdle()

        assertEquals(COMPROBANDO_SALDO, viewModel.estado.value.formulario.errorDescuento)
        assertEquals(0, repoFalso.creadas.size)
    }

    @Test
    fun siFallaLaConsultaDelSaldoPideReintentarYTrasCargarloSeGuarda() = runTest(dispatcher) {
        val repoFalso = FakeInversionesRepository()
        val viewModel = InversionesViewModel(repoFalso, SavedStateHandle()) { hoy }
        viewModel.cargarSiHaceFalta("uid-1")
        advanceUntilIdle()

        rellenarCompra(viewModel, LocalDate.of(2026, 4, 1))
        viewModel.cambiarDescontarEfectivo(true)
        viewModel.guardar("uid-1", SaldoParaDescuento.Error("No hay conexión."))
        advanceUntilIdle()

        // No dice que falte el saldo: dice que no se pudo comprobar
        assertEquals(SALDO_NO_COMPROBADO, viewModel.estado.value.formulario.errorDescuento)
        assertEquals(0, repoFalso.creadas.size)

        // Tras reintentar, el saldo llega y la misma compra se guarda con descuento
        viewModel.guardar("uid-1", saldo)
        advanceUntilIdle()
        assertTrue(repoFalso.creadas.single().descontarEfectivo)
    }

    @Test
    fun elMotivoDistingueCargaErrorAusenciaYFecha() {
        val dia = LocalDate.of(2026, 4, 1)
        assertEquals(COMPROBANDO_SALDO, SaldoParaDescuento.Cargando.motivoSinDescuento(dia))
        assertEquals(SALDO_NO_COMPROBADO, SaldoParaDescuento.Error("x").motivoSinDescuento(dia))
        assertEquals(MOTIVO_SIN_SALDO, SaldoParaDescuento.SinSaldo.motivoSinDescuento(dia))
        assertEquals(MOTIVO_SIN_DESCUENTO, saldo.motivoSinDescuento(dia.minusDays(1)))
        assertNull(saldo.motivoSinDescuento(dia))
    }
    @Test
    fun valoracionConservaFormularioEnErrorYActualizaElValorSoloAlConfirmarse() = runTest(dispatcher) {
        val repo = FakeInversionesRepository()
        val compra = hoy.minusDays(2)
        val inicial = Valoracion(compra.toEpochDay().toString(), compra, 40_000L)
        val inversion = Inversion("id", "Fondo", TipoActivo.FONDOS, compra, 40_000L,
            valoraciones = listOf(inicial))
        repo.creadas.add(inversion)
        val vm = InversionesViewModel(repo, SavedStateHandle()) { hoy }
        vm.cargarSiHaceFalta("uid-1")
        advanceUntilIdle()

        vm.abrirValoracion(inversion)
        vm.cambiarImporteValoracion("0,001")
        var recargas = 0
        vm.guardarValoracion("uid-1") { recargas++ }
        assertNotNull(vm.estado.value.valoracion?.error)
        assertFalse(vm.estado.value.valoracion!!.guardando)

        vm.cambiarImporteValoracion("0")
        repo.errorValoracion = "Sin conexión"
        vm.guardarValoracion("uid-1") { recargas++ }
        assertTrue(vm.estado.value.valoracion!!.guardando)
        advanceUntilIdle()
        assertEquals("0", vm.estado.value.valoracion?.importe)
        assertEquals(hoy, vm.estado.value.valoracion?.fecha)
        assertEquals("Sin conexión", vm.estado.value.valoracion?.error)
        assertEquals(0, recargas)
        assertEquals(0L, repo.creadas.single().valorActualCentimos)
        assertEquals(40_000L, (vm.estado.value.carga as CargaInversiones.Cargada).inversiones.single().valorActualCentimos)

        repo.errorValoracion = null
        vm.guardarValoracion("uid-1") { recargas++ }
        advanceUntilIdle()
        assertNull(vm.estado.value.valoracion)
        val actualizada = (vm.estado.value.carga as CargaInversiones.Cargada).inversiones.single()
        assertEquals(0L, actualizada.valorActualCentimos)
        assertEquals(0, recargas)

        vm.abrirValoracion(actualizada, actualizada.ultimaValoracion, eliminar = true)
        vm.guardarValoracion("uid-1") { recargas++ }
        advanceUntilIdle()
        val trasBorrar = (vm.estado.value.carga as CargaInversiones.Cargada).inversiones.single()
        assertEquals(40_000L, trasBorrar.valorActualCentimos)
        assertEquals(0, recargas)
    }

    @Test
    fun reabrirTrasUnConflictoUsaLaValoracionConfirmadaPorElServidor() = runTest(dispatcher) {
        val repo = FakeInversionesRepository()
        val inicial = Valoracion(hoy.toEpochDay().toString(), hoy, 40_000L)
        val inversion = Inversion("id", "Fondo", TipoActivo.FONDOS, hoy, 40_000L,
            valoraciones = listOf(inicial))
        repo.creadas.add(inversion)
        val vm = InversionesViewModel(repo, SavedStateHandle()) { hoy }
        vm.cargarSiHaceFalta("uid-1")
        advanceUntilIdle()

        vm.abrirValoracion(inversion, inicial)
        val remota = inicial.copy(centimos = 42_000L)
        repo.creadas[0] = inversion.copy(valoraciones = listOf(remota))
        vm.cambiarImporteValoracion("450")
        vm.guardarValoracion("uid-1") { error("No ha cambiado el efectivo") }
        advanceUntilIdle()

        val fresca = (vm.estado.value.carga as CargaInversiones.Cargada).inversiones.single()
        assertEquals(remota, fresca.ultimaValoracion)
        assertEquals("450", vm.estado.value.valoracion?.importe)
        assertNotNull(vm.estado.value.valoracion?.error)

        vm.cerrarValoracion()
        vm.abrirValoracion(fresca, fresca.ultimaValoracion)
        vm.cambiarImporteValoracion("450")
        vm.guardarValoracion("uid-1") { error("No ha cambiado el efectivo") }
        advanceUntilIdle()

        assertNull(vm.estado.value.valoracion)
        assertEquals(45_000L, repo.creadas.single().valorActualCentimos)
    }

    @Test
    fun alDesaparecerUnaInversionSeConservaElCambioConcurrenteDeOtra() = runTest(dispatcher) {
        val repo = FakeInversionesRepository()
        val inicial = Valoracion(hoy.toEpochDay().toString(), hoy, 40_000L)
        val inversion = Inversion("id", "Fondo", TipoActivo.FONDOS, hoy, 40_000L,
            descontarEfectivo = true, valoraciones = listOf(inicial))
        val otra = inversion.copy(id = "otra", descontarEfectivo = false)
        repo.creadas.addAll(listOf(inversion, otra))
        val vm = InversionesViewModel(repo, SavedStateHandle()) { hoy }
        vm.cargarSiHaceFalta("uid-1")
        advanceUntilIdle()

        val confirmacion = CompletableDeferred<Unit>()
        repo.esperaValoracion = confirmacion
        vm.abrirValoracion(inversion, inicial)
        var recargas = 0
        vm.guardarValoracion("uid-1") { recargas++ }
        advanceUntilIdle()
        vm.eliminar("uid-1", otra.id)
        advanceUntilIdle()
        repo.creadas.remove(inversion)
        confirmacion.complete(Unit)
        advanceUntilIdle()

        assertEquals(emptyList<Inversion>(), (vm.estado.value.carga as CargaInversiones.Cargada).inversiones)
        assertEquals(inversion.id, vm.estado.value.retirada)
        assertNull(vm.estado.value.valoracion)
        assertEquals(1, recargas)
    }

    private class FakeInversionesRepository(
        private var simularTimeoutQueGuardaEnSegundoPlano: Boolean = false
    ) : InversionesRepository {
        var errorValoracion: String? = null
        var esperaValoracion: CompletableDeferred<Unit>? = null
        private var ultimaOperacionValoracion: String? = null

        override suspend fun cambiarValoracion(
            uid: String,
            inversionId: String,
            cambio: CambioValoracion,
            idOperacion: String
        ): Inversion {
            esperaValoracion?.await()
            val indice = creadas.indexOfFirst { it.id == inversionId }
            if (indice < 0) throw InversionNoEncontrada()
            val inversion = creadas[indice]
            if (idOperacion == ultimaOperacionValoracion) return inversion

            cambio.error(inversion, cambio.nueva?.fecha ?: inversion.fechaCompra)?.let {
                throw ConflictoValoracion(it, inversion)
            }
            val actualizada = cambio.aplicar(inversion)
            creadas[indice] = actualizada
            ultimaOperacionValoracion = idOperacion
            errorValoracion?.let { throw ErrorRemoto(it) }
            return actualizada
        }

        val creadas = mutableListOf<Inversion>()

        override suspend fun cargar(uid: String): List<Inversion> = creadas.toList()

        override suspend fun crear(uid: String, inversion: Inversion): Inversion {
            val existente = creadas.find { it.id == inversion.id }
            if (existente != null) return existente
            val normalizada = inversion.copy(
                valoraciones = inversion.valoraciones.sortedWith(compareBy<Valoracion> { it.fecha }.thenBy { it.id })
            )
            creadas.add(normalizada)
            if (simularTimeoutQueGuardaEnSegundoPlano) {
                simularTimeoutQueGuardaEnSegundoPlano = false
                throw ErrorRemoto("Tiempo de espera agotado.")
            }
            return normalizada
        }

        override suspend fun actualizar(uid: String, inversion: Inversion, idOperacion: String): Inversion {
            val idx = creadas.indexOfFirst { it.id == inversion.id }
            if (idx >= 0) creadas[idx] = inversion
            return inversion
        }

        override suspend fun eliminar(uid: String, inversion: Inversion, idOperacion: String) {
            creadas.removeAll { it.id == inversion.id }
        }
    }
}

