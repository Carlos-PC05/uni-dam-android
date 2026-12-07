package com.example.aplicacion.ui.inicio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.aplicacion.domain.resumirEfectivo
import com.example.aplicacion.model.Movimiento
import com.example.aplicacion.model.SaldoInicial
import com.example.aplicacion.model.Usuario
import com.example.aplicacion.ui.componentes.BotonPrincipal
import com.example.aplicacion.ui.componentes.CampoTexto
import com.example.aplicacion.ui.componentes.MensajeError
import com.example.aplicacion.ui.componentes.SelectorMes
import com.example.aplicacion.ui.componentes.formatearEuros
import com.example.aplicacion.ui.componentes.formatearEurosConSigno
import com.example.aplicacion.ui.componentes.formatearFecha
import com.example.aplicacion.ui.movimientos.CargaMovimientos
import com.example.aplicacion.ui.theme.colorImportePositivo
import java.time.YearMonth

@Composable
fun InicioScreen(
    usuario: Usuario,
    estado: InicioUiState,
    viewModel: InicioViewModel,
    movimientos: CargaMovimientos,
    onReintentarMovimientos: () -> Unit
) {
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

        when (estado) {
            is InicioUiState.Cargado -> when (movimientos) {
                CargaMovimientos.Cargando -> Text("Consultando movimientos…")
                is CargaMovimientos.Error -> {
                    MensajeError(movimientos.mensaje)
                    Button(onClick = onReintentarMovimientos) { Text("Reintentar") }
                }
                is CargaMovimientos.Cargada -> ResumenEfectivo(estado.saldo, movimientos.movimientos)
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
                Button(onClick = { viewModel.reintentar(usuario.uid) }) {
                    Text("Reintentar")
                }
            }
            is InicioUiState.Formulario -> FormularioSaldoInicial(
                estado = estado,
                onCambiarImporte = viewModel::cambiarImporte,
                onCambiarSigno = viewModel::cambiarSigno,
                onGuardar = { viewModel.guardar(usuario.uid) }
            )
        }
    }
}

// EFECTIVO
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ResumenEfectivo(saldo: SaldoInicial, movimientos: List<Movimiento>) {
    var mesGuardado by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    val mes = YearMonth.parse(mesGuardado)
    val resumen = remember(saldo, movimientos, mes) { resumirEfectivo(saldo, movimientos, mes) }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        )
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("Efectivo", style = MaterialTheme.typography.labelLarge)
            Text(formatearEuros(resumen.efectivo), style = MaterialTheme.typography.displaySmall)
            Text(
                text = "Saldo inicial registrado el ${formatearFecha(saldo.fecha)}",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
    Text("Flujo de caja mensual", style = MaterialTheme.typography.titleLarge)
    SelectorMes(mes, onMes = { mesGuardado = it.toString() })
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columnas = if (maxWidth >= 280.dp * LocalDensity.current.fontScale) 2 else 1
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            maxItemsInEachRow = columnas
        ) {
            ImporteMensual(
                etiqueta = "Ingresos",
                importe = formatearEurosConSigno(resumen.ingresos),
                modifier = Modifier.weight(1f),
                color = if (resumen.ingresos.signum() > 0) colorImportePositivo else Color.Unspecified
            )
            ImporteMensual(
                etiqueta = "Gastos",
                importe = formatearEurosConSigno(resumen.gastos.negate()),
                modifier = Modifier.weight(1f)
            )
        }
    }
    ImporteMensual(
        etiqueta = "Flujo de caja",
        importe = formatearEurosConSigno(resumen.flujo),
        modifier = Modifier.fillMaxWidth(),
        color = if (resumen.flujo.signum() > 0) colorImportePositivo else Color.Unspecified
    )
}

@Composable
private fun ImporteMensual(
    etiqueta: String,
    importe: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified
) {
    Card(modifier = modifier) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(etiqueta, style = MaterialTheme.typography.labelLarge)
            Text(importe, color = color, style = MaterialTheme.typography.titleMedium)
        }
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
