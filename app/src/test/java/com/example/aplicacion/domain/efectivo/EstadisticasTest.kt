package com.example.aplicacion.domain.efectivo

import java.math.BigInteger
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EstadisticasTest {
    private val hoy = LocalDate.of(2026, 12, 6)
    private val saldo = SaldoInicial(0, LocalDate.of(2025, 1, 1))

    private fun movimiento(
        id: String,
        centimos: Long,
        fecha: LocalDate,
        categoria: CategoriaMovimiento
    ) = Movimiento(id, centimos, fecha, categoria)

    @Test
    fun losGastosPorCategoriaExcluyenIngresosYCoincidenConElResumenMensual() {
        val movimientos = listOf(
            movimiento("nomina", 300_000, LocalDate.of(2026, 12, 1), CategoriaMovimiento.INGRESO),
            movimiento("cena", 3_000, LocalDate.of(2026, 12, 2), CategoriaMovimiento.COMIDA),
            movimiento("menu", 1_500, LocalDate.of(2026, 12, 3), CategoriaMovimiento.COMIDA),
            movimiento("bus", 2_000, LocalDate.of(2026, 12, 4), CategoriaMovimiento.TRANSPORTE),
            movimiento("noviembre", 9_999, LocalDate.of(2026, 11, 30), CategoriaMovimiento.OCIO)
        )

        val mes = YearMonth.of(2026, 12)
        val resumen = calcularEstadisticas(movimientos, mes, hoy)

        assertEquals(
            listOf(
                GastoPorCategoria(CategoriaMovimiento.COMIDA, 4_500L.toBigInteger()),
                GastoPorCategoria(CategoriaMovimiento.TRANSPORTE, 2_000L.toBigInteger())
            ),
            resumen.gastosPorCategoria
        )
        assertEquals(6_500L.toBigInteger(), resumen.totalGastos)
        assertFalse(resumen.gastosPorCategoria.any { it.categoria.esIngreso })
        assertEquals(resumirEfectivo(saldo, movimientos, mes).gastos, resumen.totalGastos)
    }

    @Test
    fun elDesgloseIncluyeTodoElMesPeroLaSerieCortaEnHoy() {
        val movimientos = listOf(
            movimiento("hoy", 1_000, hoy, CategoriaMovimiento.COMIDA),
            movimiento("manana", 2_000, hoy.plusDays(1), CategoriaMovimiento.TRANSPORTE)
        )

        val mes = YearMonth.from(hoy)
        val resumen = calcularEstadisticas(movimientos, mes, hoy)

        assertEquals(3_000L.toBigInteger(), resumen.totalGastos)
        assertEquals(resumirEfectivo(saldo, movimientos, mes).gastos, resumen.totalGastos)
        assertEquals(
            listOf(
                GastoPorCategoria(CategoriaMovimiento.TRANSPORTE, 2_000L.toBigInteger()),
                GastoPorCategoria(CategoriaMovimiento.COMIDA, 1_000L.toBigInteger())
            ),
            resumen.gastosPorCategoria
        )
        assertEquals(1_000L.toBigInteger(), resumen.serieMensual.last().gastos)
    }

    @Test
    fun laSerieCubreDoceMesesNaturalesConCerosYElMesActualEsParcial() {
        val movimientos = listOf(
            movimiento("diciembre", 1_000, LocalDate.of(2026, 12, 6), CategoriaMovimiento.INGRESO),
            movimiento("futuro", 500, LocalDate.of(2026, 12, 7), CategoriaMovimiento.COMIDA),
            movimiento("enero", 300, LocalDate.of(2026, 1, 15), CategoriaMovimiento.COMIDA),
            movimiento("fuera", 900, LocalDate.of(2025, 12, 31), CategoriaMovimiento.OCIO)
        )

        val resumen = calcularEstadisticas(movimientos, YearMonth.of(2026, 12), hoy)

        assertEquals(12, resumen.serieMensual.size)
        assertEquals(YearMonth.of(2026, 1), resumen.serieMensual.first().mes)
        assertEquals(YearMonth.of(2026, 12), resumen.serieMensual.last().mes)
        assertEquals(
            MesEstadisticas(
                YearMonth.of(2026, 1),
                BigInteger.ZERO,
                300L.toBigInteger()
            ),
            resumen.serieMensual.first()
        )
        assertEquals(
            MesEstadisticas(
                YearMonth.of(2026, 12),
                1_000L.toBigInteger(),
                BigInteger.ZERO
            ),
            resumen.serieMensual.last()
        )
        assertTrue(
            resumen.serieMensual
                .filterNot { it.mes == YearMonth.of(2026, 1) || it.mes == YearMonth.of(2026, 12) }
                .all { it.ingresos.signum() == 0 && it.gastos.signum() == 0 }
        )
        // El desglose del mes elegido incluye todo el mes, como el resumen de Inicio...
        assertEquals(500L.toBigInteger(), resumen.totalGastos)
        // ...mientras que la serie descarta el movimiento posterior a hoy.
        assertEquals(0L.toBigInteger(), resumen.serieMensual.last().gastos)
    }

    @Test
    fun laSerieAtraviesaElCambioDeAnioYTerminaEnElMesActual() {
        val enero = LocalDate.of(2026, 1, 15)
        val movimientos = listOf(
            movimiento("antiguo", 1_000, LocalDate.of(2025, 1, 31), CategoriaMovimiento.COMIDA),
            movimiento("primero", 200, LocalDate.of(2025, 2, 1), CategoriaMovimiento.COMIDA),
            movimiento("actual", 300, enero, CategoriaMovimiento.INGRESO)
        )

        val resumen = calcularEstadisticas(movimientos, YearMonth.of(2025, 2), enero)

        assertEquals(YearMonth.of(2025, 2), resumen.serieMensual.first().mes)
        assertEquals(YearMonth.of(2026, 1), resumen.serieMensual.last().mes)
        assertEquals(200L.toBigInteger(), resumen.serieMensual.first().gastos)
        assertTrue(resumen.serieMensual.none { it.mes == YearMonth.of(2025, 1) })
        assertEquals(200L.toBigInteger(), resumen.totalGastos)
    }

    @Test
    fun sinMovimientosLaSerieEstaAVacioYTodosLosMesesEstanACero() {
        val resumen = calcularEstadisticas(emptyList(), YearMonth.of(2026, 12), hoy)

        assertTrue(resumen.gastosPorCategoria.isEmpty())
        assertEquals(BigInteger.ZERO, resumen.totalGastos)
        assertEquals(12, resumen.serieMensual.size)
        assertTrue(resumen.serieMensual.all { it.ingresos.signum() == 0 && it.gastos.signum() == 0 })
        assertTrue(resumen.serieMensual.all { it.flujo.signum() == 0 })
    }

    @Test
    fun losImportesGrandesSeSumanSinPerderPrecision() {
        val grande = Long.MAX_VALUE
        val movimientos = listOf(
            movimiento("uno", grande, hoy, CategoriaMovimiento.VIVIENDA),
            movimiento("dos", grande, hoy, CategoriaMovimiento.VIVIENDA)
        )

        val resumen = calcularEstadisticas(movimientos, YearMonth.of(2026, 12), hoy)

        val esperado = grande.toBigInteger() + grande.toBigInteger()
        assertEquals(esperado, resumen.totalGastos)
        assertEquals(esperado, resumen.gastosPorCategoria.single().centimos)
        assertEquals(esperado, resumen.serieMensual.last().gastos)
    }

    @Test
    fun elMesElegidoPuedeEstarFueraDeLaSerieSinCambiarSusDoceMeses() {
        val movimientos = listOf(
            movimiento("viaje", 7_000, LocalDate.of(2024, 6, 10), CategoriaMovimiento.OCIO),
            movimiento("actual", 1_000, hoy, CategoriaMovimiento.COMIDA)
        )

        val resumen = calcularEstadisticas(movimientos, YearMonth.of(2024, 6), hoy)

        assertEquals(7_000L.toBigInteger(), resumen.totalGastos)
        assertEquals(YearMonth.of(2026, 12), resumen.serieMensual.last().mes)
        assertEquals(1_000L.toBigInteger(), resumen.serieMensual.last().gastos)
    }
}
