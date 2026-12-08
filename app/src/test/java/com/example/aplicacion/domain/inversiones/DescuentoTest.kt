package com.example.aplicacion.domain.inversiones

import com.example.aplicacion.domain.efectivo.CategoriaMovimiento
import com.example.aplicacion.domain.efectivo.Movimiento
import com.example.aplicacion.domain.efectivo.SaldoInicial
import com.example.aplicacion.domain.efectivo.resumirEfectivo
import com.example.aplicacion.domain.efectivo.totalAjustesTras
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DescuentoTest {
    private val hoy = LocalDate.of(2026, 12, 8)
    private val mes = YearMonth.from(hoy)
    private val saldo = SaldoInicial(100_000, hoy.minusDays(5))
    // Ejemplo de la SRS: saldo de 1.000 €, ingreso de 500 € y gasto de 200 € → 1.300 €
    private val movimientos = listOf(
        Movimiento("nomina", 50_000, hoy.minusDays(2), CategoriaMovimiento.INGRESO),
        Movimiento("compra", 20_000, hoy.minusDays(1), CategoriaMovimiento.COMIDA)
    )

    @Test
    fun comprarPor400ConDescuentoDeja900YElFlujoSigueEn300() {
        val antes = resumirEfectivo(saldo, movimientos, mes)
        val despues = resumirEfectivo(saldo, movimientos, mes, descuentos = 40_000)

        assertEquals(130_000L.toBigInteger(), antes.efectivo)
        assertEquals(90_000L.toBigInteger(), despues.efectivo)
        assertEquals(antes.ingresos, despues.ingresos)
        assertEquals(antes.gastos, despues.gastos)
        assertEquals(30_000L.toBigInteger(), despues.flujo)
    }

    @Test
    fun elDescuentoPuedeDejarElEfectivoEnNegativo() {
        val resumen = resumirEfectivo(saldo, movimientos, mes, descuentos = 200_000)

        assertEquals((-70_000L).toBigInteger(), resumen.efectivo)
    }

    @Test
    fun soloSePuedeDescontarDesdeElDiaDelSaldoInicial() {
        assertFalse(puedeDescontar(saldo.fecha.minusDays(1), saldo))
        assertTrue(puedeDescontar(saldo.fecha, saldo))
        assertTrue(puedeDescontar(hoy, saldo))
    }

    @Test
    fun unAjusteTrasUnaCompraParteDelEfectivoConElDescuento() {
        // 900 € tras la compra; el efectivo real es 850 €: el ajuste es −50 €
        val calculado = resumirEfectivo(saldo, movimientos, mes, descuentos = 40_000).efectivo
        val ajustes = totalAjustesTras(real = 85_000, calculado = calculado, ajustesPrevios = 0)

        assertEquals(-5_000L, ajustes)
        val final = resumirEfectivo(saldo, movimientos, mes, ajustes = -5_000, descuentos = 40_000)
        assertEquals(85_000L.toBigInteger(), final.efectivo)
    }
}
