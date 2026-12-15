package com.example.aplicacion

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.navigation.NavBackStackEntry
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.aplicacion.data.repository.DeudaRepository
import com.example.aplicacion.data.repository.EfectivoConfirmado
import com.example.aplicacion.data.repository.EfectivoRepository
import com.example.aplicacion.data.repository.ErrorRemoto
import com.example.aplicacion.data.repository.InversionNoEncontrada
import com.example.aplicacion.data.repository.MovimientosRepository
import com.example.aplicacion.data.repository.RecordatorioRepository
import com.example.aplicacion.data.repository.SaldoRepository
import com.example.aplicacion.data.repository.TotalesEfectivo
import com.example.aplicacion.domain.acceso.Usuario
import com.example.aplicacion.domain.efectivo.CategoriaMovimiento
import com.example.aplicacion.domain.efectivo.Movimiento
import com.example.aplicacion.domain.efectivo.SaldoInicial
import com.example.aplicacion.domain.efectivo.resumirEfectivo
import com.example.aplicacion.domain.efectivo.totalAjustesTras
import com.example.aplicacion.domain.inversiones.CambioValoracion
import com.example.aplicacion.domain.inversiones.Inversion
import com.example.aplicacion.domain.inversiones.InversionesRepository
import com.example.aplicacion.domain.inversiones.TipoActivo
import com.example.aplicacion.domain.inversiones.Valoracion
import com.example.aplicacion.domain.recordatorio.ConfiguracionRecordatorio
import com.example.aplicacion.domain.recordatorio.HoraRecordatorio
import com.example.aplicacion.ui.ajustes.AjustesViewModel
import com.example.aplicacion.ui.estadisticas.EstadisticasViewModel
import com.example.aplicacion.ui.inicio.InicioViewModel
import com.example.aplicacion.ui.inversiones.InversionesViewModel
import com.example.aplicacion.ui.movimientos.MovimientosViewModel
import com.example.aplicacion.ui.navigation.NavegacionPrincipal
import com.example.aplicacion.ui.navigation.ProveedorViewModelsNavegacion
import com.example.aplicacion.ui.theme.AplicacionTheme
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ValidacionIntegradaUiTest {

    @get:Rule
    val compose = createComposeRule()

    private val ana = Usuario("uid-ana", "Ana López", "ana@ejemplo.com")

    @Test
    fun telefonoNavegaEntreDestinosPasaParametrosYVuelveCoherentemente() {
        val hoy = LocalDate.now()
        val entorno = RepositoriosUiEnMemoria(hoy)

        compose.setContent {
            AplicacionTheme {
                Box(Modifier.widthIn(max = 360.dp).fillMaxSize()) {
                    NavegacionPrincipal(
                        usuario = ana,
                        onCerrarSesion = {},
                        proveedorViewModels = ProveedorViewModelsPrueba(entorno, hoy)
                    )
                }
            }
        }

        // 1. Inicio: guardar saldo inicial de 1.000,00 €
        compose.onNodeWithText("Resumen de patrimonio").assertIsDisplayed()
        escribirEnCampo("Importe (€)", "1000")
        compose.onNodeWithText("Guardar saldo inicial").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Patrimonio neto").performScrollTo().assertIsDisplayed()
        compose.onAllNodesWithText("1.000,00 €").onFirst().assertIsDisplayed()

        // 2. Movimientos: registrar ingreso 500 € y gasto 200 €, abrir detalle (idMovimiento) y volver con la pestaña
        pestana("Movimientos").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Registrar movimiento").performClick()
        escribirEnCampo("Importe (€)", "500")
        compose.onNodeWithText("Elegir categoría").performScrollTo().performClick()
        compose.onNodeWithText("Ingreso").performClick()
        compose.onNodeWithText("Guardar movimiento").performScrollTo().performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Registrar movimiento").performClick()
        escribirEnCampo("Importe (€)", "200")
        compose.onNodeWithText("Elegir categoría").performScrollTo().performClick()
        compose.onNodeWithText("Comida").performClick()
        compose.onNodeWithText("Guardar movimiento").performScrollTo().performClick()
        compose.waitForIdle()

        compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex))
            .performScrollToNode(hasText("-200,00 €"))
        compose.onNodeWithText("-200,00 €").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Detalle del movimiento").assertIsDisplayed()
        compose.onNodeWithText("-200,00 €").assertIsDisplayed()

        // Pulsar la pestaña activa Movimientos vuelve a la lista desde el detalle
        pestana("Movimientos").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Registrar movimiento").assertIsDisplayed()

        // 3. Inversiones: registrar inversión descontada de 400 €, abrir detalle (idInversion) y volver
        pestana("Inversiones").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Registrar inversión").performClick()
        escribirEnCampo("Nombre de la inversión", "ETF S&P 500")
        compose.onNodeWithText("Elegir tipo de activo").performScrollTo().performClick()
        compose.onNodeWithText("Fondos").performClick()
        escribirEnCampo("Importe total de compra (€)", "400")
        compose.onNodeWithText("Descontar del saldo líquido").performScrollTo().performClick()
        compose.onNodeWithText("Guardar inversión").performScrollTo().performClick()
        compose.waitForIdle()

        compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex))
            .performScrollToNode(hasText("ETF S&P 500"))
        compose.onNodeWithText("ETF S&P 500").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Detalle de la inversión").assertIsDisplayed()
        compose.onNodeWithText("Descontada del saldo líquido").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Volver a Inversiones").performScrollTo().performClick()
        compose.waitForIdle()

        // 4. Inicio refleja efectivo 900 € (1.000 + 500 - 200 - 400) y patrimonio 1.300 €
        pestana("Inicio").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("900,00 €").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("1.300,00 €").performScrollTo().assertIsDisplayed()

        // 5. Estadísticas desde Inicio y vuelta coherente
        compose.onNodeWithText("Ver estadísticas").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Estadísticas").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Gastos por categoría").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Ingresos y gastos").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Evolución de las inversiones").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Volver a Inicio").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Patrimonio neto").performScrollTo().assertIsDisplayed()

        // 6. Perfil / Ajustes: datos de usuario, recordatorio y diálogo desplazable de hora
        pestana("Perfil").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Ana López").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("ana@ejemplo.com").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Recordatorio diario").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Hora del recordatorio: 20:00").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Hora del recordatorio").assertIsDisplayed()
        compose.onNodeWithText("Cancelar").performClick()
        compose.waitForIdle()
    }

    @Test
    fun pantallaGrandeMuestraNavigationRailYSeAdaptaSinRecortar() {
        val hoy = LocalDate.now()
        val entorno = RepositoriosUiEnMemoria(hoy).apply {
            saldos[ana.uid] = SaldoInicial(100_000L, hoy.minusDays(5))
            movimientos[ana.uid] = linkedMapOf(
                "m1" to Movimiento("m1", 50_000L, hoy, CategoriaMovimiento.INGRESO, "Nómina"),
                "m2" to Movimiento("m2", 20_000L, hoy, CategoriaMovimiento.COMIDA)
            )
            inversiones[ana.uid] = linkedMapOf(
                "inv-1" to Inversion(
                    id = "inv-1",
                    nombre = "ETF Mundial",
                    tipo = TipoActivo.FONDOS,
                    fechaCompra = hoy.minusDays(2),
                    importeCompraCentimos = 40_000L,
                    descontarEfectivo = true,
                    valoraciones = listOf(Valoracion("v1", hoy.minusDays(2), 45_000L))
                )
            )
            descuentos[ana.uid] = 40_000L
            deudas[ana.uid] = 10_000L
        }

        compose.setContent {
            AplicacionTheme {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val densidadBase = LocalDensity.current
                    val anchoPx = constraints.maxWidth.toFloat()
                    val densidadGrande = if (anchoPx > 0f) {
                        Density(density = minOf(densidadBase.density, anchoPx / 840f), fontScale = 1f)
                    } else {
                        densidadBase
                    }
                    CompositionLocalProvider(LocalDensity provides densidadGrande) {
                        Box(Modifier.fillMaxSize()) {
                            NavegacionPrincipal(
                                usuario = ana,
                                onCerrarSesion = {},
                                proveedorViewModels = ProveedorViewModelsPrueba(entorno, hoy)
                            )
                        }
                    }
                }
            }
        }

        compose.waitForIdle()
        // NavigationRail visible con todas las secciones
        pestana("Inicio").assertIsDisplayed()
        pestana("Movimientos").assertIsDisplayed()
        pestana("Inversiones").assertIsDisplayed()
        pestana("Perfil").assertIsDisplayed()

        // Inicio en dos columnas muestra patrimonio neto 1.250,00 € y flujo +300,00 € simultáneamente
        compose.onNodeWithText("1.250,00 €").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("900,00 €").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("450,00 €").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("100,00 €").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("+300,00 €").performScrollTo().assertIsDisplayed()

        // Estadísticas en pantalla grande muestra sus secciones sin recortes
        compose.onNodeWithText("Ver estadísticas").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Gastos por categoría").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Ingresos y gastos").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Evolución de las inversiones").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun falloDeRedAlGuardarConservaFormularioYSinFalsoExito() {
        val hoy = LocalDate.now()
        val entorno = RepositoriosUiEnMemoria(hoy).apply {
            errorGuardadoSaldo = ErrorRemoto("No hay conexión. Comprueba la red y vuelve a intentarlo.")
        }

        compose.setContent {
            AplicacionTheme {
                Box(Modifier.widthIn(max = 360.dp).fillMaxSize()) {
                    NavegacionPrincipal(
                        usuario = ana,
                        onCerrarSesion = {},
                        proveedorViewModels = ProveedorViewModelsPrueba(entorno, hoy)
                    )
                }
            }
        }

        compose.waitForIdle()
        escribirEnCampo("Importe (€)", "250")
        compose.onNodeWithText("Guardar saldo inicial").performScrollTo().performClick()
        compose.waitForIdle()

        compose.onNodeWithText("No hay conexión. Comprueba la red y vuelve a intentarlo.")
            .performScrollTo()
            .assertIsDisplayed()
        compose.onNodeWithText("250").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Patrimonio neto").assertDoesNotExist()
        assertTrue(entorno.saldos.isEmpty())
    }

    private fun escribirEnCampo(etiqueta: String, texto: String) {
        compose.onNodeWithText(etiqueta).performScrollTo().performTextInput(texto)
        Espresso.closeSoftKeyboard()
        compose.waitForIdle()
    }

    private fun pestana(titulo: String) =
        compose.onNode(
            hasText(titulo) and
                hasClickAction() and
                SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
        )
}

