package com.example.aplicacion.data.investment

import com.example.aplicacion.model.Investment
import com.example.aplicacion.model.InvestmentType
import com.example.aplicacion.model.Valuation
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.tasks.await

interface InvestmentRepository {
    suspend fun list(uid: String): List<Investment>
    suspend fun find(uid: String, id: String): Investment?

    /** Confirma la compra remota y admite reintentar el mismo envío sin duplicarlo. */
    suspend fun create(uid: String, investment: Investment)
}

/** El servidor rechazó el envío y una lectura verificó que la compra no se aplicó. */
class InvestmentRejected(cause: Exception) : Exception(cause)

/** Envío privado y recuperable mientras se confirma su resultado remoto. */
interface PendingInvestmentStore {
    suspend fun loadInvestment(uid: String): Investment?
    suspend fun saveInvestment(uid: String, investment: Investment)
    suspend fun clearInvestment(uid: String)
}

class FirebaseInvestmentRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
) : InvestmentRepository {
    override suspend fun list(uid: String): List<Investment> =
        investments(uid).get(Source.SERVER).await().documents.map { it.toInvestment() }
            .sortedWith(compareByDescending<Investment> { it.purchase.date }.thenBy { it.id })

    override suspend fun find(uid: String, id: String): Investment? {
        if (!investmentId.matches(id)) return null
        val snapshot = investments(uid).document(id).get(Source.SERVER).await()
        return if (snapshot.exists()) snapshot.toInvestment() else null
    }

    override suspend fun create(uid: String, investment: Investment) {
        val reference = investments(uid).document(investment.id)
        try {
            firestore.runTransaction { transaction ->
                val existing = transaction.get(reference)
                if (existing.exists()) {
                    check(existing.toInvestment() == investment)
                } else {
                    transaction.set(reference, buildMap<String, Any> {
                        put("nombre", investment.name)
                        put("tipo", investment.type.name)
                        put("compra", investment.purchase.toFields())
                        investment.ticker?.let { put("ticker", it) }
                        investment.current?.let { put("actual", it.toFields()) }
                    })
                }
            }.await()
        } catch (error: FirebaseFirestoreException) {
            if (error.code != FirebaseFirestoreException.Code.PERMISSION_DENIED &&
                error.code != FirebaseFirestoreException.Code.INVALID_ARGUMENT
            ) throw error

            // Un intento anterior pudo confirmarse aunque se perdiera su respuesta.
            val saved = reference.get(Source.SERVER).await()
            if (!saved.exists()) throw InvestmentRejected(error)
            check(saved.toInvestment() == investment)
        }
    }

    private fun investments(uid: String) =
        firestore.collection("usuarios").document(uid).collection("inversiones")

    private fun DocumentSnapshot.toInvestment() = Investment(
        id = id,
        name = requireNotNull(getString("nombre")),
        type = InvestmentType.valueOf(requireNotNull(getString("tipo"))),
        ticker = getString("ticker"),
        purchase = valuation("compra"),
        current = if (contains("actual")) valuation("actual") else null,
    )

    private fun DocumentSnapshot.valuation(field: String) = Valuation(
        LocalDate.ofEpochDay(requireNotNull(getLong("$field.dia"))),
        requireNotNull(getLong("$field.centimos")),
    )

    private fun Valuation.toFields() = mapOf("dia" to date.toEpochDay(), "centimos" to cents)
}

private val investmentId = Regex("[a-f0-9-]{36}")
