package com.example.aplicacion.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aplicacion.data.repository.AuthError
import com.example.aplicacion.data.repository.AuthRepository
import com.example.aplicacion.domain.acceso.validarContrasenaLogin
import com.example.aplicacion.domain.acceso.validarCorreo
import com.example.aplicacion.domain.acceso.Usuario
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

const val AVISO_RECUPERACION =
    "Si hay una cuenta con ese correo, te llegará un enlace para cambiar la contraseña."

data class LoginUiState(
    val correo: String = "",
    val contrasena: String = "",
    val errorCorreo: String? = null,
    val errorContrasena: String? = null,
    val cargando: Boolean = false,
    val mensajeError: String? = null,
    val avisoRecuperacion: String? = null,
    val usuario: Usuario? = null
)

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val repositorio: AuthRepository
) : ViewModel() {

    private val _estado = MutableStateFlow(LoginUiState())
    val estado: StateFlow<LoginUiState> = _estado.asStateFlow()

    fun cambiarCorreo(valor: String) {
        _estado.update {
            it.copy(correo = valor, errorCorreo = null, mensajeError = null, avisoRecuperacion = null)
        }
    }

    fun cambiarContrasena(valor: String) {
        _estado.update { it.copy(contrasena = valor, errorContrasena = null, mensajeError = null) }
    }

    fun entrar() {
        val formulario = _estado.value
        if (formulario.cargando) {
            return
        }

        val errorCorreo = validarCorreo(formulario.correo)
        val errorContrasena = validarContrasenaLogin(formulario.contrasena)
        if (errorCorreo != null || errorContrasena != null) {
            _estado.update { it.copy(errorCorreo = errorCorreo, errorContrasena = errorContrasena) }
            return
        }

        _estado.update { it.copy(cargando = true, mensajeError = null, avisoRecuperacion = null) }
        viewModelScope.launch {
            try {
                val usuario = repositorio.iniciarSesion(formulario.correo.trim(), formulario.contrasena)
                _estado.update { it.copy(cargando = false, usuario = usuario) }
            } catch (e: AuthError) {
                _estado.update { it.copy(cargando = false, mensajeError = e.mensaje) }
            }
        }
    }

    // CONTRASEÑA OLVIDADA
    fun recuperarContrasena() {
        val formulario = _estado.value
        if (formulario.cargando) {
            return
        }

        val errorCorreo = validarCorreo(formulario.correo)
        if (errorCorreo != null) {
            _estado.update { it.copy(errorCorreo = errorCorreo, avisoRecuperacion = null) }
            return
        }

        _estado.update { it.copy(cargando = true, mensajeError = null, avisoRecuperacion = null) }
        viewModelScope.launch {
            try {
                repositorio.recuperarContrasena(formulario.correo.trim())
                _estado.update { it.copy(cargando = false, avisoRecuperacion = AVISO_RECUPERACION) }
            } catch (e: AuthError) {
                _estado.update { it.copy(cargando = false, mensajeError = e.mensaje) }
            }
        }
    }
}
