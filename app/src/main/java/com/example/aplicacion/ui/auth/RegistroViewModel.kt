package com.example.aplicacion.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aplicacion.data.repository.AuthError
import com.example.aplicacion.data.repository.AuthRepository
import com.example.aplicacion.domain.acceso.validarContrasenaNueva
import com.example.aplicacion.domain.acceso.validarCorreo
import com.example.aplicacion.domain.acceso.validarNombre
import com.example.aplicacion.domain.acceso.validarRepeticion
import com.example.aplicacion.domain.acceso.Usuario
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RegistroUiState(
    val nombre: String = "",
    val correo: String = "",
    val contrasena: String = "",
    val repetida: String = "",
    val errorNombre: String? = null,
    val errorCorreo: String? = null,
    val errorContrasena: String? = null,
    val errorRepetida: String? = null,
    val cargando: Boolean = false,
    val mensajeError: String? = null,
    val usuario: Usuario? = null
)

@HiltViewModel
class RegistroViewModel @Inject constructor(
    private val repositorio: AuthRepository
) : ViewModel() {

    private val _estado = MutableStateFlow(RegistroUiState())
    val estado: StateFlow<RegistroUiState> = _estado.asStateFlow()

    fun cambiarNombre(valor: String) {
        _estado.update { it.copy(nombre = valor, errorNombre = null, mensajeError = null) }
    }

    fun cambiarCorreo(valor: String) {
        _estado.update { it.copy(correo = valor, errorCorreo = null, mensajeError = null) }
    }

    fun cambiarContrasena(valor: String) {
        _estado.update {
            it.copy(contrasena = valor, errorContrasena = null, errorRepetida = null, mensajeError = null)
        }
    }

    fun cambiarRepetida(valor: String) {
        _estado.update { it.copy(repetida = valor, errorRepetida = null, mensajeError = null) }
    }

    fun registrar() {
        val formulario = _estado.value
        if (formulario.cargando) {
            return
        }

        val errorNombre = validarNombre(formulario.nombre)
        val errorCorreo = validarCorreo(formulario.correo)
        val errorContrasena = validarContrasenaNueva(formulario.contrasena)
        val errorRepetida = validarRepeticion(formulario.contrasena, formulario.repetida)
        if (errorNombre != null || errorCorreo != null || errorContrasena != null || errorRepetida != null) {
            _estado.update {
                it.copy(
                    errorNombre = errorNombre,
                    errorCorreo = errorCorreo,
                    errorContrasena = errorContrasena,
                    errorRepetida = errorRepetida
                )
            }
            return
        }

        _estado.update { it.copy(cargando = true, mensajeError = null) }
        viewModelScope.launch {
            try {
                val usuario = repositorio.registrar(
                    formulario.nombre.trim(),
                    formulario.correo.trim(),
                    formulario.contrasena
                )
                _estado.update { it.copy(cargando = false, usuario = usuario) }
            } catch (e: AuthError) {
                _estado.update { it.copy(cargando = false, mensajeError = e.mensaje) }
            }
        }
    }
}
