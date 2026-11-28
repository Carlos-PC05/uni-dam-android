package com.example.aplicacion.model

import java.time.LocalDate

enum class InvestmentType(val label: String) {
    STOCKS("Acciones"),
    FUNDS("Fondos"),
    GOLD("Oro"),
    REAL_ESTATE("Inmuebles"),
    OTHER("Otros"),
}

/** Valor total de una compra en euros, expresado en céntimos. */
data class Valuation(val date: LocalDate, val cents: Long)

/** La compra es también la valoración inicial y cada alta tiene su propio identificador. */
data class Investment(
    val id: String,
    val name: String,
    val type: InvestmentType,
    val ticker: String?,
    val purchase: Valuation,
    val current: Valuation?,
) {
    val latest: Valuation get() = current ?: purchase
}
