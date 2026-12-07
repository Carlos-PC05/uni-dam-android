package com.example.aplicacion.data.repository

import com.example.aplicacion.domain.efectivo.SaldoInicial
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import java.time.LocalDate
import kotlinx.coroutines.tasks.await

private const val CAMPO_CENTIMOS = "centimos"
private const val CAMPO_DIA = "dia"
internal const val SIN_SALDO_INICIAL = "Todavía no hay saldo inicial. Regístralo en Inicio."

class FirebaseSaldoRepository(
    private val firestore: FirebaseFirestore
) : SaldoRepository {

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
        return llamadaRemota {
            firestore.runTransaction { transaccion ->
                val existente = leer(transaccion.get(referencia))
                val confirmado: SaldoInicial
                if (existente == null) {
                    transaccion.set(referencia, datos)
                    confirmado = saldo
                } else {
                    confirmado = existente
                }
                confirmado
            }.await()
        }
    }

    override suspend fun corregir(uid: String, centimos: Long): SaldoInicial {
        val referencia = referencia(uid)
        val estado = referenciaEstado(firestore, uid)
        return llamadaRemota {
            val corregido = firestore.runTransaction { transaccion ->
                val actual = leer(transaccion.get(referencia))
                val version = leerEstado(transaccion.get(estado))
                // Repetir la misma corrección no vuelve a escribir
                if (actual != null && actual.centimos != centimos) {
                    transaccion.update(referencia, CAMPO_CENTIMOS, centimos)
                    transaccion.subirVersion(estado, version)
                }
                actual?.copy(centimos = centimos)
            }.await()
            corregido ?: throw ErrorRemoto(SIN_SALDO_INICIAL)
        }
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
