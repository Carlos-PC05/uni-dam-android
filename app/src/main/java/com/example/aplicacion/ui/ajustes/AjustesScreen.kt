package com.example.aplicacion.ui.ajustes

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.aplicacion.R
import com.example.aplicacion.data.local.RecordatorioNotificacion
import com.example.aplicacion.domain.acceso.Usuario

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AjustesScreen(
    usuario: Usuario,
    onCerrarSesion: () -> Unit,
    viewModel: AjustesViewModel = hiltViewModel()
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var confirmandoCierre by rememberSaveable { mutableStateOf(false) }
    var mostrandoHora by rememberSaveable { mutableStateOf(false) }
    var mostrarAvisoPermiso by rememberSaveable { mutableStateOf(false) }
    var notificacionesActivas by remember { mutableStateOf(notificacionesPermitidas(context)) }

    LaunchedEffect(usuario.uid) { viewModel.cargar(usuario.uid) }

    // Al volver de los ajustes del sistema, refresca si el usuario concedió el permiso.
    DisposableEffect(lifecycleOwner, context) {
        val observador = LifecycleEventObserver { _, evento ->
            if (evento == Lifecycle.Event.ON_RESUME) {
                notificacionesActivas = notificacionesPermitidas(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observador)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observador) }
    }

    val solicitarPermiso = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { concedido ->
        notificacionesActivas = notificacionesPermitidas(context)
        if (concedido) {
            viewModel.activar(usuario.uid)
        } else {
            mostrarAvisoPermiso = true
        }
    }

    fun cambiarRecordatorio(activo: Boolean) {
        if (!activo) {
            viewModel.desactivar(usuario.uid)
            return
        }
        when {
            notificacionesActivas -> viewModel.activar(usuario.uid)
            permisoRuntimePendiente(context) -> solicitarPermiso.launch(
                Manifest.permission.POST_NOTIFICATIONS
            )
            else -> mostrarAvisoPermiso = true
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .wrapContentWidth()
            .widthIn(max = 480.dp)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Perfil", style = MaterialTheme.typography.headlineMedium)

        // DATOS DEL PERFIL
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            )
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(painterResource(R.drawable.ic_perfil), null, Modifier.size(32.dp))
                Text(
                    usuario.nombre,
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center
                )
                Text(
                    usuario.correo,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
            }
        }

        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Preferencias", style = MaterialTheme.typography.titleMedium)

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                "Recordatorio diario",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                when {
                                    estado.cargando -> "Cargando…"
                                    estado.activo ->
                                        "Activo · cada día a las ${estado.hora.formatear()}"
                                    else -> "Desactivado"
                                },
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        Switch(
                            checked = estado.activo,
                            onCheckedChange = ::cambiarRecordatorio,
                            enabled = !estado.cargando,
                            modifier = Modifier.semantics {
                                contentDescription = if (estado.activo) {
                                    "Desactivar recordatorio diario"
                                } else {
                                    "Activar recordatorio diario"
                                }
                            }
                        )
                    }

                    OutlinedButton(
                        onClick = { mostrandoHora = true },
                        enabled = !estado.cargando,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Hora del recordatorio: ${estado.hora.formatear()}")
                    }

                    estado.error?.let { mensaje ->
                        Text(
                            mensaje,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Text(
                        "La hora es aproximada: Android puede retrasar el aviso si el dispositivo está en reposo o ahorrando batería. La configuración se guarda solo en este dispositivo y se cancela al cerrar sesión.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (estado.activo && !notificacionesActivas) {
                        Text(
                            "Las notificaciones están desactivadas, así que el recordatorio no puede mostrarse.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        OutlinedButton(
                            onClick = { abrirAjustesNotificaciones(context) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Abrir ajustes de notificaciones")
                        }
                    }
                }
            }

            HorizontalDivider()
            Text("Sesión", style = MaterialTheme.typography.titleMedium)
        }

        // CERRAR SESIÓN
        OutlinedButton(
            onClick = { confirmandoCierre = true },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Cerrar sesión")
        }
    }

    if (mostrandoHora) {
        val selectorHora = rememberTimePickerState(
            initialHour = estado.hora.hora,
            initialMinute = estado.hora.minuto,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { mostrandoHora = false },
            title = { Text("Hora del recordatorio") },
            text = {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    contentAlignment = Alignment.Center
                ) {
                    TimePicker(state = selectorHora)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.cambiarHora(
                            usuario.uid,
                            selectorHora.hour,
                            selectorHora.minute
                        )
                        mostrandoHora = false
                    }
                ) {
                    Text("Guardar")
                }
            },
            dismissButton = {
                TextButton(onClick = { mostrandoHora = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (mostrarAvisoPermiso) {
        AlertDialog(
            onDismissRequest = { mostrarAvisoPermiso = false },
            title = { Text("Notificaciones desactivadas") },
            text = {
                Text(
                    "El recordatorio necesita permiso para mostrar avisos. Puedes seguir usando la aplicación sin concederlo; si cambias de opinión, activa las notificaciones desde los ajustes del sistema."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        mostrarAvisoPermiso = false
                        abrirAjustesNotificaciones(context)
                    }
                ) {
                    Text("Abrir ajustes")
                }
            },
            dismissButton = {
                TextButton(onClick = { mostrarAvisoPermiso = false }) {
                    Text("Entendido")
                }
            }
        )
    }

    if (confirmandoCierre) {
        AlertDialog(
            onDismissRequest = { confirmandoCierre = false },
            title = { Text("¿Cerrar sesión?") },
            text = {
                Text(
                    "Para volver a entrar tendrás que escribir tu correo y contraseña. También se cancelará el recordatorio diario de esta cuenta en este dispositivo."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmandoCierre = false
                        onCerrarSesion()
                    }
                ) {
                    Text("Cerrar sesión")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmandoCierre = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

/** Permiso de notificaciones y ajustes generales de la app. */
private fun notificacionesPermitidas(context: Context): Boolean {
    if (permisoRuntimePendiente(context)) return false
    return RecordatorioNotificacion.puedeMostrar(context)
}

/** En Android 13+ el permiso se puede pedir en tiempo de ejecución. */
private fun permisoRuntimePendiente(context: Context): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) != PackageManager.PERMISSION_GRANTED

private fun abrirAjustesNotificaciones(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}
