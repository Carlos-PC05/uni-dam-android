package com.example.aplicacion.ui.movimientos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.aplicacion.R
import com.example.aplicacion.domain.LONGITUD_MAXIMA_NOTA
import com.example.aplicacion.model.CategoriaMovimiento
import com.example.aplicacion.model.Usuario
import com.example.aplicacion.ui.componentes.BotonPrincipal
import com.example.aplicacion.ui.componentes.CampoTexto
import com.example.aplicacion.ui.componentes.MensajeError
import com.example.aplicacion.ui.componentes.SelectorFecha
import com.example.aplicacion.ui.componentes.formatearFecha
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun NuevoMovimientoScreen(
    usuario: Usuario,
    onVolver: () -> Unit,
    onGuardado: (YearMonth) -> Unit,
    viewModel: NuevoMovimientoViewModel = hiltViewModel()
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()

    LaunchedEffect(usuario.uid) {
        viewModel.cargarSiHaceFalta(usuario.uid)
    }

    LaunchedEffect(viewModel) {
        viewModel.guardado.collect { mes ->
            onGuardado(mes)
        }
    }

    NuevoMovimientoContenido(
        estado = estado,
        onVolver = onVolver,
        onReintentar = { viewModel.reintentar(usuario.uid) },
        onCambiarImporte = viewModel::cambiarImporte,
        onCambiarFecha = viewModel::cambiarFecha,
        onSeleccionarCategoria = viewModel::seleccionarCategoria,
        onCambiarNota = viewModel::cambiarNota,
        onGuardar = { viewModel.guardar(usuario.uid) }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NuevoMovimientoContenido(
    estado: NuevoMovimientoUiState,
    onVolver: () -> Unit,
    onReintentar: () -> Unit,
    onCambiarImporte: (String) -> Unit,
    onCambiarFecha: (LocalDate) -> Unit,
    onSeleccionarCategoria: (CategoriaMovimiento) -> Unit,
    onCambiarNota: (String) -> Unit,
    onGuardar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val guardando = (estado as? NuevoMovimientoUiState.Formulario)?.guardando == true

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Nuevo movimiento") },
                navigationIcon = {
                    IconButton(onClick = onVolver, enabled = !guardando) {
                        Icon(
                            painter = painterResource(R.drawable.ic_volver),
                            contentDescription = "Volver"
                        )
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                when (estado) {
                    is NuevoMovimientoUiState.Cargando -> Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator()
                        Text("Preparando el formulario…")
                    }

                    is NuevoMovimientoUiState.ErrorCarga -> {
                        MensajeError(estado.mensaje)
                        Button(onClick = onReintentar) {
                            Text("Reintentar")
                        }
                    }

                    is NuevoMovimientoUiState.SinSaldoInicial -> {
                        Text("Configura primero tu saldo inicial en Inicio antes de registrar movimientos.")
                        Button(onClick = onVolver) {
                            Text("Volver")
                        }
                    }

                    is NuevoMovimientoUiState.Formulario -> FormularioMovimiento(
                        estado = estado,
                        onCambiarImporte = onCambiarImporte,
                        onCambiarFecha = onCambiarFecha,
                        onSeleccionarCategoria = onSeleccionarCategoria,
                        onCambiarNota = onCambiarNota,
                        onGuardar = onGuardar
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FormularioMovimiento(
    estado: NuevoMovimientoUiState.Formulario,
    onCambiarImporte: (String) -> Unit,
    onCambiarFecha: (LocalDate) -> Unit,
    onSeleccionarCategoria: (CategoriaMovimiento) -> Unit,
    onCambiarNota: (String) -> Unit,
    onGuardar: () -> Unit
) {
    var eligiendoFecha by rememberSaveable { mutableStateOf(false) }

    CampoTexto(
        valor = estado.importe,
        onCambio = onCambiarImporte,
        etiqueta = "Importe (€)",
        error = estado.errorImporte,
        habilitado = !estado.guardando,
        tipoTeclado = KeyboardType.Decimal,
        ayuda = "Importe positivo con hasta dos decimales. La categoría decide si suma o resta."
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Categoría", style = MaterialTheme.typography.titleSmall)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            for (categoria in CategoriaMovimiento.entries) {
                FilterChip(
                    selected = estado.categoria == categoria,
                    onClick = { onSeleccionarCategoria(categoria) },
                    enabled = !estado.guardando,
                    label = { Text(categoria.etiqueta) }
                )
            }
        }
        val errorCategoria = estado.errorCategoria
        if (errorCategoria != null) {
            MensajeError(errorCategoria)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Fecha", style = MaterialTheme.typography.titleSmall)
        OutlinedButton(
            onClick = { eligiendoFecha = true },
            enabled = !estado.guardando,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(formatearFecha(estado.fecha))
        }
        Text(
            text = "Entre el ${formatearFecha(estado.fechaMinima)} y el ${formatearFecha(estado.fechaMaxima)}.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        val errorFecha = estado.errorFecha
        if (errorFecha != null) {
            MensajeError(errorFecha)
        }
    }

    OutlinedTextField(
        value = estado.nota,
        onValueChange = onCambiarNota,
        label = { Text("Nota (opcional)") },
        isError = estado.errorNota != null,
        supportingText = {
            val errorNota = estado.errorNota
            if (errorNota != null) {
                Text(errorNota)
            } else {
                Text("${estado.nota.trim().length}/$LONGITUD_MAXIMA_NOTA caracteres")
            }
        },
        enabled = !estado.guardando,
        maxLines = 3,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        modifier = Modifier.fillMaxWidth()
    )

    val errorGuardado = estado.errorGuardado
    if (errorGuardado != null) {
        MensajeError(errorGuardado)
    }

    BotonPrincipal(
        texto = "Guardar movimiento",
        cargando = estado.guardando,
        onClick = onGuardar
    )

    if (eligiendoFecha) {
        SelectorFecha(
            fecha = estado.fecha,
            fechaMinima = estado.fechaMinima,
            fechaMaxima = estado.fechaMaxima,
            onElegir = onCambiarFecha,
            onCerrar = { eligiendoFecha = false }
        )
    }
}
