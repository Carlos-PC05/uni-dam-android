package com.example.aplicacion.data.repository

import android.content.Context
import com.example.aplicacion.data.local.RecordatorioCoordinacion
import com.example.aplicacion.data.local.RecordatorioNotificacion
import com.example.aplicacion.data.local.RecordatorioPreferencias
import com.example.aplicacion.data.local.RecordatorioProgramacion
import com.example.aplicacion.domain.recordatorio.ConfiguracionRecordatorio
import com.example.aplicacion.domain.recordatorio.HoraRecordatorio
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.withLock

/**
 * Recordatorio aproximado con WorkManager: sobrevive a reinicios sin pedir
 * alarmas exactas y puede retrasarse si el sistema está en reposo.
 */
@Singleton
class AndroidRecordatorioRepository @Inject constructor(
    @ApplicationContext private val context: Context
) : RecordatorioRepository {

    private val preferencias = RecordatorioPreferencias(context)

    override suspend fun cargar(uid: String): ConfiguracionRecordatorio =
        RecordatorioCoordinacion.mutex.withLock {
            val configuracion = preferencias.cargar(uid)
            if (configuracion.activo) {
                if (!RecordatorioProgramacion.estaProgramado(context, uid)) {
                    // Recupera una programación perdida tras un fallo o un cierre
                    // forzado del proceso: sin trabajo no habría ningún aviso.
                    if (!RecordatorioProgramacion.programar(context, uid, configuracion.hora)) {
                        preferencias.guardar(uid, configuracion.copy(activo = false))
                        return@withLock configuracion.copy(activo = false)
                    }
                }
            } else {
                // Limpia un trabajo huérfano si la preferencia quedó desactivada.
                RecordatorioProgramacion.cancelar(context, uid)
            }
            configuracion
        }

    override suspend fun guardarHora(uid: String, hora: HoraRecordatorio): Boolean =
        RecordatorioCoordinacion.mutex.withLock {
            val actual = preferencias.cargar(uid)
            if (actual.activo && !RecordatorioProgramacion.programar(context, uid, hora)) {
                return@withLock false
            }
            preferencias.guardar(uid, actual.copy(hora = hora))
            true
        }

    override suspend fun activar(uid: String, hora: HoraRecordatorio): Boolean =
        RecordatorioCoordinacion.mutex.withLock {
            // Primero se confirma el alta en WorkManager; solo después se marca
            // como activo. Así Ajustes nunca muestra un aviso sin trabajo.
            if (!RecordatorioProgramacion.programar(context, uid, hora)) {
                return@withLock false
            }
            preferencias.guardar(uid, ConfiguracionRecordatorio(activo = true, hora = hora))
            true
        }

    override suspend fun desactivar(uid: String) {
        RecordatorioCoordinacion.mutex.withLock {
            preferencias.guardar(uid, preferencias.cargar(uid).copy(activo = false))
            RecordatorioProgramacion.cancelar(context, uid)
            RecordatorioNotificacion.cancelar(context)
        }
    }

    override suspend fun cancelarAlCerrarSesion(uid: String) {
        RecordatorioCoordinacion.mutex.withLock {
            preferencias.guardar(uid, preferencias.cargar(uid).copy(activo = false))
            RecordatorioProgramacion.cancelarTodos(context)
            RecordatorioNotificacion.cancelar(context)
        }
    }

    override suspend fun cancelarTodos() {
        RecordatorioCoordinacion.mutex.withLock {
            preferencias.desactivarTodas()
            RecordatorioProgramacion.cancelarTodos(context)
            RecordatorioNotificacion.cancelar(context)
        }
    }
}
