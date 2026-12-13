package com.example.aplicacion.data.local

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.google.firebase.auth.FirebaseAuth

/**
 * Publica el recordatorio si sigue activo y pertenece a la sesión actual.
 * La comprobación de sesión evita avisos de una cuenta anterior.
 */
class RecordatorioWorker(
    appContext: Context,
    params: WorkerParameters
) : Worker(appContext, params) {

    override fun doWork(): Result {
        val uid = inputData.getString(CLAVE_UID) ?: return Result.success()
        if (FirebaseAuth.getInstance().currentUser?.uid != uid) return Result.success()

        val configuracion = RecordatorioPreferencias(applicationContext).cargar(uid)
        if (!configuracion.activo) return Result.success()

        RecordatorioNotificacion.mostrar(applicationContext)
        return Result.success()
    }

    companion object {
        const val CLAVE_UID = "uid"
        const val ETIQUETA = "recordatorio-diario"
    }
}
