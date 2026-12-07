package com.example.aplicacion.ui.movimientos

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.aplicacion.R
import com.example.aplicacion.domain.efectivo.CategoriaMovimiento
import com.example.aplicacion.domain.efectivo.Movimiento
import com.example.aplicacion.domain.efectivo.filtrarMovimientos
import com.example.aplicacion.domain.acceso.Usuario
import com.example.aplicacion.ui.componentes.MensajeError
import com.example.aplicacion.ui.componentes.SelectorMes
import com.example.aplicacion.ui.componentes.etiqueta
import com.example.aplicacion.ui.componentes.formatearEurosConSigno
import com.example.aplicacion.ui.componentes.formatearFecha
import com.example.aplicacion.ui.inicio.InicioUiState
import com.example.aplicacion.ui.theme.colorImportePositivo
import java.time.YearMonth

@OptIn(ExperimentalLayoutApi::class)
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
    // null = todas las categorías
    var categoria by rememberSaveable { mutableStateOf<CategoriaMovimiento?>(null) }
    val lista = rememberLazyListState()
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
    val movimientosFiltrados = remember(carga, mes, categoria) {
        filtrarMovimientos((carga as? CargaMovimientos.Cargada)?.movimientos.orEmpty(), mes, categoria)
    }

    if (formularioVisible && inicio is InicioUiState.Cargado) {
        BackHandler { if (!estado.formulario.guardando) formularioVisible = false }
        Column(
            modifier = Modifier.fillMaxWidth().wrapContentWidth().widthIn(max = 480.dp)
                .fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            OutlinedButton(
                onClick = { formularioVisible = false },
                enabled = !estado.formulario.guardando
            ) { Text("Volver a Movimientos") }
            Text("Registrar movimiento", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            FormularioMovimiento(estado.formulario, inicio.saldo, viewModel) {
                viewModel.guardar(usuario.uid, inicio.saldo)
            }
        }
        return
    }

    LazyColumn(
        state = lista,
        modifier = Modifier.fillMaxWidth().wrapContentWidth().widthIn(max = 640.dp).fillMaxWidth().imePadding(),
        contentPadding = PaddingValues(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Text("Movimientos", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                if (inicio is InicioUiState.Cargado && carga is CargaMovimientos.Cargada) {
                    Button(
                        enabled = !estado.formulario.guardando,
                        onClick = { formularioVisible = true },
                        shape = MaterialTheme.shapes.small
                    ) { Text("Registrar movimiento") }
                }
            }
        }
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
                    if (confirmado != null) item {
                        Text("Movimiento guardado.", modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    }
                    item {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SelectorMes(mes) { mesGuardado = it.toString() }
                            SelectorCategoria(categoria) { categoria = it }
                        }
                    }
                    if (movimientosFiltrados.isEmpty()) item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                mensajeSinMovimientos(mes, categoria),
                                modifier = Modifier.padding(16.dp).semantics { liveRegion = LiveRegionMode.Polite }
                            )
                        }
                    }
                    items(movimientosFiltrados, key = { it.id }) { movimiento ->
                        FilaMovimiento(movimiento, onClick = { onVerMovimiento(movimiento.id) })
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
        modifier = Modifier.fillMaxWidth().wrapContentWidth().widthIn(max = 560.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        OutlinedButton(onClick = onVolver) { Text("Volver a Movimientos") }
        Text("Detalle del movimiento", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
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
                        Column(
                            modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)
                                .background(MaterialTheme.colorScheme.primaryContainer).padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(movimiento.categoria.nombre, style = MaterialTheme.typography.titleMedium)
                            ImporteMovimiento(movimiento, destacado = true)
                        }
                        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Fecha", style = MaterialTheme.typography.labelLarge)
                            Text(formatearFecha(movimiento.fecha))
                            HorizontalDivider()
                            Text("Nota", style = MaterialTheme.typography.labelLarge)
                            Text(movimiento.nota ?: "Sin nota.")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectorCategoria(categoria: CategoriaMovimiento?, onCategoria: (CategoriaMovimiento?) -> Unit) {
    var abierto by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { abierto = true }, shape = MaterialTheme.shapes.small) {
            Text(categoria?.nombre ?: "Todas las categorías")
            Spacer(Modifier.width(6.dp))
            Icon(painterResource(R.drawable.ic_expandir), contentDescription = null)
        }
        DropdownMenu(expanded = abierto, onDismissRequest = { abierto = false }) {
            for (opcion in listOf(null) + CategoriaMovimiento.entries) {
                DropdownMenuItem(
                    modifier = Modifier.semantics { selected = opcion == categoria },
                    text = {
                        Text(
                            opcion?.nombre ?: "Todas las categorías",
                            color = if (opcion == categoria) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurface
                        )
                    },
                    onClick = {
                        abierto = false
                        onCategoria(opcion)
                    }
                )
            }
        }
    }
}

private fun mensajeSinMovimientos(mes: YearMonth, categoria: CategoriaMovimiento?): String {
    val periodo = mes.etiqueta()
    return if (categoria == null) "No hay movimientos en $periodo."
    else "No hay movimientos de ${categoria.nombre} en $periodo."
}

@Composable
private fun ErrorConsulta(mensaje: String, onReintentar: () -> Unit) {
    MensajeError(mensaje)
    Button(onClick = onReintentar) { Text("Reintentar") }
}

@Composable
private fun FilaMovimiento(movimiento: Movimiento, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = 64.dp).padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier.size(36.dp).clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (movimiento.categoria.esIngreso) "↗" else "↘",
                    modifier = Modifier.semantics { hideFromAccessibility() }
                )
            }
            Column(Modifier.weight(1f)) {
                Text(movimiento.categoria.nombre, style = MaterialTheme.typography.titleMedium)
                Text(
                    formatearFecha(movimiento.fecha),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            ImporteMovimiento(movimiento, modifier = Modifier.weight(1f))
        }
        HorizontalDivider()
    }
}

@Composable
private fun ImporteMovimiento(
    movimiento: Movimiento,
    modifier: Modifier = Modifier,
    destacado: Boolean = false
) {
    val ingreso = movimiento.categoria.esIngreso
    val centimos = movimiento.centimos.toBigInteger()
    Text(
        text = formatearEurosConSigno(if (ingreso) centimos else -centimos),
        color = if (ingreso && centimos.signum() > 0) colorImportePositivo else Color.Unspecified,
        style = if (destacado) MaterialTheme.typography.displaySmall else MaterialTheme.typography.titleMedium,
        textAlign = if (destacado) TextAlign.Center else TextAlign.End,
        modifier = modifier
    )
}
