package com.example.aplicacion.data.cash

import com.example.aplicacion.model.InitialBalance
import java.math.BigInteger

interface InitialBalanceRepository {
    /** Consulta la referencia remota. Devuelve null si no existe y propaga los fallos de lectura. */
    suspend fun load(uid: String): InitialBalance?

    /** Crea la referencia si está vacía y devuelve la confirmada, sin sobrescribir una existente. */
    suspend fun create(uid: String, balance: InitialBalance): InitialBalance

    /** Corrige el importe de la revisión indicada, conservando su fecha. */
    suspend fun correct(uid: String, original: InitialBalance, cents: Long, operationId: String)

    /** Guarda una única diferencia por operación sobre un saldo remoto coherente. */
    suspend fun adjust(uid: String, targetCents: Long, operationId: String)

    /** Suma los ajustes confirmados de la cuenta. */
    suspend fun adjustments(uid: String): BigInteger
}

/** El saldo usado para preparar la escritura cambió antes de poder confirmarla. */
class CashChanged : Exception()
