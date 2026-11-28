package com.example.aplicacion.data.cash

import com.example.aplicacion.model.InitialBalance
import com.example.aplicacion.model.cashCents
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import java.math.BigInteger
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.tasks.await

class FirebaseInitialBalanceRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val movements: MovementRepository,
) : InitialBalanceRepository, CashRepository {
    override suspend fun load(uid: String): InitialBalance? =
        reference(uid).get(Source.SERVER).await().toBalance()

    override suspend fun create(uid: String, balance: InitialBalance): InitialBalance {
        val reference = reference(uid)
        // Una transacción recupera la referencia ya confirmada si se repite el alta.
        return firestore.runTransaction { transaction ->
            transaction.get(reference).toBalance() ?: balance.also {
                transaction.set(reference, mapOf("centimos" to it.cents, "dia" to it.date.toEpochDay()))
            }
        }.await()
    }

    override suspend fun correct(uid: String, original: InitialBalance, cents: Long, operationId: String) {
        val reference = reference(uid)
        val confirmed = firestore.runTransaction { transaction ->
            val current = transaction.get(reference).toBalance()
            when {
                current?.revision == operationId -> true
                current != original -> false
                else -> {
                    transaction.update(reference, mapOf("centimos" to cents, "revision" to operationId))
                    transaction.touchCash(firestore, uid)
                    true
                }
            }
        }.await()
        if (!confirmed) throw CashChanged()
    }

    override suspend fun adjust(uid: String, targetCents: Long, operationId: String) {
        val receipt = adjustmentCollection(uid).document(operationId)
        if (receipt.get(Source.SERVER).await().exists()) return
        val version = firestore.cashVersion(uid)
        // El SDK Android no admite consultas de colecciones dentro de una transacción.
        // Todas las escrituras que afectan al cálculo deben cambiar esta versión.
        val before = version.get(Source.SERVER).await().getString("revision")
        val snapshot = readCash(uid)
        val cash = checkNotNull(snapshot.balance).cashCents(snapshot.movements, snapshot.adjustments)
        val difference = BigInteger.valueOf(targetCents) - cash
        val confirmed = firestore.runTransaction { transaction ->
            when {
                transaction.get(receipt).exists() -> true
                transaction.get(version).getString("revision") != before -> false
                else -> {
                    transaction.set(receipt, mapOf("diferenciaCentimos" to difference.toString()))
                    transaction.touchCash(firestore, uid)
                    true
                }
            }
        }.await()
        if (!confirmed) throw CashChanged()
    }

    override suspend fun snapshot(uid: String): CashSnapshot {
        val version = firestore.cashVersion(uid)
        val before = version.get(Source.SERVER).await().getString("revision")
        val cash = readCash(uid)
        if (before != version.get(Source.SERVER).await().getString("revision")) throw CashChanged()
        return cash
    }

    private suspend fun readCash(uid: String): CashSnapshot {
        val balance = load(uid) ?: return CashSnapshot(null)
        return CashSnapshot(balance, movements.load(uid), adjustments(uid))
    }

    // shortcut: lee todos los ajustes, materializar su suma si el volumen hace lenta la consulta.
    private suspend fun adjustments(uid: String): BigInteger =
        adjustmentCollection(uid).get(Source.SERVER).await().documents.fold(BigInteger.ZERO) { sum, document ->
            sum + checkNotNull(document.getString("diferenciaCentimos")).toBigInteger()
        }

    private fun adjustmentCollection(uid: String) =
        firestore.collection("usuarios").document(uid).collection("ajustesEfectivo")

    private fun reference(uid: String) =
        firestore.collection("usuarios").document(uid).collection("efectivo").document("saldoInicial")

    private fun DocumentSnapshot.toBalance(): InitialBalance? {
        if (!exists()) return null
        val cents = checkNotNull(getLong("centimos"))
        val date = LocalDate.ofEpochDay(checkNotNull(getLong("dia")))
        return InitialBalance(cents, date, getString("revision"))
    }
}
