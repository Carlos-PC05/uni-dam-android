package com.example.aplicacion.data.repository

import com.example.aplicacion.domain.inversiones.Inversion
import com.example.aplicacion.domain.inversiones.InversionesRepository
import com.example.aplicacion.domain.inversiones.TipoActivo
import com.example.aplicacion.domain.inversiones.Valoracion
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import java.time.LocalDate
import kotlinx.coroutines.tasks.await

class FirebaseInversionesRepository(private val firestore: FirebaseFirestore) : InversionesRepository {

    override suspend fun cargar(uid: String): List<Inversion> = llamadaRemota {
        val documentos = coleccionInversiones(uid).get(Source.SERVER).await().documents
        documentos.map { doc ->
            val valoraciones = coleccionValoraciones(uid, doc.id)
                .get(Source.SERVER)
                .await()
                .documents
                .map(::leerValoracion)
                .sortedBy { it.fecha }
            leerInversion(doc, valoraciones)
        }
    }

    override suspend fun crear(uid: String, inversion: Inversion): Inversion = llamadaRemota {
        val refInversion = coleccionInversiones(uid).document(inversion.id)
        val refEstado = referenciaEstado(firestore, uid)

        // Transacción: la inversión, su valoración inicial y el descuento se guardan juntos o nada,
        // y solo con confirmación del servidor (sin conexión falla en vez de quedar pendiente)
        val creada = firestore.runTransaction { transaccion ->
            // Primero todas las lecturas
            if (transaccion.get(refInversion).exists()) return@runTransaction false
            val estado = if (inversion.descontarEfectivo) leerEstado(transaccion.get(refEstado)) else null

            val datosInversion = mutableMapOf<String, Any>(
                "nombre" to inversion.nombre,
                "tipo" to inversion.tipo.name,
                "fechaCompraDia" to inversion.fechaCompra.toEpochDay(),
                "importeCompraCentimos" to inversion.importeCompraCentimos,
                "descontarEfectivo" to inversion.descontarEfectivo
            )
            inversion.ticker?.let { datosInversion["ticker"] = it }
            transaccion.set(refInversion, datosInversion)

            for (valoracion in inversion.valoraciones) {
                val dia = valoracion.fecha.toEpochDay()
                val refValoracion = coleccionValoraciones(uid, inversion.id).document(dia.toString())
                transaccion.set(refValoracion, mapOf("dia" to dia, "centimos" to valoracion.centimos))
            }

            // Descontar resta la compra del efectivo una sola vez: sube la versión y los descuentos
            if (estado != null) {
                transaccion.guardarEstado(
                    refEstado,
                    estado.copy(
                        version = estado.version + 1,
                        descuentos = estado.descuentos + inversion.importeCompraCentimos,
                        ultimaCompra = inversion.id
                    )
                )
            }
            true
        }.await()

        if (!creada) {
            // Reintento de un guardado que ya se confirmó: se devuelve lo guardado sin repetir el descuento
            val existente = refInversion.get(Source.SERVER).await()
            val valoracionesExistentes = coleccionValoraciones(uid, inversion.id)
                .get(Source.SERVER)
                .await()
                .documents
                .map(::leerValoracion)
                .sortedBy { it.fecha }
            return@llamadaRemota leerInversion(existente, valoracionesExistentes)
        }
        inversion.copy(
            valoraciones = inversion.valoraciones
                .map { it.copy(id = it.fecha.toEpochDay().toString()) }
                .sortedBy { it.fecha }
        )
    }

    private fun coleccionInversiones(uid: String) =
        firestore.collection("usuarios").document(uid).collection("inversiones")

    private fun coleccionValoraciones(uid: String, inversionId: String) =
        coleccionInversiones(uid).document(inversionId).collection("valoraciones")

    private fun leerInversion(documento: DocumentSnapshot, valoraciones: List<Valoracion>): Inversion {
        val tipo = TipoActivo.valueOf(checkNotNull(documento.getString("tipo")))
        return Inversion(
            id = documento.id,
            nombre = checkNotNull(documento.getString("nombre")),
            tipo = tipo,
            fechaCompra = LocalDate.ofEpochDay(checkNotNull(documento.getLong("fechaCompraDia"))),
            importeCompraCentimos = checkNotNull(documento.getLong("importeCompraCentimos")),
            ticker = documento.getString("ticker"),
            descontarEfectivo = documento.getBoolean("descontarEfectivo") ?: false,
            valoraciones = valoraciones
        )
    }

    private fun leerValoracion(documento: DocumentSnapshot): Valoracion {
        val dia = checkNotNull(documento.getLong("dia"))
        return Valoracion(
            id = dia.toString(),
            fecha = LocalDate.ofEpochDay(dia),
            centimos = checkNotNull(documento.getLong("centimos"))
        )
    }
}