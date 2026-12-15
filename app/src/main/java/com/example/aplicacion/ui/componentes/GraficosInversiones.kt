package com.example.aplicacion.ui.componentes

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.aplicacion.domain.inversiones.Inversion
import com.example.aplicacion.domain.inversiones.MesValorInversiones
import com.example.aplicacion.domain.inversiones.TipoActivo
import com.example.aplicacion.domain.inversiones.ValorPorTipo
import com.example.aplicacion.domain.inversiones.calcularDistribucionInversiones
import ir.ehsannarmani.compose_charts.models.BarProperties
import ir.ehsannarmani.compose_charts.models.Bars
import java.math.BigDecimal
import java.math.BigInteger

private const val MESES_GRAFICO_INVERSIONES = 12
private const val FILAS_TABLA_SIN_DESPLAZAMIENTO = 12

/**
 * Distribución actual del valor de las inversiones por tipo de activo. Los
 * porcentajes solo se calculan si el total no es cero.
 */
@Composable
fun SeccionDistribucionInversiones(
    inversiones: List<Inversion>,
    modifier: Modifier = Modifier
) {
    // La tarjeta solo necesita el reparto actual; la evolución se calcula en las
    // pantallas que realmente la muestran.
    val distribucion = remember(inversiones) {
        calcularDistribucionInversiones(inversiones)
    }
    val total = remember(distribucion) {
        distribucion.fold(BigInteger.ZERO) { acumulado, valor -> acumulado + valor.centimos }
    }
    TarjetaSeccion(modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                "Distribución actual",
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                "Último valor de cada inversión por tipo de activo",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (total.signum() == 0) {
            Text("El valor actual total es 0,00 €")
        } else {
            GraficoDistribucion(
                distribucion,
                total,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (valor in distribucion) {
                    FilaDistribucion(valor)
                }
            }
            HorizontalDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Valor actual total",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    formatearEuros(total),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.End
                )
            }
        }

        Text(
            "El total recoge las valoraciones manuales y las nuevas compras. " +
                "La rentabilidad también depende de cuánto invertiste.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun GraficoDistribucion(
    distribucion: List<ValorPorTipo>,
    total: BigInteger,
    modifier: Modifier = Modifier
) {
    val colores = distribucion.map { colorTipo(it.tipo) }
    val angulos = remember(distribucion, total) {
        distribucion.map { 360.0 * it.centimos.toDouble() / total.toDouble() }
    }

    Canvas(
        modifier
            .padding(vertical = 8.dp)
            .widthIn(max = 208.dp)
            .fillMaxWidth()
            .aspectRatio(1f)
            .semantics {
                contentDescription = "Gráfico circular del valor actual por tipo de activo"
            }
    ) {
        var inicio = -90.0
        angulos.forEachIndexed { indice, angulo ->
            if (angulo > 0) {
                drawArc(
                    color = colores[indice],
                    startAngle = inicio.toFloat(),
                    sweepAngle = angulo.toFloat(),
                    useCenter = true
                )
                inicio += angulo
            }
        }
    }
}

@Composable
private fun FilaDistribucion(valor: ValorPorTipo) {
    val porcentaje = formatearPorcentaje(valor.porcentaje)
    val importe = formatearEuros(valor.centimos)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(8.dp)
                .background(colorTipo(valor.tipo), CircleShape)
        )
        Text(
            valor.tipo.nombre,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge
        )
        Column(horizontalAlignment = Alignment.End) {
            Text(
                importe,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.End
            )
            Text(
                porcentaje,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End
            )
        }
    }
}

/**
 * Evolución mensual del valor de una o varias inversiones. La serie ya viene
 * calculada desde el primer mes de compra; aquí solo se elige qué parte se pinta
 * en el gráfico para no saturar las etiquetas.
 */
