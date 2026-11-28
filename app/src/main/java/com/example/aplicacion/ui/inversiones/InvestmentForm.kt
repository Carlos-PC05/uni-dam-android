package com.example.aplicacion.ui.inversiones

import com.example.aplicacion.model.Investment
import com.example.aplicacion.model.InvestmentType
import com.example.aplicacion.model.Valuation
import com.example.aplicacion.ui.inicio.calendarDateFormat
import com.example.aplicacion.ui.inicio.parseCents
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeParseException

data class InvestmentForm(
    val name: String = "",
    val type: InvestmentType = InvestmentType.STOCKS,
    val ticker: String = "",
    val date: String = "",
    val amount: String = "",
    val currentDate: String = "",
    val currentAmount: String = "",
) {
    val usesPurchaseValuation: Boolean
        get() = currentAmount.isNotBlank() && parseDate(currentDate)?.let { it == parseDate(date) } == true

    /** Convierte el borrador en una única compra con hasta dos fechas de valoración. */
    fun toInvestment(id: String, today: LocalDate): Investment {
        val name = name.trim()
        val ticker = ticker.trim().takeIf { type == InvestmentType.STOCKS && it.isNotEmpty() }
        require(name.isNotEmpty()) { "Introduce el nombre de la inversión." }

        val purchaseDate = parseDate(date)
        require(purchaseDate != null && purchaseDate <= today) { "La fecha de compra debe ser válida y no posterior a hoy." }
        val purchaseCents = parseCents(amount.trim())
        require(purchaseCents != null && purchaseCents > 0) { "Introduce un importe de compra positivo con hasta dos decimales." }

        val current = if (currentDate.isBlank() && currentAmount.isBlank()) null else {
            val valuationDate = parseDate(currentDate)
            require(valuationDate != null && valuationDate in purchaseDate..today) {
                "La fecha de valoración debe estar entre la compra y hoy."
            }
            val cents = parseCents(currentAmount.trim())
            require(cents != null && cents >= 0) { "Introduce una valoración de cero o más con hasta dos decimales." }
            // En la fecha de compra prevalece su importe, como indica el formulario.
            if (valuationDate == purchaseDate) null else Valuation(valuationDate, cents)
        }
        return Investment(id, name, type, ticker, Valuation(purchaseDate, purchaseCents), current)
    }
}

internal fun Investment.toForm() = InvestmentForm(
    name = name,
    type = type,
    ticker = ticker.orEmpty(),
    date = purchase.date.format(calendarDateFormat),
    amount = BigDecimal.valueOf(purchase.cents, 2).toPlainString(),
    currentDate = current?.date?.format(calendarDateFormat).orEmpty(),
    currentAmount = current?.let { BigDecimal.valueOf(it.cents, 2).toPlainString() }.orEmpty(),
)

private fun parseDate(value: String): LocalDate? = try {
    LocalDate.parse(value.trim(), calendarDateFormat).takeIf { it.year in 1..9999 }
} catch (_: DateTimeParseException) {
    null
}
