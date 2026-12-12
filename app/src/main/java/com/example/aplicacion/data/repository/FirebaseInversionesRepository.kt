package com.example.aplicacion.data.repository

import com.example.aplicacion.domain.inversiones.CambioValoracion
import com.example.aplicacion.domain.inversiones.Inversion
import com.example.aplicacion.domain.inversiones.InversionesRepository
import com.example.aplicacion.domain.inversiones.TipoActivo
import com.example.aplicacion.domain.inversiones.Valoracion
import com.example.aplicacion.domain.inversiones.validarFechaCompraContraHistorial
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import java.time.LocalDate
import kotlinx.coroutines.tasks.await

internal const val INVERSION_NO_EXISTE = "La inversión ya no existe. Puede que se haya eliminado desde otro dispositivo."

class InversionNoEncontrada : ErrorRemoto(INVERSION_NO_EXISTE)
class ConflictoValoracion(mensaje: String, val inversion: Inversion) : ErrorRemoto(mensaje)
class HistorialValoracionesIncompatible(mensaje: String) : ErrorRemoto(mensaje)

private enum class ResultadoOperacionInversion {
    APLICADA,
    YA_APLICADA,
    NO_EXISTE
}

class FirebaseInversionesRepository(private val firestore: FirebaseFirestore) : InversionesRepository {

    override suspend fun cargar(uid: String): List<Inversion> = llamadaRemota {
        val documentos = coleccionInversiones(uid).get(Source.SERVER).await().documents
        documentos.mapNotNull { cargarConHistorial(it) }
    }