private class ProveedorViewModelsPrueba(
    private val entorno: RepositoriosUiEnMemoria,
    private val hoy: LocalDate
) : ProveedorViewModelsNavegacion {

    @Composable
    override fun inicio(entrada: NavBackStackEntry): InicioViewModel = remember(entrada.id) {
        InicioViewModel(entorno.saldoRepo, entorno.efectivoRepo, entorno.deudaRepo) { hoy }
    }

    @Composable
    override fun movimientos(entrada: NavBackStackEntry): MovimientosViewModel = remember(entrada.id) {
        MovimientosViewModel(entorno.movimientosRepo, SavedStateHandle()) { hoy }
    }

    @Composable
    override fun inversiones(entrada: NavBackStackEntry): InversionesViewModel = remember(entrada.id) {
        InversionesViewModel(entorno.inversionesRepo, SavedStateHandle()) { hoy }
    }

    @Composable
    override fun estadisticas(entrada: NavBackStackEntry): EstadisticasViewModel = remember(entrada.id) {
        EstadisticasViewModel(entorno.movimientosRepo, entorno.inversionesRepo) { hoy }
    }

    @Composable
    override fun ajustes(entrada: NavBackStackEntry): AjustesViewModel = remember(entrada.id) {
        AjustesViewModel(entorno.recordatorioRepo)
    }
}

