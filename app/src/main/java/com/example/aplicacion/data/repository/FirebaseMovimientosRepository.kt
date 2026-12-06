package com.example.aplicacion.data.repository

import com.example.aplicacion.model.CategoriaMovimiento
import com.example.aplicacion.model.Movimiento
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import java.time.LocalDate
import kotlinx.coroutines.tasks.await

class FirebaseMovimientosRepository(private val firestore: FirebaseFirestore) : MovimientosRepository {
    override suspend fun cargar(uid: String): List<Movimiento> = llamadaRemota {
        coleccion(uid).get(Source.SERVER).await().documents.map(::leer)
    }

    override suspend fun crear(uid: String, movimiento: Movimiento): Movimiento = llamadaRemota {
        val referencia = coleccion(uid).document(movimiento.id)
        firestore.runTransaction { transaccion ->
            val existente = transaccion.get(referencia)
            if (existente.exists()) {
                leer(existente)
            } else {
                val datos = mutableMapOf(
                    "centimos" to movimiento.centimos,
                    "dia" to movimiento.fecha.toEpochDay(),
                    "categoria" to movimiento.categoria.name
                )
                movimiento.nota?.let { datos["nota"] = it }
                transaccion.set(referencia, datos)
                movimiento
            }
        }.await()
    }

    private fun coleccion(uid: String) = firestore.collection("usuarios").document(uid).collection("movimientos")

    private fun leer(documento: DocumentSnapshot) = Movimiento(
        id = documento.id,
        centimos = checkNotNull(documento.getLong("centimos")),
        fecha = LocalDate.ofEpochDay(checkNotNull(documento.getLong("dia"))),
        categoria = CategoriaMovimiento.valueOf(checkNotNull(documento.getString("categoria"))),
        nota = documento.getString("nota")
    )
}
