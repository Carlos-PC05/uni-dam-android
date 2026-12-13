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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import com.example.aplicacion.domain.acceso.Usuario
import com.example.aplicacion.domain.efectivo.Movimiento
import com.example.aplicacion.domain.efectivo.ResumenEfectivo
import com.example.aplicacion.domain.efectivo.ResumenPatrimonio
import com.example.aplicacion.domain.efectivo.SaldoInicial
import com.example.aplicacion.domain.efectivo.resumirEfectivo
import com.example.aplicacion.domain.efectivo.resumirPatrimonio
import com.example.aplicacion.ui.componentes.BotonPrincipal
import com.example.aplicacion.ui.componentes.CampoTexto
import com.example.aplicacion.ui.componentes.MensajeError
import com.example.aplicacion.ui.componentes.MensajeInformativo
import com.example.aplicacion.ui.componentes.SelectorMes
import com.example.aplicacion.ui.componentes.formatearEuros
import com.example.aplicacion.ui.componentes.formatearEurosConSigno
import com.example.aplicacion.ui.componentes.formatearFecha
import com.example.aplicacion.ui.inversiones.CargaInversiones
import com.example.aplicacion.ui.movimientos.CargaMovimientos
import com.example.aplicacion.ui.theme.CifraEfectivo
import com.example.aplicacion.ui.theme.FondoEfectivo
import com.example.aplicacion.ui.theme.FondoEfectivoFinal
import com.example.aplicacion.ui.theme.colorImportePositivo
import java.time.YearMonth

// Color claro de error con contraste > 6,5:1 sobre el degradado verde oscuro (#00482F..#006642)
private val CifraPatrimonioNegativo = Color(0xFFFFB4AB)