@Composable
fun SeccionEvolucionInversiones(
    serie: List<MesValorInversiones>,
    titulo: String,
    modifier: Modifier = Modifier,
    descripcion: String = "Valor al cierre de cada mes desde la primera compra. " +
        "El mes actual está en curso.",
    nota: String = "Las valoraciones son manuales: no es una medida de rentabilidad."
) {
    TarjetaSeccion(modifier) {
        Text(titulo, style = MaterialTheme.typography.titleLarge)

        if (serie.isEmpty()) {
            Text("Aún no hay inversiones que mostrar.")
        } else {
            Text(
                descripcion,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val hayDatos = serie.any { it.centimos.signum() > 0 }
            if (hayDatos) {
                if (serie.size > MESES_GRAFICO_INVERSIONES) {
                    Text(
                        "El gráfico muestra los últimos doce meses; la tabla recoge todo el histórico.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                GraficoEvolucion(
                    if (serie.size > MESES_GRAFICO_INVERSIONES) {
                        serie.takeLast(MESES_GRAFICO_INVERSIONES)
                    } else {
                        serie
                    }
                )
                HorizontalDivider()
            } else {
                Text("Todos los meses registran 0,00 €; no hay una evolución que dibujar.")
            }
            TablaEvolucion(serie)
            Text(
                nota,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun GraficoEvolucion(serie: List<MesValorInversiones>) {
    val color = MaterialTheme.colorScheme.primary
    val datos = remember(serie, color) {
        serie.map { mes ->
            Bars(
                label = mes.mes.etiquetaCorta(),
                values = listOf(
                    Bars.Data(value = valorGrafico(mes.centimos), color = SolidColor(color))
                )
            )
        }
    }
    GraficoColumnasDesplazable(
        datos = datos,
        descripcion = "Gráfico de evolución del valor de las inversiones. " +
            "Los importes exactos están en la tabla siguiente.",
        altura = 230.dp,
        propiedadesBarras = BarProperties(
            thickness = 7.dp,
            spacing = 2.dp,
            cornerRadius = Bars.Data.Radius.Rectangle(topLeft = 2.dp, topRight = 2.dp)
        )
    )
}

@Composable
private fun TablaEvolucion(serie: List<MesValorInversiones>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Text(
                "Mes",
                modifier = Modifier.weight(1.3f),
                style = MaterialTheme.typography.labelMedium
            )
            Text(
                "Valor",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.End
            )
        }
        HorizontalDivider()
        if (serie.size <= FILAS_TABLA_SIN_DESPLAZAMIENTO) {
            for (mes in serie) FilaEvolucion(mes)
        } else {
            // Un histórico de varios años no debe componerse entero de golpe.
            val estadoLista = rememberLazyListState()
            LaunchedEffect(serie) {
                estadoLista.scrollToItem(serie.lastIndex)
            }
            LazyColumn(
                state = estadoLista,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(320.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(serie, key = { it.mes }) { mes -> FilaEvolucion(mes) }
            }
            Text(
                "Desliza dentro de la tabla para consultar todo el histórico.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun FilaEvolucion(mes: MesValorInversiones) {
    val etiqueta = mes.mes.etiqueta()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = "$etiqueta: ${formatearEuros(mes.centimos)}"
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            etiqueta,
            modifier = Modifier.weight(1.3f),
            style = MaterialTheme.typography.bodySmall
        )
        Text(
            formatearEuros(mes.centimos),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.End
        )
    }
}

@Composable
private fun colorTipo(tipo: TipoActivo): Color = when (tipo) {
    TipoActivo.ACCIONES -> MaterialTheme.colorScheme.primary
    TipoActivo.FONDOS -> MaterialTheme.colorScheme.secondary
    TipoActivo.ORO -> MaterialTheme.colorScheme.tertiary
    TipoActivo.INMUEBLES -> Color(0xFF946963)
    TipoActivo.OTROS -> MaterialTheme.colorScheme.outline
}

private fun formatearPorcentaje(porcentaje: BigDecimal): String =
    "${porcentaje.toPlainString().replace('.', ',')} %"
