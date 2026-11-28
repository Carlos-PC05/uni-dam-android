package com.example.aplicacion.ui.inversiones

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.aplicacion.model.InvestmentType
import com.example.aplicacion.model.Valuation
import com.example.aplicacion.ui.inicio.calendarDateFormat
import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Locale

@Composable
fun InvestmentsScreen(
    state: InvestmentsUiState,
    onAdd: () -> Unit,
    onOpen: (String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Inversiones", style = MaterialTheme.typography.headlineMedium)
            Button(onClick = onAdd) { Text("Registrar inversión") }
            InvestmentLoadStatus(state, onRetry)
        }
        if (state.loaded && !state.busy && state.message == null && state.investments.isEmpty()) {
            item { Text("Todavía no tienes inversiones registradas.") }
        }
        items(state.investments, key = { it.id }) { investment ->
            Card(onClick = { onOpen(investment.id) }, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(investment.name, style = MaterialTheme.typography.titleMedium)
                    Text(investment.type.label)
                    Text("Última valoración: ${investment.latest.euros()}")
                }
            }
        }
    }
}

@Composable
fun InvestmentDetailScreen(state: InvestmentsUiState, onRetry: () -> Unit, onBack: () -> Unit) {
    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Detalle de inversión", style = MaterialTheme.typography.headlineMedium)
        InvestmentLoadStatus(state, onRetry)
        val investment = state.detail
        if (investment != null) {
            Text(investment.name, style = MaterialTheme.typography.titleLarge)
            Text(investment.type.label)
            investment.ticker?.let { Text("Ticker: $it") }
            Text("Compra y valoración inicial", style = MaterialTheme.typography.titleMedium)
            Text(investment.purchase.summary())
            investment.current?.let {
                Text("Valoración más reciente", style = MaterialTheme.typography.titleMedium)
                Text(it.summary())
            }
        } else if (state.loaded) {
            Text("Esta inversión no está disponible.")
        }
        TextButton(onClick = onBack) { Text("Volver a Inversiones") }
    }
}

@Composable
fun InvestmentFormScreen(
    state: InvestmentsUiState,
    onEdit: (InvestmentForm) -> Unit,
    onSave: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
) {
    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Registrar inversión", style = MaterialTheme.typography.headlineMedium)
        if (!state.loaded) {
            InvestmentLoadStatus(state, onRetry)
        } else {
            val form = state.form
            val editable = !state.busy && state.pending == null
            InvestmentField("Nombre", form.name, editable) { onEdit(form.copy(name = it)) }
            InvestmentTypePicker(form.type, editable) { onEdit(form.copy(type = it, ticker = "")) }
            if (form.type == InvestmentType.STOCKS) {
                InvestmentField("Ticker (opcional)", form.ticker, editable) { onEdit(form.copy(ticker = it)) }
            }
            InvestmentField("Fecha de compra (dd/mm/aaaa)", form.date, editable) {
                onEdit(form.copy(date = it))
            }
            InvestmentField("Importe de compra (€)", form.amount, editable, KeyboardType.Decimal) {
                onEdit(form.copy(amount = it))
            }
            Text("Valoración actual (opcional)", style = MaterialTheme.typography.titleMedium)
            InvestmentField("Fecha de valoración (dd/mm/aaaa)", form.currentDate, editable) {
                onEdit(form.copy(currentDate = it))
            }
            InvestmentField("Valor actual (€)", form.currentAmount, editable, KeyboardType.Decimal) {
                onEdit(form.copy(currentAmount = it))
            }
            if (form.usesPurchaseValuation) {
                InvestmentNotice("Las fechas coinciden. Se guardará una sola valoración con el importe de compra.")
            }
            if (state.busy) {
                CircularProgressIndicator()
                InvestmentNotice("Confirmando el guardado…")
            } else if (state.pending != null) {
                InvestmentNotice("Hay un envío pendiente de confirmar. Reintenta para recuperar el resultado.")
            }
            state.message?.let { InvestmentNotice(it, error = true) }
            Button(onClick = onSave, enabled = !state.busy && state.confirmedId == null) {
                Text(if (state.pending == null) "Guardar inversión" else "Reintentar guardado")
            }
        }
        TextButton(onClick = onBack, enabled = !state.busy) { Text("Volver a Inversiones") }
    }
}

@Composable
private fun InvestmentTypePicker(type: InvestmentType, enabled: Boolean, onSelect: (InvestmentType) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { expanded = true }, enabled = enabled) { Text("Tipo: ${type.label}") }
        DropdownMenu(expanded = expanded && enabled, onDismissRequest = { expanded = false }) {
            InvestmentType.entries.forEach { option ->
                DropdownMenuItem(text = { Text(option.label) }, onClick = {
                    expanded = false
                    onSelect(option)
                })
            }
        }
    }
}

@Composable
private fun InvestmentField(
    label: String,
    value: String,
    enabled: Boolean,
    keyboardType: KeyboardType = KeyboardType.Text,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        enabled = enabled,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun InvestmentLoadStatus(state: InvestmentsUiState, onRetry: () -> Unit) {
    if (state.busy || (!state.loaded && state.message == null)) {
        CircularProgressIndicator()
        InvestmentNotice("Cargando…")
    }
    state.message?.let {
        InvestmentNotice(it, error = true)
        TextButton(onClick = onRetry) { Text("Reintentar") }
    }
}

@Composable
private fun InvestmentNotice(message: String, error: Boolean = false) {
    Text(
        message,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
    )
}

private fun Valuation.euros(): String =
    NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-ES")).format(BigDecimal.valueOf(cents, 2))

private fun Valuation.summary(): String = "${date.format(calendarDateFormat)} · ${euros()}"
