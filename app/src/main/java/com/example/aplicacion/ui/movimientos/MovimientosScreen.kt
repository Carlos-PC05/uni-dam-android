package com.example.aplicacion.ui.movimientos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.aplicacion.R
import com.example.aplicacion.model.Movimiento
import com.example.aplicacion.model.Usuario
import com.example.aplicacion.ui.componentes.MensajeError
import com.example.aplicacion.ui.componentes.SelectorMes
import com.example.aplicacion.ui.componentes.formatearFecha
import com.example.aplicacion.ui.componentes.formatearImporteConSigno
import com.example.aplicacion.ui.componentes.formatearMes
import com.example.aplicacion.ui.theme.coloresFinancieros
import java.time.YearMonth

@Composable
fun MovimientosScreen(
    usuario: Usuario,
    mesCreado: YearMonth?,
    onMesCreadoConsumido: () -> Unit,
    onIrAInicio: () -> Unit,
    onNuevoMovimiento: () -> Unit,
    viewModel: MovimientosViewModel = hiltViewModel()
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()

    LaunchedEffect(usuario.uid) {
        viewModel.cargarSiHaceFalta(usuario.uid)
    }

    LaunchedEffect(mesCreado) {
        if (mesCreado != null) {
            viewModel.seleccionarMes(mesCreado)
            onMesCreadoConsumido()
        }
    }

    MovimientosContenido(
        estado = estado,
        onReintentar = { viewModel.reintentar(usuario.uid) },
        onIrAInicio = onIrAInicio,
        onNuevoMovimiento = onNuevoMovimiento,
        onMesAnterior = viewModel::mesAnterior,
        onMesSiguiente = viewModel::mesSiguiente
    )
}

@Composable
fun MovimientosContenido(
    estado: MovimientosUiState,
    onReintentar: () -> Unit,
    onIrAInicio: () -> Unit,
    onNuevoMovimiento: () -> Unit,
    onMesAnterior: () -> Unit,
    onMesSiguiente: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            if (estado is MovimientosUiState.Cargado) {
                ExtendedFloatingActionButton(
                    onClick = onNuevoMovimiento,
                    icon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_agregar),
                            contentDescription = null
                        )
                    },
                    text = { Text("Nuevo movimiento") }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text("Movimientos", style = MaterialTheme.typography.headlineMedium)

                when (estado) {
                    is MovimientosUiState.Cargando -> Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator()
                        Text("Consultando tus movimientos…")
                    }

                    is MovimientosUiState.ErrorCarga -> {
                        MensajeError(estado.mensaje)
                        Button(onClick = onReintentar) {
                            Text("Reintentar")
                        }
                    }

                    is MovimientosUiState.SinSaldoInicial -> {
                        Text(
                            text = "Configura primero tu saldo inicial en Inicio para poder registrar ingresos y gastos.",
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Button(onClick = onIrAInicio) {
                            Text("Ir a Inicio")
                        }
                    }

                    is MovimientosUiState.Cargado -> {
                        SelectorMes(
                            mes = estado.mesSeleccionado,
                            puedeRetroceder = estado.mesSeleccionado > estado.mesMinimo,
                            puedeAvanzar = estado.mesSeleccionado < estado.mesMaximo,
                            onAnterior = onMesAnterior,
                            onSiguiente = onMesSiguiente
                        )

                        if (estado.movimientosDelMes.isEmpty()) {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "No hay movimientos en ${formatearMes(estado.mesSeleccionado)}.",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "Pulsa «Nuevo movimiento» para registrar un ingreso o un gasto.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                contentPadding = PaddingValues(bottom = 88.dp)
                            ) {
                                items(
                                    items = estado.movimientosDelMes,
                                    key = { it.id },
                                    contentType = { "movimiento" }
                                ) { movimiento ->
                                    FilaMovimiento(movimiento = movimiento)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilaMovimiento(movimiento: Movimiento) {
    val esIngreso = movimiento.categoria.esIngreso
    val colorImporte = if (esIngreso) {
        MaterialTheme.coloresFinancieros.ingreso
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = movimiento.categoria.etiqueta,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = formatearFecha(movimiento.fecha),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (movimiento.nota.isNotBlank()) {
                    Text(
                        text = movimiento.nota,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = formatearImporteConSigno(movimiento.centimos, esIngreso),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = colorImporte
            )
        }
    }
}
