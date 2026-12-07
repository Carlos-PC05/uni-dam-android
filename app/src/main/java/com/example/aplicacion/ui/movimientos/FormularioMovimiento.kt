package com.example.aplicacion.ui.movimientos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.aplicacion.domain.efectivo.LIMITE_NOTA_MOVIMIENTO
import com.example.aplicacion.domain.efectivo.fechaMovimientoValida
import com.example.aplicacion.domain.efectivo.CategoriaMovimiento
import com.example.aplicacion.domain.efectivo.SaldoInicial
import com.example.aplicacion.ui.componentes.BotonPrincipal
import com.example.aplicacion.ui.componentes.CampoTexto
import com.example.aplicacion.ui.componentes.MensajeError
import com.example.aplicacion.ui.componentes.formatearFecha
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun FormularioMovimiento(
    estado: FormularioMovimiento,
    saldo: SaldoInicial,
    onImporte: (String) -> Unit,
    onFecha: (LocalDate) -> Unit,
    onCategoria: (CategoriaMovimiento) -> Unit,
    onNota: (String) -> Unit,
    textoBoton: String,
    onGuardar: () -> Unit
) {
    var calendarioAbierto by rememberSaveable { mutableStateOf(false) }
    var categoriasAbiertas by remember { mutableStateOf(false) }
    val habilitado = !estado.guardando
    val hoy = LocalDate.now()
    val fechaDisponible = saldo.fecha <= hoy

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CampoTexto(
            valor = estado.importe,
            onCambio = onImporte,
            etiqueta = "Importe (€)",
            error = estado.errorImporte,
            habilitado = habilitado,
            tipoTeclado = KeyboardType.Decimal
        )
        OutlinedButton(
            enabled = habilitado && fechaDisponible,
            onClick = { calendarioAbierto = true },
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.small
        ) {
            Text("Fecha: ${formatearFecha(estado.fecha)}")
        }
        estado.errorFecha?.let { MensajeError(it) }
        if (calendarioAbierto && fechaDisponible) {
            CalendarioMovimiento(
                fecha = estado.fecha,
                saldo = saldo,
                hoy = hoy,
                onCerrar = { calendarioAbierto = false },
                onElegir = onFecha
            )
        }
        Box {
            OutlinedButton(
                enabled = habilitado,
                onClick = { categoriasAbiertas = true },
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.small
            ) {
                Text(estado.categoria?.let { "Categoría: ${it.nombre}" } ?: "Elegir categoría")
            }
            DropdownMenu(expanded = categoriasAbiertas, onDismissRequest = { categoriasAbiertas = false }) {
                for (categoria in CategoriaMovimiento.entries) {
                    DropdownMenuItem(text = { Text(categoria.nombre) }, onClick = {
                        onCategoria(categoria)
                        categoriasAbiertas = false
                    })
                }
            }
        }
        estado.errorCategoria?.let { MensajeError(it) }
        OutlinedTextField(
            value = estado.nota,
            onValueChange = onNota,
            modifier = Modifier.fillMaxWidth(),
            enabled = habilitado,
            label = { Text("Nota (opcional)") },
            isError = estado.errorNota != null,
            supportingText = {
                Text(estado.errorNota ?: "${estado.nota.length}/$LIMITE_NOTA_MOVIMIENTO")
            },
            maxLines = 3
        )
        estado.errorGuardado?.let { MensajeError(it) }
        BotonPrincipal(texto = textoBoton, cargando = estado.guardando, onClick = onGuardar)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CalendarioMovimiento(
    fecha: LocalDate,
    saldo: SaldoInicial,
    hoy: LocalDate,
    onCerrar: () -> Unit,
    onElegir: (LocalDate) -> Unit
) {
    val fechas = remember(saldo, hoy) {
        object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                return fechaMovimientoValida(fechaUtc(utcTimeMillis), saldo, hoy)
            }

            override fun isSelectableYear(year: Int): Boolean = year in saldo.fecha.year..hoy.year
        }
    }
    val fechaVisible = fecha.coerceIn(saldo.fecha, hoy)
    val estado = rememberDatePickerState(
        initialSelectedDateMillis = fechaVisible.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
        yearRange = saldo.fecha.year..hoy.year,
        selectableDates = fechas
    )
    val seleccion = estado.selectedDateMillis?.let(::fechaUtc)

    DatePickerDialog(
        onDismissRequest = onCerrar,
        dismissButton = { TextButton(onClick = onCerrar) { Text("Cancelar") } },
        confirmButton = {
            TextButton(
                enabled = seleccion != null && fechaMovimientoValida(seleccion, saldo, hoy),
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
