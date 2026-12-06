package com.example.aplicacion.ui.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.aplicacion.model.Usuario
import com.example.aplicacion.ui.ajustes.AjustesScreen
import com.example.aplicacion.ui.auth.LoginScreen
import com.example.aplicacion.ui.auth.RegistroScreen
import com.example.aplicacion.ui.inicio.InicioScreen
import com.example.aplicacion.ui.movimientos.MovimientosScreen
import com.example.aplicacion.ui.movimientos.NuevoMovimientoScreen
import java.time.YearMonth

@Composable
fun AppNavegacion(sesionViewModel: SesionViewModel = hiltViewModel()) {
    val estado by sesionViewModel.estado.collectAsStateWithLifecycle()

    when (val actual = estado) {
        is EstadoSesion.Comprobando -> PantallaCarga()
        is EstadoSesion.Error -> PantallaErrorSesion(
            mensaje = actual.mensaje,
            onReintentar = { sesionViewModel.comprobar() },
            onSalir = { sesionViewModel.salir() }
        )
        is EstadoSesion.SinSesion -> NavegacionAcceso(onEntrar = { sesionViewModel.entrar(it) })
        is EstadoSesion.Conectado -> NavegacionPrincipal(
            usuario = actual.usuario,
            onCerrarSesion = { sesionViewModel.salir() }
        )
    }
}

// SIN SESIÓN
@Composable
fun NavegacionAcceso(onEntrar: (Usuario) -> Unit) {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = Rutas.LOGIN) {
        composable(Rutas.LOGIN) {
            LoginScreen(
                onEntrar = onEntrar,
                onIrARegistro = { navController.navigate(Rutas.REGISTRO) }
            )
        }
        composable(Rutas.REGISTRO) {
            RegistroScreen(
                onEntrar = onEntrar,
                onVolver = { navController.popBackStack() }
            )
        }
    }
}

// CON SESIÓN
@Composable
fun NavegacionPrincipal(usuario: Usuario, onCerrarSesion: () -> Unit) {
    val navController = rememberNavController()
    val entradaActual by navController.currentBackStackEntryAsState()
    val rutaActual = entradaActual?.destination?.route

    BoxWithConstraints {
        // DISEÑO ADAPTATIVO
        val pantallaAncha = maxWidth >= 600.dp
        val mostrarBarraPrincipal = SECCIONES.any { it.ruta == rutaActual }

        Scaffold(
            bottomBar = {
                if (!pantallaAncha && mostrarBarraPrincipal) {
                    NavigationBar {
                        for (seccion in SECCIONES) {
                            NavigationBarItem(
                                selected = rutaActual == seccion.ruta,
                                onClick = { irASeccion(navController, seccion.ruta) },
                                icon = { Icon(painterResource(seccion.icono), contentDescription = null) },
                                label = { Text(seccion.titulo) }
                            )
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
                if (pantallaAncha && mostrarBarraPrincipal) {
                    NavigationRail(windowInsets = WindowInsets(0, 0, 0, 0)) {
                        for (seccion in SECCIONES) {
                            NavigationRailItem(
                                selected = rutaActual == seccion.ruta,
                                onClick = { irASeccion(navController, seccion.ruta) },
                                icon = { Icon(painterResource(seccion.icono), contentDescription = null) },
                                label = { Text(seccion.titulo) }
                            )
                        }
                    }
                }
                NavHost(
                    navController = navController,
                    startDestination = Rutas.INICIO,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(Rutas.INICIO) { InicioScreen(usuario = usuario) }
                    composable(Rutas.MOVIMIENTOS) { backStackEntry ->
                        val mesCreadoTexto by backStackEntry.savedStateHandle
                            .getStateFlow<String?>("mes_creado", null)
                            .collectAsStateWithLifecycle()
                        MovimientosScreen(
                            usuario = usuario,
                            mesCreado = mesCreadoTexto?.let(YearMonth::parse),
                            onMesCreadoConsumido = {
                                backStackEntry.savedStateHandle.remove<String>("mes_creado")
                            },
                            onIrAInicio = { irASeccion(navController, Rutas.INICIO) },
                            onNuevoMovimiento = { navController.navigate(Rutas.NUEVO_MOVIMIENTO) }
                        )
                    }
                    composable(Rutas.NUEVO_MOVIMIENTO) {
                        NuevoMovimientoScreen(
                            usuario = usuario,
                            onVolver = { navController.popBackStack() },
                            onGuardado = { mes ->
                                navController.previousBackStackEntry
                                    ?.savedStateHandle
                                    ?.set("mes_creado", mes.toString())
                                navController.popBackStack()
                            }
                        )
                    }
                    composable(Rutas.INVERSIONES) { PendienteScreen(titulo = "Inversiones") }
                    composable(Rutas.AJUSTES) {
                        AjustesScreen(usuario = usuario, onCerrarSesion = onCerrarSesion)
                    }
                }
            }
        }
    }
}

private fun irASeccion(navController: NavHostController, ruta: String) {
    navController.navigate(ruta) {
        popUpTo(navController.graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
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