    override suspend fun crear(uid: String, inversion: Inversion): Inversion = llamadaRemota {
        val refInversion = coleccionInversiones(uid).document(inversion.id)
        val refEstado = referenciaEstado(firestore, uid)

        val creada = firestore.runTransaction { transaccion ->
            if (transaccion.get(refInversion).exists()) return@runTransaction false
            val estado = if (inversion.descontarEfectivo) leerEstado(transaccion.get(refEstado)) else null

            val diasValoraciones = inversion.valoraciones.map { it.fecha.toEpochDay() }.distinct().sorted()
            transaccion.set(refInversion, datosInversion(inversion, diasValoraciones))

            for (valoracion in inversion.valoraciones) {
                val dia = valoracion.fecha.toEpochDay()
                val refValoracion = coleccionValoraciones(uid, inversion.id).document(dia.toString())
                transaccion.set(refValoracion, mapOf("dia" to dia, "centimos" to valoracion.centimos))
            }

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

        val historial = coleccionValoraciones(uid, inversion.id)
        val diasPrevios = cargarDiasSinIndice(refInversion, historial)

        val resultado = firestore.runTransaction { transaccion ->
            val docActual = transaccion.get(refInversion)
            val comprobante = transaccion.get(refOperacion)
            if (comprobante.exists()) return@runTransaction ResultadoOperacionInversion.YA_APLICADA
            if (!docActual.exists()) return@runTransaction ResultadoOperacionInversion.NO_EXISTE

            val estado = leerEstado(transaccion.get(refEstado))
            val diaAnterior = checkNotNull(docActual.getLong("fechaCompraDia"))
            val diaNuevo = inversion.fechaCompra.toEpochDay()
            val diasALeer = ((diasRegistrados(docActual) ?: diasPrevios) + diaAnterior + diaNuevo).distinct()
            val valoracionesVigentes = diasALeer.map { dia -> transaccion.get(historial.document(dia.toString())) }
                .filter { it.exists() }
                .map(::leerValoracion)

            val importeAnterior = checkNotNull(docActual.getLong("importeCompraCentimos"))
            val descontarAntes = docActual.getBoolean("descontarEfectivo") ?: false

            val errorHistorial = validarFechaCompraContraHistorial(
                fechaCompra = inversion.fechaCompra,
                fechaCompraOriginal = LocalDate.ofEpochDay(diaAnterior),
                valoracionesExistentes = valoracionesVigentes
            )
            if (errorHistorial != null) {
                throw HistorialValoracionesIncompatible(errorHistorial)
            }

            val descuentoAntes = if (descontarAntes) importeAnterior else 0L
            val descuentoDespues = if (inversion.descontarEfectivo) inversion.importeCompraCentimos else 0L
            val delta = descuentoDespues - descuentoAntes

            val diasFinales = (valoracionesVigentes.map { it.fecha.toEpochDay() }.filterNot { it == diaAnterior } + diaNuevo)
                .distinct()
                .sorted()
            val datos = datosInversion(inversion, diasFinales).toMutableMap()
            docActual.getString("ultimaOperacionValoracion")?.let { datos["ultimaOperacionValoracion"] = it }
            transaccion.set(refInversion, datos)

            if (diaNuevo != diaAnterior || importeAnterior != inversion.importeCompraCentimos) {
                val centimosInicial = if (importeAnterior != inversion.importeCompraCentimos) {
                    inversion.importeCompraCentimos
                } else {
                    valoracionesVigentes.first { it.fecha.toEpochDay() == diaAnterior }.centimos
                }
                if (diaNuevo != diaAnterior) {
                    transaccion.delete(historial.document(diaAnterior.toString()))
                }
                transaccion.set(
                    historial.document(diaNuevo.toString()),
                    mapOf("dia" to diaNuevo, "centimos" to centimosInicial)
                )
            }

            val nuevaVersion = estado.version + 1
            transaccion.guardarEstado(
                refEstado,
                estado.copy(
                    version = nuevaVersion,
                    descuentos = estado.descuentos + delta,
                    ultimaOperacionInversion = idOperacion
                )
            )
            transaccion.set(
                refOperacion,
                mapOf(
                    "version" to nuevaVersion,
                    "inversionId" to inversion.id,
                    "delta" to delta
                )
            )

            ResultadoOperacionInversion.APLICADA
        }.await()

        when (resultado) {
            ResultadoOperacionInversion.NO_EXISTE -> throw InversionNoEncontrada()
            ResultadoOperacionInversion.YA_APLICADA,
            ResultadoOperacionInversion.APLICADA -> cargarUna(uid, inversion.id) ?: throw InversionNoEncontrada()
        }
    }

    override suspend fun cambiarValoracion(
        uid: String,
        inversionId: String,
        cambio: CambioValoracion,
        idOperacion: String
    ): Inversion = llamadaRemota {
        val inversionRef = coleccionInversiones(uid).document(inversionId)
        val coleccion = coleccionValoraciones(uid, inversionId)
        val diasPrevios = cargarDiasSinIndice(inversionRef, coleccion)
        // Devuelve los conflictos para que el SDK no envuelva el error ni pierda el historial leído.
        firestore.runTransaction<Result<Inversion>> { transaccion ->
            val documento = transaccion.get(inversionRef)
            if (!documento.exists()) return@runTransaction Result.failure(InversionNoEncontrada())
            val diasRegistrados = diasRegistrados(documento) ?: diasPrevios
            val diaOriginal = cambio.original?.fecha?.toEpochDay()
            val diaNuevo = cambio.nueva?.fecha?.toEpochDay()
            val dias = (diasRegistrados + listOfNotNull(diaOriginal, diaNuevo)).distinct()
            val referencias = dias.associateWith { coleccion.document(it.toString()) }
            val valoraciones = referencias.values.map(transaccion::get)
                .filter { it.exists() }.map(::leerValoracion)
            val actual = leerInversion(documento, valoraciones)
            // El SDK puede confirmar la transacción después de que expire la espera de la UI.
            if (documento.getString("ultimaOperacionValoracion") == idOperacion) {
                return@runTransaction Result.success(actual)
            }
            cambio.error(actual, LocalDate.now())?.let {
                return@runTransaction Result.failure(ConflictoValoracion(it, actual))
            }
            val actualizada = cambio.aplicar(actual)
            val diasNuevos = actualizada.valoraciones.map { it.fecha.toEpochDay() }

            transaccion.update(inversionRef, mapOf(
                "valoracionesDias" to diasNuevos,
                "ultimaOperacionValoracion" to idOperacion
            ))
            if (diaOriginal != null && diaOriginal != diaNuevo) {
                transaccion.delete(referencias.getValue(diaOriginal))
            }
            cambio.nueva?.let { nueva ->
                val dia = nueva.fecha.toEpochDay()
                transaccion.set(referencias.getValue(dia), mapOf("dia" to dia, "centimos" to nueva.centimos))
            }
            Result.success(actualizada)
        }.await().getOrThrow()
    }

    override suspend fun eliminar(uid: String, inversion: Inversion, idOperacion: String) = llamadaRemota {
        val refInversion = coleccionInversiones(uid).document(inversion.id)
        val refOperacion = referenciaOperacionInversion(firestore, uid, idOperacion)
        val refEstado = referenciaEstado(firestore, uid)

        val historial = coleccionValoraciones(uid, inversion.id)
        val diasPrevios = cargarDiasSinIndice(refInversion, historial)

        firestore.runTransaction { transaccion ->
            val docActual = transaccion.get(refInversion)
            val comprobante = transaccion.get(refOperacion)
            if (comprobante.exists() || !docActual.exists()) return@runTransaction Unit
            val estado = leerEstado(transaccion.get(refEstado))

            val diasExtraDoc = diasRegistrados(docActual).orEmpty()
            val diaCompraActual = docActual.getLong("fechaCompraDia")
            val todosLosDias = (diasPrevios + diasExtraDoc + listOfNotNull(diaCompraActual)).distinct()
            val refsValoraciones = todosLosDias.map { dia -> historial.document(dia.toString()) }
            val existentes = refsValoraciones.filter { transaccion.get(it).exists() }

            val importeActual = checkNotNull(docActual.getLong("importeCompraCentimos"))
            val descontarAntes = docActual.getBoolean("descontarEfectivo") ?: false
            val delta = if (descontarAntes) -importeActual else 0L

            for (refVal in existentes) {
                transaccion.delete(refVal)
            }
            val marcaEliminada = firestore.collection("usuarios").document(uid)
                .collection("inversionesEliminadas").document(inversion.id)
            transaccion.set(marcaEliminada, mapOf("eliminada" to true))
            transaccion.delete(refInversion)

            val nuevaVersion = estado.version + 1
            transaccion.guardarEstado(
                refEstado,
                estado.copy(
                    version = nuevaVersion,
                    descuentos = estado.descuentos + delta,
                    ultimaOperacionInversion = idOperacion
                )
            )
            transaccion.set(
                refOperacion,
                mapOf(
                    "version" to nuevaVersion,
                    "inversionId" to inversion.id,
                    "delta" to delta
                )
            )
            Unit
        }.await()
    }

    private suspend fun cargarDiasSinIndice(
        inversion: DocumentReference,
        historial: CollectionReference
    ): List<Long> {
        val documento = inversion.get(Source.SERVER).await()
        if (!documento.exists() || documento.contains("valoracionesDias")) return emptyList()
        return cargarDocumentosHistorial(inversion, historial)?.map { it.id.toLong() }.orEmpty()
    }

    private suspend fun cargarDocumentosHistorial(
        inversion: DocumentReference,
        historial: CollectionReference = inversion.collection("valoraciones")
    ): List<DocumentSnapshot>? = try {
        historial.get(Source.SERVER).await().documents
    } catch (e: FirebaseFirestoreException) {
        if (e.code != FirebaseFirestoreException.Code.PERMISSION_DENIED ||
            inversion.get(Source.SERVER).await().exists()
        ) throw e
        null
    }

    private fun diasRegistrados(documento: DocumentSnapshot): List<Long>? =
        (documento.get("valoracionesDias") as? List<*>)?.filterIsInstance<Long>()

    private suspend fun cargarUna(uid: String, inversionId: String): Inversion? {
        val doc = coleccionInversiones(uid).document(inversionId).get(Source.SERVER).await()
        return if (doc.exists()) cargarConHistorial(doc) else null
    }

    private suspend fun cargarConHistorial(documento: DocumentSnapshot): Inversion? {
        val historial = cargarDocumentosHistorial(documento.reference) ?: return null
        return leerInversion(documento, historial.map(::leerValoracion).sortedBy { it.fecha })
    }

    private fun datosInversion(inversion: Inversion, valoracionesDias: List<Long>): Map<String, Any> {
        val datos = mutableMapOf<String, Any>(
            "nombre" to inversion.nombre,
            "tipo" to inversion.tipo.name,
            "fechaCompraDia" to inversion.fechaCompra.toEpochDay(),
            "importeCompraCentimos" to inversion.importeCompraCentimos,
            "descontarEfectivo" to inversion.descontarEfectivo,
            "valoracionesDias" to valoracionesDias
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