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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.aplicacion.model.SaldoInicial
import com.example.aplicacion.model.Usuario
import com.example.aplicacion.model.formatearEuros
import com.example.aplicacion.model.formatearFecha
import com.example.aplicacion.ui.componentes.BotonPrincipal
import com.example.aplicacion.ui.componentes.CampoTexto
import com.example.aplicacion.ui.componentes.MensajeError
import java.time.LocalDate

@Composable
fun InicioScreen(
    usuario: Usuario,
    viewModel: InicioViewModel = hiltViewModel()
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()

    LaunchedEffect(usuario.uid) {
        viewModel.cargar(usuario.uid)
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

        val saldo = estado.saldo
        val errorCarga = estado.errorCarga
        if (saldo != null) {
            ResumenEfectivo(saldo)
        } else if (estado.cargando) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator()
                Text("Consultando tu saldo…")
            }
        } else if (errorCarga != null) {
            MensajeError(errorCarga)
            Button(onClick = { viewModel.cargar(usuario.uid) }) {
                Text("Reintentar")
            }
        } else {
            FormularioSaldoInicial(
                estado = estado,
                onCambiarImporte = viewModel::cambiarImporte,
                onCambiarFecha = viewModel::cambiarFecha,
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
                text = "Saldo inicial al comienzo del ${formatearFecha(saldo.fecha)}",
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
    estado: InicioUiState,
    onCambiarImporte: (String) -> Unit,
    onCambiarFecha: (LocalDate) -> Unit,
    onGuardar: () -> Unit
) {
    var eligiendoFecha by rememberSaveable { mutableStateOf(false) }

    Text("Configura tu saldo inicial", style = MaterialTheme.typography.titleLarge)
    Text("Indica cuánto efectivo tenías al comienzo del día elegido, antes de registrar movimientos.")

    CampoTexto(
        valor = estado.importe,
        onCambio = onCambiarImporte,
        etiqueta = "Importe (€)",
        error = estado.errorImporte,
        habilitado = !estado.guardando,
        tipoTeclado = KeyboardType.Decimal,
        ayuda = "Admite cero y negativos, con hasta dos decimales."
    )

    Text("Fecha inicial", style = MaterialTheme.typography.labelLarge)
    OutlinedButton(
        onClick = { eligiendoFecha = true },
        enabled = !estado.guardando,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(formatearFecha(estado.fecha))
    }
    val errorFecha = estado.errorFecha
    if (errorFecha != null) {
        MensajeError(errorFecha)
    }

    val errorGuardado = estado.errorGuardado
    if (errorGuardado != null) {
        MensajeError(errorGuardado)
    }

    BotonPrincipal(texto = "Guardar saldo inicial", cargando = estado.guardando, onClick = onGuardar)

    if (eligiendoFecha) {
        SelectorFecha(
            fecha = estado.fecha,
            onElegir = onCambiarFecha,
            onCerrar = { eligiendoFecha = false }
        )
    }
}
