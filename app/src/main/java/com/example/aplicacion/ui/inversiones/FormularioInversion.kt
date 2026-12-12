package com.example.aplicacion.ui.inversiones

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.aplicacion.domain.inversiones.TipoActivo
import com.example.aplicacion.ui.componentes.BotonPrincipal
import com.example.aplicacion.ui.componentes.CampoTexto
import com.example.aplicacion.ui.componentes.MensajeError
import com.example.aplicacion.ui.componentes.formatearFecha
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun FormularioInversion(
    estado: FormularioInversion,
    viewModel: InversionesViewModel,
    saldo: SaldoParaDescuento,
    onReintentarSaldo: () -> Unit,
    onGuardar: () -> Unit
) {
    FormularioInversion(
        estado = estado,
        saldo = saldo,
        onNombre = viewModel::cambiarNombre,
        onTipo = viewModel::cambiarTipo,
        onTicker = viewModel::cambiarTicker,
        onFechaCompra = viewModel::cambiarFechaCompra,
        onImporteCompra = viewModel::cambiarImporteCompra,
        onIncluirValoracionActual = viewModel::cambiarIncluirValoracionActual,
        onImporteActual = viewModel::cambiarImporteActual,
        onFechaActual = viewModel::cambiarFechaActual,
        onDescontarEfectivo = viewModel::cambiarDescontarEfectivo,
        onReintentarSaldo = onReintentarSaldo,
        onGuardar = onGuardar
    )
}

