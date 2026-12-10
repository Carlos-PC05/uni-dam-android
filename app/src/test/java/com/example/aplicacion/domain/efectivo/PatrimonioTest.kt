package com.example.aplicacion.domain.efectivo

import com.example.aplicacion.domain.inversiones.Inversion
import com.example.aplicacion.domain.inversiones.TipoActivo
import com.example.aplicacion.domain.inversiones.Valoracion
import java.math.BigInteger
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test

class PatrimonioTest {

    private val hoy = LocalDate.of(2026, 12, 10)

    @Test
    fun casoAceptacionEfectivo900Inversiones450Deuda100DaPatrimonio1250() {
        val saldo = SaldoInicial(90000L, hoy.minusDays(5))
        val efectivo = resumirEfectivo(saldo, emptyList(), YearMonth.from(hoy)).efectivo
        val inversiones = listOf(
            Inversion(
                id = "inv-1",
                nombre = "Fondo Indexado",
                tipo = TipoActivo.FONDOS,
                fechaCompra = hoy.minusDays(4),
                importeCompraCentimos = 30000L,
                valoraciones = listOf(
                    Valoracion("v1", hoy.minusDays(4), 30000L),
                    Valoracion("v2", hoy.minusDays(1), 45000L)
                )
            )
        )

        val resumen = resumirPatrimonio(
            efectivo = efectivo,
            inversiones = inversiones,
            deudaCentimos = 10000L
        )

        assertEquals(BigInteger.valueOf(90000L), resumen.efectivo)
        assertEquals(BigInteger.valueOf(45000L), resumen.inversiones)
        assertEquals(BigInteger.valueOf(10000L), resumen.deuda)
        assertEquals(BigInteger.valueOf(125000L), resumen.patrimonioNeto)
    }

    @Test
    fun sumaSoloLaValoracionMasRecienteDeCadaInversionSinDuplicarCompra() {
        val inversiones = listOf(
            Inversion(
                id = "inv-1",
                nombre = "Acciones",
                tipo = TipoActivo.ACCIONES,
                fechaCompra = hoy.minusDays(10),
                importeCompraCentimos = 20000L,
                valoraciones = listOf(
                    Valoracion("v1", hoy.minusDays(10), 20000L),
                    Valoracion("v3", hoy.minusDays(1), 28000L),
                    Valoracion("v2", hoy.minusDays(5), 24000L)
                )
            ),
            Inversion(
                id = "inv-2",
                nombre = "Oro",
                tipo = TipoActivo.ORO,
                fechaCompra = hoy.minusDays(3),
                importeCompraCentimos = 15000L,
                valoraciones = emptyList()
            )
        )

        // 280,00 € (última valoración inv-1) + 150,00 € (compra inv-2 sin valoraciones posteriores) = 430,00 €
        assertEquals(BigInteger.valueOf(43000L), valorTotalInversiones(inversiones))
    }

    @Test
    fun admitePatrimonioNetoNegativoCuandoLaDeudaSuperaActivos() {
        val resumen = resumirPatrimonio(
            efectivo = BigInteger.valueOf(50000L),
            inversiones = emptyList(),
            deudaCentimos = 85000L
        )

        assertEquals(BigInteger.ZERO, resumen.inversiones)
        assertEquals(BigInteger.valueOf(-35000L), resumen.patrimonioNeto)
    }

    @Test
    fun sinInversionesNiDeudaPatrimonioEsIgualAlEfectivo() {
        val resumen = resumirPatrimonio(
            efectivo = BigInteger.valueOf(72550L),
            inversiones = emptyList(),
            deudaCentimos = 0L
        )

        assertEquals(BigInteger.valueOf(72550L), resumen.patrimonioNeto)
    }
}