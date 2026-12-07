package com.example.aplicacion.ui.auth

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.aplicacion.domain.acceso.Usuario
import com.example.aplicacion.ui.componentes.BotonPrincipal
import com.example.aplicacion.ui.componentes.CampoContrasena
import com.example.aplicacion.ui.componentes.CampoTexto
import com.example.aplicacion.ui.componentes.MensajeError
import com.example.aplicacion.ui.componentes.MensajeInformativo
import com.example.aplicacion.ui.componentes.PantallaAcceso

@Composable
fun LoginScreen(
    onEntrar: (Usuario) -> Unit,
    onIrARegistro: () -> Unit,
    viewModel: LoginViewModel = hiltViewModel()
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()

    var recuperando by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = recuperando) {
        if (!estado.cargando) {
            viewModel.cambiarCorreo(estado.correo)
            recuperando = false
        }
    }

    // ACCESO CONFIRMADO
    LaunchedEffect(estado.usuario) {
        val usuario = estado.usuario
        if (usuario != null) {
            onEntrar(usuario)
        }
    }

    PantallaAcceso(titulo = if (recuperando) "Recuperar contraseña" else "Iniciar sesión") {
        if (recuperando) {
            Text("Introduce el correo de tu cuenta para solicitar un enlace.")
        }
        CampoTexto(
            valor = estado.correo,
            onCambio = viewModel::cambiarCorreo,
            etiqueta = "Correo",
            error = estado.errorCorreo,
            habilitado = !estado.cargando,
            tipoTeclado = KeyboardType.Email
        )
        if (!recuperando) {
            CampoContrasena(
                valor = estado.contrasena,
                onCambio = viewModel::cambiarContrasena,
                etiqueta = "Contraseña",
                error = estado.errorContrasena,
                habilitado = !estado.cargando
            )
            TextButton(
                onClick = {
                    viewModel.cambiarCorreo(estado.correo)
                    recuperando = true
                },
                enabled = !estado.cargando,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("¿Has olvidado tu contraseña?")
            }
        }

        val mensaje = estado.mensajeError
        if (mensaje != null) {
            MensajeError(mensaje)
        }
        val aviso = estado.avisoRecuperacion
        if (recuperando && aviso != null) {
            MensajeInformativo(aviso)
        }

        if (recuperando) {
            BotonPrincipal("Enviar enlace", estado.cargando, viewModel::recuperarContrasena)
            TextButton(
                onClick = {
                    viewModel.cambiarCorreo(estado.correo)
                    recuperando = false
                },
                enabled = !estado.cargando,
                modifier = Modifier.fillMaxWidth()
            ) { Text("Iniciar sesión") }
        } else {
            BotonPrincipal("Iniciar sesión", estado.cargando, viewModel::entrar)
            TextButton(
                onClick = onIrARegistro,
                enabled = !estado.cargando,
                modifier = Modifier.fillMaxWidth()
            ) { Text("Crear cuenta") }
        }
    }
}
