package com.example.aplicacion

import androidx.lifecycle.SavedStateHandle
import com.example.aplicacion.data.repository.EfectivoConfirmado
import com.example.aplicacion.data.repository.EfectivoRepository
import com.example.aplicacion.data.repository.ErrorRemoto
import com.example.aplicacion.data.repository.InversionNoEncontrada
import com.example.aplicacion.data.repository.MovimientosRepository
import com.example.aplicacion.data.repository.TotalesEfectivo
import com.example.aplicacion.domain.acceso.Usuario
import com.example.aplicacion.domain.efectivo.CategoriaMovimiento
import com.example.aplicacion.domain.efectivo.Movimiento
import com.example.aplicacion.domain.efectivo.SaldoInicial
import com.example.aplicacion.domain.efectivo.calcularEstadisticas
import com.example.aplicacion.domain.efectivo.resumirEfectivo
import com.example.aplicacion.domain.efectivo.resumirPatrimonio
import com.example.aplicacion.domain.efectivo.totalAjustesTras
import com.example.aplicacion.domain.inversiones.CambioValoracion
import com.example.aplicacion.domain.inversiones.Inversion
import com.example.aplicacion.domain.inversiones.InversionesRepository
import com.example.aplicacion.domain.inversiones.TipoActivo
import com.example.aplicacion.domain.inversiones.Valoracion
import com.example.aplicacion.domain.inversiones.calcularDistribucionInversiones
import com.example.aplicacion.domain.inversiones.calcularEvolucionInversiones
import com.example.aplicacion.domain.recordatorio.HoraRecordatorio
import com.example.aplicacion.ui.ajustes.AjustesViewModel
import com.example.aplicacion.ui.ajustes.FakeRecordatorioRepository
import com.example.aplicacion.ui.auth.FakeAuthRepository
import com.example.aplicacion.ui.auth.MainDispatcherRule
import com.example.aplicacion.ui.auth.RegistroViewModel
import com.example.aplicacion.ui.estadisticas.CargaEstadisticas
import com.example.aplicacion.ui.estadisticas.EstadisticasViewModel
import com.example.aplicacion.ui.inicio.FakeDeudaRepository
import com.example.aplicacion.ui.inicio.FakeEfectivoRepository
import com.example.aplicacion.ui.inicio.FakeSaldoRepository
import com.example.aplicacion.ui.inicio.InicioUiState
import com.example.aplicacion.ui.inicio.InicioViewModel
import com.example.aplicacion.ui.inicio.OperacionEfectivo
import com.example.aplicacion.ui.inversiones.CargaInversiones
import com.example.aplicacion.ui.inversiones.InversionesViewModel
import com.example.aplicacion.ui.inversiones.SaldoParaDescuento
import com.example.aplicacion.ui.movimientos.CargaMovimientos
import com.example.aplicacion.ui.movimientos.MovimientosViewModel
import com.example.aplicacion.ui.navigation.EstadoSesion
import com.example.aplicacion.ui.navigation.SesionViewModel
import java.math.BigInteger
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * Validación integrada de los cálculos del SRS (§4.3) y del recorrido completo
 * entre ViewModels (registro → saldo → movimientos → inversiones/valoraciones →
 * gráficos → deuda/patrimonio → recordatorio → cierre y recuperación).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ValidacionIntegradaSrsTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val hoy = LocalDate.of(2026, 12, 15)
    private val mesActual = YearMonth.from(hoy)

    @Test
    fun todosLosEjemplosDeCalculoDelSrsYActualizacionesSinContaminarFlujo() {
        val saldo = SaldoInicial(100_000L, hoy.minusDays(5))
        val nomina = Movimiento("m1", 50_000L, hoy.minusDays(2), CategoriaMovimiento.INGRESO, "Nómina")
        val comida = Movimiento("m2", 20_000L, hoy.minusDays(1), CategoriaMovimiento.COMIDA)
        val movimientos = listOf(nomina, comida)

        // 1. Saldo inicial 1.000 €, ingreso 500 € y gasto 200 € → efectivo 1.300 €; flujo +300 €
        val resumenBase = resumirEfectivo(saldo, movimientos, mesActual)
        assertEquals(130_000L.toBigInteger(), resumenBase.efectivo)
        assertEquals(30_000L.toBigInteger(), resumenBase.flujo)

        // 2. Compra descontada de 400 € y valoración de 450 € → efectivo 900 €; inversiones 450 €; flujo +300 €
        val compra400 = Inversion(
            id = "inv-1",
            nombre = "ETF S&P 500",
            tipo = TipoActivo.FONDOS,
            fechaCompra = hoy.minusDays(1),
            importeCompraCentimos = 40_000L,
            descontarEfectivo = true,
            valoraciones = listOf(
                Valoracion("d1", hoy.minusDays(1), 40_000L),
                Valoracion("d2", hoy, 45_000L)
            )
        )
        val resumenConCompra = resumirEfectivo(saldo, movimientos, mesActual, descuentos = 40_000L)
        assertEquals(90_000L.toBigInteger(), resumenConCompra.efectivo)
        assertEquals(30_000L.toBigInteger(), resumenConCompra.flujo)

        // 3. Deuda pendiente de 100 € → patrimonio neto 1.250 €
        val patrimonio1250 = resumirPatrimonio(resumenConCompra.efectivo, listOf(compra400), deudaCentimos = 10_000L)
        assertEquals(45_000L.toBigInteger(), patrimonio1250.inversiones)
        assertEquals(125_000L.toBigInteger(), patrimonio1250.patrimonioNeto)

        // 4. Corregir compra descontada de 400 € a 500 € → efectivo baja otros 100 € (800 €)
        val resumenCompra500 = resumirEfectivo(saldo, movimientos, mesActual, descuentos = 50_000L)
        assertEquals(80_000L.toBigInteger(), resumenCompra500.efectivo)
        assertEquals(30_000L.toBigInteger(), resumenCompra500.flujo)

        // 5. Desactivar el descuento de la compra de 500 € → efectivo sube 500 € (1.300 €), sin ingreso nuevo
        val resumenSinDescuento = resumirEfectivo(saldo, movimientos, mesActual, descuentos = 0L)
        assertEquals(130_000L.toBigInteger(), resumenSinDescuento.efectivo)
        assertEquals(50_000L.toBigInteger(), resumenSinDescuento.ingresos)
        assertEquals(30_000L.toBigInteger(), resumenSinDescuento.flujo)

        // 6. Eliminar la compra descontada de 500 € → efectivo sube 500 € y valor inversiones 0 €
        val patrimonioSinInversion = resumirPatrimonio(resumenSinDescuento.efectivo, emptyList(), deudaCentimos = 0L)
        assertEquals(BigInteger.ZERO, patrimonioSinInversion.inversiones)
        assertEquals(130_000L.toBigInteger(), patrimonioSinInversion.patrimonioNeto)

        // 7. Ajustar efectivo calculado de 900 € a 850 € → ajuste −50 €, flujo intacto; gasto posterior 20 € → 830 €
        val ajusteTotal = checkNotNull(totalAjustesTras(85_000L, 90_000L.toBigInteger(), 0L))
        assertEquals(-5_000L, ajusteTotal)
        val resumenAjustado = resumirEfectivo(saldo, movimientos, mesActual, ajustes = ajusteTotal, descuentos = 40_000L)
        assertEquals(85_000L.toBigInteger(), resumenAjustado.efectivo)
        assertEquals(30_000L.toBigInteger(), resumenAjustado.flujo)

        val taxi = Movimiento("m3", 2_000L, hoy, CategoriaMovimiento.TRANSPORTE)
        val resumenTrasTaxi = resumirEfectivo(
            saldo,
            movimientos + taxi,
            mesActual,
            ajustes = ajusteTotal,
            descuentos = 40_000L
        )
        assertEquals(83_000L.toBigInteger(), resumenTrasTaxi.efectivo)
        assertEquals(28_000L.toBigInteger(), resumenTrasTaxi.flujo)

        // 8. Corregir saldo inicial 1.000 € → 1.100 € sin cambiar fecha → efectivo sube 100 €, flujo intacto
        val saldoCorregido = saldo.copy(centimos = 110_000L)
        val resumenSaldoCorregido = resumirEfectivo(
            saldoCorregido,
            movimientos + taxi,
            mesActual,
            ajustes = ajusteTotal,
            descuentos = 40_000L
        )
        assertEquals(93_000L.toBigInteger(), resumenSaldoCorregido.efectivo)
        assertEquals(28_000L.toBigInteger(), resumenSaldoCorregido.flujo)

        // 9. Compra de 1.000 € en enero y valoración de 1.100 € en marzo → ene 1.000 €, feb 1.000 €, mar 1.100 €
        val compraEnero = Inversion(
            id = "inv-ene",
            nombre = "Acciones",
            tipo = TipoActivo.ACCIONES,
            fechaCompra = LocalDate.of(2026, 1, 10),
            importeCompraCentimos = 100_000L,
            ticker = "IBE",
            valoraciones = listOf(
                Valoracion("v1", LocalDate.of(2026, 1, 10), 100_000L),
                Valoracion("v2", LocalDate.of(2026, 3, 15), 110_000L)
            )
        )
        val evolucion = calcularEvolucionInversiones(listOf(compraEnero), hoy)
        assertEquals(12, evolucion.size)
        assertEquals(100_000L.toBigInteger(), evolucion[0].centimos)
        assertEquals(100_000L.toBigInteger(), evolucion[1].centimos)
        assertEquals(110_000L.toBigInteger(), evolucion[2].centimos)

        // 10. Edición y eliminación de movimientos actualizan efectivo y estadísticas sin duplicados ni contaminación
        val comidaEditada = comida.copy(centimos = 25_000L)
        val estadisticasTrasEdicion = calcularEstadisticas(listOf(nomina, comidaEditada), mesActual, hoy)
        assertEquals(25_000L.toBigInteger(), estadisticasTrasEdicion.totalGastos)
        assertEquals(50_000L.toBigInteger(), estadisticasTrasEdicion.serieMensual.last().ingresos)
        assertEquals(25_000L.toBigInteger(), estadisticasTrasEdicion.serieMensual.last().gastos)

        val estadisticasTrasBorrado = calcularEstadisticas(listOf(nomina), mesActual, hoy)
        assertEquals(BigInteger.ZERO, estadisticasTrasBorrado.totalGastos)
        assertEquals(50_000L.toBigInteger(), estadisticasTrasBorrado.serieMensual.last().ingresos)
        assertEquals(BigInteger.ZERO, estadisticasTrasBorrado.serieMensual.last().gastos)

        // 11. Sin movimientos ni inversiones y deuda cero → totales cero salvo saldo inicial, sin porcentajes inválidos
        val soloSaldo = resumirEfectivo(saldo, emptyList(), mesActual)
        val patrimonioCero = resumirPatrimonio(soloSaldo.efectivo, emptyList(), deudaCentimos = 0L)
        val statsVacias = calcularEstadisticas(emptyList(), mesActual, hoy)
        assertEquals(100_000L.toBigInteger(), patrimonioCero.efectivo)
        assertEquals(BigInteger.ZERO, patrimonioCero.inversiones)
        assertEquals(BigInteger.ZERO, patrimonioCero.deuda)
        assertEquals(100_000L.toBigInteger(), patrimonioCero.patrimonioNeto)
        assertTrue(calcularDistribucionInversiones(emptyList()).isEmpty())
        assertTrue(calcularEvolucionInversiones(emptyList(), hoy).isEmpty())
        assertTrue(statsVacias.gastosPorCategoria.isEmpty())
        assertEquals(12, statsVacias.serieMensual.size)
        assertTrue(statsVacias.serieMensual.all { it.ingresos == BigInteger.ZERO && it.gastos == BigInteger.ZERO })
    }

    @Test
    fun recorridoCompletoDeViewModelsCierreDeSesionYRecuperacionSinDatosResiduales() = runTest {
        val entorno = EntornoIntegradoEnMemoria(hoy)
        val authRepo = FakeAuthRepository()
        val recordatorioRepo = FakeRecordatorioRepository()

        // 1. Registro de Ana y entrada en sesión
        val sesionVm = SesionViewModel(authRepo, recordatorioRepo)
        advanceUntilIdle()
        assertEquals(EstadoSesion.SinSesion, sesionVm.estado.value)

        val registroVm = RegistroViewModel(authRepo)
        registroVm.cambiarNombre("Ana López")
        registroVm.cambiarCorreo("ana@ejemplo.com")
        registroVm.cambiarContrasena("secreto123")
        registroVm.cambiarRepetida("secreto123")
        registroVm.registrar()
        advanceUntilIdle()
        val ana = checkNotNull(registroVm.estado.value.usuario)
        sesionVm.entrar(ana)
        assertEquals(EstadoSesion.Conectado(ana), sesionVm.estado.value)

        // 2. Saldo inicial de 1.000,00 €
        val inicioVm = entorno.crearInicioViewModel(hoy)
        inicioVm.cargarSiHaceFalta(ana.uid)
        advanceUntilIdle()
        assertTrue(inicioVm.estado.value is InicioUiState.Formulario)
        inicioVm.cambiarImporte("1000")
        inicioVm.guardar(ana.uid)
        advanceUntilIdle()
        val saldoAna = (inicioVm.estado.value as InicioUiState.Cargado).saldo
        assertEquals(100_000L, saldoAna.centimos)

        // 3. Movimientos: ingreso 500 €, gasto 200 € → edición a 250 € → vuelve a 200 €
        val movVm = entorno.crearMovimientosViewModel(hoy)
        movVm.cargarSiHaceFalta(ana.uid)
        advanceUntilIdle()

        movVm.cambiarImporte("500")
        movVm.cambiarCategoria(CategoriaMovimiento.INGRESO)
        movVm.cambiarNota("Nómina")
        movVm.guardar(ana.uid, saldoAna)
        advanceUntilIdle()

        movVm.cambiarImporte("200")
        movVm.cambiarCategoria(CategoriaMovimiento.COMIDA)
        movVm.guardar(ana.uid, saldoAna)
        advanceUntilIdle()

        val gastoComida = (movVm.estado.value.carga as CargaMovimientos.Cargada).movimientos
            .single { it.categoria == CategoriaMovimiento.COMIDA }
        movVm.empezarEdicion(gastoComida)
        movVm.cambiarImporteEdicion("250")
        movVm.guardarEdicion(ana.uid, saldoAna)
        advanceUntilIdle()

        // Volvemos a dejarlo en 200 € para comprobar el caso 1.300 € - 400 € + 450 € - 100 € = 1.250 €
        val gastoEditado = (movVm.estado.value.carga as CargaMovimientos.Cargada).movimientos
            .single { it.id == gastoComida.id }
        assertEquals(25_000L, gastoEditado.centimos)
        movVm.empezarEdicion(gastoEditado)
        movVm.cambiarImporteEdicion("200")
        movVm.guardarEdicion(ana.uid, saldoAna)
        advanceUntilIdle()

        // 4. Inversión descontada de 400 € con valoración actual de 450 €
        val invVm = entorno.crearInversionesViewModel(hoy)
        invVm.cargarSiHaceFalta(ana.uid)
        advanceUntilIdle()

        invVm.cambiarNombre("ETF S&P 500")
        invVm.cambiarTipo(TipoActivo.FONDOS)
        invVm.cambiarFechaCompra(hoy)
        invVm.cambiarImporteCompra("400")
        invVm.cambiarDescontarEfectivo(true)
        invVm.guardar(ana.uid, SaldoParaDescuento.Disponible(saldoAna)) {
            inicioVm.recargarTotales(ana.uid)
        }
        advanceUntilIdle()

        val inversionGuardada = (invVm.estado.value.carga as CargaInversiones.Cargada).inversiones.single()
        invVm.abrirValoracion(inversionGuardada)
        invVm.cambiarFechaValoracion(hoy.minusDays(0))
        // Valoración el mismo día falla por fecha duplicada; probamos añadir una anterior no posible y luego editar la inicial a 450 €
        invVm.guardarValoracion(ana.uid) { inicioVm.recargarTotales(ana.uid) }
        advanceUntilIdle()
        assertNotNull(invVm.estado.value.valoracion?.error)
        invVm.cerrarValoracion()

        // Editamos la valoración inicial a 450 € (sin cambiar el importe de compra de 400 €)
        invVm.abrirValoracion(inversionGuardada, inversionGuardada.valoraciones.single())
        invVm.cambiarImporteValoracion("450")
        invVm.guardarValoracion(ana.uid) { inicioVm.recargarTotales(ana.uid) }
        advanceUntilIdle()

        // 5. Deuda de 100 € → comprobación conjunta de efectivo 900 €, inversiones 450 €, patrimonio 1.250 €
        inicioVm.abrir(OperacionEfectivo.ACTUALIZAR_DEUDA)
        inicioVm.cambiarImporte("100")
        inicioVm.guardarOperacion(ana.uid) { movVm.sustituirMovimientos(ana.uid, it) }
        advanceUntilIdle()

        val cargadoAna = inicioVm.estado.value as InicioUiState.Cargado
        val listaMovAna = (movVm.estado.value.carga as CargaMovimientos.Cargada).movimientos
        val listaInvAna = (invVm.estado.value.carga as CargaInversiones.Cargada).inversiones
        val efectivoAna = resumirEfectivo(
            cargadoAna.saldo,
            listaMovAna,
            mesActual,
            cargadoAna.ajustes,
            cargadoAna.descuentos
        )
        val patrimonioAna = resumirPatrimonio(efectivoAna.efectivo, listaInvAna, cargadoAna.deudaCentimos)
        assertEquals(90_000L.toBigInteger(), efectivoAna.efectivo)
        assertEquals(30_000L.toBigInteger(), efectivoAna.flujo)
        assertEquals(45_000L.toBigInteger(), patrimonioAna.inversiones)
        assertEquals(10_000L.toBigInteger(), patrimonioAna.deuda)
        assertEquals(125_000L.toBigInteger(), patrimonioAna.patrimonioNeto)

        // 6. Gráficos / Estadísticas
        val statsVm = EstadisticasViewModel(entorno.movimientosRepo, entorno.inversionesRepo) { hoy }
        statsVm.cargar(ana.uid)
        advanceUntilIdle()
        val statsMov = (statsVm.estado.value.movimientos as CargaEstadisticas.Cargada).datos
        val statsInv = (statsVm.estado.value.inversiones as CargaEstadisticas.Cargada).datos
        assertEquals(20_000L.toBigInteger(), statsMov.totalGastos)
        assertEquals(50_000L.toBigInteger(), statsMov.serieMensual.last().ingresos)
        assertEquals(45_000L.toBigInteger(), statsInv.last().centimos)

        // 7. Recordatorio diario en Ajustes
        val ajustesVm = AjustesViewModel(recordatorioRepo)
        ajustesVm.cargar(ana.uid)
        advanceUntilIdle()
        assertFalse(ajustesVm.estado.value.activo)
        ajustesVm.activar(ana.uid)
        ajustesVm.cambiarHora(ana.uid, 21, 15)
        advanceUntilIdle()
        assertTrue(ajustesVm.estado.value.activo)
        assertEquals(HoraRecordatorio(21, 15), ajustesVm.estado.value.hora)

        // 8. Cierre de sesión: cancela recordatorio y vuelve a SinSesion
        sesionVm.salir()
        advanceUntilIdle()
        assertEquals(EstadoSesion.SinSesion, sesionVm.estado.value)
        assertEquals(listOf(ana.uid), recordatorioRepo.cancelaciones)

        // 9. Segundo usuario (Beto): no ve ningún dato ni recordatorio de Ana
        val beto = Usuario("uid-beto", "Beto Ruiz", "beto@ejemplo.com")
        sesionVm.entrar(beto)
        val inicioBeto = entorno.crearInicioViewModel(hoy)
        val movBeto = entorno.crearMovimientosViewModel(hoy)
        val invBeto = entorno.crearInversionesViewModel(hoy)
        val ajustesBeto = AjustesViewModel(recordatorioRepo)
        inicioBeto.cargarSiHaceFalta(beto.uid)
        movBeto.cargarSiHaceFalta(beto.uid)
        invBeto.cargarSiHaceFalta(beto.uid)
        ajustesBeto.cargar(beto.uid)
        advanceUntilIdle()

        assertTrue(inicioBeto.estado.value is InicioUiState.Formulario)
        assertTrue((movBeto.estado.value.carga as CargaMovimientos.Cargada).movimientos.isEmpty())
        assertTrue((invBeto.estado.value.carga as CargaInversiones.Cargada).inversiones.isEmpty())
        assertFalse(ajustesBeto.estado.value.activo)

        // 10. Recuperación en otro dispositivo para Ana: nuevos ViewModels leen los mismos datos de servidor
        val inicioOtro = entorno.crearInicioViewModel(hoy)
        val movOtro = entorno.crearMovimientosViewModel(hoy)
        val invOtro = entorno.crearInversionesViewModel(hoy)
        inicioOtro.cargarSiHaceFalta(ana.uid)
        movOtro.cargarSiHaceFalta(ana.uid)
        invOtro.cargarSiHaceFalta(ana.uid)
        advanceUntilIdle()

        val cargadoRecuperado = inicioOtro.estado.value as InicioUiState.Cargado
        val movRecuperados = (movOtro.estado.value.carga as CargaMovimientos.Cargada).movimientos
        val invRecuperadas = (invOtro.estado.value.carga as CargaInversiones.Cargada).inversiones
        val efectivoRecuperado = resumirEfectivo(
            cargadoRecuperado.saldo,
            movRecuperados,
            mesActual,
            cargadoRecuperado.ajustes,
            cargadoRecuperado.descuentos
        )
        val patrimonioRecuperado = resumirPatrimonio(
            efectivoRecuperado.efectivo,
            invRecuperadas,
            cargadoRecuperado.deudaCentimos
        )
        assertEquals(90_000L.toBigInteger(), efectivoRecuperado.efectivo)
        assertEquals(125_000L.toBigInteger(), patrimonioRecuperado.patrimonioNeto)
    }

    @Test
    fun falloDeRedConservaFormulariosYSincronizacionMultidispositivoRecuperaTotales() = runTest {
        val saldoRepo = FakeSaldoRepository()
        val efectivoRepo = FakeEfectivoRepository()
        val deudaRepo = FakeDeudaRepository()
        val otroSaldo = SaldoInicial(120_000L, hoy.minusDays(3))
        saldoRepo.guardados["ana"] = otroSaldo
        efectivoRepo.ajustes = -5_000L
        efectivoRepo.descuentos = 40_000L

        // Simula dispositivo sin saldo en caché que intenta guardar cuando otro dispositivo ya creó saldo + totales
        val inicioVm = InicioViewModel(saldoRepo, efectivoRepo, deudaRepo) { hoy }
        saldoRepo.errorCarga = ErrorRemoto("Sin red")
        inicioVm.cargarSiHaceFalta("ana")
        advanceUntilIdle()

        // Reseteamos error de carga solo para crear nuevo VM que empiece sin saldo antes de crearse en servidor
        val saldoRepo2 = FakeSaldoRepository()
        val inicioSinSaldo = InicioViewModel(saldoRepo2, efectivoRepo, deudaRepo) { hoy }
        inicioSinSaldo.cargarSiHaceFalta("ana")
        advanceUntilIdle()
        // Otro dispositivo crea el saldo y descuenta mientras tanto
        saldoRepo2.guardados["ana"] = otroSaldo

        inicioSinSaldo.cambiarImporte("50")
        inicioSinSaldo.guardar("ana")
        advanceUntilIdle()

        val cargado = inicioSinSaldo.estado.value as InicioUiState.Cargado
        assertEquals(otroSaldo, cargado.saldo)
        assertEquals(-5_000L, cargado.ajustes)
        assertEquals(40_000L, cargado.descuentos)

        // Si falla guardar deuda tras perder red, conserva el formulario y no guarda nada
        deudaRepo.errorGuardado = ErrorRemoto("Sin conexión")
        inicioSinSaldo.abrir(OperacionEfectivo.ACTUALIZAR_DEUDA)
        inicioSinSaldo.cambiarImporte("250,75")
        inicioSinSaldo.guardarOperacion("ana")
        advanceUntilIdle()
        val formDeuda = checkNotNull((inicioSinSaldo.estado.value as InicioUiState.Cargado).formulario)
        assertEquals("Sin conexión", formDeuda.errorGuardado)
        assertEquals("250,75", formDeuda.importe)
        assertNull(deudaRepo.guardados["ana"])

        // Si una inversión descontada fue eliminada en otro dispositivo antes de guardar su edición, avisa a Inicio
        val invDescontada = Inversion(
            id = "inv-borrada",
            nombre = "Fondo",
            tipo = TipoActivo.FONDOS,
            fechaCompra = hoy,
            importeCompraCentimos = 40_000L,
            descontarEfectivo = true,
            valoraciones = listOf(Valoracion("v1", hoy, 40_000L))
        )
        val invRepo = object : InversionesRepository {
            override suspend fun cargar(uid: String) = listOf(invDescontada)
            override suspend fun crear(uid: String, inversion: Inversion) = inversion
            override suspend fun actualizar(uid: String, inversion: Inversion, idOperacion: String): Inversion {
                throw InversionNoEncontrada()
            }
            override suspend fun cambiarValoracion(
                uid: String,
                inversionId: String,
                cambio: CambioValoracion,
                idOperacion: String
            ) = throw InversionNoEncontrada()
            override suspend fun eliminar(uid: String, inversion: Inversion, idOperacion: String) = Unit
        }
        val invVm = InversionesViewModel(invRepo, SavedStateHandle()) { hoy }
        invVm.cargarSiHaceFalta("ana")
        advanceUntilIdle()
        invVm.empezarEdicion(invDescontada)
        invVm.cambiarNombreEdicion("Fondo editado")
        var datosCambiados = false
        invVm.guardarEdicion("ana", SaldoParaDescuento.Disponible(otroSaldo)) {
            datosCambiados = true
        }
        advanceUntilIdle()
        assertTrue(datosCambiados)
        assertEquals("inv-borrada", invVm.estado.value.retirada)
    }
}

