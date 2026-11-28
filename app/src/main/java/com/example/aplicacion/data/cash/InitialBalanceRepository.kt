package com.example.aplicacion.data.cash

import com.example.aplicacion.model.InitialBalance
import com.example.aplicacion.model.Movement
import java.math.BigInteger

interface InitialBalanceRepository {
    /** Consulta la referencia remota. Devuelve null si no existe y propaga los fallos de lectura. */
    suspend fun load(uid: String): InitialBalance?

    /** Crea la referencia si está vacía y devuelve la confirmada, sin sobrescribir una existente. */
    suspend fun create(uid: String, balance: InitialBalance): InitialBalance
}

data class CashSnapshot(
    val balance: InitialBalance?,
    val movements: List<Movement> = emptyList(),
    val adjustments: BigInteger = BigInteger.ZERO,
)

interface CashRepository {
    /** Carga los datos del efectivo de una misma versión confirmada. */
    suspend fun snapshot(uid: String): CashSnapshot

    /** Corrige el importe de la revisión indicada, conservando su fecha. */
    suspend fun correct(uid: String, original: InitialBalance, cents: Long, operationId: String)

    /** Guarda una única diferencia por operación sobre un saldo remoto coherente. */
    suspend fun adjust(uid: String, targetCents: Long, operationId: String)
}

/** Los datos del efectivo cambiaron durante una lectura o una escritura. */
class CashChanged : Exception()
