package com.example.aplicacion.ui.componentes

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.aplicacion.R
import java.time.Year
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ESPANOL = Locale.forLanguageTag("es-ES")
private val FORMATO_MES = DateTimeFormatter.ofPattern("LLLL yyyy", ESPANOL)
private val FORMATO_MES_CORTO = DateTimeFormatter.ofPattern("LLL", ESPANOL)

internal fun YearMonth.etiqueta() = format(FORMATO_MES).replaceFirstChar { it.titlecase() }

internal fun YearMonth.etiquetaCorta() =
    format(FORMATO_MES_CORTO).lowercase(ESPANOL).trimEnd('.')

@Composable
fun SelectorMes(mes: YearMonth, onMes: (YearMonth) -> Unit) {
    var abierto by remember { mutableStateOf(false) }
    var anio by remember(mes) { mutableIntStateOf(mes.year) }
    val actual = YearMonth.now()

    Box {
        OutlinedButton(
            onClick = {
                anio = mes.year
                abierto = true
            },
            shape = MaterialTheme.shapes.small
        ) {
            Text(mes.etiqueta())
            Spacer(Modifier.width(6.dp))
            Icon(painterResource(R.drawable.ic_expandir), contentDescription = null)
        }
        DropdownMenu(expanded = abierto, onDismissRequest = { abierto = false }) {
            DropdownMenuItem(
                text = { Text("Año anterior") },
                enabled = anio > Year.MIN_VALUE,
                onClick = { anio-- }
            )
            DropdownMenuItem(
                text = { Text("Año siguiente") },
                enabled = anio < actual.year,
                onClick = { anio++ }
            )
            HorizontalDivider()
            for (numero in (if (anio == actual.year) actual.monthValue else 12) downTo 1) {
                val opcion = YearMonth.of(anio, numero)
                DropdownMenuItem(
                    modifier = Modifier.semantics { selected = opcion == mes },
                    text = {
                        Text(
                            opcion.etiqueta(),
                            color = if (opcion == mes) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurface
                        )
                    },
                    onClick = {
                        abierto = false
                        onMes(opcion)
                    }
                )
            }
        }
    }
}
