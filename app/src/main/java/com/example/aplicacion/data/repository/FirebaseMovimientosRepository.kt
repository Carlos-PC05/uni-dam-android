package com.example.aplicacion.data.repository

import com.example.aplicacion.domain.efectivo.CategoriaMovimiento
import com.example.aplicacion.domain.efectivo.Movimiento
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import java.time.LocalDate
import kotlinx.coroutines.tasks.await

internal const val MOVIMIENTO_NO_EXISTE = "El movimiento ya no existe. Puede que se haya eliminado desde otro dispositivo."

// Se distingue del resto de errores para retirar el movimiento de la lista cargada
class MovimientoNoEncontrado : ErrorRemoto(MOVIMIENTO_NO_EXISTE)

class FirebaseMovimientosRepository(private val firestore: FirebaseFirestore) : MovimientosRepository {
    override suspend fun cargar(uid: String): List<Movimiento> = llamadaRemota {
        coleccion(uid).get(Source.SERVER).await().documents.map(::leer)
    }

    override suspend fun crear(uid: String, movimiento: Movimiento): Movimiento = llamadaRemota {
        val referencia = coleccion(uid).document(movimiento.id)
        val estado = referenciaEstado(firestore, uid)
        firestore.runTransaction { transaccion ->
            // Todas las lecturas antes de cualquier escritura
            val existente = transaccion.get(referencia)
            val version = leerEstado(transaccion.get(estado))
            if (existente.exists()) {
                leer(existente)
            } else {
                transaccion.set(referencia, datos(movimiento))
                transaccion.subirVersion(estado, version)
                movimiento
            }
        }.await()
    }

    override suspend fun actualizar(uid: String, movimiento: Movimiento): Movimiento = llamadaRemota {
        val referencia = coleccion(uid).document(movimiento.id)
        val estado = referenciaEstado(firestore, uid)
        // Un set sobre un documento borrado lo volvería a crear: se comprueba antes en la misma transacción
        val existia = firestore.runTransaction { transaccion ->
            val existe = transaccion.get(referencia).exists()
            val version = leerEstado(transaccion.get(estado))
            if (existe) {
                transaccion.set(referencia, datos(movimiento))
                transaccion.subirVersion(estado, version)
            }
            existe
        }.await()
        if (!existia) throw MovimientoNoEncontrado()
        movimiento
    }

    // Sin conexión un delete() se encola y puede aplicarse después de mostrar el error;
    // una transacción falla en vez de quedarse pendiente
    override suspend fun eliminar(uid: String, id: String) = llamadaRemota {
        val referencia = coleccion(uid).document(id)
        val estado = referenciaEstado(firestore, uid)
        firestore.runTransaction { transaccion ->
            val existe = transaccion.get(referencia).exists()
            val version = leerEstado(transaccion.get(estado))
            // Si ya no existe no hay nada que cambiar en el efectivo
            if (existe) {
                transaccion.delete(referencia)
                transaccion.subirVersion(estado, version)
            }
            Unit
        }.await()
    }

    private fun coleccion(uid: String) = firestore.collection("usuarios").document(uid).collection("movimientos")

    // Sin nota no se guarda el campo; set reemplaza el documento entero y la borra si existía
    private fun datos(movimiento: Movimiento): Map<String, Any> {
        val datos = mutableMapOf<String, Any>(
            "centimos" to movimiento.centimos,
            "dia" to movimiento.fecha.toEpochDay(),
            "categoria" to movimiento.categoria.name
        )
        movimiento.nota?.let { datos["nota"] = it }
        return datos
    }

    private fun leer(documento: DocumentSnapshot) = Movimiento(
        id = documento.id,
        centimos = checkNotNull(documento.getLong("centimos")),
        fecha = LocalDate.ofEpochDay(checkNotNull(documento.getLong("dia"))),
        categoria = leerCategoria(checkNotNull(documento.getString("categoria"))),
        nota = documento.getString("nota")
    )
}

internal fun leerCategoria(valor: String): CategoriaMovimiento = when (valor) {
    "INCOME" -> CategoriaMovimiento.INGRESO
    "LEISURE" -> CategoriaMovimiento.OCIO
    "HOUSING" -> CategoriaMovimiento.VIVIENDA
    "FOOD" -> CategoriaMovimiento.COMIDA
    "TRANSPORT" -> CategoriaMovimiento.TRANSPORTE
    "HEALTH" -> CategoriaMovimiento.SALUD
    "OTHER" -> CategoriaMovimiento.OTROS
    else -> CategoriaMovimiento.valueOf(valor)
}
