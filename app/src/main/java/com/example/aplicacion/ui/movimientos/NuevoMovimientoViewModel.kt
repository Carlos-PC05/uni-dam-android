package com.example.aplicacion.ui.movimientos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aplicacion.data.repository.ErrorRemoto
import com.example.aplicacion.data.repository.MovimientoRepository
import com.example.aplicacion.data.repository.SaldoRepository
import com.example.aplicacion.domain.parsearCentimos
import com.example.aplicacion.domain.validarCategoria
import com.example.aplicacion.domain.validarFechaMovimiento
import com.example.aplicacion.domain.validarImportePositivo
import com.example.aplicacion.domain.validarNota
import com.example.aplicacion.model.CategoriaMovimiento
import com.example.aplicacion.model.Movimiento
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface NuevoMovimientoUiState {
    data object Cargando : NuevoMovimientoUiState
    data class ErrorCarga(val mensaje: String) : NuevoMovimientoUiState
    data object SinSaldoInicial : NuevoMovimientoUiState
    data class Formulario(
        val idMovimiento: String,
        val fechaMinima: LocalDate,
        val fechaMaxima: LocalDate,
        val importe: String = "",
        val fecha: LocalDate = fechaMaxima,
        val categoria: CategoriaMovimiento? = null,
        val nota: String = "",
        val errorImporte: String? = null,
        val errorFecha: String? = null,
        val errorCategoria: String? = null,
        val errorNota: String? = null,
        val guardando: Boolean = false,
        val errorGuardado: String? = null
    ) : NuevoMovimientoUiState
}

@HiltViewModel
class NuevoMovimientoViewModel internal constructor(
    private val saldoRepository: SaldoRepository,
    private val movimientoRepository: MovimientoRepository,
    private val hoy: () -> LocalDate,
    private val ahoraMillis: () -> Long,
    private val generarId: () -> String
) : ViewModel() {

    @Inject
    constructor(
        saldoRepository: SaldoRepository,
        movimientoRepository: MovimientoRepository
    ) : this(
        saldoRepository = saldoRepository,
        movimientoRepository = movimientoRepository,
        hoy = { LocalDate.now() },
        ahoraMillis = { System.currentTimeMillis() },
        generarId = { UUID.randomUUID().toString() }
    )

    private val _estado = MutableStateFlow<NuevoMovimientoUiState>(NuevoMovimientoUiState.Cargando)
    val estado: StateFlow<NuevoMovimientoUiState> = _estado.asStateFlow()

    private val _guardado = Channel<YearMonth>(Channel.BUFFERED)
    val guardado = _guardado.receiveAsFlow()

    private var uidActual: String? = null
    private var trabajoCarga: Job? = null
    private var trabajoGuardado: Job? = null

    /** Carga los límites de fecha a partir del saldo inicial solo si aún no se ha cargado para [uid]. */
    fun cargarSiHaceFalta(uid: String) {
        if (uid == uidActual) {
            return
        }
        iniciarCarga(uid)
    }

    /** Reintenta cargar la configuración inicial tras un fallo de red. */
    fun reintentar(uid: String) {
        if (uid == uidActual && _estado.value !is NuevoMovimientoUiState.ErrorCarga) {
            return
        }
        iniciarCarga(uid)
    }

    private fun iniciarCarga(uid: String) {
        trabajoCarga?.cancel()
        trabajoGuardado?.cancel()
        uidActual = uid
        _estado.value = NuevoMovimientoUiState.Cargando
        trabajoCarga = viewModelScope.launch {
            try {
                val saldo = saldoRepository.cargar(uid)
                if (uid != uidActual) return@launch
                if (saldo == null) {
                    _estado.value = NuevoMovimientoUiState.SinSaldoInicial
                    return@launch
                }
                val fechaActual = hoy()
                val fechaMinima = minOf(saldo.fecha, fechaActual)
                _estado.value = NuevoMovimientoUiState.Formulario(
                    idMovimiento = generarId(),
                    fechaMinima = fechaMinima,
                    fechaMaxima = fechaActual,
                    fecha = fechaActual
                )
            } catch (e: ErrorRemoto) {
                if (uid != uidActual) return@launch
                _estado.value = NuevoMovimientoUiState.ErrorCarga(e.mensaje)
            }
        }
    }

    fun cambiarImporte(valor: String) {
        actualizarFormulario { it.copy(importe = valor, errorImporte = null, errorGuardado = null) }
    }

    fun cambiarFecha(fecha: LocalDate) {
        actualizarFormulario { it.copy(fecha = fecha, errorFecha = null, errorGuardado = null) }
    }

    fun seleccionarCategoria(categoria: CategoriaMovimiento) {
        actualizarFormulario { it.copy(categoria = categoria, errorCategoria = null, errorGuardado = null) }
    }

    fun cambiarNota(nota: String) {
        actualizarFormulario { it.copy(nota = nota, errorNota = null, errorGuardado = null) }
    }

    private inline fun actualizarFormulario(
        transformar: (NuevoMovimientoUiState.Formulario) -> NuevoMovimientoUiState.Formulario
    ) {
        _estado.update { actual ->
            if (actual !is NuevoMovimientoUiState.Formulario || actual.guardando) {
                actual
            } else {
                transformar(actual)
            }
        }
    }

    fun guardar(uid: String) {
        val formulario = _estado.value as? NuevoMovimientoUiState.Formulario ?: return
        if (formulario.guardando || uid != uidActual) {
            return
        }

        val errorImporte = validarImportePositivo(formulario.importe)
        val errorFecha = validarFechaMovimiento(
            fecha = formulario.fecha,
            fechaSaldoInicial = formulario.fechaMinima,
            hoy = formulario.fechaMaxima
        )
        val errorCategoria = validarCategoria(formulario.categoria)
        val errorNota = validarNota(formulario.nota)

        val centimos = parsearCentimos(formulario.importe)
        val categoria = formulario.categoria
        if (errorImporte != null ||
            errorFecha != null ||
            errorCategoria != null ||
            errorNota != null ||
            centimos == null ||
            centimos <= 0L ||
            categoria == null
        ) {
            _estado.value = formulario.copy(
                errorImporte = errorImporte,
                errorFecha = errorFecha,
                errorCategoria = errorCategoria,
                errorNota = errorNota
            )
            return
        }

        val movimiento = Movimiento(
            id = formulario.idMovimiento,
            centimos = centimos,
            fecha = formulario.fecha,
            categoria = categoria,
            nota = formulario.nota.trim(),
            creadoEn = ahoraMillis()
        )

        _estado.value = formulario.copy(guardando = true, errorGuardado = null)
        trabajoGuardado = viewModelScope.launch {
            try {
                val confirmado = movimientoRepository.crear(uid, movimiento)
                if (uid != uidActual) return@launch
                _guardado.send(YearMonth.from(confirmado.fecha))
            } catch (e: ErrorRemoto) {
                if (uid != uidActual) return@launch
                _estado.update { actual ->
                    if (actual is NuevoMovimientoUiState.Formulario) {
                        actual.copy(guardando = false, errorGuardado = e.mensaje)
                    } else {
                        actual
                    }
                }
            }
        }
    }
}
