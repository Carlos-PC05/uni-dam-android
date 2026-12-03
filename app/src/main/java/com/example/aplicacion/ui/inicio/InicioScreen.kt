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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.aplicacion.model.SaldoInicial
import com.example.aplicacion.model.Usuario
import com.example.aplicacion.ui.componentes.BotonPrincipal
import com.example.aplicacion.ui.componentes.CampoTexto
import com.example.aplicacion.ui.componentes.MensajeError
import com.example.aplicacion.ui.componentes.formatearEuros
import com.example.aplicacion.ui.componentes.formatearFecha

@Composable
fun InicioScreen(
    usuario: Usuario,
    viewModel: InicioViewModel = hiltViewModel()
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()

    LaunchedEffect(usuario.uid) {
        viewModel.cargarSiHaceFalta(usuario.uid)
    }

    Column(
        modifier = Modifier
            .widthIn(max = 600.dp)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Hola, ${usuario.nombre}", style = MaterialTheme.typography.headlineMedium)

        when (val actual = estado) {
            is InicioUiState.Cargado -> ResumenEfectivo(actual.saldo)
            is InicioUiState.Cargando -> Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator()
                Text("Consultando tu saldo…")
            }
            is InicioUiState.ErrorCarga -> {
                MensajeError(actual.mensaje)
                Button(onClick = { viewModel.reintentar(usuario.uid) }) {
                    Text("Reintentar")
                }
            }
            is InicioUiState.Formulario -> FormularioSaldoInicial(
                estado = actual,
                onCambiarImporte = viewModel::cambiarImporte,
                onCambiarSigno = viewModel::cambiarSigno,
                onGuardar = { viewModel.guardar(usuario.uid) }
            )
        }
    }
}

// EFECTIVO
@Composable
private fun ResumenEfectivo(saldo: SaldoInicial) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("Efectivo", style = MaterialTheme.typography.labelLarge)
            Text(formatearEuros(saldo.centimos), style = MaterialTheme.typography.headlineSmall)
            Text(
                text = "Saldo inicial registrado el ${formatearFecha(saldo.fecha)}",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
    Text(
        text = "Pendiente: aquí aparecerán el resumen del mes y el patrimonio.",
        style = MaterialTheme.typography.bodyMedium
    )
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