private class EntornoIntegradoEnMemoria(private val hoy: LocalDate) {
    private val saldos = mutableMapOf<String, SaldoInicial>()
    private val ajustes = mutableMapOf<String, Long>()
    private val descuentos = mutableMapOf<String, Long>()
    private val comprobantesAjustes = mutableSetOf<String>()
    private val operacionesInversion = mutableSetOf<String>()
    private val movimientosPorUsuario = mutableMapOf<String, LinkedHashMap<String, Movimiento>>()
    private val inversionesPorUsuario = mutableMapOf<String, LinkedHashMap<String, Inversion>>()
    private val deudaPorUsuario = mutableMapOf<String, Long>()

    val saldoRepo = object : com.example.aplicacion.data.repository.SaldoRepository {
        override suspend fun cargar(uid: String) = saldos[uid]
        override suspend fun crear(uid: String, saldo: SaldoInicial): SaldoInicial =
            saldos.getOrPut(uid) { saldo }
        override suspend fun corregir(uid: String, centimos: Long): SaldoInicial {
            val actualizado = checkNotNull(saldos[uid]).copy(centimos = centimos)
            saldos[uid] = actualizado
            return actualizado
        }
    }

    val movimientosRepo = object : MovimientosRepository {
        override suspend fun cargar(uid: String) =
            movimientosPorUsuario[uid]?.values?.toList().orEmpty()

        override suspend fun crear(uid: String, movimiento: Movimiento): Movimiento {
            val mapa = movimientosPorUsuario.getOrPut(uid) { LinkedHashMap() }
            return mapa.getOrPut(movimiento.id) { movimiento }
        }

        override suspend fun actualizar(uid: String, movimiento: Movimiento): Movimiento {
            val mapa = movimientosPorUsuario.getOrPut(uid) { LinkedHashMap() }
            mapa[movimiento.id] = movimiento
            return movimiento
        }

        override suspend fun eliminar(uid: String, id: String) {
            movimientosPorUsuario[uid]?.remove(id)
        }
    }

