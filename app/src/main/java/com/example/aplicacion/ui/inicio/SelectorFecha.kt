package com.example.aplicacion.ui.inicio

import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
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

// SIN FECHAS FUTURAS
@OptIn(ExperimentalMaterial3Api::class)
private class HastaHoy(private val hoy: LocalDate) : SelectableDates {
    override fun isSelectableDate(utcTimeMillis: Long): Boolean {
        return !aFecha(utcTimeMillis).isAfter(hoy)
    }

    override fun isSelectableYear(year: Int): Boolean {
        return year <= hoy.year
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectorFecha(
    fecha: LocalDate,
    onElegir: (LocalDate) -> Unit,
    onCerrar: () -> Unit
) {
    val estado = rememberDatePickerState(
        initialSelectedDateMillis = aMilisegundos(fecha),
        selectableDates = HastaHoy(LocalDate.now())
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
        DatePicker(state = estado)
    }
}
