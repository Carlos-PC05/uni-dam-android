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

    override fun cargar(uid: String): ConfiguracionRecordatorio =
        configuraciones[uid] ?: ConfiguracionRecordatorio()

    override fun guardarHora(uid: String, hora: HoraRecordatorio) {
        cambiosHora += uid to hora
        configuraciones[uid] = cargar(uid).copy(hora = hora)
    }

    override fun activar(uid: String, hora: HoraRecordatorio) {
        activaciones += uid to hora
        configuraciones[uid] = ConfiguracionRecordatorio(activo = true, hora = hora)
    }

    override fun desactivar(uid: String) {
        desactivaciones += uid
        configuraciones[uid] = cargar(uid).copy(activo = false)
    }

    override fun cancelarAlCerrarSesion(uid: String) {
        cancelaciones += uid
        configuraciones[uid] = cargar(uid).copy(activo = false)
    }

    override fun cancelarTodos() {
        cancelacionesTotales++
        for (uid in configuraciones.keys.toList()) {
            configuraciones[uid] = configuraciones.getValue(uid).copy(activo = false)
        }
    }
}
