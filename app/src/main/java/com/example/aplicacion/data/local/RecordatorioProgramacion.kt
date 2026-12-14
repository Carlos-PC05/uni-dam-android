package com.example.aplicacion.data.local

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.await
import androidx.work.workDataOf
import com.example.aplicacion.domain.recordatorio.HoraRecordatorio
import com.example.aplicacion.domain.recordatorio.proximoRecordatorio
import java.time.Duration
import java.time.ZonedDateTime
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Programa el recordatorio como una cadena de trabajos de una sola ejecución.
 * Cada ejecución vuelve a calcular la próxima desde la hora elegida, así un
 * retraso del sistema no desplaza los avisos siguientes.
 */
object RecordatorioProgramacion {

    /** Primera programación, o reprogramación al activar o cambiar la hora. */
    suspend fun programar(
        context: Context,
        uid: String,
        hora: HoraRecordatorio,
        ahora: ZonedDateTime = ZonedDateTime.now()
    ): Boolean = encolar(context, uid, hora, ahora, ExistingWorkPolicy.REPLACE)

    /**
     * Reencadena la siguiente ejecución desde el propio worker. Debe usar
     * `APPEND_OR_REPLACE`: el trabajo actual sigue ocupando el nombre único y
     * un `REPLACE` lo cancelaría a sí mismo.
     */
    suspend fun programarSiguiente(
        context: Context,
        uid: String,
        hora: HoraRecordatorio,
        ahora: ZonedDateTime = ZonedDateTime.now()
    ): Boolean = encolar(context, uid, hora, ahora, ExistingWorkPolicy.APPEND_OR_REPLACE)

    fun cancelar(context: Context, uid: String) {
        WorkManager.getInstance(context).cancelUniqueWork(nombreTrabajo(uid))
    }

    fun cancelarTodos(context: Context) {
        WorkManager.getInstance(context).cancelAllWorkByTag(RecordatorioWorker.ETIQUETA)
    }

    /** Hay un aviso pendiente con la hora guardada. */
    suspend fun estaProgramado(
        context: Context,
        uid: String,
        hora: HoraRecordatorio,
        excluir: UUID? = null
    ): Boolean = runCatching {
        // getWorkInfosForUniqueWork devuelve un ListenableFuture sin extensión
        // suspendida en WorkManager 2.12; la consulta se espera fuera del hilo UI.
        val trabajos = withContext(Dispatchers.IO) {
            WorkManager.getInstance(context)
                .getWorkInfosForUniqueWork(nombreTrabajo(uid))
                .get()
        }
        trabajos.any { trabajo ->
            trabajo.id != excluir && !trabajo.state.isFinished && coincideHora(trabajo.tags, hora)
        }
    }.onFailure { if (it is CancellationException) throw it }.getOrDefault(false)

    fun coincideHora(etiquetas: Set<String>, hora: HoraRecordatorio): Boolean =
        etiquetaHora(hora) in etiquetas

    private suspend fun encolar(
        context: Context,
        uid: String,
        hora: HoraRecordatorio,
        ahora: ZonedDateTime,
        politica: ExistingWorkPolicy
    ): Boolean = runCatching {
        val proximo = proximoRecordatorio(hora, ahora)
        val retraso = Duration.between(ahora, proximo).toMillis().coerceAtLeast(0L)
        val solicitud = OneTimeWorkRequestBuilder<RecordatorioWorker>()
            .setInitialDelay(retraso, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(RecordatorioWorker.CLAVE_UID to uid))
            .addTag(RecordatorioWorker.ETIQUETA)
            .addTag(etiquetaHora(hora))
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(nombreTrabajo(uid), politica, solicitud)
            .await()
    }.onFailure { if (it is CancellationException) throw it }.isSuccess

    private fun etiquetaHora(hora: HoraRecordatorio) = "hora-${hora.hora}-${hora.minuto}"
    private fun nombreTrabajo(uid: String) = "recordatorio-diario-$uid"
}
