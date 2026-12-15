package com.example.aplicacion.ui.inicio

import androidx.compose.animation.core.snap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.aplicacion.domain.efectivo.ResumenEfectivo
import com.example.aplicacion.ui.componentes.formatearEurosConSigno
import com.example.aplicacion.ui.theme.colorImportePositivo
import ir.ehsannarmani.compose_charts.ColumnChart
import ir.ehsannarmani.compose_charts.models.BarProperties
import ir.ehsannarmani.compose_charts.models.Bars
import ir.ehsannarmani.compose_charts.models.DividerProperties
import ir.ehsannarmani.compose_charts.models.GridProperties
import ir.ehsannarmani.compose_charts.models.HorizontalIndicatorProperties
import ir.ehsannarmani.compose_charts.models.LabelHelperProperties
import ir.ehsannarmani.compose_charts.models.LabelProperties
import ir.ehsannarmani.compose_charts.models.PopupProperties
import ir.ehsannarmani.compose_charts.models.ZeroLineProperties

@Composable
internal fun GraficoFlujo(resumen: ResumenEfectivo) {
    val ingreso = colorImportePositivo
    val gasto = MaterialTheme.colorScheme.outline
    val datos = remember(resumen.ingresos, resumen.gastos, ingreso, gasto) {
        listOf(
            Bars(
                label = "",
                values = listOf(
                    Bars.Data(value = resumen.ingresos.toDouble(), color = SolidColor(ingreso)),
                    Bars.Data(value = resumen.gastos.toDouble(), color = SolidColor(gasto))
                )
            )
        )
    }
    if (resumen.ingresos.signum() != 0 || resumen.gastos.signum() != 0) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val ancho = minOf(48.dp, maxWidth / 4)
            ColumnChart(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(88.dp)
                    .semantics {
                        contentDescription = "Gráfico de ingresos y gastos del mes. Los importes exactos están debajo."
                    },
                data = datos,
                barProperties = BarProperties(
                    thickness = ancho,
                    spacing = maxWidth / 2 - ancho,
                    cornerRadius = Bars.Data.Radius.Rectangle(topLeft = 4.dp, topRight = 4.dp)
                ),
                labelProperties = LabelProperties(enabled = false),
                indicatorProperties = HorizontalIndicatorProperties(enabled = false),
                labelHelperProperties = LabelHelperProperties(enabled = false),
                gridProperties = GridProperties(enabled = false),
                dividerProperties = DividerProperties(enabled = false),
                zeroLineProperties = ZeroLineProperties(enabled = false),
                popupProperties = PopupProperties(enabled = false),
                animationSpec = snap(),
                animationDelay = 0
            )
        }
        HorizontalDivider()
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ImporteMensual(
            "Ingresos",
            formatearEurosConSigno(resumen.ingresos),
            Modifier.weight(1f),
            if (resumen.ingresos.signum() > 0) ingreso else Color.Unspecified
        )
        ImporteMensual("Gastos", formatearEurosConSigno(resumen.gastos.negate()), Modifier.weight(1f))
    }
}

@Composable
private fun ImporteMensual(
    etiqueta: String,
    importe: String,
    modifier: Modifier,
    color: Color = Color.Unspecified
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(etiqueta, style = MaterialTheme.typography.labelLarge)
        Text(importe, color = color, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    }
}
