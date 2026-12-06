package com.example.aplicacion.ui.componentes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val FORMATO_MES = DateTimeFormatter.ofPattern("LLLL yyyy", Locale.forLanguageTag("es-ES"))

@Composable
fun SelectorMes(mes: YearMonth, onMes: (YearMonth) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        TextButton(onClick = { onMes(mes.minusMonths(1)) }) { Text("Anterior") }
        Text(
            text = mes.format(FORMATO_MES).replaceFirstChar { it.titlecase() },
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleMedium
        )
        TextButton(onClick = { onMes(mes.plusMonths(1)) }, enabled = mes < YearMonth.now()) {
            Text("Siguiente")
        }
    }
}
