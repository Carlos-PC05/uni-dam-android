package com.example.aplicacion.ui.inicio

import com.example.aplicacion.data.repository.EFECTIVO_CAMBIANDO
import com.example.aplicacion.data.repository.ErrorRemoto
import com.example.aplicacion.domain.efectivo.CategoriaMovimiento
import com.example.aplicacion.domain.efectivo.Movimiento
import com.example.aplicacion.domain.efectivo.SaldoInicial
import com.example.aplicacion.domain.efectivo.resumirEfectivo
import com.example.aplicacion.ui.auth.MainDispatcherRule
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class InicioViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val hoy = LocalDate.of(2026, 12, 3)
    private val repositorio = FakeSaldoRepository()
    private val efectivo = FakeEfectivoRepository()
    private val deuda = FakeDeudaRepository()
    private val viewModel = InicioViewModel(repositorio, efectivo, deuda) { hoy }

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
            val vm = InicioViewModel(repo, FakeEfectivoRepository(), FakeDeudaRepository()) { hoy }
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

    // CORREGIR SALDO INICIAL Y AJUSTAR EFECTIVO

    private val fechaSaldo = hoy.minusDays(10)

    private fun cargarConSaldo(centimos: Long) {
        repositorio.guardados["ana"] = SaldoInicial(centimos, fechaSaldo)
        // Sin movimientos: el efectivo calculado sin ajustes es el saldo inicial
        efectivo.saldo = SaldoInicial(centimos, fechaSaldo)
        viewModel.cargarSiHaceFalta("ana")
    }

    private fun guardarAjuste(texto: String, negativo: Boolean = false) {
        viewModel.abrir(OperacionEfectivo.AJUSTAR_EFECTIVO)
        viewModel.cambiarSigno(negativo)
        viewModel.cambiarImporte(texto)
        viewModel.guardarOperacion("ana")
    }

    private fun cargado() = viewModel.estado.value as InicioUiState.Cargado

    private fun formulario() = checkNotNull(cargado().formulario)

    @Test
    fun alCargarMuestraLosAjustesGuardados() = runTest {
        efectivo.ajustes = -5000
        cargarConSaldo(90000)
        advanceUntilIdle()

        assertEquals(InicioUiState.Cargado(SaldoInicial(90000, fechaSaldo), ajustes = -5000), viewModel.estado.value)
    }

    @Test
    fun corregirElSaldoMantieneSuFechaYSubeElEfectivo() = runTest {
        cargarConSaldo(100000)
        advanceUntilIdle()

        viewModel.abrir(OperacionEfectivo.CORREGIR_SALDO)
        assertEquals("1000,00", formulario().importe)
        assertFalse(formulario().negativo)

        viewModel.cambiarImporte("1100")
        viewModel.guardarOperacion("ana")
        advanceUntilIdle()

        val corregido = SaldoInicial(110000, fechaSaldo)
        assertEquals(
            InicioUiState.Cargado(corregido, confirmada = OperacionEfectivo.CORREGIR_SALDO),
            viewModel.estado.value
        )
        assertEquals(corregido, repositorio.guardados["ana"])
        // 1.000 € → 1.100 €: el efectivo sube 100 €
        assertEquals(110000L.toBigInteger(), resumirEfectivo(corregido, emptyList(), YearMonth.from(hoy)).efectivo)
    }

    @Test
    fun corregirUnSaldoNegativoAbreConElSignoNegativo() = runTest {
        cargarConSaldo(-3050)
        advanceUntilIdle()

        viewModel.abrir(OperacionEfectivo.CORREGIR_SALDO)

        assertEquals("30,50", formulario().importe)
        assertTrue(formulario().negativo)
    }

    @Test
    fun ajustarGuardaLaDiferenciaSinCambiarElFlujo() = runTest {
        cargarConSaldo(90000)
        advanceUntilIdle()

        // 900 € calculados y 850 € reales: se guarda −50 €
        guardarAjuste("850")
        advanceUntilIdle()

        val estado = cargado()
        assertEquals(-5000L, estado.ajustes)
        assertNull(estado.formulario)
        assertEquals(OperacionEfectivo.AJUSTAR_EFECTIVO, estado.confirmada)

        // Un gasto posterior de 20 € deja 830 €, y el flujo es el mismo que sin ajuste
        val gasto = listOf(Movimiento("taxi", 2000, hoy, CategoriaMovimiento.TRANSPORTE))
        val mes = YearMonth.from(hoy)
        val conAjuste = resumirEfectivo(estado.saldo, gasto, mes, estado.ajustes)
        val sinAjuste = resumirEfectivo(estado.saldo, gasto, mes)
        assertEquals(83000L.toBigInteger(), conAjuste.efectivo)
        assertEquals(sinAjuste.flujo, conAjuste.flujo)
    }

    @Test
    fun alCargarMuestraLosDescuentosDeCompras() = runTest {
        efectivo.descuentos = 40000
        cargarConSaldo(130000)
        advanceUntilIdle()

        assertEquals(
            InicioUiState.Cargado(SaldoInicial(130000, fechaSaldo), descuentos = 40000),
            viewModel.estado.value
        )
    }

    @Test
    fun ajustarTrasUnaCompraDescontadaParteDelEfectivoConDescuento() = runTest {
        efectivo.descuentos = 40000
        cargarConSaldo(130000)
        advanceUntilIdle()

        // 1.300 € − 400 € de compra = 900 € calculados; el real es 850 €
        guardarAjuste("850")
        advanceUntilIdle()

        val estado = cargado()
        assertEquals(-5000L, estado.ajustes)
        assertEquals(40000L, estado.descuentos)
        val mostrado = resumirEfectivo(estado.saldo, emptyList(), YearMonth.from(hoy), estado.ajustes, estado.descuentos)
        assertEquals(85000L.toBigInteger(), mostrado.efectivo)
    }

    @Test
    fun siOtroDispositivoCambiaLosMovimientosMuestraElImporteAjustado() = runTest {
        cargarConSaldo(90000)
        advanceUntilIdle()
        // Inicio tiene 900 € en memoria; otro dispositivo registra un gasto de 20 € (880 € en el servidor)
        val gasto = Movimiento("taxi", 2000, hoy, CategoriaMovimiento.TRANSPORTE)
        efectivo.movimientos = listOf(gasto)
        var confirmados: List<Movimiento>? = null

        viewModel.abrir(OperacionEfectivo.AJUSTAR_EFECTIVO)
        viewModel.cambiarImporte("850")
        viewModel.guardarOperacion("ana") { confirmados = it }
        advanceUntilIdle()

        // Se guarda −30 € sobre los 880 € del servidor, y la pantalla recibe esa misma lista
        val estado = cargado()
        assertEquals(-3000L, estado.ajustes)
        assertEquals(listOf(gasto), confirmados)
        val mostrado = resumirEfectivo(estado.saldo, checkNotNull(confirmados), YearMonth.from(hoy), estado.ajustes)
        assertEquals(85000L.toBigInteger(), mostrado.efectivo)
    }

    @Test
    fun siOtroDispositivoCorrigeElSaldoInicioUsaElConfirmado() = runTest {
        cargarConSaldo(90000)
        advanceUntilIdle()
        efectivo.saldo = SaldoInicial(100000, fechaSaldo)

        guardarAjuste("850")
        advanceUntilIdle()

        assertEquals(SaldoInicial(100000, fechaSaldo), cargado().saldo)
        assertEquals(-15000L, cargado().ajustes)
    }

    @Test
    fun ajustarAdmiteCeroYNegativos() = runTest {
        cargarConSaldo(1000)
        advanceUntilIdle()

        guardarAjuste("30", negativo = true)
        advanceUntilIdle()
        assertEquals(-3000L, efectivo.efectivo)
        assertEquals(efectivo.ajustes, cargado().ajustes)

        guardarAjuste("0")
        advanceUntilIdle()
        assertEquals(0L, efectivo.efectivo)
        assertEquals(efectivo.ajustes, cargado().ajustes)
    }

    @Test
    fun importeNoValidoNoLlamaAlServidor() = runTest {
        cargarConSaldo(90000)
        advanceUntilIdle()

        guardarAjuste("10,999")

        assertNotNull(formulario().errorImporte)
        assertTrue(efectivo.intentos.isEmpty())
    }

    @Test
    fun pulsarDosVecesSoloAjustaUnaVez() = runTest {
        cargarConSaldo(90000)
        advanceUntilIdle()
        val servidor = CompletableDeferred<Unit>()
        efectivo.esperaServidor = servidor

        guardarAjuste("850")
        viewModel.guardarOperacion("ana")
        // Mientras guarda no se puede cancelar ni cambiar lo escrito
        viewModel.cancelar()
        viewModel.cambiarImporte("700")

        assertTrue(formulario().guardando)
        assertEquals("850", formulario().importe)
        assertEquals(1, efectivo.intentos.size)

        servidor.complete(Unit)
        advanceUntilIdle()

        assertEquals(-5000L, cargado().ajustes)
    }

    @Test
    fun falloRemotoConservaElFormularioYElReintentoNoDuplica() = runTest {
        cargarConSaldo(90000)
        advanceUntilIdle()
        // El servidor guarda el ajuste, pero la respuesta se pierde
        efectivo.perderRespuesta = true

        guardarAjuste("850")
        advanceUntilIdle()

        assertEquals("Sin conexión", formulario().errorGuardado)
        assertEquals("850", formulario().importe)
        assertFalse(formulario().guardando)

        efectivo.perderRespuesta = false
        viewModel.guardarOperacion("ana")
        advanceUntilIdle()

        // Mismo id en los dos intentos: el ajuste se aplica una sola vez
        assertEquals(2, efectivo.intentos.size)
        assertEquals(efectivo.intentos[0], efectivo.intentos[1])
        assertEquals(-5000L, cargado().ajustes)
    }

    @Test
    fun cambiarElImporteTrasUnFalloEsOtroAjuste() = runTest {
        cargarConSaldo(90000)
        advanceUntilIdle()
        efectivo.errorAjuste = ErrorRemoto("Sin conexión")

        guardarAjuste("850")
        advanceUntilIdle()
        viewModel.cambiarImporte("800")
        efectivo.errorAjuste = null
        viewModel.guardarOperacion("ana")
        advanceUntilIdle()

        assertNotEquals(efectivo.intentos[0], efectivo.intentos[1])
        assertEquals(-10000L, cargado().ajustes)
    }

    @Test
    fun conflictoConOtroDispositivoMuestraElAviso() = runTest {
        cargarConSaldo(90000)
        advanceUntilIdle()
        efectivo.errorAjuste = ErrorRemoto(EFECTIVO_CAMBIANDO)

        guardarAjuste("850")
        advanceUntilIdle()

        assertEquals(EFECTIVO_CAMBIANDO, formulario().errorGuardado)
        assertEquals(0L, cargado().ajustes)
    }

    @Test
    fun falloAlCorregirConservaElFormularioYElSaldo() = runTest {
        cargarConSaldo(100000)
        advanceUntilIdle()
        repositorio.errorGuardado = ErrorRemoto("No hay conexión.")

        viewModel.abrir(OperacionEfectivo.CORREGIR_SALDO)
        viewModel.cambiarImporte("1100")
        viewModel.guardarOperacion("ana")
        advanceUntilIdle()

        assertEquals("No hay conexión.", formulario().errorGuardado)
        assertEquals("1100", formulario().importe)
        assertEquals(100000L, cargado().saldo.centimos)
    }

    @Test
    fun cancelarCierraElFormularioSinGuardar() = runTest {
        cargarConSaldo(90000)
        advanceUntilIdle()

        viewModel.abrir(OperacionEfectivo.AJUSTAR_EFECTIVO)
        viewModel.cambiarImporte("850")
        viewModel.cancelar()

        assertNull(cargado().formulario)
        assertTrue(efectivo.intentos.isEmpty())
        assertEquals(0, repositorio.llamadasCorreccion)
    }

    @Test
    fun recargarTotalesMarcaPendienteMientrasConsultaYRestaAlConfirmar() = runTest {
        cargarConSaldo(130000)
        advanceUntilIdle()

        val servidor = CompletableDeferred<Unit>()
        efectivo.esperaServidor = servidor
        efectivo.descuentos = 40000

        viewModel.recargarTotales("ana")
        assertTrue(cargado().recargandoTotales)

        servidor.complete(Unit)
        advanceUntilIdle()

        val estado = cargado()
        assertFalse(estado.recargandoTotales)
        assertFalse(estado.totalesPendientes)
        assertEquals(40000L, estado.descuentos)
        val mostrado = resumirEfectivo(estado.saldo, emptyList(), YearMonth.from(hoy), estado.ajustes, estado.descuentos)
        assertEquals(90000L.toBigInteger(), mostrado.efectivo)
    }

    @Test
    fun siFallaLaRecargaTrasUnaCompraAvisaYAlReintentarMuestraElEfectivoNuevo() = runTest {
        cargarConSaldo(130000)
        advanceUntilIdle()

        // La compra de 400 € ya está guardada, pero la lectura de los totales falla
        efectivo.descuentos = 40000
        efectivo.errorTotales = ErrorRemoto("Sin conexión")
        viewModel.recargarTotales("ana")
        advanceUntilIdle()
        assertTrue(cargado().totalesPendientes)
        assertEquals(0L, cargado().descuentos)

        // Vuelve la conexión y el usuario pulsa Actualizar
        efectivo.errorTotales = null
        viewModel.recargarTotales("ana")
        advanceUntilIdle()

        val estado = cargado()
        assertFalse(estado.totalesPendientes)
        val mostrado = resumirEfectivo(estado.saldo, emptyList(), YearMonth.from(hoy), estado.ajustes, estado.descuentos)
        assertEquals(90000L.toBigInteger(), mostrado.efectivo)
    }

    @Test
    fun volverAInicioReintentaLaRecargaPendiente() = runTest {
        cargarConSaldo(130000)
        advanceUntilIdle()
        efectivo.descuentos = 40000
        efectivo.errorTotales = ErrorRemoto("Sin conexión")
        viewModel.recargarTotales("ana")
        advanceUntilIdle()

        efectivo.errorTotales = null
        viewModel.cargarSiHaceFalta("ana")
        advanceUntilIdle()

        assertFalse(cargado().totalesPendientes)
        assertEquals(40000L, cargado().descuentos)
    }

    @Test
    fun unAjusteConfirmadoQuitaElAvisoDeTotalesPendientes() = runTest {
        cargarConSaldo(130000)
        advanceUntilIdle()
        efectivo.descuentos = 40000
        efectivo.errorTotales = ErrorRemoto("Sin conexión")
        viewModel.recargarTotales("ana")
        advanceUntilIdle()

        // El ajuste trae los descuentos del servidor: 900 € calculados y 850 € reales
        guardarAjuste("850")
        advanceUntilIdle()

        val estado = cargado()
        assertFalse(estado.totalesPendientes)
        assertEquals(40000L, estado.descuentos)
        assertEquals(-5000L, estado.ajustes)
    }

    // DEUDA TOTAL MANUAL

    @Test
    fun deudaInexistenteSeInterpretaComoCeroYSeCargaSiExiste() = runTest {
        cargarConSaldo(90000)
        advanceUntilIdle()
        assertEquals(0L, cargado().deudaCentimos)

        deuda.guardados["beto"] = 10000L
        repositorio.guardados["beto"] = SaldoInicial(90000, fechaSaldo)
        viewModel.cargarSiHaceFalta("beto")
        advanceUntilIdle()
        assertEquals(10000L, cargado().deudaCentimos)
    }

    @Test
    fun falloAlCargarDeudaNoBloqueaInicioYPermiteReintentarDeuda() = runTest {
        repositorio.guardados["ana"] = SaldoInicial(90000, fechaSaldo)
        deuda.errorCarga = ErrorRemoto("Error al consultar deuda")

        viewModel.cargarSiHaceFalta("ana")
        advanceUntilIdle()

        val conError = cargado()
        assertEquals(SaldoInicial(90000, fechaSaldo), conError.saldo)
        assertEquals("Error al consultar deuda", conError.errorDeuda)
        assertFalse(conError.cargandoDeuda)

        deuda.errorCarga = null
        deuda.guardados["ana"] = 25000L
        viewModel.reintentarDeuda("ana")
        advanceUntilIdle()

        val recuperado = cargado()
        assertEquals(25000L, recuperado.deudaCentimos)
        assertNull(recuperado.errorDeuda)
        assertFalse(recuperado.cargandoDeuda)
    }

    @Test
    fun falloAlConsultarDeudaTrasGuardarSaldoInicialNoRevierteElSaldoConfirmado() = runTest {
        cargarSinSaldo()
        advanceUntilIdle()
        deuda.errorCarga = ErrorRemoto("Error al consultar deuda")

        viewModel.cambiarImporte("1000")
        viewModel.guardar("ana")
        advanceUntilIdle()

        val estado = cargado()
        assertEquals(SaldoInicial(100000L, hoy), estado.saldo)
        assertEquals(1, repositorio.llamadasGuardado)
        assertEquals("Error al consultar deuda", estado.errorDeuda)

        deuda.errorCarga = null
        deuda.guardados["ana"] = 10000L
        viewModel.reintentarDeuda("ana")
        advanceUntilIdle()

        assertEquals(10000L, cargado().deudaCentimos)
        assertNull(cargado().errorDeuda)
    }

    @Test
    fun actualizarDeudaCeroOPositivaNoModificaEfectivoNiMovimientos() = runTest {
        cargarConSaldo(90000)
        advanceUntilIdle()

        viewModel.abrir(OperacionEfectivo.ACTUALIZAR_DEUDA)
        assertEquals("0,00", formulario().importe)
        assertFalse(formulario().negativo)

        viewModel.cambiarImporte("100")
        var movimientosConfirmadosLlamado = false
        viewModel.guardarOperacion("ana") { movimientosConfirmadosLlamado = true }
        advanceUntilIdle()

        val estado = cargado()
        assertEquals(10000L, estado.deudaCentimos)
        assertEquals(90000L, estado.saldo.centimos)
        assertEquals(0L, estado.ajustes)
        assertEquals(0L, estado.descuentos)
        assertEquals(OperacionEfectivo.ACTUALIZAR_DEUDA, estado.confirmada)
        assertFalse(movimientosConfirmadosLlamado)
        assertTrue(efectivo.intentos.isEmpty())

        // Actualizar deuda a cero
        viewModel.abrir(OperacionEfectivo.ACTUALIZAR_DEUDA)
        assertEquals("100,00", formulario().importe)
        viewModel.cambiarImporte("0")
        viewModel.guardarOperacion("ana")
        advanceUntilIdle()

        assertEquals(0L, cargado().deudaCentimos)
    }

    @Test
    fun rechazaDeudaNegativaOInvalidaSinLlamarAlServidor() = runTest {
        cargarConSaldo(90000)
        advanceUntilIdle()

        for (invalido in listOf("-50", "10,999", "")) {
            viewModel.abrir(OperacionEfectivo.ACTUALIZAR_DEUDA)
            viewModel.cambiarSigno(true)
            viewModel.cambiarImporte(invalido)
            viewModel.guardarOperacion("ana")

            assertNotNull(formulario().errorImporte)
            assertEquals(0, deuda.llamadasGuardado)
        }
    }

    @Test
    fun falloAlGuardarDeudaConservaElFormulario() = runTest {
        cargarConSaldo(90000)
        advanceUntilIdle()
        deuda.errorGuardado = ErrorRemoto("Sin conexión")

        viewModel.abrir(OperacionEfectivo.ACTUALIZAR_DEUDA)
        viewModel.cambiarImporte("150,50")
        viewModel.guardarOperacion("ana")
        advanceUntilIdle()

        assertEquals("Sin conexión", formulario().errorGuardado)
        assertEquals("150,50", formulario().importe)
        assertFalse(formulario().guardando)
        assertEquals(0L, cargado().deudaCentimos)
    }
}
