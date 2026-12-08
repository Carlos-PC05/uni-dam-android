package com.example.aplicacion.domain.inversiones

import com.example.aplicacion.domain.efectivo.SaldoInicial
import java.time.LocalDate

// DESCONTAR UNA COMPRA DEL SALDO LÍQUIDO
// El saldo inicial ya es el efectivo al empezar ese día: una compra anterior ya estaba
// pagada con dinero que no se contó, así que descontarla la restaría dos veces.

const val MOTIVO_SIN_DESCUENTO =
    "El saldo inicial ya refleja tu efectivo de ese día: una compra anterior no puede descontarse."

const val MOTIVO_SIN_SALDO = "Registra primero tu saldo inicial en Inicio para poder descontar compras."

/** Solo se descuentan compras desde el día del saldo inicial, ese día incluido. */
fun puedeDescontar(fechaCompra: LocalDate, saldo: SaldoInicial): Boolean {
    return !fechaCompra.isBefore(saldo.fecha)
}