@Composable
fun FormularioInversion(
    estado: FormularioInversion,
    saldo: SaldoParaDescuento,
    onNombre: (String) -> Unit,
    onTipo: (TipoActivo) -> Unit,
    onTicker: (String) -> Unit,
    onFechaCompra: (LocalDate) -> Unit,
    onImporteCompra: (String) -> Unit,
    onDescontarEfectivo: (Boolean) -> Unit,
    onReintentarSaldo: () -> Unit,
    onIncluirValoracionActual: (Boolean) -> Unit = {},
    onImporteActual: (String) -> Unit = {},
    onFechaActual: (LocalDate) -> Unit = {},
    mostrarValoracionActual: Boolean = true,
    avisoValoracionInicial: String? = null,
    textoBoton: String = "Guardar inversión",
    onGuardar: () -> Unit
) {
    var tiposAbiertos by remember { mutableStateOf(false) }
    var calendarioCompraAbierto by rememberSaveable { mutableStateOf(false) }
    var calendarioActualAbierto by rememberSaveable { mutableStateOf(false) }
    val habilitado = !estado.guardando
    val hoy = LocalDate.now()

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        CampoTexto(
            valor = estado.nombre,
            onCambio = onNombre,
            etiqueta = "Nombre de la inversión",
            error = estado.errorNombre,
            habilitado = habilitado
        )

        Box {
            OutlinedButton(
                enabled = habilitado,
                onClick = { tiposAbiertos = true },
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.small
            ) {
                Text(estado.tipo?.let { "Tipo: ${it.nombre}" } ?: "Elegir tipo de activo")
            }
            DropdownMenu(expanded = tiposAbiertos, onDismissRequest = { tiposAbiertos = false }) {
                for (tipo in TipoActivo.entries) {
                    DropdownMenuItem(
                        text = { Text(tipo.nombre) },
                        onClick = {
                            onTipo(tipo)
                            tiposAbiertos = false
                        }
                    )
                }
            }
        }
        estado.errorTipo?.let { MensajeError(it) }

        if (estado.tipo == TipoActivo.ACCIONES) {
            CampoTexto(
                valor = estado.ticker,
                onCambio = onTicker,
                etiqueta = "Ticker (opcional, ej. AAPL)",
                error = estado.errorTicker,
                habilitado = habilitado
            )
        }

        OutlinedButton(
            enabled = habilitado,
            onClick = { calendarioCompraAbierto = true },
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.small
        ) {
            Text("Fecha de compra: ${formatearFecha(estado.fechaCompra)}")
        }
        estado.errorFechaCompra?.let { MensajeError(it) }
        if (calendarioCompraAbierto) {
            CalendarioInversion(
                fecha = estado.fechaCompra,
                minFecha = LocalDate.of(1970, 1, 1),
                maxFecha = hoy,
                onCerrar = { calendarioCompraAbierto = false },
                onElegir = onFechaCompra
            )
        }

        CampoTexto(
            valor = estado.importeCompra,
            onCambio = onImporteCompra,
            etiqueta = "Importe total de compra (€)",
            error = estado.errorImporteCompra,
            habilitado = habilitado,
            tipoTeclado = KeyboardType.Decimal
        )

        if (avisoValoracionInicial != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
            ) {
                Text(
                    text = avisoValoracionInicial,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        if (mostrarValoracionActual) {
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = estado.incluirValoracionActual,
                        enabled = habilitado,
                        role = Role.Checkbox,
                        onValueChange = onIncluirValoracionActual
                    )
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Checkbox(checked = estado.incluirValoracionActual, onCheckedChange = null, enabled = habilitado)
                Text(
                    "Añadir valoración actual distinta de la compra",
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            if (estado.incluirValoracionActual) {
                CampoTexto(
                    valor = estado.importeActual,
                    onCambio = onImporteActual,
                    etiqueta = "Valoración actual (€)",
                    error = estado.errorImporteActual,
                    habilitado = habilitado,
                    tipoTeclado = KeyboardType.Decimal
                )

                OutlinedButton(
                    enabled = habilitado,
                    onClick = { calendarioActualAbierto = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.small
                ) {
                    Text("Fecha de valoración actual: ${formatearFecha(estado.fechaActual)}")
                }
                estado.errorFechaActual?.let { MensajeError(it) }
                if (calendarioActualAbierto) {
                    CalendarioInversion(
                        fecha = estado.fechaActual,
                        minFecha = estado.fechaCompra,
                        maxFecha = hoy,
                        onCerrar = { calendarioActualAbierto = false },
                        onElegir = onFechaActual
                    )
                }
            }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

        // Solo se puede encender si la compra es del día del saldo inicial o posterior;
        // si ya estaba encendido, se deja apagar siempre
        val motivoBloqueo = saldo.motivoSinDescuento(estado.fechaCompra)
        val interruptorHabilitado = habilitado && (motivoBloqueo == null || estado.descontarEfectivo)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(
                    value = estado.descontarEfectivo,
                    enabled = interruptorHabilitado,
                    role = Role.Switch,
                    onValueChange = onDescontarEfectivo
                )
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                "Descontar del saldo líquido",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
            Switch(checked = estado.descontarEfectivo, onCheckedChange = null, enabled = interruptorHabilitado)
        }
        when {
            // Si falló la consulta del saldo, se puede reintentar desde aquí
            saldo is SaldoParaDescuento.Error -> {
                MensajeError(saldo.mensaje)
                OutlinedButton(
                    enabled = habilitado,
                    onClick = onReintentarSaldo,
                    shape = MaterialTheme.shapes.small
                ) { Text("Reintentar") }
            }
            motivoBloqueo == null -> Unit
            // Tras pulsar Guardar se resalta como error; antes, es solo una explicación
            estado.errorDescuento != null -> MensajeError(motivoBloqueo)
            else -> Text(motivoBloqueo, style = MaterialTheme.typography.bodySmall)
        }

        estado.errorGuardado?.let { MensajeError(it) }
        BotonPrincipal(texto = textoBoton, cargando = estado.guardando, onClick = onGuardar)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CalendarioInversion(
    fecha: LocalDate,
    minFecha: LocalDate,
    maxFecha: LocalDate,
    onCerrar: () -> Unit,
    onElegir: (LocalDate) -> Unit
) {
    val minEfectivo = if (minFecha.isAfter(maxFecha)) maxFecha else minFecha
    val fechas = remember(minEfectivo, maxFecha) {
        object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                val dia = fechaUtc(utcTimeMillis)
                return !dia.isBefore(minEfectivo) && !dia.isAfter(maxFecha)
            }

            override fun isSelectableYear(year: Int): Boolean = year in minEfectivo.year..maxFecha.year
        }
    }
    val fechaVisible = fecha.coerceIn(minEfectivo, maxFecha)
    val estado = rememberDatePickerState(
        initialSelectedDateMillis = fechaVisible.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
        yearRange = minEfectivo.year..maxFecha.year,
        selectableDates = fechas
    )
    val seleccion = estado.selectedDateMillis?.let(::fechaUtc)

    DatePickerDialog(
        onDismissRequest = onCerrar,
        dismissButton = { TextButton(onClick = onCerrar) { Text("Cancelar") } },
        confirmButton = {
            TextButton(
                enabled = seleccion != null && !seleccion.isBefore(minEfectivo) && !seleccion.isAfter(maxFecha),
                onClick = {
                    seleccion?.let(onElegir)
                    onCerrar()
                }
            ) { Text("Aceptar") }
        }
    ) {
        DatePicker(state = estado, modifier = Modifier.verticalScroll(rememberScrollState()))
    }
}

private fun fechaUtc(milisegundos: Long): LocalDate {
    return Instant.ofEpochMilli(milisegundos).atOffset(ZoneOffset.UTC).toLocalDate()
}
