package com.example.aplicacion.domain.efectivo

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AjustesTest {
    private val hoy = LocalDate.of(2026, 12, 7)
    private val mes = YearMonth.from(hoy)
    private val saldo = SaldoInicial(100_000, hoy.minusDays(3))
    private val gastos = listOf(Movimiento("compra", 10_000, hoy.minusDays(1), CategoriaMovimiento.COMIDA))

    @Test
    fun ajustarDe900A850GuardaMenos50YUnGastoPosteriorDeja830() {
        val antes = resumirEfectivo(saldo, gastos, mes)
        assertEquals(90_000L.toBigInteger(), antes.efectivo)

        val ajustes = totalAjustesTras(real = 85_000, calculado = antes.efectivo, ajustesPrevios = 0)
        assertEquals(-5_000L, ajustes)

        val conGasto = gastos + Movimiento("taxi", 2_000, hoy, CategoriaMovimiento.TRANSPORTE)
        val despues = resumirEfectivo(saldo, conGasto, mes, checkNotNull(ajustes))
        assertEquals(83_000L.toBigInteger(), despues.efectivo)
    }

    @Test
    fun elAjusteNoCambiaIngresosGastosNiFlujo() {
        val sinAjuste = resumirEfectivo(saldo, gastos, mes)
        val conAjuste = resumirEfectivo(saldo, gastos, mes, ajustes = -5_000)

        assertEquals(sinAjuste.ingresos, conAjuste.ingresos)
        assertEquals(sinAjuste.gastos, conAjuste.gastos)
        assertEquals(sinAjuste.flujo, conAjuste.flujo)
        assertEquals(sinAjuste.efectivo - 5_000L.toBigInteger(), conAjuste.efectivo)
    }

    @Test
    fun unSegundoAjusteSeSumaAlAnteriorYAdmiteCeroYNegativos() {
        val conPrimero = resumirEfectivo(saldo, gastos, mes, ajustes = -5_000) // 850 €
        val aCero = checkNotNull(totalAjustesTras(real = 0, calculado = conPrimero.efectivo, ajustesPrevios = -5_000))
        assertEquals(0L.toBigInteger(), resumirEfectivo(saldo, gastos, mes, aCero).efectivo)

        val enNegativo = checkNotNull(totalAjustesTras(real = -1_234, calculado = 0L.toBigInteger(), ajustesPrevios = aCero))
        assertEquals((-1_234L).toBigInteger(), resumirEfectivo(saldo, gastos, mes, enNegativo).efectivo)
    }

    @Test
    fun indicarElMismoEfectivoQueElCalculadoNoCambiaLosAjustes() {
        assertEquals(-5_000L, totalAjustesTras(real = 85_000, calculado = 85_000L.toBigInteger(), ajustesPrevios = -5_000))
    }

    @Test
    fun corregirElSaldoInicialDe1000A1100SubeElEfectivo100SinTocarElFlujo() {
        val antes = resumirEfectivo(SaldoInicial(100_000, saldo.fecha), gastos, mes, ajustes = -5_000)
        val despues = resumirEfectivo(SaldoInicial(110_000, saldo.fecha), gastos, mes, ajustes = -5_000)

        assertEquals(10_000L.toBigInteger(), despues.efectivo - antes.efectivo)
        assertEquals(antes.flujo, despues.flujo)
    }

    @Test
    fun unTotalQueNoCabeEnFirestoreSeRechaza() {
        assertNull(totalAjustesTras(real = Long.MAX_VALUE, calculado = (-1L).toBigInteger(), ajustesPrevios = 0))
        assertEquals(Long.MAX_VALUE, totalAjustesTras(real = Long.MAX_VALUE, calculado = 0L.toBigInteger(), ajustesPrevios = 0))
    }
}
