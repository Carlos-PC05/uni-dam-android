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
    // Último intento de ajuste confirmado: un reintento con el mismo id no se aplica dos veces
    val ultimoAjuste: String? = null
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
        ultimoAjuste = documento.getString("ultimoAjuste")
    )
}

internal fun Transaction.guardarEstado(referencia: DocumentReference, estado: EstadoEfectivo) {
    val datos = mutableMapOf<String, Any>("version" to estado.version, "ajustes" to estado.ajustes)
    estado.ultimoAjuste?.let { datos["ultimoAjuste"] = it }
    set(referencia, datos)
}

/** Sube la versión; [estado] debe haberse leído antes en la misma transacción. */
internal fun Transaction.subirVersion(referencia: DocumentReference, estado: EstadoEfectivo) {
    guardarEstado(referencia, estado.copy(version = estado.version + 1))
}
