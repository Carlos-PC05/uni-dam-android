package com.example.aplicacion.ui.navigation

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextGeometricTransform
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.aplicacion.domain.acceso.Usuario
import com.example.aplicacion.ui.ajustes.AjustesScreen
import com.example.aplicacion.ui.ajustes.AjustesViewModel
import com.example.aplicacion.ui.auth.BienvenidaScreen
import com.example.aplicacion.ui.auth.LoginScreen
import com.example.aplicacion.ui.auth.RegistroScreen
import com.example.aplicacion.ui.estadisticas.EstadisticasScreen
import com.example.aplicacion.ui.estadisticas.EstadisticasViewModel
import com.example.aplicacion.ui.inicio.InicioScreen
import com.example.aplicacion.ui.inicio.InicioUiState
import com.example.aplicacion.ui.inicio.InicioViewModel
import com.example.aplicacion.ui.inversiones.DetalleInversionScreen
import com.example.aplicacion.ui.inversiones.InversionesScreen
import com.example.aplicacion.ui.inversiones.InversionesUiState
import com.example.aplicacion.ui.inversiones.InversionesViewModel
import com.example.aplicacion.ui.inversiones.SaldoParaDescuento
import com.example.aplicacion.ui.movimientos.DetalleMovimientoScreen
import com.example.aplicacion.ui.movimientos.MovimientosScreen
import com.example.aplicacion.ui.movimientos.MovimientosUiState
import com.example.aplicacion.ui.movimientos.MovimientosViewModel

@Composable
fun AppNavegacion(sesionViewModel: SesionViewModel = hiltViewModel()) {
    val estado by sesionViewModel.estado.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val preferencias = remember(context) { context.getSharedPreferences("bienvenida", Context.MODE_PRIVATE) }
    var destinoAcceso by rememberSaveable {
        mutableStateOf(Rutas.LOGIN.takeIf { preferencias.getBoolean("vista", false) })
    }

    fun completarBienvenida(destino: String) {
        preferencias.edit { putBoolean("vista", true) }
        destinoAcceso = destino
    }

    when (val actual = estado) {
        is EstadoSesion.Comprobando -> PantallaCarga()
        is EstadoSesion.Error -> PantallaErrorSesion(
            mensaje = actual.mensaje,
            onReintentar = { sesionViewModel.comprobar() },
            onSalir = { sesionViewModel.salir() }
        )
        is EstadoSesion.SinSesion -> {
            val destino = destinoAcceso
            if (destino == null) {
                BienvenidaScreen(
                    onIniciarSesion = { completarBienvenida(Rutas.LOGIN) },
                    onCrearCuenta = { completarBienvenida(Rutas.REGISTRO) }
                )
            } else {
                NavegacionAcceso(destinoInicial = destino, onEntrar = { sesionViewModel.entrar(it) })
            }
        }
        is EstadoSesion.Conectado -> key(actual.usuario.uid) {
            LaunchedEffect(Unit) { completarBienvenida(Rutas.LOGIN) }
            NavegacionPrincipal(usuario = actual.usuario, onCerrarSesion = {
                destinoAcceso = Rutas.LOGIN
                sesionViewModel.salir()
            })
        }
    }
}

// SIN SESIÓN
@Composable
fun NavegacionAcceso(destinoInicial: String, onEntrar: (Usuario) -> Unit) {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = destinoInicial) {
        composable(Rutas.LOGIN) {
            LoginScreen(
                onEntrar = onEntrar,
                onIrARegistro = { navController.navigate(Rutas.REGISTRO) }
            )
        }
        composable(Rutas.REGISTRO) {
            RegistroScreen(
                onEntrar = onEntrar,
                onVolver = {
                    if (!navController.popBackStack(Rutas.LOGIN, inclusive = false)) {
                        navController.navigate(Rutas.LOGIN) {
                            popUpTo(Rutas.REGISTRO) { inclusive = true }
                        }
                    }
                }
            )
        }
    }
}

// CON SESIÓN
internal interface ProveedorViewModelsNavegacion {
    @Composable
    fun inicio(entrada: NavBackStackEntry): InicioViewModel

    @Composable
    fun movimientos(entrada: NavBackStackEntry): MovimientosViewModel

    @Composable
    fun inversiones(entrada: NavBackStackEntry): InversionesViewModel

    @Composable
    fun estadisticas(entrada: NavBackStackEntry): EstadisticasViewModel

    @Composable
    fun ajustes(entrada: NavBackStackEntry): AjustesViewModel
}

