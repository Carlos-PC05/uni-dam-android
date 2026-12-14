package com.example.aplicacion.ui.estadisticas

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.aplicacion.domain.efectivo.CategoriaMovimiento
import com.example.aplicacion.domain.efectivo.GastoPorCategoria
import com.example.aplicacion.domain.efectivo.MesEstadisticas
import com.example.aplicacion.domain.efectivo.ResumenEstadisticas
import com.example.aplicacion.ui.componentes.MensajeError
import com.example.aplicacion.ui.componentes.SelectorMes
import com.example.aplicacion.ui.componentes.etiqueta
import com.example.aplicacion.ui.componentes.formatearEuros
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
import java.math.BigDecimal
import java.math.BigInteger
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ESPANOL = Locale.forLanguageTag("es-ES")
private val FORMATO_MES_CORTO = DateTimeFormatter.ofPattern("LLL", ESPANOL)

private fun YearMonth.etiquetaCorta(): String =
    format(FORMATO_MES_CORTO).lowercase(ESPANOL).trimEnd('.')

// El gráfico solo necesita una escala visual; los importes exactos se muestran en las tablas
private fun enEuros(centimos: BigInteger): Double = BigDecimal(centimos, 2).toDouble()

@Composable
fun EstadisticasScreen(
    estado: EstadisticasUiState,
    onReintentar: () -> Unit,
    onCambiarMes: (YearMonth) -> Unit,
    onVolver: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .wrapContentWidth()
            .widthIn(max = 1000.dp)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        TextButton(onClick = onVolver, modifier = Modifier.align(Alignment.Start)) {
            Text("Volver a Inicio")
        }
        Text(
            "Estadísticas",
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center
        )
        Text(
            "Consulta en qué se va tu dinero y cómo evoluciona tu flujo de caja. " +
                "El flujo cotidiano no incluye inversiones, ajustes de efectivo ni deuda.",
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium
        )

        when (estado) {
            EstadisticasUiState.Cargando -> Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator()
                Text("Calculando tus estadísticas…")
            }
            is EstadisticasUiState.Error -> {
                MensajeError(estado.mensaje)
                Button(onClick = onReintentar) {
                    Text("Reintentar")
                }
            }
            is EstadisticasUiState.Cargada -> ContenidoEstadisticas(estado.resumen, onCambiarMes)
        }
    }
}

@Composable
private fun ContenidoEstadisticas(
    resumen: ResumenEstadisticas,
    onCambiarMes: (YearMonth) -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Con letra grande se pasa antes a una sola columna para no cortar cifras
        val pantallaAncha = maxWidth >= 720.dp * LocalDensity.current.fontScale
        if (pantallaAncha) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                SeccionGastos(resumen, onCambiarMes, Modifier.weight(1f))
                SeccionSerieMensual(resumen, Modifier.weight(1f))
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                SeccionGastos(resumen, onCambiarMes)
                SeccionSerieMensual(resumen)
            }
        }
    }
}

@Composable
private fun SeccionGastos(
    resumen: ResumenEstadisticas,
    onCambiarMes: (YearMonth) -> Unit,
    modifier: Modifier = Modifier
) {
    Tarjeta(modifier) {
        Text("Gastos por categoría", style = MaterialTheme.typography.titleLarge)
        SelectorMes(resumen.mes, onCambiarMes)
        Text(
            "Solo se suman los movimientos de gasto; los ingresos no cuentan.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (resumen.gastosPorCategoria.isEmpty()) {
            Text("No hay gastos registrados en ${resumen.mes.etiqueta()}.")
        } else {
            GraficoGastos(resumen.mes, resumen.gastosPorCategoria)
            HorizontalDivider()
            for (gasto in resumen.gastosPorCategoria) {
                FilaGasto(gasto, colorCategoria(gasto.categoria))
            }
            HorizontalDivider()
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Total de gastos",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    formatearEuros(resumen.totalGastos),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.End
                )
            }
        }
    }
}

