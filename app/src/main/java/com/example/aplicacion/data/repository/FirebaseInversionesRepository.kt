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
        val existente = refInversion.get(Source.SERVER).await()
        if (existente.exists()) {
            if (existente.metadata.hasPendingWrites()) {
                throw ErrorRemoto("El guardado anterior sigue pendiente de confirmación en el servidor. Inténtalo de nuevo.")
            }
            val consultaValoraciones = coleccionValoraciones(uid, inversion.id)
                .get(Source.SERVER)
                .await()
            if (consultaValoraciones.metadata.hasPendingWrites()) {
                throw ErrorRemoto("El guardado anterior sigue pendiente de confirmación en el servidor. Inténtalo de nuevo.")
            }
            val valoracionesExistentes = consultaValoraciones.documents
                .map(::leerValoracion)
                .sortedBy { it.fecha }
            return@llamadaRemota leerInversion(existente, valoracionesExistentes)
        }

        val lote = firestore.batch()
        val datosInversion = mutableMapOf<String, Any>(
            "nombre" to inversion.nombre,
            "tipo" to inversion.tipo.name,
            "fechaCompraDia" to inversion.fechaCompra.toEpochDay(),
            "importeCompraCentimos" to inversion.importeCompraCentimos,
            "descontarEfectivo" to false
        )
        inversion.ticker?.let { datosInversion["ticker"] = it }
        lote.set(refInversion, datosInversion)

        for (valoracion in inversion.valoraciones) {
            val dia = valoracion.fecha.toEpochDay()
            val refValoracion = coleccionValoraciones(uid, inversion.id).document(dia.toString())
            lote.set(
                refValoracion,
                mapOf(
                    "dia" to dia,
                    "centimos" to valoracion.centimos
                )
            )
        }

        lote.commit().await()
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