internal object ProveedorViewModelsHilt : ProveedorViewModelsNavegacion {
    @Composable
    override fun inicio(entrada: NavBackStackEntry): InicioViewModel = hiltViewModel(entrada)

    @Composable
    override fun movimientos(entrada: NavBackStackEntry): MovimientosViewModel = hiltViewModel(entrada)

    @Composable
    override fun inversiones(entrada: NavBackStackEntry): InversionesViewModel = hiltViewModel(entrada)

    @Composable
    override fun estadisticas(entrada: NavBackStackEntry): EstadisticasViewModel = hiltViewModel(entrada)

    @Composable
    override fun ajustes(entrada: NavBackStackEntry): AjustesViewModel = hiltViewModel(entrada)
}

private fun seccionDeRuta(ruta: String?): String? = when (ruta) {
    Rutas.DETALLE_MOVIMIENTO -> Rutas.MOVIMIENTOS
    Rutas.DETALLE_INVERSION -> Rutas.INVERSIONES
    Rutas.ESTADISTICAS -> Rutas.INICIO
    else -> ruta
}

private const val ABRIR_FORMULARIO_MOVIMIENTO = "abrirFormularioMovimiento"

@Composable
internal fun NavegacionPrincipal(
    usuario: Usuario,
    onCerrarSesion: () -> Unit,
    navController: NavHostController = rememberNavController(),
    proveedorViewModels: ProveedorViewModelsNavegacion = ProveedorViewModelsHilt
) {
    val entradaActual by navController.currentBackStackEntryAsState()
    val rutaActual = seccionDeRuta(entradaActual?.destination?.route)

    BoxWithConstraints {
        // DISEÑO ADAPTATIVO
        val pantallaAncha = maxWidth >= 600.dp

        Scaffold(
            bottomBar = {
                if (!pantallaAncha) {
                    Column {
                        HorizontalDivider()
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            tonalElevation = 0.dp
                        ) {
                            for (seccion in SECCIONES) {
                                NavigationBarItem(
                                    selected = rutaActual == seccion.ruta,
                                    onClick = { irASeccion(navController, seccion.ruta) },
                                    icon = { Icon(painterResource(seccion.icono), contentDescription = null) },
                                    label = { EtiquetaSeccion(seccion.titulo) },
                                    colors = NavigationBarItemDefaults.colors(
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                    )
                                )
                            }
                        }
                    }
                }
            }
        ) { padding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                if (pantallaAncha) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        windowInsets = WindowInsets(0, 0, 0, 0)
                    ) {
                        for (seccion in SECCIONES) {
                            NavigationRailItem(
                                selected = rutaActual == seccion.ruta,
                                onClick = { irASeccion(navController, seccion.ruta) },
                                icon = { Icon(painterResource(seccion.icono), contentDescription = null) },
                                label = { EtiquetaSeccion(seccion.titulo) },
                                colors = NavigationRailItemDefaults.colors(
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                )
                            )
                        }
                    }
                }
                NavHost(
                    navController = navController,
                    startDestination = Rutas.INICIO,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(Rutas.INICIO) { entrada ->
                        ConDatosEfectivo(entrada, usuario, proveedorViewModels) { inicio, movimientos, inicioVm, movimientosVm ->
                            ConDatosInversiones(entrada, usuario, proveedorViewModels) { inversiones, inversionesVm ->
                                InicioScreen(
                                    usuario = usuario,
                                    estado = inicio,
                                    viewModel = inicioVm,
                                    movimientos = movimientos.carga,
                                    inversiones = inversiones.carga,
                                    onIrAMovimientos = { irASeccion(navController, Rutas.MOVIMIENTOS, restaurarEstado = false) },
                                    onRegistrarMovimiento = {
                                        irASeccion(navController, Rutas.MOVIMIENTOS, restaurarEstado = false)
                                        navController.getBackStackEntry(Rutas.MOVIMIENTOS)
                                            .savedStateHandle[ABRIR_FORMULARIO_MOVIMIENTO] = true
                                    },
                                    onIrAInversiones = { irASeccion(navController, Rutas.INVERSIONES, restaurarEstado = false) },
                                    onIrAEstadisticas = { navController.navigate(Rutas.ESTADISTICAS) },
                                    onReintentarMovimientos = { movimientosVm.cargarSiHaceFalta(usuario.uid) },
                                    onReintentarInversiones = { inversionesVm.cargarSiHaceFalta(usuario.uid) },
                                    onMovimientosConfirmados = { movimientosVm.sustituirMovimientos(usuario.uid, it) }
                                )
                            }
                        }
                    }
                    composable(Rutas.MOVIMIENTOS) { entrada ->
                        val abrirFormulario by entrada.savedStateHandle
                            .getStateFlow(ABRIR_FORMULARIO_MOVIMIENTO, false)
                            .collectAsStateWithLifecycle()
                        val inicio = remember(entrada) { navController.getBackStackEntry(Rutas.INICIO) }
                        ConDatosEfectivo(inicio, usuario, proveedorViewModels) { saldo, movimientos, inicioVm, movimientosVm ->
                            MovimientosScreen(
                                usuario = usuario,
                                inicio = saldo,
                                estado = movimientos,
                                viewModel = movimientosVm,
                                onReintentarSaldo = { inicioVm.reintentar(usuario.uid) },
                                onIrAInicio = { irASeccion(navController, Rutas.INICIO, restaurarEstado = false) },
                                onVerMovimiento = { navController.navigate(Rutas.detalleMovimiento(it)) },
                                abrirFormulario = abrirFormulario,
                                onFormularioAbierto = {
                                    entrada.savedStateHandle[ABRIR_FORMULARIO_MOVIMIENTO] = false
                                }
                            )
                        }
                    }
                    composable(
                        route = Rutas.DETALLE_MOVIMIENTO,
                        arguments = listOf(navArgument(Rutas.ID_MOVIMIENTO) { type = NavType.StringType })
                    ) { entrada ->
                        val inicio = remember(entrada) { navController.getBackStackEntry(Rutas.INICIO) }
                        val id = entrada.arguments?.getString(Rutas.ID_MOVIMIENTO).orEmpty()
                        ConDatosEfectivo(inicio, usuario, proveedorViewModels) { saldo, movimientos, inicioVm, movimientosVm ->
                            DetalleMovimientoScreen(
                                usuario = usuario,
                                inicio = saldo,
                                estado = movimientos,
                                viewModel = movimientosVm,
                                id = id,
                                onReintentarSaldo = { inicioVm.reintentar(usuario.uid) },
                                onVolver = { navController.popBackStack(Rutas.MOVIMIENTOS, inclusive = false) }
                            )
                        }
                    }
                    composable(Rutas.INVERSIONES) { entrada ->
                        val inicio = remember(entrada) { navController.getBackStackEntry(Rutas.INICIO) }
                        // Inversiones necesita el saldo inicial de Inicio para saber si puede descontar
                        val inicioVm = proveedorViewModels.inicio(inicio)
                        val estadoInicio by inicioVm.estado.collectAsStateWithLifecycle()
                        LaunchedEffect(usuario.uid, inicioVm) { inicioVm.cargarSiHaceFalta(usuario.uid) }
                        ConDatosInversiones(inicio, usuario, proveedorViewModels) { inversiones, inversionesVm ->
                            InversionesScreen(
                                usuario = usuario,
                                estado = inversiones,
                                viewModel = inversionesVm,
                                saldo = estadoInicio.saldoParaDescuento(),
                                onReintentarSaldo = { inicioVm.reintentar(usuario.uid) },
                                onDescontada = { inicioVm.recargarTotales(usuario.uid) },
                                onVerInversion = { navController.navigate(Rutas.detalleInversion(it)) }
                            )
                        }
                    }
                    composable(
                        route = Rutas.DETALLE_INVERSION,
                        arguments = listOf(navArgument(Rutas.ID_INVERSION) { type = NavType.StringType })
                    ) { entrada ->
                        val inicio = remember(entrada) { navController.getBackStackEntry(Rutas.INICIO) }
                        val inicioVm = proveedorViewModels.inicio(inicio)
                        val estadoInicio by inicioVm.estado.collectAsStateWithLifecycle()
                        LaunchedEffect(usuario.uid, inicioVm) { inicioVm.cargarSiHaceFalta(usuario.uid) }
                        val id = entrada.arguments?.getString(Rutas.ID_INVERSION).orEmpty()
                        ConDatosInversiones(inicio, usuario, proveedorViewModels) { inversiones, inversionesVm ->
                            DetalleInversionScreen(
                                usuario = usuario,
                                estado = inversiones,
                                viewModel = inversionesVm,
                                saldo = estadoInicio.saldoParaDescuento(),
                                id = id,
                                onReintentarSaldo = { inicioVm.reintentar(usuario.uid) },
                                onDatosCambiados = { inicioVm.recargarTotales(usuario.uid) },
                                onVolver = { navController.popBackStack(Rutas.INVERSIONES, inclusive = false) }
                            )
                        }
                    }
                    composable(Rutas.ESTADISTICAS) { entrada ->
                        val estadisticasVm = proveedorViewModels.estadisticas(entrada)
                        val estado by estadisticasVm.estado.collectAsStateWithLifecycle()
                        LaunchedEffect(usuario.uid, estadisticasVm) {
                            estadisticasVm.cargar(usuario.uid)
                        }
                        EstadisticasScreen(
                            estado = estado,
                            onReintentarMovimientos = {
                                estadisticasVm.reintentarMovimientos(usuario.uid)
                            },
                            onReintentarInversiones = {
                                estadisticasVm.reintentarInversiones(usuario.uid)
                            },
                            onCambiarMes = estadisticasVm::cambiarMes,
                            onVolver = {
                                if (!navController.popBackStack(Rutas.INICIO, inclusive = false)) {
                                    irASeccion(navController, Rutas.INICIO, restaurarEstado = false)
                                }
                            }
                        )
                    }
                    composable(Rutas.AJUSTES) { entrada ->
                        AjustesScreen(
                            usuario = usuario,
                            onCerrarSesion = onCerrarSesion,
                            viewModel = proveedorViewModels.ajustes(entrada)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ConDatosEfectivo(
    entradaInicio: NavBackStackEntry,
    usuario: Usuario,
    proveedorViewModels: ProveedorViewModelsNavegacion,
    contenido: @Composable (InicioUiState, MovimientosUiState, InicioViewModel, MovimientosViewModel) -> Unit
) {
    val inicioVm = proveedorViewModels.inicio(entradaInicio)
    val movimientosVm = proveedorViewModels.movimientos(entradaInicio)
    val inicio by inicioVm.estado.collectAsStateWithLifecycle()
    val movimientos by movimientosVm.estado.collectAsStateWithLifecycle()
    val saldoDisponible = inicio is InicioUiState.Cargado

    LaunchedEffect(usuario.uid, inicioVm) { inicioVm.cargarSiHaceFalta(usuario.uid) }
    LaunchedEffect(usuario.uid, movimientosVm, saldoDisponible) {
        if (saldoDisponible) movimientosVm.cargarSiHaceFalta(usuario.uid)
    }
    contenido(inicio, movimientos, inicioVm, movimientosVm)
}

@Composable
private fun ConDatosInversiones(
    entradaInicio: NavBackStackEntry,
    usuario: Usuario,
    proveedorViewModels: ProveedorViewModelsNavegacion,
    contenido: @Composable (InversionesUiState, InversionesViewModel) -> Unit
) {
    val inversionesVm = proveedorViewModels.inversiones(entradaInicio)
    val inversiones by inversionesVm.estado.collectAsStateWithLifecycle()

    LaunchedEffect(usuario.uid, inversionesVm) { inversionesVm.cargarSiHaceFalta(usuario.uid) }
    contenido(inversiones, inversionesVm)
}

private fun InicioUiState.saldoParaDescuento(): SaldoParaDescuento = when (this) {
    InicioUiState.Cargando -> SaldoParaDescuento.Cargando
    is InicioUiState.ErrorCarga -> SaldoParaDescuento.Error(mensaje)
    is InicioUiState.Formulario -> SaldoParaDescuento.SinSaldo
    is InicioUiState.Cargado -> SaldoParaDescuento.Disponible(saldo)
}

@Composable
private fun EtiquetaSeccion(titulo: String) {
    Text(
        titulo,
        style = MaterialTheme.typography.labelSmall.copy(
            letterSpacing = 0.sp,
            textGeometricTransform = TextGeometricTransform(scaleX = 0.94f)
        ),
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

private fun irASeccion(
    navController: NavHostController,
    ruta: String,
    restaurarEstado: Boolean = true
) {
    val destinoActual = navController.currentDestination?.route
    if (destinoActual == ruta) return
    if (seccionDeRuta(destinoActual) == ruta) {
        navController.popBackStack(ruta, inclusive = false)
        return
    }
    navController.navigate(ruta) {
        popUpTo(navController.graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = restaurarEstado
    }
}

@Composable
fun PantallaCarga() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CircularProgressIndicator()
        Text("Comprobando la sesión…", modifier = Modifier.padding(top = 16.dp))
    }
}

@Composable
fun PantallaErrorSesion(mensaje: String, onReintentar: () -> Unit, onSalir: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(mensaje, color = MaterialTheme.colorScheme.error)
        Button(onClick = onReintentar) {
            Text("Reintentar")
        }
        TextButton(onClick = onSalir) {
            Text("Iniciar sesión con otra cuenta")
        }
    }
}
