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

internal const val INVERSION_NO_EXISTE = "La inversión ya no existe. Puede que se haya eliminado desde otro dispositivo."

class InversionNoEncontrada : ErrorRemoto(INVERSION_NO_EXISTE)

private enum class ResultadoOperacionInversion {
    APLICADA,
    YA_APLICADA,
    NO_EXISTE
}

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

            transaccion.set(refInversion, datosInversion(inversion))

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
            return@llamadaRemota cargarUna(uid, inversion.id) ?: throw InversionNoEncontrada()
        }
        inversion.copy(
            valoraciones = inversion.valoraciones
                .map { it.copy(id = it.fecha.toEpochDay().toString()) }
                .sortedBy { it.fecha }
        )
    }

    override suspend fun actualizar(uid: String, inversion: Inversion, idOperacion: String): Inversion = llamadaRemota {
        val refInversion = coleccionInversiones(uid).document(inversion.id)
        val refOperacion = referenciaOperacionInversion(firestore, uid, idOperacion)
        val refEstado = referenciaEstado(firestore, uid)

        var diaAnteriorAplicado: Long? = null

        val resultado = firestore.runTransaction { transaccion ->
            val docActual = transaccion.get(refInversion)
            val comprobante = transaccion.get(refOperacion)
            val estado = leerEstado(transaccion.get(refEstado))

            if (comprobante.exists()) return@runTransaction ResultadoOperacionInversion.YA_APLICADA
            if (!docActual.exists()) return@runTransaction ResultadoOperacionInversion.NO_EXISTE

            val diaAnterior = checkNotNull(docActual.getLong("fechaCompraDia"))
            val importeAnterior = checkNotNull(docActual.getLong("importeCompraCentimos"))
            val descontarAntes = docActual.getBoolean("descontarEfectivo") ?: false
            diaAnteriorAplicado = diaAnterior

            val descuentoAntes = if (descontarAntes) importeAnterior else 0L
            val descuentoDespues = if (inversion.descontarEfectivo) inversion.importeCompraCentimos else 0L
            val delta = descuentoDespues - descuentoAntes

            transaccion.set(refInversion, datosInversion(inversion))

            val diaNuevo = inversion.fechaCompra.toEpochDay()
            val refValoracionNueva = coleccionValoraciones(uid, inversion.id).document(diaNuevo.toString())
            if (diaNuevo != diaAnterior) {
                val refValoracionAnterior = coleccionValoraciones(uid, inversion.id).document(diaAnterior.toString())
                transaccion.delete(refValoracionAnterior)
            }
            transaccion.set(
                refValoracionNueva,
                mapOf("dia" to diaNuevo, "centimos" to inversion.importeCompraCentimos)
            )

            if (delta != 0L) {
                val nuevaVersion = estado.version + 1
                transaccion.guardarEstado(
                    refEstado,
                    estado.copy(
                        version = nuevaVersion,
                        descuentos = estado.descuentos + delta,
                        ultimaOperacionInversion = idOperacion
                    )
                )
                transaccion.set(refOperacion, mapOf("version" to nuevaVersion))
            }

            ResultadoOperacionInversion.APLICADA
        }.await()

        when (resultado) {
            ResultadoOperacionInversion.NO_EXISTE -> throw InversionNoEncontrada()
            ResultadoOperacionInversion.YA_APLICADA -> cargarUna(uid, inversion.id) ?: throw InversionNoEncontrada()
            ResultadoOperacionInversion.APLICADA -> {
                val diaAnterior = diaAnteriorAplicado
                val diaNuevo = inversion.fechaCompra.toEpochDay()
                val valoracionesActualizadas = inversion.valoraciones
                    .filterNot { diaAnterior != null && it.fecha.toEpochDay() == diaAnterior }
                    .filterNot { it.fecha.toEpochDay() == diaNuevo } +
                    Valoracion(
                        id = diaNuevo.toString(),
                        fecha = inversion.fechaCompra,
                        centimos = inversion.importeCompraCentimos
                    )
                inversion.copy(valoraciones = valoracionesActualizadas.sortedBy { it.fecha })
            }
        }
    }

    override suspend fun eliminar(uid: String, inversion: Inversion, idOperacion: String) = llamadaRemota {
        val refInversion = coleccionInversiones(uid).document(inversion.id)
        val refOperacion = referenciaOperacionInversion(firestore, uid, idOperacion)
        val refEstado = referenciaEstado(firestore, uid)

        firestore.runTransaction { transaccion ->
            val docActual = transaccion.get(refInversion)
            val comprobante = transaccion.get(refOperacion)
            val estado = leerEstado(transaccion.get(refEstado))

            if (comprobante.exists() || !docActual.exists()) return@runTransaction Unit

            val diaCompraActual = checkNotNull(docActual.getLong("fechaCompraDia"))
            val importeActual = checkNotNull(docActual.getLong("importeCompraCentimos"))
            val descontarAntes = docActual.getBoolean("descontarEfectivo") ?: false

            val diasValoraciones = (inversion.valoraciones.map { it.fecha.toEpochDay() } + diaCompraActual).distinct()
            for (dia in diasValoraciones) {
                transaccion.delete(coleccionValoraciones(uid, inversion.id).document(dia.toString()))
            }
            transaccion.delete(refInversion)

            if (descontarAntes) {
                val nuevaVersion = estado.version + 1
                transaccion.guardarEstado(
                    refEstado,
                    estado.copy(
                        version = nuevaVersion,
                        descuentos = estado.descuentos - importeActual,
                        ultimaOperacionInversion = idOperacion
                    )
                )
                transaccion.set(refOperacion, mapOf("version" to nuevaVersion))
            }
            Unit
        }.await()
    }

    private suspend fun cargarUna(uid: String, inversionId: String): Inversion? {
        val doc = coleccionInversiones(uid).document(inversionId).get(Source.SERVER).await()
        if (!doc.exists()) return null
        val valoraciones = coleccionValoraciones(uid, inversionId)
            .get(Source.SERVER)
            .await()
            .documents
            .map(::leerValoracion)
            .sortedBy { it.fecha }
        return leerInversion(doc, valoraciones)
    }

    private fun datosInversion(inversion: Inversion): Map<String, Any> {
        val datos = mutableMapOf<String, Any>(
            "nombre" to inversion.nombre,
            "tipo" to inversion.tipo.name,
            "fechaCompraDia" to inversion.fechaCompra.toEpochDay(),
            "importeCompraCentimos" to inversion.importeCompraCentimos,
            "descontarEfectivo" to inversion.descontarEfectivo
        )
        inversion.ticker?.let { datos["ticker"] = it }
        return datos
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
