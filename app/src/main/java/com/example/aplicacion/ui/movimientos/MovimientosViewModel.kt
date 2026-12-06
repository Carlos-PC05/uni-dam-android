package com.example.aplicacion.ui.movimientos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aplicacion.data.repository.ErrorRemoto
import com.example.aplicacion.data.repository.MovimientoRepository
import com.example.aplicacion.data.repository.SaldoRepository
import com.example.aplicacion.domain.filtrarMovimientosDelMes
import com.example.aplicacion.domain.limitarMes
import com.example.aplicacion.model.Movimiento
import com.example.aplicacion.model.SaldoInicial
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface MovimientosUiState {
    data object Cargando : MovimientosUiState
    data class ErrorCarga(val mensaje: String) : MovimientosUiState
    data object SinSaldoInicial : MovimientosUiState
    data class Cargado(
        val saldoInicial: SaldoInicial,
        val todosLosMovimientos: List<Movimiento>,
        val mesSeleccionado: YearMonth,
        val mesMinimo: YearMonth,
        val mesMaximo: YearMonth,
        val movimientosDelMes: List<Movimiento>
    ) : MovimientosUiState
}

@HiltViewModel
class MovimientosViewModel internal constructor(
    private val saldoRepository: SaldoRepository,
    private val movimientoRepository: MovimientoRepository,
    private val hoy: () -> LocalDate
) : ViewModel() {

    @Inject
    constructor(
        saldoRepository: SaldoRepository,
        movimientoRepository: MovimientoRepository
    ) : this(saldoRepository, movimientoRepository, { LocalDate.now() })

    private val _estado = MutableStateFlow<MovimientosUiState>(MovimientosUiState.Cargando)
    val estado: StateFlow<MovimientosUiState> = _estado.asStateFlow()

    private var uidActual: String? = null
    private var trabajoCarga: Job? = null
    private var mesPendiente: YearMonth? = null

    init {
        viewModelScope.launch {
            saldoRepository.cambios.collect { uid ->
                if (uid == uidActual) {
                    iniciarCarga(uid)
                }
            }
        }
        viewModelScope.launch {
            movimientoRepository.cambios.collect { uid ->
                if (uid == uidActual) {
                    if (_estado.value is MovimientosUiState.Cargado) {
                        recargarMovimientos(uid)
                    } else {
                        iniciarCarga(uid)
                    }
                }
            }
        }
    }

    /** Carga saldo y movimientos solo si aún no se ha iniciado para [uid]. */
    fun cargarSiHaceFalta(uid: String) {
        if (uid == uidActual) {
            return
        }
        mesPendiente = null
        iniciarCarga(uid)
    }

    /** Reintenta la carga tras un error o un cambio de usuario. */
    fun reintentar(uid: String) {
        if (uid == uidActual && _estado.value !is MovimientosUiState.ErrorCarga) {
            return
        }
        iniciarCarga(uid)
    }

    private fun iniciarCarga(uid: String) {
        trabajoCarga?.cancel()
        uidActual = uid
        _estado.value = MovimientosUiState.Cargando
        trabajoCarga = viewModelScope.launch {
            try {
                val saldo = saldoRepository.cargar(uid)
                if (uid != uidActual) return@launch
                if (saldo == null) {
                    _estado.value = MovimientosUiState.SinSaldoInicial
                    return@launch
                }
                val movimientos = movimientoRepository.listar(uid)
                if (uid != uidActual) return@launch
                val mesDeseado = mesPendiente ?: YearMonth.from(hoy())
                mesPendiente = null
                _estado.value = construirEstadoCargado(saldo, movimientos, mesDeseado)
            } catch (e: ErrorRemoto) {
                if (uid != uidActual) return@launch
                _estado.value = MovimientosUiState.ErrorCarga(e.mensaje)
            }
        }
    }

    private fun recargarMovimientos(uid: String) {
        trabajoCarga?.cancel()
        trabajoCarga = viewModelScope.launch {
            try {
                val movimientos = movimientoRepository.listar(uid)
                if (uid != uidActual) return@launch
                _estado.update { actual ->
                    if (actual is MovimientosUiState.Cargado) {
                        val mesDeseado = mesPendiente ?: actual.mesSeleccionado
                        mesPendiente = null
                        construirEstadoCargado(actual.saldoInicial, movimientos, mesDeseado)
                    } else {
                        actual
                    }
                }
            } catch (e: ErrorRemoto) {
                if (uid != uidActual) return@launch
                _estado.value = MovimientosUiState.ErrorCarga(e.mensaje)
            }
        }
    }

    private fun construirEstadoCargado(
        saldo: SaldoInicial,
        movimientos: List<Movimiento>,
        mesDeseado: YearMonth
    ): MovimientosUiState.Cargado {
        val mesMaximo = YearMonth.from(hoy())
        val mesMinimo = minOf(YearMonth.from(saldo.fecha), mesMaximo)
        val mes = limitarMes(mesDeseado, mesMinimo, mesMaximo)
        return MovimientosUiState.Cargado(
            saldoInicial = saldo,
            todosLosMovimientos = movimientos,
            mesSeleccionado = mes,
            mesMinimo = mesMinimo,
            mesMaximo = mesMaximo,
            movimientosDelMes = filtrarMovimientosDelMes(mes, movimientos)
        )
    }

    fun mesAnterior() {
        cambiarMes { it.minusMonths(1) }
    }

    fun mesSiguiente() {
        cambiarMes { it.plusMonths(1) }
    }

    /** Posiciona la lista en [mes] (acotado al rango permitido), incluso si la carga aún está en curso. */
    fun seleccionarMes(mes: YearMonth) {
        mesPendiente = mes
        _estado.update { actual ->
            if (actual !is MovimientosUiState.Cargado) return@update actual
            mesPendiente = null
            val acotado = limitarMes(mes, actual.mesMinimo, actual.mesMaximo)
            if (acotado == actual.mesSeleccionado) return@update actual
            actual.copy(
                mesSeleccionado = acotado,
                movimientosDelMes = filtrarMovimientosDelMes(acotado, actual.todosLosMovimientos)
            )
        }
    }

    private fun cambiarMes(transformar: (YearMonth) -> YearMonth) {
        _estado.update { actual ->
            if (actual !is MovimientosUiState.Cargado) return@update actual
            val nuevoMes = limitarMes(transformar(actual.mesSeleccionado), actual.mesMinimo, actual.mesMaximo)
            if (nuevoMes == actual.mesSeleccionado) return@update actual
            actual.copy(
                mesSeleccionado = nuevoMes,
                movimientosDelMes = filtrarMovimientosDelMes(nuevoMes, actual.todosLosMovimientos)
            )
        }
    }
}
