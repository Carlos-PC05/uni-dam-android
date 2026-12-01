package com.example.aplicacion.data.repository

import com.example.aplicacion.model.Usuario

interface AuthRepository {

    // null si no hay sesión abierta
    suspend fun usuarioActual(): Usuario?

    suspend fun iniciarSesion(correo: String, contrasena: String): Usuario

    suspend fun registrar(nombre: String, correo: String, contrasena: String): Usuario
}

open class AuthError(val mensaje: String) : Exception(mensaje)

class CorreoEnUsoError : AuthError("Ya existe una cuenta con ese correo.")