private class RepositoriosUiEnMemoria(private val hoy: LocalDate) {
    val saldos = mutableMapOf<String, SaldoInicial>()
    val movimientos = mutableMapOf<String, LinkedHashMap<String, Movimiento>>()
    val inversiones = mutableMapOf<String, LinkedHashMap<String, Inversion>>()
    val ajustes = mutableMapOf<String, Long>()
    val descuentos = mutableMapOf<String, Long>()
    val deudas = mutableMapOf<String, Long>()
    var errorGuardadoSaldo: ErrorRemoto? = null

    val saldoRepo = object : SaldoRepository {
        override suspend fun cargar(uid: String) = saldos[uid]
        override suspend fun crear(uid: String, saldo: SaldoInicial): SaldoInicial {
            errorGuardadoSaldo?.let { throw it }
            return saldos.getOrPut(uid) { saldo }
        }
        override suspend fun corregir(uid: String, centimos: Long): SaldoInicial {
            val corregido = checkNotNull(saldos[uid]).copy(centimos = centimos)
            saldos[uid] = corregido
            return corregido
        }
    }

    val movimientosRepo = object : MovimientosRepository {
        override suspend fun cargar(uid: String) = movimientos[uid]?.values?.toList().orEmpty()
        override suspend fun crear(uid: String, movimiento: Movimiento): Movimiento {
            val mapa = movimientos.getOrPut(uid) { LinkedHashMap() }
            return mapa.getOrPut(movimiento.id) { movimiento }
        }
        override suspend fun actualizar(uid: String, movimiento: Movimiento): Movimiento {
            movimientos.getOrPut(uid) { LinkedHashMap() }[movimiento.id] = movimiento
            return movimiento
        }
        override suspend fun eliminar(uid: String, id: String) {
            movimientos[uid]?.remove(id)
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
            val calculado = resumirEfectivo(saldo, lista, YearMonth.from(hoy), ajustePrevio, desc).efectivo
            val nuevo = checkNotNull(totalAjustesTras(real, calculado, ajustePrevio))
            ajustes[uid] = nuevo
            return EfectivoConfirmado(saldo, lista, nuevo, desc)
        }
    }

