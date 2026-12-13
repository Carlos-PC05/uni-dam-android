package com.example.aplicacion.ui.componentes

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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
import java.math.BigDecimal
import java.math.BigInteger

/**
 * Configuración común de los gráficos de barras. Se desactivan las ayudas que
 * no aportan al MVP para dejar espacio a las barras en el teléfono.
 */
@Composable
fun GraficoColumnas(
    datos: List<Bars>,
    descripcion: String,
    propiedadesBarras: BarProperties,
    modifier: Modifier = Modifier,
    altura: Dp = 220.dp,
    estiloEtiquetas: TextStyle? = null
) {
    ColumnChart(
        modifier = modifier
            .fillMaxWidth()
            .height(altura)
            .semantics { contentDescription = descripcion },
        data = datos,
        barProperties = propiedadesBarras,
        labelProperties = LabelProperties(
            enabled = true,
            textStyle = estiloEtiquetas ?: MaterialTheme.typography.labelSmall.copy(
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        ),
        indicatorProperties = HorizontalIndicatorProperties(enabled = false),
        labelHelperProperties = LabelHelperProperties(enabled = false),
        gridProperties = GridProperties(enabled = false),
        dividerProperties = DividerProperties(enabled = false),
        zeroLineProperties = ZeroLineProperties(enabled = false),
        popupProperties = PopupProperties(enabled = false)
    )
}

/** Convierte céntimos a euros solo para la escala visual del gráfico. */
fun valorGrafico(centimos: BigInteger): Double = BigDecimal(centimos, 2).toDouble()
