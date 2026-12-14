package com.example.aplicacion.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.example.aplicacion.domain.recordatorio.ConfiguracionRecordatorio
import com.example.aplicacion.domain.recordatorio.HoraRecordatorio

/**
 * Preferencias del recordatorio guardadas solo en este dispositivo.
 * Las claves incluyen el uid para que dos cuentas no compartan configuración.
 */
class RecordatorioPreferencias(context: Context) {

    private val preferencias: SharedPreferences =
        context.getSharedPreferences("recordatorio_diario", Context.MODE_PRIVATE)

    fun cargar(uid: String): ConfiguracionRecordatorio {
        val hora = HoraRecordatorio(
            hora = preferencias.getInt(clave(uid, "hora"), HoraRecordatorio.PREDETERMINADA.hora)
                .coerceIn(0, 23),
            minuto = preferencias.getInt(clave(uid, "minuto"), HoraRecordatorio.PREDETERMINADA.minuto)
                .coerceIn(0, 59)
        )
        return ConfiguracionRecordatorio(
            activo = preferencias.getBoolean(clave(uid, "activo"), false),
            hora = hora
        )
    }

    fun guardar(uid: String, configuracion: ConfiguracionRecordatorio) {
        preferencias.edit {
            putBoolean(clave(uid, "activo"), configuracion.activo)
            putInt(clave(uid, "hora"), configuracion.hora.hora)
            putInt(clave(uid, "minuto"), configuracion.hora.minuto)
        }
    }

    /** Desactiva el recordatorio de cualquier cuenta guardada en este dispositivo. */
    fun desactivarTodas() {
        val clavesActivo = preferencias.all.keys.filter { it.endsWith(".activo") }
        if (clavesActivo.isEmpty()) return
        preferencias.edit {
            for (clave in clavesActivo) putBoolean(clave, false)
        }
    }

    private fun clave(uid: String, campo: String) = "$uid.$campo"
}
