package com.example.aplicacion.ui.ajustes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aplicacion.data.repository.RecordatorioRepository
import com.example.aplicacion.domain.recordatorio.ConfiguracionRecordatorio
import com.example.aplicacion.domain.recordatorio.HoraRecordatorio
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AjustesUiState(
    val cargando: Boolean = true,
    val activo: Boolean = false,
    val hora: HoraRecordatorio = HoraRecordatorio.PREDETERMINADA,
    val error: String? = null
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
        viewModelScope.launch {
            val configuracion = repositorio.cargar(uid)
            if (uidActual == uid) publicar(configuracion)
        }
    }

    fun cambiarHora(uid: String, hora: Int, minuto: Int) {
        if (uid != uidActual || _estado.value.cargando) return
        val nueva = HoraRecordatorio(hora, minuto)
        viewModelScope.launch {
            if (repositorio.guardarHora(uid, nueva)) {
                if (uidActual == uid) _estado.update { it.copy(hora = nueva, error = null) }
            } else if (uidActual == uid) {
                _estado.update { it.copy(error = MENSAJE_ERROR_PROGRAMACION) }
            }
        }
    }

    fun activar(uid: String) {
        if (uid != uidActual || _estado.value.cargando) return
        val hora = _estado.value.hora
        viewModelScope.launch {
            if (repositorio.activar(uid, hora)) {
                if (uidActual == uid) _estado.update { it.copy(activo = true, error = null) }
            } else if (uidActual == uid) {
                _estado.update { it.copy(activo = false, error = MENSAJE_ERROR_PROGRAMACION) }
            }
        }
    }

    fun desactivar(uid: String) {
        if (uid != uidActual || _estado.value.cargando) return
        viewModelScope.launch {
            repositorio.desactivar(uid)
            if (uidActual == uid) _estado.update { it.copy(activo = false, error = null) }
        }
    }

    private fun publicar(configuracion: ConfiguracionRecordatorio) {
        _estado.value = AjustesUiState(
            cargando = false,
            activo = configuracion.activo,
            hora = configuracion.hora,
            error = null
        )
    }

    private companion object {
        const val MENSAJE_ERROR_PROGRAMACION =
            "No se pudo programar el recordatorio. Inténtalo de nuevo."
    }
}
