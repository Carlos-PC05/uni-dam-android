package com.example.aplicacion.data.local

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.sync.withLock

/**
 * Publica el recordatorio si sigue activo y pertenece a la sesión actual.
 * La comprobación, la reprogramación y la publicación comparten el bloqueo con
 * la desactivación y el cierre de sesión: una limpieza no puede colarse entre
 * la comprobación y el aviso.
 */
class RecordatorioWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = RecordatorioCoordinacion.mutex.withLock {
        val uid = inputData.getString(CLAVE_UID) ?: return@withLock Result.success()
        if (FirebaseAuth.getInstance().currentUser?.uid != uid) return@withLock Result.success()

        val configuracion = RecordatorioPreferencias(applicationContext).cargar(uid)
        if (!configuracion.activo) return@withLock Result.success()

        // Reencadena desde la hora elegida antes de publicar. Si Android retrasa
        // este aviso, el siguiente vuelve a caer a la hora configurada.
        if (!RecordatorioProgramacion.programarSiguiente(
                applicationContext,
                uid,
                configuracion.hora
            )
        ) {
            return@withLock Result.retry()
        }

        RecordatorioNotificacion.mostrar(applicationContext)
        Result.success()
    }

    companion object {
        const val CLAVE_UID = "uid"
        const val ETIQUETA = "recordatorio-diario"
    }
}
