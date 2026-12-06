package com.example.aplicacion.data.repository

import com.example.aplicacion.domain.ORDEN_MOVIMIENTOS
import com.example.aplicacion.model.CategoriaMovimiento
import com.example.aplicacion.model.Movimiento
import com.google.firebase.firestore.CollectionReference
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
private const val CAMPO_CATEGORIA = "categoria"
private const val CAMPO_NOTA = "nota"
private const val CAMPO_CREADO_EN = "creadoEn"

class FirebaseMovimientoRepository(
    private val firestore: FirebaseFirestore
) : MovimientoRepository {

    private val _cambios = MutableSharedFlow<String>(extraBufferCapacity = 1)
    override val cambios: SharedFlow<String> = _cambios.asSharedFlow()

    override suspend fun listar(uid: String): List<Movimiento> {
        return llamadaRemota {
            coleccion(uid)
                .get(Source.SERVER)
                .await()
                .documents
                .map { leer(it) }
                .sortedWith(ORDEN_MOVIMIENTOS)
        }
    }

    override suspend fun crear(uid: String, movimiento: Movimiento): Movimiento {
        val referencia = coleccion(uid).document(movimiento.id)
        val datos = mapOf(
            CAMPO_CENTIMOS to movimiento.centimos,
            CAMPO_DIA to movimiento.fecha.toEpochDay(),
            CAMPO_CATEGORIA to movimiento.categoria.codigo,
            CAMPO_NOTA to movimiento.nota,
            CAMPO_CREADO_EN to movimiento.creadoEn
        )
        // IDEMPOTENCIA POR ID: un reintento no duplica un movimiento ya confirmado
        val confirmado = llamadaRemota {
            firestore.runTransaction { transaccion ->
                val actual = transaccion.get(referencia)
                if (actual.exists()) {
                    leer(actual)
                } else {
                    transaccion.set(referencia, datos)
                    movimiento
                }
            }.await()
        }
        _cambios.tryEmit(uid)
        return confirmado
    }

    private fun leer(documento: DocumentSnapshot): Movimiento {
        val centimos = checkNotNull(documento.getLong(CAMPO_CENTIMOS))
        val dia = checkNotNull(documento.getLong(CAMPO_DIA))
        val codigoCategoria = checkNotNull(documento.getString(CAMPO_CATEGORIA))
        val categoria = checkNotNull(CategoriaMovimiento.desdeCodigo(codigoCategoria))
        val nota = documento.getString(CAMPO_NOTA).orEmpty()
        val creadoEn = documento.getLong(CAMPO_CREADO_EN) ?: 0L
        return Movimiento(
            id = documento.id,
            centimos = centimos,
            fecha = LocalDate.ofEpochDay(dia),
            categoria = categoria,
            nota = nota,
            creadoEn = creadoEn
        )
    }

    private fun coleccion(uid: String): CollectionReference {
        return firestore.collection("usuarios").document(uid)
            .collection("movimientos")
    }
}
