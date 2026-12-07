package com.example.aplicacion.ui.auth

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.aplicacion.domain.acceso.Usuario
import com.example.aplicacion.ui.componentes.BotonPrincipal
import com.example.aplicacion.ui.componentes.CampoContrasena
import com.example.aplicacion.ui.componentes.CampoTexto
import com.example.aplicacion.ui.componentes.MensajeError
import com.example.aplicacion.ui.componentes.PantallaAcceso

@Composable
fun RegistroScreen(
    onEntrar: (Usuario) -> Unit,
    onVolver: () -> Unit,
    viewModel: RegistroViewModel = hiltViewModel()
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()

    // REGISTRO CONFIRMADO
    LaunchedEffect(estado.usuario) {
        val usuario = estado.usuario
        if (usuario != null) {
            onEntrar(usuario)
        }
    }

    PantallaAcceso(titulo = "Crear cuenta") {
        CampoTexto(
            valor = estado.nombre,
            onCambio = viewModel::cambiarNombre,
            etiqueta = "Nombre completo",
            error = estado.errorNombre,
            habilitado = !estado.cargando
        )
        CampoTexto(
            valor = estado.correo,
            onCambio = viewModel::cambiarCorreo,
            etiqueta = "Correo",
            error = estado.errorCorreo,
            habilitado = !estado.cargando,
            tipoTeclado = KeyboardType.Email
        )
        CampoContrasena(
            valor = estado.contrasena,
            onCambio = viewModel::cambiarContrasena,
            etiqueta = "Contraseña",
            error = estado.errorContrasena,
            habilitado = !estado.cargando
        )
        CampoContrasena(
            valor = estado.repetida,
            onCambio = viewModel::cambiarRepetida,
            etiqueta = "Repite la contraseña",
            error = estado.errorRepetida,
            habilitado = !estado.cargando
        )

        val mensaje = estado.mensajeError
        if (mensaje != null) {
            MensajeError(mensaje)
        }

        BotonPrincipal(texto = "Registrarme", cargando = estado.cargando, onClick = viewModel::registrar)
        TextButton(
            onClick = onVolver,
            enabled = !estado.cargando,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Iniciar sesión")
        }
    }
}