@Composable
private fun GraficoGastos(mes: YearMonth, gastos: List<GastoPorCategoria>) {
    val colores = gastos.map { colorCategoria(it.categoria) }
    val datos = remember(gastos, colores) {
        gastos.mapIndexed { indice, gasto ->
            Bars(
                label = gasto.categoria.nombre,
                values = listOf(
                    Bars.Data(
                        value = enEuros(gasto.centimos),
                        color = SolidColor(colores[indice])
                    )
                )
            )
        }
    }
    ColumnChart(
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp)
            .semantics {
                contentDescription = "Gráfico de gastos por categoría de ${mes.etiqueta()}. " +
                    "Los importes exactos están en la lista siguiente."
            },
        data = datos,
        barProperties = BarProperties(
            thickness = 20.dp,
            spacing = 10.dp,
            cornerRadius = Bars.Data.Radius.Rectangle(topLeft = 4.dp, topRight = 4.dp)
        ),
        labelProperties = LabelProperties(
            enabled = true,
            textStyle = MaterialTheme.typography.labelSmall.copy(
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

@Composable
private fun FilaGasto(gasto: GastoPorCategoria, color: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(10.dp)
                .background(color, CircleShape)
        )
        Text(
            gasto.categoria.nombre,
            modifier = Modifier
                .weight(1f)
                .padding(start = 8.dp),
            style = MaterialTheme.typography.bodyLarge
        )
        Text(
            formatearEuros(gasto.centimos),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.End
        )
    }
}

@Composable
private fun SeccionSerieMensual(
    resumen: ResumenEstadisticas,
    modifier: Modifier = Modifier
) {
    val serie = resumen.serieMensual
    val hayDatos = serie.any { it.ingresos.signum() != 0 || it.gastos.signum() != 0 }
    Tarjeta(modifier) {
        Text("Ingresos y gastos", style = MaterialTheme.typography.titleLarge)
        if (serie.isNotEmpty()) {
            Text(
                "Los últimos doce meses, de ${serie.first().mes.etiqueta()} a ${serie.last().mes.etiqueta()}. " +
                    "El mes actual está en curso.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (!hayDatos) {
            Text("Aún no hay ingresos ni gastos en los últimos doce meses.")
        } else {
            GraficoSerieMensual(serie)
            LeyendaSerieMensual()
        }
        HorizontalDivider()
        TablaSerieMensual(serie)
    }
}

@Composable
private fun GraficoSerieMensual(serie: List<MesEstadisticas>) {
    val ingreso = colorImportePositivo
    val gasto = MaterialTheme.colorScheme.outline
    val datos = remember(serie, ingreso, gasto) {
        serie.map { mes ->
            Bars(
                label = mes.mes.etiquetaCorta(),
                values = listOf(
                    Bars.Data(value = enEuros(mes.ingresos), color = SolidColor(ingreso)),
                    Bars.Data(value = enEuros(mes.gastos), color = SolidColor(gasto))
                )
            )
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Con letra grande o pantallas estrechas, las doce etiquetas necesitan más
        // sitio: el gráfico se desplaza en horizontal en lugar de amontonarlas.
        val anchoMinimo = 30.dp * serie.size.toFloat() * LocalDensity.current.fontScale
        val anchoGrafico = maxOf(maxWidth, anchoMinimo)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            ColumnChart(
                modifier = Modifier
                    .width(anchoGrafico)
                    .height(230.dp)
                    .semantics {
                        contentDescription = "Gráfico de ingresos y gastos de los últimos doce meses. " +
                            "Los importes exactos están en la tabla siguiente."
                    },
                data = datos,
                barProperties = BarProperties(
                    thickness = 7.dp,
                    spacing = 2.dp,
                    cornerRadius = Bars.Data.Radius.Rectangle(topLeft = 2.dp, topRight = 2.dp)
                ),
                labelProperties = LabelProperties(
                    enabled = true,
                    textStyle = MaterialTheme.typography.labelSmall.copy(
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
    }
}

@Composable
private fun LeyendaSerieMensual() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Leyenda(colorImportePositivo, "Ingresos")
        Leyenda(MaterialTheme.colorScheme.outline, "Gastos")
    }
}

@Composable
private fun Leyenda(color: Color, texto: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(10.dp)
                .background(color, CircleShape)
        )
        Text(texto, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun TablaSerieMensual(serie: List<MesEstadisticas>) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Text(
                "Mes",
                modifier = Modifier.weight(1.3f),
                style = MaterialTheme.typography.labelMedium
            )
            Text(
                "Ingresos",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.End
            )
            Text(
                "Gastos",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.End
            )
        }
        HorizontalDivider()
        for (mes in serie) {
            FilaMes(mes)
        }
    }
}

@Composable
private fun FilaMes(mes: MesEstadisticas) {
    val etiqueta = mes.mes.etiqueta()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = "$etiqueta: ingresos ${formatearEuros(mes.ingresos)}, " +
                    "gastos ${formatearEuros(mes.gastos)}"
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            etiqueta,
            modifier = Modifier.weight(1.3f),
            style = MaterialTheme.typography.bodySmall
        )
        Text(
            formatearEurosConSigno(mes.ingresos),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.End,
            color = if (mes.ingresos.signum() > 0) colorImportePositivo else Color.Unspecified
        )
        Text(
            formatearEuros(mes.gastos),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.End
        )
    }
}

@Composable
private fun Tarjeta(
    modifier: Modifier = Modifier,
    contenido: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = contenido
        )
    }
}

@Composable
private fun colorCategoria(categoria: CategoriaMovimiento): Color = when (categoria) {
    CategoriaMovimiento.OCIO -> MaterialTheme.colorScheme.tertiary
    CategoriaMovimiento.VIVIENDA -> MaterialTheme.colorScheme.primary
    CategoriaMovimiento.COMIDA -> MaterialTheme.colorScheme.secondary
    CategoriaMovimiento.TRANSPORTE -> MaterialTheme.colorScheme.outline
    CategoriaMovimiento.SALUD -> MaterialTheme.colorScheme.error
    CategoriaMovimiento.OTROS -> MaterialTheme.colorScheme.onSurfaceVariant
    CategoriaMovimiento.INGRESO -> MaterialTheme.colorScheme.primary
}
