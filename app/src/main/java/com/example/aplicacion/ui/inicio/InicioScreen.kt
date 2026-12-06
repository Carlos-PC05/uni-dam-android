package com.example.aplicacion.ui.inicio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.aplicacion.model.SaldoInicial
import com.example.aplicacion.model.Usuario
import com.example.aplicacion.ui.componentes.BotonPrincipal
import com.example.aplicacion.ui.componentes.CampoTexto
import com.example.aplicacion.ui.componentes.MensajeError
import com.example.aplicacion.ui.componentes.SelectorMes
import com.example.aplicacion.ui.componentes.formatearEuros
import com.example.aplicacion.ui.componentes.formatearFecha
import com.example.aplicacion.ui.componentes.formatearFlujoEuros
import com.example.aplicacion.ui.componentes.formatearImporteConSigno
import com.example.aplicacion.ui.theme.coloresFinancieros

@Composable
fun InicioScreen(
    usuario: Usuario,
    viewModel: InicioViewModel = hiltViewModel()
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()

    LaunchedEffect(usuario.uid) {
        viewModel.cargarSiHaceFalta(usuario.uid)
    }

    InicioContenido(
        nombreUsuario = usuario.nombre,
        estado = estado,
        onReintentar = { viewModel.reintentar(usuario.uid) },
        onCambiarImporte = viewModel::cambiarImporte,
        onCambiarSigno = viewModel::cambiarSigno,
        onGuardar = { viewModel.guardar(usuario.uid) },
        onMesAnterior = viewModel::mesAnterior,
        onMesSiguiente = viewModel::mesSiguiente
    )
}

@Composable
fun InicioContenido(
    nombreUsuario: String,
    estado: InicioUiState,
    onReintentar: () -> Unit,
    onCambiarImporte: (String) -> Unit,
    onCambiarSigno: (Boolean) -> Unit,
    onGuardar: () -> Unit,
    onMesAnterior: () -> Unit,
    onMesSiguiente: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .widthIn(max = 600.dp)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Hola, $nombreUsuario", style = MaterialTheme.typography.headlineMedium)

        when (estado) {
            is InicioUiState.Cargado -> {
                ResumenEfectivo(
                    saldo = estado.saldo,
                    efectivoCentimos = estado.efectivoCentimos
                )
                ResumenMensualCard(
                    estado = estado,
                    onMesAnterior = onMesAnterior,
                    onMesSiguiente = onMesSiguiente
                )
                Text(
                    text = "Pendiente: aquí aparecerán la deuda y el patrimonio neto.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            is InicioUiState.Cargando -> Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator()
                Text("Consultando tu saldo…")
            }
            is InicioUiState.ErrorCarga -> {
                MensajeError(estado.mensaje)
                Button(onClick = onReintentar) {
                    Text("Reintentar")
                }
            }
            is InicioUiState.Formulario -> FormularioSaldoInicial(
                estado = estado,
                onCambiarImporte = onCambiarImporte,
                onCambiarSigno = onCambiarSigno,
                onGuardar = onGuardar
            )
        }
    }
}

// EFECTIVO
@Composable
private fun ResumenEfectivo(saldo: SaldoInicial, efectivoCentimos: Long) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("Efectivo", style = MaterialTheme.typography.labelLarge)
            Text(formatearEuros(efectivoCentimos), style = MaterialTheme.typography.headlineSmall)
            Text(
                text = "Saldo inicial registrado el ${formatearFecha(saldo.fecha)}",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

// RESUMEN MENSUAL
@Composable
private fun ResumenMensualCard(
    estado: InicioUiState.Cargado,
    onMesAnterior: () -> Unit,
    onMesSiguiente: () -> Unit
) {
    val resumen = estado.resumenMensual
    val colores = MaterialTheme.coloresFinancieros

    val textoIngresos = if (resumen.ingresosCentimos == 0L) {
        formatearEuros(0L)
    } else {
        formatearImporteConSigno(resumen.ingresosCentimos, esIngreso = true)
    }
    val colorIngresos = if (resumen.ingresosCentimos > 0L) {
        colores.ingreso
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    val textoGastos = if (resumen.gastosCentimos == 0L) {
        formatearEuros(0L)
    } else {
        formatearImporteConSigno(resumen.gastosCentimos, esIngreso = false)
    }

    val flujo = resumen.flujoCajaCentimos
    val colorFlujo = when {
        flujo > 0L -> colores.ingreso
        flujo < 0L -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurface
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Resumen del mes", style = MaterialTheme.typography.titleMedium)

            SelectorMes(
                mes = estado.mesSeleccionado,
                puedeRetroceder = estado.mesSeleccionado > estado.mesMinimo,
                puedeAvanzar = estado.mesSeleccionado < estado.mesMaximo,
                onAnterior = onMesAnterior,
                onSiguiente = onMesSiguiente
            )

            FilaResumen(
                etiqueta = "Ingresos",
                valor = textoIngresos,
                colorValor = colorIngresos
            )
            FilaResumen(
                etiqueta = "Gastos",
                valor = textoGastos,
                colorValor = MaterialTheme.colorScheme.onSurface
            )

            HorizontalDivider()

            FilaResumen(
                etiqueta = "Flujo de caja cotidiano",
                valor = formatearFlujoEuros(flujo),
                colorValor = colorFlujo,
                destacado = true
            )
            Text(
                text = "Ingresos menos gastos del mes (sin inversiones ni ajustes).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun FilaResumen(
    etiqueta: String,
    valor: String,
    colorValor: Color,
    destacado: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = etiqueta,
            style = if (destacado) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium
        )
        Text(
            text = valor,
            style = if (destacado) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
            fontWeight = if (destacado) FontWeight.SemiBold else FontWeight.Medium,
            color = colorValor
        )
    }
}

// SALDO INICIAL
@Composable
private fun FormularioSaldoInicial(
    estado: InicioUiState.Formulario,
    onCambiarImporte: (String) -> Unit,
    onCambiarSigno: (Boolean) -> Unit,
    onGuardar: () -> Unit
) {
    Text("¿Con cuánta liquidez empiezas?", style = MaterialTheme.typography.titleLarge)
    Text("Indica el efectivo disponible con el que empiezas hoy antes de registrar movimientos.")

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = !estado.negativo,
            onClick = { onCambiarSigno(false) },
            enabled = !estado.guardando,
            label = { Text("Positivo (+)") }
        )
        FilterChip(
            selected = estado.negativo,
            onClick = { onCambiarSigno(true) },
            enabled = !estado.guardando,
            label = { Text("Negativo (−)") }
        )
    }

    CampoTexto(
        valor = estado.importe,
        onCambio = onCambiarImporte,
        etiqueta = "Importe (€)",
        error = estado.errorImporte,
        habilitado = !estado.guardando,
        tipoTeclado = KeyboardType.Decimal,
        ayuda = "Elige si es positivo o negativo; usa como mucho dos decimales."
    )

    val errorGuardado = estado.errorGuardado
    if (errorGuardado != null) {
        MensajeError(errorGuardado)
    }

    BotonPrincipal(texto = "Guardar saldo inicial", cargando = estado.guardando, onClick = onGuardar)
}
