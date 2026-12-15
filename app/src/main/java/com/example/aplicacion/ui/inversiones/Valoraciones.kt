package com.example.aplicacion.ui.inversiones

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.aplicacion.domain.inversiones.Inversion
import com.example.aplicacion.domain.inversiones.Valoracion
import com.example.aplicacion.ui.componentes.CampoTexto
import com.example.aplicacion.ui.componentes.MensajeError
import com.example.aplicacion.ui.componentes.formatearEuros
import com.example.aplicacion.ui.componentes.formatearFecha
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HistorialValoraciones(
    inversion: Inversion,
    habilitado: Boolean,
    onAnadir: () -> Unit,
    onEditar: (Valoracion) -> Unit,
    onEliminar: (Valoracion) -> Unit
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Historial de valoraciones", style = MaterialTheme.typography.titleLarge)
        TextButton(onClick = onAnadir, enabled = habilitado) { Text("Añadir valoración") }
        if (inversion.valoraciones.isEmpty()) Text("Sin valoraciones registradas.")
        for (valoracion in inversion.valoraciones.sortedByDescending { it.fecha }) {
            val fecha = formatearFecha(valoracion.fecha)
            val inicial = valoracion.fecha == inversion.fechaCompra
            Text(if (inicial) "$fecha · Valoración inicial" else fecha)
            Text(formatearEuros(valoracion.centimos.toBigInteger()), style = MaterialTheme.typography.titleMedium)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TextButton(
                    onClick = { onEditar(valoracion) },
                    enabled = habilitado,
                    modifier = Modifier.semantics { contentDescription = "Editar valoración del $fecha" }
                ) { Text("Editar") }
                if (!inicial) {
                    TextButton(
                        onClick = { onEliminar(valoracion) },
                        enabled = habilitado,
                        modifier = Modifier.semantics { contentDescription = "Eliminar valoración del $fecha" },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) { Text("Eliminar") }
                }
            }
        }
    }
}

@Composable
internal fun DialogoValoracion(
    formulario: FormularioValoracion,
    compra: LocalDate,
    onFecha: (LocalDate) -> Unit,
    onImporte: (String) -> Unit,
    onCerrar: () -> Unit,
    onGuardar: () -> Unit
) {
    var calendario by rememberSaveable { mutableStateOf(false) }
    val inicial = formulario.original?.fecha == compra
    val titulo = when {
        formulario.eliminando -> "¿Eliminar esta valoración?"
        inicial -> "Editar valoración inicial"
        formulario.original != null -> "Editar valoración"
        else -> "Añadir valoración"
    }
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text(titulo) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val fecha = formatearFecha(formulario.fecha)
                if (formulario.eliminando) {
                    Text("Se eliminará la valoración del $fecha.")
                } else {
                    if (inicial) {
                        Text("Fecha de compra · $fecha")
                    } else {
                        TextButton(onClick = { calendario = true }, enabled = !formulario.guardando) {
                            Text("Fecha · $fecha")
                        }
                    }
                    CampoTexto(
                        valor = formulario.importe,
                        onCambio = onImporte,
                        etiqueta = "Valor total en euros",
                        error = null,
                        habilitado = !formulario.guardando,
                        tipoTeclado = KeyboardType.Decimal
                    )
                }
                formulario.error?.let { MensajeError(it) }
            }
        },
        confirmButton = {
            TextButton(onClick = onGuardar, enabled = !formulario.guardando) {
                Text(when {
                    formulario.guardando -> "Confirmando…"
                    formulario.eliminando -> "Eliminar"
                    else -> "Guardar"
                })
            }
        },
        dismissButton = {
            TextButton(onClick = onCerrar, enabled = !formulario.guardando) { Text("Cancelar") }
        }
    )
    if (calendario) {
        CalendarioInversion(
            fecha = formulario.fecha,
            minFecha = compra,
            maxFecha = LocalDate.now(),
            onCerrar = { calendario = false },
            onElegir = onFecha
        )
    }
}
