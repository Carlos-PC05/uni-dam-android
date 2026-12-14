package com.example.aplicacion.domain.inversiones

import java.math.BigDecimal
import java.math.BigInteger
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EstadisticasInversionesTest {
    private val hoy = LocalDate.of(2026, 12, 6)

    private fun inversion(
        id: String,
        tipo: TipoActivo,
        fechaCompra: LocalDate,
        importeCompraCentimos: Long,
        valoraciones: List<Pair<LocalDate, Long>> = emptyList()
    ) = Inversion(
        id = id,
        nombre = id,
        tipo = tipo,
        fechaCompra = fechaCompra,
        importeCompraCentimos = importeCompraCentimos,
        valoraciones = valoraciones.mapIndexed { indice, (fecha, centimos) ->
            Valoracion(
                id = "$id-$indice",
                fecha = fecha,
                centimos = centimos
            )
        }
    )

    @Test
    fun laEvolucionAplicaLaUltimaValoracionAlCierreDeCadaMes() {
        val compra = LocalDate.of(2026, 1, 10)
        val inversion = inversion(
            id = "acciones",
            tipo = TipoActivo.ACCIONES,
            fechaCompra = compra,
            importeCompraCentimos = 100_000,
            valoraciones = listOf(
                compra to 100_000,
                LocalDate.of(2026, 3, 15) to 110_000
            )
        )

        val serie = calcularEvolucionInversiones(listOf(inversion), hoy)

        assertEquals(YearMonth.of(2026, 1), serie.first().mes)
        assertEquals(YearMonth.of(2026, 12), serie.last().mes)
        assertEquals(12, serie.size)
        assertEquals(100_000L.toBigInteger(), serie.first().centimos)
        assertEquals(100_000L.toBigInteger(), serie[1].centimos)
        assertEquals(110_000L.toBigInteger(), serie[2].centimos)
        assertEquals(110_000L.toBigInteger(), serie.last().centimos)
    }

    @Test
    fun laDistribucionAgrupaPorTipoYCalculaPorcentajes() {
        val inversiones = listOf(
            inversion(
                id = "acciones-1",
                tipo = TipoActivo.ACCIONES,
                fechaCompra = LocalDate.of(2026, 1, 10),
                importeCompraCentimos = 100_000,
                valoraciones = listOf(LocalDate.of(2026, 1, 10) to 100_000)
            ),
            inversion(
                id = "acciones-2",
                tipo = TipoActivo.ACCIONES,
                fechaCompra = LocalDate.of(2026, 2, 10),
                importeCompraCentimos = 40_000,
                valoraciones = listOf(LocalDate.of(2026, 2, 10) to 50_000)
            ),
            inversion(
                id = "fondos",
                tipo = TipoActivo.FONDOS,
                fechaCompra = LocalDate.of(2026, 3, 10),
                importeCompraCentimos = 40_000,
                valoraciones = listOf(LocalDate.of(2026, 3, 10) to 50_000)
            )
        )

        val distribucion = calcularDistribucionInversiones(inversiones)

        assertEquals(
            listOf(
                ValorPorTipo(
                    tipo = TipoActivo.ACCIONES,
                    centimos = 150_000L.toBigInteger(),
                    porcentaje = BigDecimal("75.0")
                ),
                ValorPorTipo(
                    tipo = TipoActivo.FONDOS,
                    centimos = 50_000L.toBigInteger(),
                    porcentaje = BigDecimal("25.0")
                )
            ),
            distribucion
        )
        assertEquals(200_000L.toBigInteger(), distribucion.fold(BigInteger.ZERO) { total, valor -> total + valor.centimos })
    }

    @Test
    fun unTotalCeroNoGeneraDistribucionNiDividePorCero() {
        val inversiones = listOf(
            inversion(
                id = "cero-1",
                tipo = TipoActivo.ACCIONES,
                fechaCompra = LocalDate.of(2026, 1, 10),
                importeCompraCentimos = 100_000,
                valoraciones = listOf(LocalDate.of(2026, 1, 10) to 0)
            ),
            inversion(
                id = "cero-2",
                tipo = TipoActivo.ORO,
                fechaCompra = LocalDate.of(2026, 2, 10),
                importeCompraCentimos = 50_000,
                valoraciones = listOf(LocalDate.of(2026, 2, 10) to 0)
            )
        )

        val resumen = calcularResumenInversiones(inversiones, hoy)

        assertTrue(resumen.distribucionPorTipo.isEmpty())
        assertEquals(BigInteger.ZERO, resumen.totalCentimos)
    }

    @Test
    fun laEvolucionSumaVariasInversionesYAportaCeroAntesDeCadaCompra() {
        val primera = inversion(
            id = "primera",
            tipo = TipoActivo.ACCIONES,
            fechaCompra = LocalDate.of(2026, 1, 10),
            importeCompraCentimos = 100_000,
            valoraciones = listOf(
                LocalDate.of(2026, 1, 10) to 100_000,
                LocalDate.of(2026, 2, 20) to 110_000
            )
        )
        val segunda = inversion(
            id = "segunda",
            tipo = TipoActivo.FONDOS,
            fechaCompra = LocalDate.of(2026, 3, 5),
            importeCompraCentimos = 50_000,
            valoraciones = listOf(
                LocalDate.of(2026, 3, 5) to 50_000,
                LocalDate.of(2026, 4, 10) to 60_000
            )
        )

        val serie = calcularEvolucionInversiones(listOf(primera, segunda), hoy)

        assertEquals(100_000L.toBigInteger(), serie[0].centimos)
        assertEquals(110_000L.toBigInteger(), serie[1].centimos)
        assertEquals(160_000L.toBigInteger(), serie[2].centimos)
        assertEquals(170_000L.toBigInteger(), serie[3].centimos)
        assertEquals(170_000L.toBigInteger(), serie.last().centimos)
    }

    @Test
    fun laDistribucionUsaLaUltimaValoracionAunqueSeaPosteriorAHoy() {
        val compra = LocalDate.of(2026, 11, 1)
        val inversion = inversion(
            id = "zona-horaria",
            tipo = TipoActivo.ORO,
            fechaCompra = compra,
            importeCompraCentimos = 100_000,
            valoraciones = listOf(
                compra to 100_000,
                LocalDate.of(2026, 12, 10) to 130_000
            )
        )

        val serie = calcularEvolucionInversiones(listOf(inversion), hoy)
        val distribucion = calcularDistribucionInversiones(listOf(inversion))

        // La evolución cierra el mes actual en hoy, pero la distribución coincide
        // con la última valoración que muestra la ficha, sin depender de la zona.
        assertEquals(100_000L.toBigInteger(), serie.last().centimos)
        assertEquals(130_000L.toBigInteger(), distribucion.single().centimos)
        assertEquals(inversion.valorActualCentimos.toBigInteger(), distribucion.single().centimos)
    }

    @Test
    fun unTipoConValorCeroSeMuestraConCeroPorCientoSiElTotalNoEsCero() {
        val inversiones = listOf(
            inversion(
                id = "con-valor",
                tipo = TipoActivo.ACCIONES,
                fechaCompra = LocalDate.of(2026, 1, 10),
                importeCompraCentimos = 100_000
            ),
            inversion(
                id = "sin-valor",
                tipo = TipoActivo.ORO,
                fechaCompra = LocalDate.of(2026, 2, 10),
                importeCompraCentimos = 50_000,
                valoraciones = listOf(LocalDate.of(2026, 2, 10) to 0)
            )
        )

        val distribucion = calcularDistribucionInversiones(inversiones)

        assertEquals(2, distribucion.size)
        assertEquals(100_000L.toBigInteger(), distribucion.first().centimos)
        assertEquals(BigDecimal("100.0"), distribucion.first().porcentaje)
        assertEquals(TipoActivo.ORO, distribucion.last().tipo)
        assertEquals(BigInteger.ZERO, distribucion.last().centimos)
        assertEquals(BigDecimal("0.0"), distribucion.last().porcentaje)
    }

    @Test
    fun sinInversionesLasSeriesYLaDistribucionEstanVacias() {
        val resumen = calcularResumenInversiones(emptyList(), hoy)

        assertTrue(resumen.distribucionPorTipo.isEmpty())
        assertTrue(resumen.evolucionMensual.isEmpty())
        assertEquals(BigInteger.ZERO, resumen.totalCentimos)
    }

    @Test
    fun losImportesGrandesSeSumanSinPerderPrecision() {
        val grande = Long.MAX_VALUE
        val inversiones = listOf(
            inversion(
                id = "grande-1",
                tipo = TipoActivo.INMUEBLES,
                fechaCompra = LocalDate.of(2026, 1, 10),
                importeCompraCentimos = grande
            ),
            inversion(
                id = "grande-2",
                tipo = TipoActivo.INMUEBLES,
                fechaCompra = LocalDate.of(2026, 2, 10),
                importeCompraCentimos = grande
            )
        )

        val resumen = calcularResumenInversiones(inversiones, hoy)
        val esperado = grande.toBigInteger() + grande.toBigInteger()

        assertEquals(esperado, resumen.totalCentimos)
        assertEquals(esperado, resumen.distribucionPorTipo.single().centimos)
        assertEquals(esperado, resumen.evolucionMensual.last().centimos)
    }
}
