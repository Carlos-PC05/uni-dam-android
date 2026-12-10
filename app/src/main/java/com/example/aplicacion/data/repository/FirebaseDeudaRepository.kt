package com.example.aplicacion.data.repository

import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await

private const val CAMPO_CENTIMOS = "centimos"

class FirebaseDeudaRepository(
    private val firestore: FirebaseFirestore
) : DeudaRepository {

    override suspend fun cargar(uid: String): Long {
        return llamadaRemota {
            val documento = referencia(uid).get(Source.SERVER).await()
            if (!documento.exists()) {
                0L
            } else {
                checkNotNull(documento.getLong(CAMPO_CENTIMOS))
            }
        }
    }

    // Sin conexión un set() se encola y puede aplicarse al reconectar tras pulsar Cancelar;
    // una transacción falla inmediatamente en lugar de quedarse pendiente
    override suspend fun guardar(uid: String, centimos: Long): Long {
        require(centimos >= 0L) { "La deuda no puede ser negativa." }
        return llamadaRemota {
            val ref = referencia(uid)
            firestore.runTransaction { transaccion ->
                transaccion.get(ref)
                transaccion.set(ref, mapOf(CAMPO_CENTIMOS to centimos))
                centimos
            }.await()
        }
    }

    private fun referencia(uid: String): DocumentReference {
        return firestore.collection("usuarios").document(uid)
            .collection("deuda").document("total")
    }
}