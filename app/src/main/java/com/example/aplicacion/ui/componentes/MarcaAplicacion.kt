package com.example.aplicacion.ui.componentes

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.aplicacion.R
import com.example.aplicacion.ui.theme.CifraEfectivo
import com.example.aplicacion.ui.theme.FondoEfectivo

@Composable
internal fun MarcaAplicacion(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.size(64.dp),
        shape = MaterialTheme.shapes.medium,
        color = FondoEfectivo,
        contentColor = CifraEfectivo
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_marca), null, Modifier.size(36.dp))
        }
    }
}
