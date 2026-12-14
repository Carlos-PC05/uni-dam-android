package com.example.aplicacion.ui.ajustes

import com.example.aplicacion.data.repository.RecordatorioRepository
import com.example.aplicacion.domain.recordatorio.ConfiguracionRecordatorio
import com.example.aplicacion.domain.recordatorio.HoraRecordatorio

class FakeRecordatorioRepository : RecordatorioRepository {

    private val configuraciones = mutableMapOf<String, ConfiguracionRecordatorio>()

    val activaciones = mutableListOf<Pair<String, HoraRecordatorio>>()
    val cambiosHora = mutableListOf<Pair<String, HoraRecordatorio>>()
    val desactivaciones = mutableListOf<String>()
    val cancelaciones = mutableListOf<String>()
    var cancelacionesTotales = 0
    var falloAlActivar = false
    var falloAlGuardarHora = false

    override suspend fun cargar(uid: String): ConfiguracionRecordatorio =
        configuraciones[uid] ?: ConfiguracionRecordatorio()

    override suspend fun guardarHora(uid: String, hora: HoraRecordatorio): Boolean {
        cambiosHora += uid to hora
        if (falloAlGuardarHora) return false
        configuraciones[uid] = cargar(uid).copy(hora = hora)
        return true
    }

    override suspend fun activar(uid: String, hora: HoraRecordatorio): Boolean {
        activaciones += uid to hora
        if (falloAlActivar) return false
        configuraciones[uid] = ConfiguracionRecordatorio(activo = true, hora = hora)
        return true
    }

    override suspend fun desactivar(uid: String) {
        desactivaciones += uid
        configuraciones[uid] = cargar(uid).copy(activo = false)
    }

    var antesDeCerrarSesion: suspend () -> Unit = {}

    override suspend fun cerrarSesion(uid: String?, cerrarAutenticacion: () -> Unit) {
        antesDeCerrarSesion()
        if (uid == null) {
            cancelacionesTotales++
            configuraciones.replaceAll { _, configuracion -> configuracion.copy(activo = false) }
        } else {
            cancelaciones += uid
            configuraciones[uid] = cargar(uid).copy(activo = false)
        }
        cerrarAutenticacion()
    }
}