    val efectivoRepo = object : EfectivoRepository {
        override suspend fun cargarTotales(uid: String) =
            TotalesEfectivo(ajustes[uid] ?: 0L, descuentos[uid] ?: 0L)

        override suspend fun ajustar(uid: String, real: Long, idIntento: String): EfectivoConfirmado {
            val saldo = checkNotNull(saldos[uid])
            val lista = movimientosRepo.cargar(uid)
            val ajustePrevio = ajustes[uid] ?: 0L
            val desc = descuentos[uid] ?: 0L
            if (comprobantesAjustes.add("$uid:$idIntento")) {
                val calculado = resumirEfectivo(saldo, lista, YearMonth.from(hoy), ajustePrevio, desc).efectivo
                ajustes[uid] = checkNotNull(totalAjustesTras(real, calculado, ajustePrevio))
            }
            return EfectivoConfirmado(saldo, lista, ajustes[uid] ?: 0L, desc)
        }
    }

    val deudaRepo = object : com.example.aplicacion.data.repository.DeudaRepository {
        override suspend fun cargar(uid: String) = deudaPorUsuario[uid] ?: 0L
        override suspend fun guardar(uid: String, centimos: Long): Long {
            deudaPorUsuario[uid] = centimos
            return centimos
        }
    }

    val inversionesRepo = object : InversionesRepository {
        override suspend fun cargar(uid: String) =
            inversionesPorUsuario[uid]?.values?.toList().orEmpty()

        override suspend fun crear(uid: String, inversion: Inversion): Inversion {
            val mapa = inversionesPorUsuario.getOrPut(uid) { LinkedHashMap() }
            val existente = mapa[inversion.id]
            if (existente != null) return existente
            mapa[inversion.id] = inversion
            if (inversion.descontarEfectivo) {
                descuentos[uid] = (descuentos[uid] ?: 0L) + inversion.importeCompraCentimos
            }
            return inversion
        }

        override suspend fun actualizar(uid: String, inversion: Inversion, idOperacion: String): Inversion {
            val mapa = inversionesPorUsuario.getOrPut(uid) { LinkedHashMap() }
            val actual = mapa[inversion.id] ?: throw InversionNoEncontrada()
            if (!operacionesInversion.add("$uid:$idOperacion")) return actual
            val antesDesc = if (actual.descontarEfectivo) actual.importeCompraCentimos else 0L
            val despuesDesc = if (inversion.descontarEfectivo) inversion.importeCompraCentimos else 0L
            descuentos[uid] = (descuentos[uid] ?: 0L) + (despuesDesc - antesDesc)
            val valoraciones = if (inversion.importeCompraCentimos != actual.importeCompraCentimos ||
                inversion.fechaCompra != actual.fechaCompra
            ) {
                val centimosInit = if (inversion.importeCompraCentimos != actual.importeCompraCentimos) {
                    inversion.importeCompraCentimos
                } else {
                    actual.valoraciones.first { it.fecha == actual.fechaCompra }.centimos
                }
                actual.valoraciones.filterNot { it.fecha == actual.fechaCompra } +
                    Valoracion(inversion.fechaCompra.toEpochDay().toString(), inversion.fechaCompra, centimosInit)
            } else {
                actual.valoraciones
            }
            val guardada = inversion.copy(valoraciones = valoraciones.sortedBy { it.fecha })
            mapa[inversion.id] = guardada
            return guardada
        }

        override suspend fun cambiarValoracion(
            uid: String,
            inversionId: String,
            cambio: CambioValoracion,
            idOperacion: String
        ): Inversion {
            val mapa = inversionesPorUsuario.getOrPut(uid) { LinkedHashMap() }
            val actual = mapa[inversionId] ?: throw InversionNoEncontrada()
            if (!operacionesInversion.add("$uid:$idOperacion")) return actual
            val actualizada = cambio.aplicar(actual)
            mapa[inversionId] = actualizada
            return actualizada
        }

        override suspend fun eliminar(uid: String, inversion: Inversion, idOperacion: String) {
            val mapa = inversionesPorUsuario.getOrPut(uid) { LinkedHashMap() }
            val actual = mapa.remove(inversion.id) ?: return
            if (operacionesInversion.add("$uid:$idOperacion") && actual.descontarEfectivo) {
                descuentos[uid] = (descuentos[uid] ?: 0L) - actual.importeCompraCentimos
            }
        }
    }

    fun crearInicioViewModel(hoy: LocalDate) =
        InicioViewModel(saldoRepo, efectivoRepo, deudaRepo) { hoy }

    fun crearMovimientosViewModel(hoy: LocalDate) =
        MovimientosViewModel(movimientosRepo, SavedStateHandle()) { hoy }

    fun crearInversionesViewModel(hoy: LocalDate) =
        InversionesViewModel(inversionesRepo, SavedStateHandle()) { hoy }
}
