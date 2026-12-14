package com.example.aplicacion.data.repository

import com.example.aplicacion.domain.recordatorio.ConfiguracionRecordatorio
import com.example.aplicacion.domain.recordatorio.HoraRecordatorio

/**
 * Configuración del recordatorio diario local. No usa Firestore ni sincroniza
 * la preferencia entre dispositivos.
 */
interface RecordatorioRepository {

    /**
     * Lee la configuración y recupera la programación si no coincide con la
     * hora guardada.
     */
    suspend fun cargar(uid: String): ConfiguracionRecordatorio

    /**
     * Guarda la hora; si el recordatorio está activo, confirma la
     * reprogramación antes de guardarla. Devuelve `false` si WorkManager falla.
     */
    suspend fun guardarHora(uid: String, hora: HoraRecordatorio): Boolean

    /**
     * Programa y confirma el alta en WorkManager antes de marcar la preferencia
     * como activa. Devuelve `false` si la programación falla.
     */
    suspend fun activar(uid: String, hora: HoraRecordatorio): Boolean

    suspend fun desactivar(uid: String)

    /** Retira los avisos y cierra la sesión en la misma operación. */
    suspend fun cerrarSesion(uid: String?, cerrarAutenticacion: () -> Unit)
}
