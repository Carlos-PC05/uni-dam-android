package com.example.aplicacion.model

import java.time.YearMonth

/** Totales de ingresos, gastos y flujo de caja cotidiano para un mes natural. */
data class ResumenMensual(
    val mes: YearMonth,
    val ingresosCentimos: Long,
    val gastosCentimos: Long
) {
    val flujoCajaCentimos: Long
        get() = ingresosCentimos - gastosCentimos
}
