package com.example.aplicacion.data.repository

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout

internal const val TIEMPO_MAXIMO = 15_000L
internal const val SIN_CONEXION = "No hay conexión. Comprueba la red y vuelve a intentarlo."
internal const val SIN_PERMISO = "No tienes permiso para hacer esta operación."
internal const val SESION_NO_VALIDA = "Tu sesión ya no es válida. Vuelve a iniciar sesión."
internal const val ERROR_GENERICO = "Algo ha fallado. Vuelve a intentarlo."

// Error con un mensaje que se puede mostrar tal cual en la interfaz
open class ErrorRemoto(val mensaje: String) : Exception(mensaje)

/** Ejecuta una operación suspendida aplicando el tiempo máximo estándar de red. */
internal suspend fun <T> conTiempoMaximo(accion: suspend () -> T): T {
    return withTimeout(TIEMPO_MAXIMO) { accion() }
}

/** Traduce un [FirebaseFirestoreException] a un mensaje comprensible para la interfaz. */
internal fun mensajeErrorFirestore(
    e: FirebaseFirestoreException,
    mensajePermisoDenegado: String = SIN_PERMISO
): String {
    return when (e.code) {
        FirebaseFirestoreException.Code.UNAVAILABLE -> SIN_CONEXION
        FirebaseFirestoreException.Code.PERMISSION_DENIED -> mensajePermisoDenegado
        FirebaseFirestoreException.Code.UNAUTHENTICATED -> SESION_NO_VALIDA
        else -> ERROR_GENERICO
    }
}

// LLAMADAS A FIRESTORE
suspend fun <T> llamadaRemota(accion: suspend () -> T): T {
    try {
        return conTiempoMaximo { accion() }
    } catch (e: TimeoutCancellationException) {
        throw ErrorRemoto(SIN_CONEXION)
    } catch (e: CancellationException) {
        throw e
    } catch (e: ErrorRemoto) {
        throw e
    } catch (e: FirebaseNetworkException) {
        throw ErrorRemoto(SIN_CONEXION)
    } catch (e: FirebaseFirestoreException) {
        throw ErrorRemoto(mensajeErrorFirestore(e))
    } catch (e: Exception) {
        throw ErrorRemoto(ERROR_GENERICO)
    }
}
