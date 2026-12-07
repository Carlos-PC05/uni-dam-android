package com.example.aplicacion.ui.movimientos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.aplicacion.model.Movimiento
import com.example.aplicacion.model.Usuario
import com.example.aplicacion.ui.componentes.MensajeError
import com.example.aplicacion.ui.componentes.SelectorMes
import com.example.aplicacion.ui.componentes.formatearEurosConSigno
import com.example.aplicacion.ui.componentes.formatearFecha
import com.example.aplicacion.ui.inicio.InicioUiState
import java.time.YearMonth
import com.example.aplicacion.ui.theme.colorImportePositivo

@Composable
fun MovimientosScreen(
    usuario: Usuario,
    inicio: InicioUiState,
    estado: MovimientosUiState,
    viewModel: MovimientosViewModel,
    onReintentarSaldo: () -> Unit,
    onIrAInicio: () -> Unit,
    onVerMovimiento: (String) -> Unit
) {
    var formularioVisible by rememberSaveable { mutableStateOf(false) }
    var mesGuardado by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    var confirmacionMostrada by rememberSaveable { mutableStateOf<String?>(null) }
    val mes = YearMonth.parse(mesGuardado)
    val confirmado = estado.confirmado

    LaunchedEffect(confirmado?.id) {
        if (confirmado != null && confirmado.id != confirmacionMostrada) {
            confirmacionMostrada = confirmado.id
            mesGuardado = YearMonth.from(confirmado.fecha).toString()
            if (estado.formulario.errorGuardado == null) formularioVisible = false
        }
    }

    val carga = estado.carga
    val movimientosDelMes = remember(carga, mes) {
        (carga as? CargaMovimientos.Cargada)?.movimientos.orEmpty()
            .filter { YearMonth.from(it.fecha) == mes }
            .sortedByDescending { it.fecha }
    }

    LazyColumn(
        modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth().imePadding(),
        contentPadding = PaddingValues(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Text("Movimientos", style = MaterialTheme.typography.headlineMedium) }
        when (inicio) {
            InicioUiState.Cargando -> item { Text("Consultando tu saldo…") }
            is InicioUiState.ErrorCarga -> item { ErrorConsulta(inicio.mensaje, onReintentarSaldo) }
            is InicioUiState.Formulario -> item {
                Text("Registra el saldo inicial en Inicio para añadir movimientos.")
                Button(onClick = onIrAInicio) { Text("Ir a Inicio") }
            }
            is InicioUiState.Cargado -> when (carga) {
                CargaMovimientos.Cargando -> item { Text("Consultando movimientos…") }
                is CargaMovimientos.Error -> item {
                    ErrorConsulta(carga.mensaje, onReintentar = { viewModel.cargarSiHaceFalta(usuario.uid) })
                }
                is CargaMovimientos.Cargada -> {
                    item {
                        if (confirmado != null) {
                            Text("Movimiento guardado.", modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                        }
                        OutlinedButton(
                            enabled = !estado.formulario.guardando,
                            onClick = { formularioVisible = !formularioVisible }
                        ) { Text(if (formularioVisible) "Ocultar formulario" else "Registrar movimiento") }
                    }
                    if (formularioVisible) item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp)) {
                                FormularioMovimiento(estado.formulario, inicio.saldo, viewModel) {
                                    viewModel.guardar(usuario.uid, inicio.saldo)
                                }
                            }
                        }
                    }
                    item { SelectorMes(mes) { mesGuardado = it.toString() } }
                    if (movimientosDelMes.isEmpty()) item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Text("No hay movimientos en este mes.", modifier = Modifier.padding(16.dp))
                        }
                    }
                    items(movimientosDelMes, key = { it.id }) { movimiento ->
                        Card(onClick = { onVerMovimiento(movimiento.id) }, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                DatosMovimiento(movimiento)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DetalleMovimientoScreen(
    inicio: InicioUiState,
    carga: CargaMovimientos,
    id: String,
    onReintentarSaldo: () -> Unit,
    onReintentar: () -> Unit,
    onVolver: () -> Unit
) {
    Column(
        modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedButton(onClick = onVolver) { Text("Volver a Movimientos") }
        Text("Detalle del movimiento", style = MaterialTheme.typography.headlineMedium)
        when (inicio) {
            InicioUiState.Cargando -> Text("Consultando tu saldo…")
            is InicioUiState.ErrorCarga -> ErrorConsulta(inicio.mensaje, onReintentarSaldo)
            is InicioUiState.Formulario -> Text("El movimiento no está disponible.")
            is InicioUiState.Cargado -> when (carga) {
                CargaMovimientos.Cargando -> Text("Consultando movimientos…")
                is CargaMovimientos.Error -> ErrorConsulta(carga.mensaje, onReintentar)
                is CargaMovimientos.Cargada -> {
                    val movimiento = carga.movimientos.find { it.id == id }
                    if (movimiento == null) {
                        Text("El movimiento no está disponible.")
                    } else {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DatosMovimiento(movimiento)
                                Text(movimiento.nota ?: "Sin nota.")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ErrorConsulta(mensaje: String, onReintentar: () -> Unit) {
    MensajeError(mensaje)
    Button(onClick = onReintentar) { Text("Reintentar") }
}

@Composable
private fun DatosMovimiento(movimiento: Movimiento) {
    val ingreso = movimiento.categoria.esIngreso
    val centimos = movimiento.centimos.toBigInteger()
    Text(movimiento.categoria.nombre, style = MaterialTheme.typography.titleMedium)
    Text(formatearFecha(movimiento.fecha))
    Text(
        text = formatearEurosConSigno(if (ingreso) centimos else -centimos),
        color = if (ingreso && centimos.signum() > 0) colorImportePositivo else Color.Unspecified,
        style = MaterialTheme.typography.titleMedium
    )
}
