package com.example.aplicacion.ui.inicio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.aplicacion.domain.efectivo.ResumenEfectivo
import com.example.aplicacion.ui.componentes.formatearEurosConSigno
import com.example.aplicacion.ui.theme.colorImportePositivo
import java.math.BigInteger

@Composable
internal fun GraficoFlujo(resumen: ResumenEfectivo) {
    val ingreso = colorImportePositivo
    val mayorImporte = maxOf(resumen.ingresos, resumen.gastos)

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        ColumnaFlujo("Ingresos", resumen.ingresos, mayorImporte, ingreso, Modifier.weight(1f))
        ColumnaFlujo(
            "Gastos",
            resumen.gastos.negate(),
            mayorImporte,
            MaterialTheme.colorScheme.tertiary,
            Modifier.weight(1f)
        )
    }
}

@Composable
private fun ColumnaFlujo(
    etiqueta: String,
    importe: BigInteger,
    mayorImporte: BigInteger,
    colorBarra: Color,
    modifier: Modifier
) {
    Column(
        modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (mayorImporte.signum() > 0) {
            val fraccion = (importe.abs().toDouble() / mayorImporte.toDouble()).toFloat()
            Box(
                Modifier.widthIn(max = 44.dp).fillMaxWidth().height(64.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                Box(
                    Modifier.fillMaxWidth().fillMaxHeight(fraccion)
                        .background(colorBarra, RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                )
            }
        }
        Text(etiqueta, style = MaterialTheme.typography.labelLarge)
        Text(
            formatearEurosConSigno(importe),
            color = if (importe.signum() > 0) colorBarra else Color.Unspecified,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center
        )
    }
}
