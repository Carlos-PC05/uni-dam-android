package com.example.aplicacion.ui.inversiones

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.aplicacion.data.repository.INVERSION_NO_EXISTE
import com.example.aplicacion.domain.acceso.Usuario
import com.example.aplicacion.domain.inversiones.Inversion
import com.example.aplicacion.ui.componentes.MensajeError
import com.example.aplicacion.ui.componentes.formatearEuros
import com.example.aplicacion.ui.componentes.formatearFecha

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InversionesScreen(
    usuario: Usuario,
    estado: InversionesUiState,
    viewModel: InversionesViewModel,
    saldo: SaldoParaDescuento,
    onReintentarSaldo: () -> Unit,
    onDescontada: () -> Unit,
    onVerInversion: (String) -> Unit
) {
    var formularioVisible by rememberSaveable { mutableStateOf(false) }
    var confirmacionMostrada by rememberSaveable { mutableStateOf<String?>(null) }
    val lista = rememberLazyListState()
    val confirmada = estado.confirmada

    LaunchedEffect(confirmada?.id) {
        if (confirmada != null && confirmada.id != confirmacionMostrada) {
            confirmacionMostrada = confirmada.id
            if (estado.formulario.errorGuardado == null) formularioVisible = false
        }
    }

    val carga = estado.carga
    val inversionesOrdenadas = remember(carga) {
        (carga as? CargaInversiones.Cargada)?.inversiones.orEmpty()
            .sortedByDescending { it.fechaCompra }
    }

    if (formularioVisible) {
        BackHandler { if (!estado.formulario.guardando) formularioVisible = false }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentWidth()
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            OutlinedButton(
                onClick = { formularioVisible = false },
                enabled = !estado.formulario.guardando
            ) { Text("Volver a Inversiones") }
            Text("Registrar inversión", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            FormularioInversion(estado.formulario, viewModel, saldo, onReintentarSaldo) {
                viewModel.guardar(usuario.uid, saldo, onDescontada)
            }
        }
        return
    }

    LazyColumn(
        state = lista,
        modifier = Modifier
            .fillMaxWidth()
            .wrapContentWidth()
            .widthIn(max = 640.dp)
            .fillMaxWidth()
            .imePadding(),
        contentPadding = PaddingValues(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Text("Inversiones", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                if (carga is CargaInversiones.Cargada) {
                    Button(
                        enabled = !estado.formulario.guardando,
                        onClick = { formularioVisible = true },
                        shape = MaterialTheme.shapes.small
                    ) { Text("Registrar inversión") }
                }
            }
        }
        when (carga) {
            CargaInversiones.Cargando -> item { Text("Consultando tus inversiones…") }
            is CargaInversiones.Error -> item {
                ErrorConsultaInversiones(carga.mensaje, onReintentar = { viewModel.cargarSiHaceFalta(usuario.uid) })
            }
            is CargaInversiones.Cargada -> {
                if (confirmada != null) item {
                    Text(
                        "Inversión guardada.",
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    )
                }
                if (estado.eliminacion is EliminacionInversion.Hecha) item {
                    Text(
                        "Inversión eliminada.",
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    )
                }
                if (inversionesOrdenadas.isEmpty()) item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "Aún no has registrado ninguna inversión.",
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
                items(inversionesOrdenadas, key = { it.id }) { inversion ->
                    FilaInversion(inversion, onClick = { onVerInversion(inversion.id) })
                }
            }
        }
    }
}

