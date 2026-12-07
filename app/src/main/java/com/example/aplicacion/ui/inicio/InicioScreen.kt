package com.example.aplicacion.ui.inicio

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.aplicacion.domain.efectivo.ResumenEfectivo
import com.example.aplicacion.domain.efectivo.resumirEfectivo
import com.example.aplicacion.domain.efectivo.Movimiento
import com.example.aplicacion.domain.efectivo.SaldoInicial
import com.example.aplicacion.domain.acceso.Usuario
import com.example.aplicacion.ui.componentes.BotonPrincipal
import com.example.aplicacion.ui.componentes.CampoTexto
import com.example.aplicacion.ui.componentes.MensajeError
import com.example.aplicacion.ui.componentes.SelectorMes
import com.example.aplicacion.ui.componentes.formatearEuros
import com.example.aplicacion.ui.componentes.formatearEurosConSigno
import com.example.aplicacion.ui.movimientos.CargaMovimientos
import com.example.aplicacion.ui.theme.CifraEfectivo
import com.example.aplicacion.ui.theme.FondoEfectivo
import com.example.aplicacion.ui.theme.FondoEfectivoFinal
import com.example.aplicacion.ui.theme.colorImportePositivo
import java.time.YearMonth

@Composable
fun InicioScreen(
    usuario: Usuario,
    estado: InicioUiState,
    viewModel: InicioViewModel,
    movimientos: CargaMovimientos,
    onIrAMovimientos: () -> Unit,
    onReintentarMovimientos: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .wrapContentWidth()
            .widthIn(max = 760.dp)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Hola, ${usuario.nombre}", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)

        when (estado) {
            is InicioUiState.Cargado -> when (movimientos) {
                CargaMovimientos.Cargando -> Text("Consultando movimientos…")
                is CargaMovimientos.Error -> {
                    MensajeError(movimientos.mensaje)
                    Button(onClick = onReintentarMovimientos) { Text("Reintentar") }
                }
                is CargaMovimientos.Cargada -> ResumenEfectivo(estado.saldo, movimientos.movimientos, onIrAMovimientos)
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

@Composable
private fun ResumenEfectivo(
    saldo: SaldoInicial,
    movimientos: List<Movimiento>,
    onIrAMovimientos: () -> Unit
) {
    var mesGuardado by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    val mes = YearMonth.parse(mesGuardado)
    val resumen = remember(saldo, movimientos, mes) { resumirEfectivo(saldo, movimientos, mes) }

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cambiarMes: (YearMonth) -> Unit = { mesGuardado = it.toString() }
        if (maxWidth >= 640.dp * LocalDensity.current.fontScale) {
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                TarjetaEfectivo(resumen, Modifier.weight(1f))
                FlujoMensual(resumen, mes, cambiarMes, Modifier.weight(1f))
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
                TarjetaEfectivo(resumen)
                FlujoMensual(resumen, mes, cambiarMes)
            }
        }
    }
    TextButton(onClick = onIrAMovimientos, modifier = Modifier.fillMaxWidth()) {
        Text("Ver movimientos")
    }
}

@Composable
private fun TarjetaEfectivo(resumen: ResumenEfectivo, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)
            .background(Brush.horizontalGradient(listOf(FondoEfectivo, FondoEfectivoFinal)))
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text("Efectivo disponible", style = MaterialTheme.typography.bodyMedium, color = Color.White)
        Text(
            formatearEuros(resumen.efectivo),
            style = MaterialTheme.typography.displaySmall,
            color = CifraEfectivo,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun FlujoMensual(
    resumen: ResumenEfectivo,
    mes: YearMonth,
    onMes: (YearMonth) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Flujo de caja mensual", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        SelectorMes(mes, onMes)
        GraficoFlujo(resumen)
        HorizontalDivider()
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Flujo de caja", modifier = Modifier.weight(1f))
            Text(
                text = formatearEurosConSigno(resumen.flujo),
                color = if (resumen.flujo.signum() > 0) colorImportePositivo else Color.Unspecified,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.End
            )
        }
    }
}

// SALDO INICIAL
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FormularioSaldoInicial(
    estado: InicioUiState.Formulario,
    onCambiarImporte: (String) -> Unit,
    onCambiarSigno: (Boolean) -> Unit,
    onGuardar: () -> Unit
) {
    Text("¿Con cuánta liquidez empiezas?", style = MaterialTheme.typography.titleLarge)
    Text("Indica el efectivo disponible con el que empiezas hoy antes de registrar movimientos.")

    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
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
