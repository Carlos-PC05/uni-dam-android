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

    override suspend fun guardar(uid: String, centimos: Long): Long {
        require(centimos >= 0L) { "La deuda no puede ser negativa." }
        return llamadaRemota {
            referencia(uid).set(mapOf(CAMPO_CENTIMOS to centimos)).await()
            centimos
        }
    }

    private fun referencia(uid: String): DocumentReference {
        return firestore.collection("usuarios").document(uid)
            .collection("deuda").document("total")
    }
}