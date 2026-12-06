package com.example.aplicacion.ui.componentes

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

// FECHAS EN UTC
private fun aMilisegundos(fecha: LocalDate): Long {
    return fecha.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
}

private fun aFecha(milisegundos: Long): LocalDate {
    return Instant.ofEpochMilli(milisegundos).atZone(ZoneOffset.UTC).toLocalDate()
}

@OptIn(ExperimentalMaterial3Api::class)
private class RangoFechas(
    private val minima: LocalDate,
    private val maxima: LocalDate
) : SelectableDates {
    override fun isSelectableDate(utcTimeMillis: Long): Boolean {
        val fecha = aFecha(utcTimeMillis)
        return !fecha.isBefore(minima) && !fecha.isAfter(maxima)
    }

    override fun isSelectableYear(year: Int): Boolean {
        return year in minima.year..maxima.year
    }
}

/** Diálogo de selección de fecha acotado entre [fechaMinima] y [fechaMaxima]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectorFecha(
    fecha: LocalDate,
    fechaMinima: LocalDate,
    fechaMaxima: LocalDate,
    onElegir: (LocalDate) -> Unit,
    onCerrar: () -> Unit
) {
    val estado = rememberDatePickerState(
        initialSelectedDateMillis = aMilisegundos(fecha),
        selectableDates = RangoFechas(fechaMinima, fechaMaxima)
    )

    DatePickerDialog(
        onDismissRequest = onCerrar,
        confirmButton = {
            TextButton(
                onClick = {
                    val elegida = estado.selectedDateMillis
                    if (elegida != null) {
                        onElegir(aFecha(elegida))
                    }
                    onCerrar()
                }
            ) {
                Text("Aceptar")
            }
        },
        dismissButton = {
            TextButton(onClick = onCerrar) {
                Text("Cancelar")
            }
        }
    ) {
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            DatePicker(state = estado)
        }
    }
}
