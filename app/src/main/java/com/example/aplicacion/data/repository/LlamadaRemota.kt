package com.example.aplicacion.data.repository

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout

private const val TIEMPO_MAXIMO = 15_000L
private const val SIN_CONEXION = "No hay conexión. Comprueba la red y vuelve a intentarlo."
private const val SIN_PERMISO = "No tienes permiso para hacer esta operación."
private const val ERROR_GENERICO = "Algo ha fallado. Vuelve a intentarlo."

// Error con un mensaje que se puede mostrar tal cual en la interfaz
class ErrorRemoto(val mensaje: String) : Exception(mensaje)

// LLAMADAS A FIRESTORE
suspend fun <T> llamadaRemota(accion: suspend () -> T): T {
    try {
        return withTimeout(TIEMPO_MAXIMO) { accion() }
    } catch (e: TimeoutCancellationException) {
        throw ErrorRemoto(SIN_CONEXION)
    } catch (e: CancellationException) {
        throw e
    } catch (e: ErrorRemoto) {
        throw e
    } catch (e: FirebaseNetworkException) {
        throw ErrorRemoto(SIN_CONEXION)
    } catch (e: FirebaseFirestoreException) {
        if (e.code == FirebaseFirestoreException.Code.UNAVAILABLE) {
            throw ErrorRemoto(SIN_CONEXION)
        }
        if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
            throw ErrorRemoto(SIN_PERMISO)
        }
        throw ErrorRemoto(ERROR_GENERICO)
    } catch (e: Exception) {
        throw ErrorRemoto(ERROR_GENERICO)
    }
}
