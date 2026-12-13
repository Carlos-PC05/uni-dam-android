package com.example.aplicacion.data.repository

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.example.aplicacion.data.local.RecordatorioNotificacion
import com.example.aplicacion.data.local.RecordatorioPreferencias
import com.example.aplicacion.data.local.RecordatorioWorker
import com.example.aplicacion.domain.recordatorio.ConfiguracionRecordatorio
import com.example.aplicacion.domain.recordatorio.HoraRecordatorio
import com.example.aplicacion.domain.recordatorio.proximoRecordatorio
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Duration
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Recordatorio aproximado con WorkManager: sobrevive a reinicios sin pedir
 * alarmas exactas y puede retrasarse si el sistema está en reposo.
 */
@Singleton
class AndroidRecordatorioRepository @Inject constructor(
    @ApplicationContext private val context: Context
) : RecordatorioRepository {

    private val preferencias = RecordatorioPreferencias(context)
    private val workManager: WorkManager
        get() = WorkManager.getInstance(context)

    override fun cargar(uid: String): ConfiguracionRecordatorio = preferencias.cargar(uid)

    override fun guardarHora(uid: String, hora: HoraRecordatorio) {
        val actual = preferencias.cargar(uid)
        preferencias.guardar(uid, actual.copy(hora = hora))
        // Solo se reprograma si estaba activo; cambiar la hora no lo activa.
        if (actual.activo) programar(uid, hora)
    }

    override fun activar(uid: String, hora: HoraRecordatorio) {
        preferencias.guardar(uid, ConfiguracionRecordatorio(activo = true, hora = hora))
        programar(uid, hora)
    }

    override fun desactivar(uid: String) {
        val actual = preferencias.cargar(uid)
        preferencias.guardar(uid, actual.copy(activo = false))
        workManager.cancelUniqueWork(nombreTrabajo(uid))
        RecordatorioNotificacion.cancelar(context)
    }

    override fun cancelarAlCerrarSesion(uid: String) {
        val actual = preferencias.cargar(uid)
        preferencias.guardar(uid, actual.copy(activo = false))
        cancelarTodosLosTrabajos()
    }

    override fun cancelarTodos() {
        preferencias.desactivarTodas()
        cancelarTodosLosTrabajos()
    }

    private fun cancelarTodosLosTrabajos() {
        workManager.cancelAllWorkByTag(RecordatorioWorker.ETIQUETA)
        RecordatorioNotificacion.cancelar(context)
    }

    private fun programar(uid: String, hora: HoraRecordatorio) {
        val ahora = ZonedDateTime.now()
        val proximo = proximoRecordatorio(hora, ahora)
        val retraso = Duration.between(ahora, proximo).toMillis().coerceAtLeast(0L)
        val solicitud = PeriodicWorkRequestBuilder<RecordatorioWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(retraso, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(RecordatorioWorker.CLAVE_UID to uid))
            .addTag(RecordatorioWorker.ETIQUETA)
            .build()
        // Un único trabajo por usuario: cambiar la hora o reactivar sustituye al anterior.
        workManager.enqueueUniquePeriodicWork(
            nombreTrabajo(uid),
            ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE,
            solicitud
        )
    }

    private fun nombreTrabajo(uid: String) = "recordatorio-diario-$uid"
}