@Composable
fun InicioScreen(
    usuario: Usuario,
    estado: InicioUiState,
    viewModel: InicioViewModel,
    movimientos: CargaMovimientos,
    inversiones: CargaInversiones,
    onIrAMovimientos: () -> Unit,
    onIrAInversiones: () -> Unit,
    onIrAEstadisticas: () -> Unit,
    onReintentarMovimientos: () -> Unit,
    onReintentarInversiones: () -> Unit,
    onMovimientosConfirmados: (List<Movimiento>) -> Unit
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
                is CargaMovimientos.Cargando -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator()
                        Text("Consultando tu patrimonio…")
                    }
                }
                is CargaMovimientos.Error -> {
                    MensajeError(movimientos.mensaje)
                    Button(onClick = onReintentarMovimientos) { Text("Reintentar") }
                }
                is CargaMovimientos.Cargada -> {
                    ResumenInicio(
                        estado = estado,
                        movimientos = movimientos.movimientos,
                        inversiones = inversiones,
                        onIrAMovimientos = onIrAMovimientos,
                        onIrAInversiones = onIrAInversiones,
                        onIrAEstadisticas = onIrAEstadisticas,
                        onReintentarInversiones = onReintentarInversiones,
                        onReintentarDeuda = { viewModel.reintentarDeuda(usuario.uid) }
                    )
                    if (estado.totalesPendientes) {
                        MensajeError("El efectivo está pendiente de actualizar con tu última compra descontada.")
                        Button(onClick = { viewModel.recargarTotales(usuario.uid) }) { Text("Actualizar") }
                    }
                    OperacionesInicio(
                        estado = estado,
                        movimientos = movimientos.movimientos,
                        onAbrir = viewModel::abrir,
                        onCambiarImporte = viewModel::cambiarImporte,
                        onCambiarSigno = viewModel::cambiarSigno,
                        onGuardar = { viewModel.guardarOperacion(usuario.uid, onMovimientosConfirmados) },
                        onCancelar = viewModel::cancelar
                    )
                }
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
private fun ResumenInicio(
    estado: InicioUiState.Cargado,
    movimientos: List<Movimiento>,
    inversiones: CargaInversiones,
    onIrAMovimientos: () -> Unit,
    onIrAInversiones: () -> Unit,
    onIrAEstadisticas: () -> Unit,
    onReintentarInversiones: () -> Unit,
    onReintentarDeuda: () -> Unit
) {
    var mesGuardado by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    val mes = YearMonth.parse(mesGuardado)
    val resumenEfectivo = remember(estado.saldo, movimientos, mes, estado.ajustes, estado.descuentos) {
        resumirEfectivo(estado.saldo, movimientos, mes, estado.ajustes, estado.descuentos)
    }
    val listaInversiones = (inversiones as? CargaInversiones.Cargada)?.inversiones.orEmpty()
    val patrimonio = remember(resumenEfectivo.efectivo, listaInversiones, estado.deudaCentimos) {
        resumirPatrimonio(resumenEfectivo.efectivo, listaInversiones, estado.deudaCentimos)
    }

    val efectivoPendiente = estado.totalesPendientes || estado.recargandoTotales
    val inversionesPendientes = inversiones is CargaInversiones.Cargando
    val deudaPendiente = estado.cargandoDeuda
    val errorInversiones = (inversiones as? CargaInversiones.Error)?.mensaje
    val errorDeuda = estado.errorDeuda
    val patrimonioDisponible = !efectivoPendiente &&
        inversiones is CargaInversiones.Cargada &&
        !deudaPendiente &&
        errorDeuda == null

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cambiarMes: (YearMonth) -> Unit = { mesGuardado = it.toString() }
        if (maxWidth >= 640.dp * LocalDensity.current.fontScale) {
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    TarjetaPatrimonio(
                        patrimonio = patrimonio,
                        disponible = patrimonioDisponible,
                        pendiente = efectivoPendiente || inversionesPendientes || deudaPendiente
                    )
                    DesglosePatrimonio(
                        patrimonio = patrimonio,
                        efectivoPendiente = efectivoPendiente,
                        inversiones = inversiones,
                        cargandoDeuda = estado.cargandoDeuda,
                        errorDeuda = errorDeuda,
                        onIrAInversiones = onIrAInversiones,
                        onReintentarInversiones = onReintentarInversiones,
                        onReintentarDeuda = onReintentarDeuda
                    )
                }
                FlujoMensual(resumenEfectivo, mes, cambiarMes, Modifier.weight(1f))
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                TarjetaPatrimonio(
                    patrimonio = patrimonio,
                    disponible = patrimonioDisponible,
                    pendiente = efectivoPendiente || inversionesPendientes || deudaPendiente
                )
                DesglosePatrimonio(
                    patrimonio = patrimonio,
                    efectivoPendiente = efectivoPendiente,
                    inversiones = inversiones,
                    cargandoDeuda = estado.cargandoDeuda,
                    errorDeuda = errorDeuda,
                    onIrAInversiones = onIrAInversiones,
                    onReintentarInversiones = onReintentarInversiones,
                    onReintentarDeuda = onReintentarDeuda
                )
                FlujoMensual(resumenEfectivo, mes, cambiarMes)
            }
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        TextButton(onClick = onIrAMovimientos, modifier = Modifier.weight(1f)) {
            Text("Ver movimientos")
        }
        TextButton(onClick = onIrAEstadisticas, modifier = Modifier.weight(1f)) {
            Text("Ver estadísticas")
        }
    }
}