    val deudaRepo = object : DeudaRepository {
        override suspend fun cargar(uid: String) = deudas[uid] ?: 0L
        override suspend fun guardar(uid: String, centimos: Long): Long {
            deudas[uid] = centimos
            return centimos
        }
    }

    val inversionesRepo = object : InversionesRepository {
        override suspend fun cargar(uid: String) = inversiones[uid]?.values?.toList().orEmpty()
        override suspend fun crear(uid: String, inversion: Inversion): Inversion {
            val mapa = inversiones.getOrPut(uid) { LinkedHashMap() }
            val existente = mapa[inversion.id]
            if (existente != null) return existente
            mapa[inversion.id] = inversion
            if (inversion.descontarEfectivo) {
                descuentos[uid] = (descuentos[uid] ?: 0L) + inversion.importeCompraCentimos
            }
            return inversion
        }
        override suspend fun actualizar(uid: String, inversion: Inversion, idOperacion: String) = inversion
        override suspend fun cambiarValoracion(
            uid: String,
            inversionId: String,
            cambio: CambioValoracion,
            idOperacion: String
        ) = throw InversionNoEncontrada()
        override suspend fun eliminar(uid: String, inversion: Inversion, idOperacion: String) {
            inversiones[uid]?.remove(inversion.id)
        }
    }

    val recordatorioRepo = object : RecordatorioRepository {
        private val config = mutableMapOf<String, ConfiguracionRecordatorio>()
        override suspend fun cargar(uid: String) = config[uid] ?: ConfiguracionRecordatorio()
        override suspend fun guardarHora(uid: String, hora: HoraRecordatorio): Boolean {
            config[uid] = cargar(uid).copy(hora = hora)
            return true
        }
        override suspend fun activar(uid: String, hora: HoraRecordatorio): Boolean {
            config[uid] = cargar(uid).copy(activo = true, hora = hora)
            return true
        }
        override suspend fun desactivar(uid: String) {
            config[uid] = cargar(uid).copy(activo = false)
        }
        override suspend fun cerrarSesion(uid: String?, cerrarAutenticacion: () -> Unit) {
            cerrarAutenticacion()
        }
    }
}
