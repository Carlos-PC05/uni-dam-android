package com.example.aplicacion.ui.auth

import com.example.aplicacion.data.repository.AuthError
import com.example.aplicacion.data.repository.AuthRepository
import com.example.aplicacion.domain.acceso.Usuario
import kotlinx.coroutines.CompletableDeferred

// Repositorio en memoria para probar los ViewModel sin Firebase
class FakeAuthRepository : AuthRepository {

    var usuarioConectado: Usuario? = null
    var error: AuthError? = null

    // Si no es null, la respuesta espera hasta que se complete
    var esperaServidor: CompletableDeferred<Unit>? = null

    var llamadasLogin = 0
    var llamadasRegistro = 0
    var llamadasRecuperacion = 0
    var sesionCerrada = false
    var ultimoCorreo = ""
    var ultimoNombre = ""

    override suspend fun usuarioActual(): Usuario? {
        responder()
        return usuarioConectado
    }

    override suspend fun iniciarSesion(correo: String, contrasena: String): Usuario {
        llamadasLogin++
        ultimoCorreo = correo
        responder()
        return Usuario("uid-1", "Ana López", correo)
    }

    override suspend fun registrar(nombre: String, correo: String, contrasena: String): Usuario {
        llamadasRegistro++
        ultimoNombre = nombre
        ultimoCorreo = correo
        responder()
        return Usuario("uid-1", nombre, correo)
    }

    override suspend fun recuperarContrasena(correo: String) {
        llamadasRecuperacion++
        ultimoCorreo = correo
        responder()
    }

    override fun cerrarSesion() {
        sesionCerrada = true
    }

    private suspend fun responder() {
        val espera = esperaServidor
        if (espera != null) {
            espera.await()
        }
        val fallo = error
        if (fallo != null) {
            throw fallo
        }
    }
}
