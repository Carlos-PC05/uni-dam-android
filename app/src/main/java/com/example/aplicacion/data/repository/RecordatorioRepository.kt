package com.example.aplicacion.data.repository

import com.example.aplicacion.domain.recordatorio.ConfiguracionRecordatorio
import com.example.aplicacion.domain.recordatorio.HoraRecordatorio

/**
 * Configuración del recordatorio diario local. No usa Firestore ni sincroniza
 * la preferencia entre dispositivos.
 */
interface RecordatorioRepository {

    fun cargar(uid: String): ConfiguracionRecordatorio

    /** Guarda la hora; si el recordatorio está activo, lo reprograma sin duplicarlo. */
    fun guardarHora(uid: String, hora: HoraRecordatorio)

    fun activar(uid: String, hora: HoraRecordatorio)

    fun desactivar(uid: String)

    /** Cancela el trabajo y descarta cualquier aviso pendiente de esa cuenta. */
    fun cancelarAlCerrarSesion(uid: String)

    /** Respaldo al cerrar sesión sin uid conocido: limpia todos los avisos locales. */
    fun cancelarTodos()
}