@Composable
fun DetalleInversionScreen(
    usuario: Usuario,
    estado: InversionesUiState,
    viewModel: InversionesViewModel,
    saldo: SaldoParaDescuento,
    id: String,
    onReintentarSaldo: () -> Unit,
    onEfectivoCambiado: () -> Unit,
    onVolver: () -> Unit
) {
    val carga = estado.carga
    val edicion = estado.edicion?.takeIf { it.id == id }
    val eliminacion = estado.eliminacion?.takeIf { it.id == id }
    val ocupado = edicion?.formulario?.guardando == true || eliminacion is EliminacionInversion.EnCurso
    var confirmarEliminacion by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(eliminacion) {
        if (eliminacion is EliminacionInversion.Hecha) onVolver()
    }
    if (edicion != null) {
        BackHandler { if (!ocupado) viewModel.cancelarEdicion() }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .wrapContentWidth()
            .widthIn(max = 560.dp)
            .fillMaxWidth()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        OutlinedButton(onClick = onVolver, enabled = !ocupado) { Text("Volver a Inversiones") }
        Text(
            if (edicion != null) "Editar inversión" else "Detalle de la inversión",
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center
        )
        when (carga) {
            CargaInversiones.Cargando -> Text("Consultando inversiones…")
            is CargaInversiones.Error -> ErrorConsultaInversiones(
                carga.mensaje,
                onReintentar = { viewModel.cargarSiHaceFalta(usuario.uid) }
            )
            is CargaInversiones.Cargada -> {
                val inversion = carga.inversiones.find { it.id == id }
                if (inversion == null) {
                    if (estado.retirada == id) MensajeError(INVERSION_NO_EXISTE)
                    else Text("La inversión no está disponible.")
                } else if (edicion != null) {
                    val avisoValoracion = if (edicion.cambiaValoracionInicial) {
                        "Aviso: al guardar, la valoración inicial de la compra se reemplazará por el nuevo importe y fecha de compra."
                    } else null

                    FormularioInversion(
                        estado = edicion.formulario,
                        saldo = saldo,
                        onNombre = viewModel::cambiarNombreEdicion,
                        onTipo = viewModel::cambiarTipoEdicion,
                        onTicker = viewModel::cambiarTickerEdicion,
                        onFechaCompra = viewModel::cambiarFechaCompraEdicion,
                        onImporteCompra = viewModel::cambiarImporteCompraEdicion,
                        onDescontarEfectivo = viewModel::cambiarDescontarEfectivoEdicion,
                        onReintentarSaldo = onReintentarSaldo,
                        mostrarValoracionActual = false,
                        avisoValoracionInicial = avisoValoracion,
                        textoBoton = "Guardar cambios",
                        onGuardar = {
                            viewModel.guardarEdicion(usuario.uid, saldo, onEfectivoCambiado)
                        }
                    )
                    OutlinedButton(
                        onClick = viewModel::cancelarEdicion,
                        enabled = !ocupado,
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.small
                    ) { Text("Cancelar edición") }
                } else {
                    if (estado.actualizada?.id == id) {
                        Text(
                            "Cambios guardados.",
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                        )
                    }
                    val valorActual = inversion.valorActualCentimos.toBigInteger()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.large)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (inversion.ticker != null) {
                                "${inversion.nombre} (${inversion.ticker})"
                            } else {
                                inversion.nombre
                            },
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = formatearEuros(valorActual),
                            style = MaterialTheme.typography.displaySmall,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Última valoración (${formatearFecha(inversion.ultimaValoracion?.fecha ?: inversion.fechaCompra)})",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }

                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Tipo de activo", style = MaterialTheme.typography.labelLarge)
                        Text(inversion.tipo.nombre)
                        HorizontalDivider()
                        if (inversion.ticker != null) {
                            Text("Ticker", style = MaterialTheme.typography.labelLarge)
                            Text(inversion.ticker)
                            HorizontalDivider()
                        }
                        Text("Fecha de compra", style = MaterialTheme.typography.labelLarge)
                        Text(formatearFecha(inversion.fechaCompra))
                        HorizontalDivider()
                        Text("Importe de compra", style = MaterialTheme.typography.labelLarge)
                        Text(formatearEuros(inversion.importeCompraCentimos.toBigInteger()))
                        HorizontalDivider()
                        Text("Descuento de efectivo", style = MaterialTheme.typography.labelLarge)
                        Text(
                            if (inversion.descontarEfectivo) "Descontada del saldo líquido"
                            else "Sin descuento de efectivo"
                        )
                    }

                    if (eliminacion is EliminacionInversion.Fallida) MensajeError(eliminacion.mensaje)

                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = { viewModel.empezarEdicion(inversion) },
                            enabled = !ocupado,
                            shape = MaterialTheme.shapes.small
                        ) { Text("Editar") }
                        OutlinedButton(
                            onClick = { confirmarEliminacion = true },
                            enabled = !ocupado,
                            shape = MaterialTheme.shapes.small,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) { Text(if (eliminacion is EliminacionInversion.EnCurso) "Eliminando…" else "Eliminar") }
                    }

                    if (confirmarEliminacion) {
                        val mensajeConfirmacion = if (inversion.descontarEfectivo) {
                            "Se eliminará la inversión, su historial de valoraciones y se devolverán ${formatearEuros(inversion.importeCompraCentimos.toBigInteger())} al saldo líquido. No se puede deshacer."
                        } else {
                            "Se eliminará la inversión y su historial de valoraciones. No se puede deshacer."
                        }
                        AlertDialog(
                            onDismissRequest = { confirmarEliminacion = false },
                            title = { Text("¿Eliminar esta inversión?") },
                            text = { Text(mensajeConfirmacion) },
                            confirmButton = {
                                TextButton(
                                    onClick = {
                                        confirmarEliminacion = false
                                        viewModel.eliminar(usuario.uid, id, onEfectivoCambiado)
                                    },
                                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                ) { Text("Eliminar") }
                            },
                            dismissButton = {
                                TextButton(onClick = { confirmarEliminacion = false }) { Text("Cancelar") }
                            }
                        )
                    }

                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Historial de valoraciones", style = MaterialTheme.typography.titleLarge)
                        val valoracionesOrdenadas = inversion.valoraciones.sortedByDescending { it.fecha }
                        if (valoracionesOrdenadas.isEmpty()) {
                            Text("Sin valoraciones registradas.")
                        } else {
                            for (valoracion in valoracionesOrdenadas) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(formatearFecha(valoracion.fecha), style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        formatearEuros(valoracion.centimos.toBigInteger()),
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                }
                                HorizontalDivider()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ErrorConsultaInversiones(mensaje: String, onReintentar: () -> Unit) {
    MensajeError(mensaje)
    Button(onClick = onReintentar) { Text("Reintentar") }
}

@Composable
private fun FilaInversion(inversion: Inversion, onClick: () -> Unit) {
    val fechaUltima = inversion.ultimaValoracion?.fecha ?: inversion.fechaCompra
    val valorActual = inversion.valorActualCentimos.toBigInteger()
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = 64.dp)
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = if (inversion.ticker != null) "${inversion.nombre} (${inversion.ticker})" else inversion.nombre,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "${inversion.tipo.nombre} · ${formatearFecha(fechaUltima)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = formatearEuros(valorActual),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.End
            )
        }
        HorizontalDivider()
    }
}
