package com.example.aplicacion.ui.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aplicacion.data.repository.AuthError
import com.example.aplicacion.data.repository.AuthRepository
import com.example.aplicacion.data.repository.RecordatorioRepository
import com.example.aplicacion.domain.acceso.Usuario
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface EstadoSesion {
    data object Comprobando : EstadoSesion
    data object SinSesion : EstadoSesion
    data class Error(val mensaje: String) : EstadoSesion
    data class Conectado(val usuario: Usuario) : EstadoSesion
}

@HiltViewModel
class SesionViewModel @Inject constructor(
    private val repositorio: AuthRepository,
    private val recordatorio: RecordatorioRepository
) : ViewModel() {

    private val _estado = MutableStateFlow<EstadoSesion>(EstadoSesion.Comprobando)
    val estado: StateFlow<EstadoSesion> = _estado.asStateFlow()

    init {
        comprobar()
    }

    fun comprobar() {
        _estado.value = EstadoSesion.Comprobando
        viewModelScope.launch {
            try {
                val usuario = repositorio.usuarioActual()
                if (usuario == null) {
                    _estado.value = EstadoSesion.SinSesion
                } else {
                    _estado.value = EstadoSesion.Conectado(usuario)
                }
            } catch (e: AuthError) {
                _estado.value = EstadoSesion.Error(e.mensaje)
            }
        }
    }

    fun entrar(usuario: Usuario) {
        _estado.value = EstadoSesion.Conectado(usuario)
    }

    // CERRAR SESIÓN (Ajustes o error al arrancar)
    fun salir() {
        val uid = (_estado.value as? EstadoSesion.Conectado)?.usuario?.uid
        // La limpieza del recordatorio comparte bloqueo con la publicación del
        // aviso; se espera antes de volver al login para no dejarlo a medias.
        viewModelScope.launch {
            repositorio.cerrarSesion()
            if (uid != null) {
                recordatorio.cancelarAlCerrarSesion(uid)
            } else {
                // Sin uid no se puede distinguir la cuenta: se limpian todos los avisos locales.
                recordatorio.cancelarTodos()
            }
            _estado.value = EstadoSesion.SinSesion
        }
    }
}
