package com.example.aplicacion.data.repository

import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Transaction

// VERSIÓN DEL EFECTIVO
// Las transacciones de Android no pueden consultar colecciones, así que no pueden releer los
// movimientos. Cada escritura que cambia el efectivo sube la versión en su transacción: si la
// versión cambia entre calcular un ajuste y guardarlo, alguien escribió entre medias.

internal data class EstadoEfectivo(
    val version: Long = 0,
    // Suma de todos los ajustes, en céntimos
    val ajustes: Long = 0,
    // Id del último ajuste: las reglas exigen crear su comprobante al cambiar la suma
    val ultimoAjuste: String? = null,
    // Suma de las compras de inversiones descontadas del efectivo, en céntimos
    val descuentos: Long = 0,
    // Id de la última compra descontada: las reglas comprueban que se crea a la vez
    val ultimaCompra: String? = null,
    // Id de la última corrección o eliminación de inversión descontada
    val ultimaOperacionInversion: String? = null
)

internal fun referenciaEstado(firestore: FirebaseFirestore, uid: String): DocumentReference {
    return firestore.collection("usuarios").document(uid).collection("efectivo").document("estado")
}

// Si aún no existe (cuentas anteriores a los ajustes), equivale a versión 0 sin ajustes
internal fun leerEstado(documento: DocumentSnapshot): EstadoEfectivo {
    if (!documento.exists()) return EstadoEfectivo()
    return EstadoEfectivo(
        version = checkNotNull(documento.getLong("version")),
        ajustes = checkNotNull(documento.getLong("ajustes")),
        ultimoAjuste = documento.getString("ultimoAjuste"),
        // Los estados anteriores a la 08 no tienen descuentos
        descuentos = documento.getLong("descuentos") ?: 0,
        ultimaCompra = documento.getString("ultimaCompra"),
        ultimaOperacionInversion = documento.getString("ultimaOperacionInversion")
    )
}

// COMPROBANTES DE AJUSTE
// Uno por id, creado en la misma transacción que el ajuste y nunca modificado ni borrado.
// Recordar solo el último id no basta: si A pierde la respuesta y B ajusta después,
// el reintento de A ya no vería su id y volvería a aplicarse encima del ajuste de B.
internal fun referenciaComprobante(firestore: FirebaseFirestore, uid: String, idIntento: String): DocumentReference {
    return firestore.collection("usuarios").document(uid).collection("ajustes").document(idIntento)
}

internal fun referenciaOperacionInversion(
    firestore: FirebaseFirestore,
    uid: String,
    idOperacion: String
): DocumentReference {
    return firestore.collection("usuarios").document(uid).collection("operacionesInversion").document(idOperacion)
}

internal sealed interface DecisionAjuste {
    data object YaAplicado : DecisionAjuste
    data object VersionCambiada : DecisionAjuste
    data class Aplicar(val estado: EstadoEfectivo) : DecisionAjuste
}

/** Lo que hace la transacción del ajuste con lo que ha leído; separado para probarlo sin Firebase. */
internal fun decidirAjuste(
    actual: EstadoEfectivo,
    comprobanteExiste: Boolean,
    versionLeida: Long,
    total: Long,
    idIntento: String
): DecisionAjuste = when {
    comprobanteExiste -> DecisionAjuste.YaAplicado
    actual.version != versionLeida -> DecisionAjuste.VersionCambiada
    // copy conserva lo que el ajuste no toca, como los descuentos de inversiones
    else -> DecisionAjuste.Aplicar(actual.copy(version = actual.version + 1, ajustes = total, ultimoAjuste = idIntento))
}

internal fun Transaction.guardarEstado(referencia: DocumentReference, estado: EstadoEfectivo) {
    val datos = mutableMapOf<String, Any>("version" to estado.version, "ajustes" to estado.ajustes)
    estado.ultimoAjuste?.let { datos["ultimoAjuste"] = it }
    if (estado.descuentos != 0L) datos["descuentos"] = estado.descuentos
    estado.ultimaCompra?.let { datos["ultimaCompra"] = it }
    estado.ultimaOperacionInversion?.let { datos["ultimaOperacionInversion"] = it }
    set(referencia, datos)
}

/** Sube la versión; [estado] debe haberse leído antes en la misma transacción. */
internal fun Transaction.subirVersion(referencia: DocumentReference, estado: EstadoEfectivo) {
    guardarEstado(referencia, estado.copy(version = estado.version + 1))
}