@Composable
private fun TarjetaPatrimonio(
    patrimonio: ResumenPatrimonio,
    disponible: Boolean,
    pendiente: Boolean,
    modifier: Modifier = Modifier
) {
    val colorCifra = when {
        !disponible -> CifraEfectivo
        patrimonio.patrimonioNeto.signum() < 0 -> CifraPatrimonioNegativo
        else -> CifraEfectivo
    }
    val textoCifra = when {
        disponible -> formatearEuros(patrimonio.patrimonioNeto)
        pendiente -> "Pendiente…"
        else -> "No disponible"
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(Brush.horizontalGradient(listOf(FondoEfectivo, FondoEfectivoFinal)))
            .padding(horizontal = 24.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text("Patrimonio neto", style = MaterialTheme.typography.bodyMedium, color = Color.White)
        Text(
            textoCifra,
            style = MaterialTheme.typography.displaySmall,
            color = colorCifra,
            textAlign = TextAlign.Center
        )
        Text(
            "Efectivo + inversiones − deuda",
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.85f),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun DesglosePatrimonio(
    patrimonio: ResumenPatrimonio,
    efectivoPendiente: Boolean,
    inversiones: CargaInversiones,
    cargandoDeuda: Boolean,
    errorDeuda: String?,
    onIrAInversiones: () -> Unit,
    onReintentarInversiones: () -> Unit,
    onReintentarDeuda: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FilaPatrimonio(
                etiqueta = "Efectivo disponible",
                valor = if (efectivoPendiente) "Pendiente…" else formatearEuros(patrimonio.efectivo),
                colorValor = if (!efectivoPendiente && patrimonio.efectivo.signum() < 0) {
                    MaterialTheme.colorScheme.error
                } else {
                    Color.Unspecified
                }
            )
            HorizontalDivider()
            when (inversiones) {
                is CargaInversiones.Cargando -> FilaPatrimonio(
                    etiqueta = "Valor de inversiones",
                    valor = "Consultando…"
                )
                is CargaInversiones.Error -> FilaPatrimonioConError(
                    etiqueta = "Valor de inversiones",
                    mensajeError = inversiones.mensaje,
                    onReintentar = onReintentarInversiones
                )
                is CargaInversiones.Cargada -> FilaPatrimonio(
                    etiqueta = "Valor de inversiones",
                    valor = formatearEuros(patrimonio.inversiones)
                )
            }
            HorizontalDivider()
            when {
                cargandoDeuda -> FilaPatrimonio(
                    etiqueta = "Deuda total",
                    valor = "Consultando…"
                )
                errorDeuda != null -> FilaPatrimonioConError(
                    etiqueta = "Deuda total",
                    mensajeError = errorDeuda,
                    onReintentar = onReintentarDeuda
                )
                else -> FilaPatrimonio(
                    etiqueta = "Deuda total",
                    valor = formatearEuros(patrimonio.deuda),
                    colorValor = if (patrimonio.deuda.signum() > 0) MaterialTheme.colorScheme.error else Color.Unspecified
                )
            }
            TextButton(onClick = onIrAInversiones, modifier = Modifier.fillMaxWidth()) {
                Text("Ver inversiones")
            }
        }
    }
}

@Composable
private fun FilaPatrimonio(
    etiqueta: String,
    valor: String,
    colorValor: Color = Color.Unspecified
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(etiqueta, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(
            text = valor,
            style = MaterialTheme.typography.titleMedium,
            color = colorValor,
            textAlign = TextAlign.End
        )
    }
}

@Composable
private fun FilaPatrimonioConError(
    etiqueta: String,
    mensajeError: String,
    onReintentar: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(etiqueta, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            TextButton(onClick = onReintentar) {
                Text("Reintentar")
            }
        }
        MensajeError(mensajeError)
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
@Composable
private fun FormularioSaldoInicial(
    estado: InicioUiState.Formulario,
    onCambiarImporte: (String) -> Unit,
    onCambiarSigno: (Boolean) -> Unit,
    onGuardar: () -> Unit
) {
    Text("¿Con cuánta liquidez empiezas?", style = MaterialTheme.typography.titleLarge)
    Text("Indica el efectivo disponible con el que empiezas hoy antes de registrar movimientos.")

    ImporteConSigno(
        importe = estado.importe,
        negativo = estado.negativo,
        errorImporte = estado.errorImporte,
        errorGuardado = estado.errorGuardado,
        guardando = estado.guardando,
        onCambiarImporte = onCambiarImporte,
        onCambiarSigno = onCambiarSigno
    )

    BotonPrincipal(texto = "Guardar saldo inicial", cargando = estado.guardando, onClick = onGuardar)
}

// Selector de signo, importe y error de guardado: lo comparten el saldo inicial, su corrección y el ajuste
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ImporteConSigno(
    importe: String,
    negativo: Boolean,
    errorImporte: String?,
    errorGuardado: String?,
    guardando: Boolean,
    onCambiarImporte: (String) -> Unit,
    onCambiarSigno: (Boolean) -> Unit
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
        FilterChip(
            selected = !negativo,
            onClick = { onCambiarSigno(false) },
            enabled = !guardando,
            label = { Text("Positivo (+)") }
        )
        FilterChip(
            selected = negativo,
            onClick = { onCambiarSigno(true) },
            enabled = !guardando,
            label = { Text("Negativo (−)") }
        )
    }

    CampoTexto(
        valor = importe,
        onCambio = onCambiarImporte,
        etiqueta = "Importe (€)",
        error = errorImporte,
        habilitado = !guardando,
        tipoTeclado = KeyboardType.Decimal,
        ayuda = "Elige si es positivo o negativo; usa como mucho dos decimales."
    )

    if (errorGuardado != null) {
        MensajeError(errorGuardado)
    }
}

// CORREGIR SALDO INICIAL, AJUSTAR EFECTIVO Y ACTUALIZAR DEUDA
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OperacionesInicio(
    estado: InicioUiState.Cargado,
    movimientos: List<Movimiento>,
    onAbrir: (OperacionEfectivo) -> Unit,
    onCambiarImporte: (String) -> Unit,
    onCambiarSigno: (Boolean) -> Unit,
    onGuardar: () -> Unit,
    onCancelar: () -> Unit
) {
    val formulario = estado.formulario
    if (formulario == null) {
        when (estado.confirmada) {
            OperacionEfectivo.CORREGIR_SALDO -> MensajeInformativo("Saldo inicial corregido.")
            OperacionEfectivo.AJUSTAR_EFECTIVO -> MensajeInformativo("Efectivo ajustado.")
            OperacionEfectivo.ACTUALIZAR_DEUDA -> MensajeInformativo("Deuda total actualizada.")
            null -> Unit
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(onClick = { onAbrir(OperacionEfectivo.ACTUALIZAR_DEUDA) }) {
                Text("Actualizar deuda", textAlign = TextAlign.Center)
            }
            OutlinedButton(onClick = { onAbrir(OperacionEfectivo.CORREGIR_SALDO) }) {
                Text("Corregir saldo inicial", textAlign = TextAlign.Center)
            }
            OutlinedButton(onClick = { onAbrir(OperacionEfectivo.AJUSTAR_EFECTIVO) }) {
                Text("Ajustar efectivo", textAlign = TextAlign.Center)
            }
        }
        return
    }

    HorizontalDivider()
    when (formulario.operacion) {
        OperacionEfectivo.CORREGIR_SALDO -> {
            Text("Corregir saldo inicial", style = MaterialTheme.typography.titleLarge)
            Text("Fecha: ${formatearFecha(estado.saldo.fecha)} (no cambia)")
            Text("Cambia el importe con el que empezaste; los movimientos no se modifican.")
        }
        OperacionEfectivo.AJUSTAR_EFECTIVO -> {
            // El efectivo no depende del mes: cualquier mes da la misma cifra
            val calculado = remember(estado.saldo, movimientos, estado.ajustes, estado.descuentos) {
                resumirEfectivo(estado.saldo, movimientos, YearMonth.now(), estado.ajustes, estado.descuentos).efectivo
            }
            Text("Ajustar efectivo", style = MaterialTheme.typography.titleLarge)
            Text("Efectivo calculado: ${formatearEuros(calculado)}")
            Text("Indica el efectivo que tienes de verdad; se guardará la diferencia sin contar en el flujo de caja.")
        }
        OperacionEfectivo.ACTUALIZAR_DEUDA -> {
            Text("Actualizar deuda total", style = MaterialTheme.typography.titleLarge)
            Text("Indica tu deuda total actual (cero o positiva). Registrar un gasto para pagar una deuda reduce tu efectivo, pero no actualiza automáticamente esta deuda: cámbiala aquí manualmente.")
        }
    }

    if (formulario.operacion == OperacionEfectivo.ACTUALIZAR_DEUDA) {
        CampoTexto(
            valor = formulario.importe,
            onCambio = onCambiarImporte,
            etiqueta = "Deuda total (€)",
            error = formulario.errorImporte,
            habilitado = !formulario.guardando,
            tipoTeclado = KeyboardType.Decimal,
            ayuda = "Introduce 0 o un importe positivo con hasta dos decimales."
        )
        if (formulario.errorGuardado != null) {
            MensajeError(formulario.errorGuardado)
        }
    } else {
        ImporteConSigno(
            importe = formulario.importe,
            negativo = formulario.negativo,
            errorImporte = formulario.errorImporte,
            errorGuardado = formulario.errorGuardado,
            guardando = formulario.guardando,
            onCambiarImporte = onCambiarImporte,
            onCambiarSigno = onCambiarSigno
        )
    }

    val textoGuardar = when (formulario.operacion) {
        OperacionEfectivo.CORREGIR_SALDO -> "Guardar corrección"
        OperacionEfectivo.AJUSTAR_EFECTIVO -> "Guardar ajuste"
        OperacionEfectivo.ACTUALIZAR_DEUDA -> "Guardar deuda"
    }
    BotonPrincipal(texto = textoGuardar, cargando = formulario.guardando, onClick = onGuardar)
    TextButton(onClick = onCancelar, enabled = !formulario.guardando, modifier = Modifier.fillMaxWidth()) {
        Text("Cancelar")
    }
}