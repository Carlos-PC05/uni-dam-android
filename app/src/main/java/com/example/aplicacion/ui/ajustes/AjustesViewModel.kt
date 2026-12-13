package com.example.aplicacion.ui.ajustes

import androidx.lifecycle.ViewModel
import com.example.aplicacion.data.repository.RecordatorioRepository
import com.example.aplicacion.domain.recordatorio.ConfiguracionRecordatorio
import com.example.aplicacion.domain.recordatorio.HoraRecordatorio
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AjustesUiState(
    val activo: Boolean = false,
    val hora: HoraRecordatorio = HoraRecordatorio.PREDETERMINADA
)

@HiltViewModel
class AjustesViewModel @Inject constructor(
    private val repositorio: RecordatorioRepository
) : ViewModel() {

    private val _estado = MutableStateFlow(AjustesUiState())
    val estado = _estado.asStateFlow()

    private var uidActual: String? = null

    fun cargar(uid: String) {
        if (uid == uidActual) return
        uidActual = uid
        publicar(repositorio.cargar(uid))
    }

    fun cambiarHora(uid: String, hora: Int, minuto: Int) {
        asegurarUsuario(uid)
        val nueva = HoraRecordatorio(hora, minuto)
        repositorio.guardarHora(uid, nueva)
        _estado.value = _estado.value.copy(hora = nueva)
    }

    fun activar(uid: String) {
        asegurarUsuario(uid)
        val hora = _estado.value.hora
        repositorio.activar(uid, hora)
        _estado.value = _estado.value.copy(activo = true)
    }

    fun desactivar(uid: String) {
        asegurarUsuario(uid)
        repositorio.desactivar(uid)
        _estado.value = _estado.value.copy(activo = false)
    }

    private fun asegurarUsuario(uid: String) {
        if (uid != uidActual) cargar(uid)
    }

    private fun publicar(configuracion: ConfiguracionRecordatorio) {
        _estado.value = AjustesUiState(
            activo = configuracion.activo,
            hora = configuracion.hora
        )
    }
}
