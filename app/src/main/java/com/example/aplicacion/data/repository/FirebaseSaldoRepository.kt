package com.example.aplicacion.data.repository

import com.example.aplicacion.model.SaldoInicial
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.tasks.await

private const val CAMPO_CENTIMOS = "centimos"
private const val CAMPO_DIA = "dia"

class FirebaseSaldoRepository(
    private val firestore: FirebaseFirestore
) : SaldoRepository {

    private val _cambios = MutableSharedFlow<String>(extraBufferCapacity = 1)
    override val cambios: SharedFlow<String> = _cambios.asSharedFlow()

    override suspend fun cargar(uid: String): SaldoInicial? {
        return llamadaRemota {
            leer(referencia(uid).get(Source.SERVER).await())
        }
    }

    override suspend fun crear(uid: String, saldo: SaldoInicial): SaldoInicial {
        val referencia = referencia(uid)
        val datos = mapOf(
            CAMPO_CENTIMOS to saldo.centimos,
            CAMPO_DIA to saldo.fecha.toEpochDay()
        )
        // UN SALDO POR USUARIO
        val confirmado = llamadaRemota {
            firestore.runTransaction { transaccion ->
                val existente = leer(transaccion.get(referencia))
                if (existente == null) {
                    transaccion.set(referencia, datos)
                    saldo
                } else {
                    existente
                }
            }.await()
        }
        _cambios.tryEmit(uid)
        return confirmado
    }

    private fun leer(documento: DocumentSnapshot): SaldoInicial? {
        if (!documento.exists()) {
            return null
        }
        val centimos = checkNotNull(documento.getLong(CAMPO_CENTIMOS))
        val dia = checkNotNull(documento.getLong(CAMPO_DIA))
        return SaldoInicial(centimos, LocalDate.ofEpochDay(dia))
    }

    private fun referencia(uid: String): DocumentReference {
        return firestore.collection("usuarios").document(uid)
            .collection("efectivo").document("saldoInicial")
    }
}
