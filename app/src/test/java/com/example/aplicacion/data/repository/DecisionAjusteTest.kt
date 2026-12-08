package com.example.aplicacion.data.repository

import org.junit.Assert.assertEquals
import org.junit.Test

class DecisionAjusteTest {

    // Servidor mínimo: el estado y los comprobantes, como en Firestore
    private var estado = EstadoEfectivo(version = 1)
    private val comprobantes = mutableSetOf<String>()

    /** Una transacción de ajuste con la versión leída antes de calcular [total]. */
    private fun transaccion(versionLeida: Long, total: Long, id: String): DecisionAjuste {
        val decision = decidirAjuste(estado, id in comprobantes, versionLeida, total, id)
        if (decision is DecisionAjuste.Aplicar) {
            estado = decision.estado
            comprobantes += id
        }
        return decision
    }

    @Test
    fun aplicaElAjusteYSubeLaVersion() {
        val decision = transaccion(versionLeida = 1, total = -5000, id = "A")

        assertEquals(DecisionAjuste.Aplicar(EstadoEfectivo(2, -5000, "A")), decision)
    }

    @Test
    fun ajustarConservaLosDescuentosDeCompras() {
        estado = EstadoEfectivo(version = 1, descuentos = 40000)

        val decision = transaccion(versionLeida = 1, total = -5000, id = "A")

        assertEquals(DecisionAjuste.Aplicar(EstadoEfectivo(2, -5000, "A", descuentos = 40000)), decision)
    }

    @Test
    fun noGuardaSiLaVersionHaCambiadoDesdeElCalculo() {
        estado = EstadoEfectivo(version = 2)

        assertEquals(DecisionAjuste.VersionCambiada, transaccion(versionLeida = 1, total = -5000, id = "A"))
        assertEquals(EstadoEfectivo(version = 2), estado)
    }

    @Test
    fun elReintentoDeUnAjusteNoPisaOtroPosterior() {
        // A ajusta a 850 € (−50 €) y pierde la respuesta
        transaccion(versionLeida = 1, total = -5000, id = "A")
        // B ajusta después a 800 € (−100 € en total)
        transaccion(versionLeida = 2, total = -10000, id = "B")

        // A reintenta: aunque el último ajuste es el de B, su comprobante sigue ahí
        val reintento = transaccion(versionLeida = 3, total = -5000, id = "A")

        assertEquals(DecisionAjuste.YaAplicado, reintento)
        assertEquals(EstadoEfectivo(3, -10000, "B"), estado)
    }
}
