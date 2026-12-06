package com.example.aplicacion.ui.componentes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import com.example.aplicacion.R
import java.time.YearMonth

/** Selector horizontal de mes natural con botones anterior y siguiente. */
@Composable
fun SelectorMes(
    mes: YearMonth,
    puedeRetroceder: Boolean,
    puedeAvanzar: Boolean,
    onAnterior: () -> Unit,
    onSiguiente: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        IconButton(onClick = onAnterior, enabled = puedeRetroceder) {
            Icon(
                painter = painterResource(R.drawable.ic_anterior),
                contentDescription = "Mes anterior"
            )
        }
        Text(
            text = formatearMes(mes),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onSiguiente, enabled = puedeAvanzar) {
            Icon(
                painter = painterResource(R.drawable.ic_siguiente),
                contentDescription = "Mes siguiente"
            )
        }
    }
}
