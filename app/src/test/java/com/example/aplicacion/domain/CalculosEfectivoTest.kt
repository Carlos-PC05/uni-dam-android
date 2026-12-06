package com.example.aplicacion.domain

import com.example.aplicacion.model.CategoriaMovimiento
import com.example.aplicacion.model.Movimiento
import com.example.aplicacion.model.ResumenMensual
import com.example.aplicacion.model.SaldoInicial
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test

class CalculosEfectivoTest {

    @Test
    fun ejemploMvpSaldoMilIngresoQuinientosGastoDoscientos() {
        val saldo = SaldoInicial(centimos = 100_000L, fecha = LocalDate.of(2026, 12, 1))
        val movimientos = listOf(
            Movimiento(
                id = "m1",
                centimos = 50_000L,
                fecha = LocalDate.of(2026, 12, 2),
                categoria = CategoriaMovimiento.INGRESO,
                nota = "Nómina",
                creadoEn = 100L
            ),
            Movimiento(
                id = "m2",
                centimos = 20_000L,
                fecha = LocalDate.of(2026, 12, 3),
                categoria = CategoriaMovimiento.COMIDA,
                nota = "Compra",
                creadoEn = 200L
            )
        )

        val efectivo = calcularEfectivo(saldo, movimientos)
        val resumen = calcularResumenMensual(YearMonth.of(2026, 12), movimientos)

        assertEquals(130_000L, efectivo)
        assertEquals(
            ResumenMensual(
                mes = YearMonth.of(2026, 12),
                ingresosCentimos = 50_000L,
                gastosCentimos = 20_000L
            ),
            resumen
        )
        assertEquals(30_000L, resumen.flujoCajaCentimos)
    }

    @Test
    fun conservaPrecisionDeCentimosSinErrorDeComaFlotante() {
        val saldo = SaldoInicial(centimos = 10L, fecha = LocalDate.of(2026, 12, 1))
        val movimientos = listOf(
            Movimiento("1", 20L, LocalDate.of(2026, 12, 1), CategoriaMovimiento.INGRESO, "", 1L),
            Movimiento("2", 15L, LocalDate.of(2026, 12, 1), CategoriaMovimiento.OCIO, "", 2L),
            Movimiento("3", 7L, LocalDate.of(2026, 12, 1), CategoriaMovimiento.TRANSPORTE, "", 3L)
        )

        assertEquals(8L, calcularEfectivo(saldo, movimientos))
    }

    @Test
    fun mesSinMovimientosMuestraCeros() {
        val movimientos = listOf(
            Movimiento("1", 10_000L, LocalDate.of(2026, 11, 15), CategoriaMovimiento.VIVIENDA, "", 1L)
        )

        val resumen = calcularResumenMensual(YearMonth.of(2026, 12), movimientos)

        assertEquals(0L, resumen.ingresosCentimos)
        assertEquals(0L, resumen.gastosCentimos)
        assertEquals(0L, resumen.flujoCajaCentimos)
    }

    @Test
    fun filtraPorMesYOrdenaPorFechaYCreadoEnDescendente() {
        val mAntiguo = Movimiento("a", 100L, LocalDate.of(2026, 12, 1), CategoriaMovimiento.COMIDA, "", 10L)
        val mMismoDiaPrimero = Movimiento("b", 200L, LocalDate.of(2026, 12, 5), CategoriaMovimiento.OCIO, "", 20L)
        val mMismoDiaSegundo = Movimiento("c", 300L, LocalDate.of(2026, 12, 5), CategoriaMovimiento.INGRESO, "", 30L)
        val mOtroMes = Movimiento("d", 400L, LocalDate.of(2026, 11, 30), CategoriaMovimiento.SALUD, "", 40L)

        val filtrados = filtrarMovimientosDelMes(
            mes = YearMonth.of(2026, 12),
            movimientos = listOf(mAntiguo, mMismoDiaPrimero, mOtroMes, mMismoDiaSegundo)
        )

        assertEquals(listOf(mMismoDiaSegundo, mMismoDiaPrimero, mAntiguo), filtrados)
    }

    @Test
    fun limitaMesAlRangoPermitido() {
        val minimo = YearMonth.of(2026, 10)
        val maximo = YearMonth.of(2026, 12)

        assertEquals(minimo, limitarMes(YearMonth.of(2026, 9), minimo, maximo))
        assertEquals(YearMonth.of(2026, 11), limitarMes(YearMonth.of(2026, 11), minimo, maximo))
        assertEquals(maximo, limitarMes(YearMonth.of(2027, 1), minimo, maximo))
    }
}
