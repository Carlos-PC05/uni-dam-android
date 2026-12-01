package com.example.aplicacion.data.repository

import com.example.aplicacion.model.Usuario
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout

private const val CAMPO_NOMBRE = "nombreCompleto"
private const val TIEMPO_MAXIMO = 15_000L
private const val SIN_CONEXION = "No hay conexión. Comprueba la red y vuelve a intentarlo."
private const val ERROR_GENERICO = "Algo ha fallado. Vuelve a intentarlo."
private const val CREDENCIALES_INCORRECTAS = "Correo o contraseña incorrectos."
private const val REGISTRO_INCOMPLETO =
    "Tu registro no llegó a completarse. Vuelve a registrarte con el mismo correo y contraseña."

class FirebaseAuthRepository(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) : AuthRepository {

    override suspend fun usuarioActual(): Usuario? {
        val actual = auth.currentUser
        if (actual == null) {
            return null
        }
        val usuario = leerPerfil(actual.uid, correoDeLaCuenta(""))
        if (usuario == null) {
            auth.signOut()
        }
        return usuario
    }

    override suspend fun iniciarSesion(correo: String, contrasena: String): Usuario {
        val uid = entrar(correo, contrasena)
        val usuario = leerPerfil(uid, correoDeLaCuenta(correo))
        if (usuario == null) {
            auth.signOut()
            throw AuthError(REGISTRO_INCOMPLETO)
        }
        return usuario
    }

    override suspend fun registrar(nombre: String, correo: String, contrasena: String): Usuario {
        val uid = crearCuenta(correo, contrasena)
        val datos = mapOf(CAMPO_NOMBRE to nombre)
        try {
            remoto { perfil(uid).set(datos).await() }
        } catch (e: AuthError) {
            auth.signOut()
            throw e
        }
        return Usuario(uid, nombre, correoDeLaCuenta(correo))
    }

    private suspend fun entrar(correo: String, contrasena: String): String {
        return remoto {
            checkNotNull(auth.signInWithEmailAndPassword(correo, contrasena).await().user).uid
        }
    }

    private suspend fun crearCuenta(correo: String, contrasena: String): String {
        try {
            return remoto {
                checkNotNull(auth.createUserWithEmailAndPassword(correo, contrasena).await().user).uid
            }
        } catch (e: CorreoEnUsoError) {
            val uid = recuperarRegistroIncompleto(correo, contrasena)
            if (uid == null) {
                throw e
            }
            return uid
        }
    }

    // REGISTRO A MEDIAS
    private suspend fun recuperarRegistroIncompleto(correo: String, contrasena: String): String? {
        val uid = try {
            entrar(correo, contrasena)
        } catch (e: AuthError) {
            return null
        }
        if (leerPerfil(uid, correo) != null) {
            auth.signOut()
            return null
        }
        return uid
    }

    private suspend fun leerPerfil(uid: String, correo: String): Usuario? {
        val documento = remoto { perfil(uid).get(Source.SERVER).await() }
        if (!documento.exists()) {
            return null
        }
        val nombre = documento.getString(CAMPO_NOMBRE)
        if (nombre == null || nombre.isBlank()) {
            return null
        }
        return Usuario(uid, nombre, correo)
    }

    // CORREO DE AUTHENTICATION
    private fun correoDeLaCuenta(porDefecto: String): String {
        val correo = auth.currentUser?.email
        if (correo == null) {
            return porDefecto
        }
        return correo
    }

    private fun perfil(uid: String): DocumentReference {
        return firestore.collection("usuarios").document(uid)
    }

    // LLAMADAS A FIREBASE
    private suspend fun <T> remoto(accion: suspend () -> T): T {
        try {
            return withTimeout(TIEMPO_MAXIMO) { accion() }
        } catch (e: TimeoutCancellationException) {
            throw AuthError(SIN_CONEXION)
        } catch (e: CancellationException) {
            throw e
        } catch (e: AuthError) {
            throw e
        } catch (e: Exception) {
            throw traducir(e)
        }
    }

    // MENSAJES DE ERROR
    private fun traducir(e: Exception): AuthError {
        if (e is FirebaseAuthUserCollisionException) {
            return CorreoEnUsoError()
        }
        if (e is FirebaseNetworkException) {
            return AuthError(SIN_CONEXION)
        }
        if (e is FirebaseTooManyRequestsException) {
            return AuthError("Demasiados intentos. Espera un momento y vuelve a intentarlo.")
        }
        if (e is FirebaseAuthWeakPasswordException) {
            return AuthError("La contraseña es demasiado débil. Usa al menos 6 caracteres.")
        }
        if (e is FirebaseAuthInvalidCredentialsException) {
            if (e.errorCode == "ERROR_INVALID_EMAIL") {
                return AuthError("El correo no es válido.")
            }
            return AuthError(CREDENCIALES_INCORRECTAS)
        }
        if (e is FirebaseAuthInvalidUserException) {
            return AuthError(CREDENCIALES_INCORRECTAS)
        }
        if (e is FirebaseAuthException && e.errorCode.contains("PASSWORD")) {
            return AuthError("La contraseña no cumple los requisitos de seguridad.")
        }
        if (e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.UNAVAILABLE) {
            return AuthError(SIN_CONEXION)
        }
        return AuthError(ERROR_GENERICO)
    }
}
