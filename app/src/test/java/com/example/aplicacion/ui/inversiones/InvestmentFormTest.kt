package com.example.aplicacion.ui.inversiones

import com.example.aplicacion.model.Valuation
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class InvestmentFormTest {
    private val today = LocalDate.of(2026, 11, 28)
    private val form = InvestmentForm(name = " Ejemplo ", date = "27/11/2026", amount = "100,25")

    @Test
    fun sameDayKeepsPurchaseValuation() {
        val investment = form.copy(currentDate = form.date, currentAmount = "80")
            .toInvestment("id", today)

        assertEquals("Ejemplo", investment.name)
        assertEquals(Valuation(today.minusDays(1), 10025), investment.latest)
        assertNull(investment.current)
    }

    @Test
    fun laterValuationCanBeZero() {
        val investment = form.copy(currentDate = "28/11/2026", currentAmount = "0")
            .toInvestment("id", today)

        assertEquals(Valuation(today, 0), investment.latest)
        assertEquals(10025L, investment.purchase.cents)
    }

    @Test
    fun rejectsInvalidPurchaseAndCurrentValuation() {
        for (invalid in listOf(
            form.copy(name = " "),
            form.copy(amount = "0"),
            form.copy(amount = "1,234"),
            form.copy(date = "29/11/2026"),
            form.copy(currentAmount = "2"),
            form.copy(currentDate = "26/11/2026", currentAmount = "2"),
            form.copy(currentDate = "29/11/2026", currentAmount = "2"),
            form.copy(currentDate = form.date, currentAmount = "-1"),
        )) {
            assertThrows(IllegalArgumentException::class.java) { invalid.toInvestment("id", today) }
        }
    }
}
