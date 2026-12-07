package com.example.aplicacion.domain

import com.example.aplicacion.model.CategoriaMovimiento
import com.example.aplicacion.model.Movimiento
import com.example.aplicacion.model.SaldoInicial
import java.math.BigInteger
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test

class MovimientosTest {
    private val fecha = LocalDate.of(2026, 12, 6)
    private val saldo = SaldoInicial(100_000, fecha)

    @Test
    fun elEfectivoEsAcumuladoYElFlujoSeLimitaAlMesElegido() {
        val movimientos = listOf(
            Movimiento("ingreso", 50_000, fecha, CategoriaMovimiento.INGRESO),
            Movimiento("gasto", 20_000, fecha, CategoriaMovimiento.COMIDA)
        )

        val diciembre = resumirEfectivo(saldo, movimientos, YearMonth.from(fecha))
        assertEquals(130_000L.toBigInteger(), diciembre.efectivo)
        assertEquals(50_000L.toBigInteger(), diciembre.ingresos)
        assertEquals(20_000L.toBigInteger(), diciembre.gastos)
        assertEquals(30_000L.toBigInteger(), diciembre.flujo)

        val noviembre = resumirEfectivo(saldo, movimientos, YearMonth.from(fecha).minusMonths(1))
        assertEquals(diciembre.efectivo, noviembre.efectivo)
        assertEquals(BigInteger.ZERO, noviembre.ingresos)
        assertEquals(BigInteger.ZERO, noviembre.gastos)
        assertEquals(BigInteger.ZERO, noviembre.flujo)
    }

    @Test
    fun losTotalesMantienenLaPrecisionAunqueSuperenElRangoDeUnImporte() {
        val movimientos = listOf(
            Movimiento("grande", Long.MAX_VALUE, fecha, CategoriaMovimiento.INGRESO),
            Movimiento("centimo", 1, fecha, CategoriaMovimiento.INGRESO)
        )

        val resumen = resumirEfectivo(saldo, movimientos, YearMonth.from(fecha))
        assertEquals(BigInteger("9223372036854775808"), resumen.ingresos)
        assertEquals(BigInteger("9223372036854875808"), resumen.efectivo)
    }
}
