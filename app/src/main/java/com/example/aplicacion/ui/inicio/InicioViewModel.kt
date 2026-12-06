package com.example.aplicacion.ui.inicio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aplicacion.data.repository.ErrorRemoto
import com.example.aplicacion.data.repository.MovimientoRepository
import com.example.aplicacion.data.repository.SaldoRepository
import com.example.aplicacion.domain.calcularEfectivo
import com.example.aplicacion.domain.calcularResumenMensual
import com.example.aplicacion.domain.limitarMes
import com.example.aplicacion.domain.parsearCentimos
import com.example.aplicacion.domain.validarImporte
import com.example.aplicacion.model.Movimiento
import com.example.aplicacion.model.ResumenMensual
import com.example.aplicacion.model.SaldoInicial
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import kotlin.math.abs
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface InicioUiState {
    data object Cargando : InicioUiState
    data class ErrorCarga(val mensaje: String) : InicioUiState
    data class Formulario(
        val importe: String = "",
        val negativo: Boolean = false,
        val errorImporte: String? = null,
        val guardando: Boolean = false,
        val errorGuardado: String? = null
    ) : InicioUiState

    data class Cargado(
        val saldo: SaldoInicial,
        val movimientos: List<Movimiento>,
        val mesSeleccionado: YearMonth,
        val mesMinimo: YearMonth,
        val mesMaximo: YearMonth,
        val efectivoCentimos: Long,
        val resumenMensual: ResumenMensual
    ) : InicioUiState
}

@HiltViewModel
class InicioViewModel internal constructor(
    private val saldoRepository: SaldoRepository,
    private val movimientoRepository: MovimientoRepository,
    private val hoy: () -> LocalDate
) : ViewModel() {

    @Inject
    constructor(
        saldoRepository: SaldoRepository,
        movimientoRepository: MovimientoRepository
    ) : this(saldoRepository, movimientoRepository, { LocalDate.now() })

    private val _estado = MutableStateFlow<InicioUiState>(InicioUiState.Cargando)
    val estado: StateFlow<InicioUiState> = _estado.asStateFlow()

    private var uidActual: String? = null
    private var trabajoCarga: Job? = null
    private var trabajoGuardado: Job? = null

    init {
        viewModelScope.launch {
            movimientoRepository.cambios.collect { uid ->
                if (uid == uidActual && _estado.value is InicioUiState.Cargado) {
                    recargarMovimientos(uid)
                }
            }
        }
    }

    /** Carga el saldo y los movimientos solo si aún no se han iniciado para [uid]. */
    fun cargarSiHaceFalta(uid: String) {
        if (uid == uidActual) {
            return
        }
        iniciarCarga(uid)
    }

    /** Reintenta la consulta inicial únicamente tras un fallo de carga o un cambio de usuario. */
    fun reintentar(uid: String) {
        if (uid == uidActual && _estado.value !is InicioUiState.ErrorCarga) {
            return
        }
        iniciarCarga(uid)
    }

    private fun iniciarCarga(uid: String) {
        trabajoCarga?.cancel()
        trabajoGuardado?.cancel()
        uidActual = uid
        _estado.value = InicioUiState.Cargando
        trabajoCarga = viewModelScope.launch {
            try {
                val saldo = saldoRepository.cargar(uid)
                if (uid != uidActual) return@launch
                if (saldo == null) {
                    _estado.value = InicioUiState.Formulario()
                    return@launch
                }
                val movimientos = movimientoRepository.listar(uid)
                if (uid != uidActual) return@launch
                _estado.value = construirEstadoCargado(saldo, movimientos, YearMonth.from(hoy()))
            } catch (e: ErrorRemoto) {
                if (uid != uidActual) return@launch
                _estado.value = InicioUiState.ErrorCarga(e.mensaje)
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
                    if (actual is InicioUiState.Cargado) {
                        construirEstadoCargado(actual.saldo, movimientos, actual.mesSeleccionado)
                    } else {
                        actual
                    }
                }
            } catch (e: ErrorRemoto) {
                if (uid != uidActual) return@launch
                _estado.value = InicioUiState.ErrorCarga(e.mensaje)
            }
        }
    }

    private fun construirEstadoCargado(
        saldo: SaldoInicial,
        movimientos: List<Movimiento>,
        mesDeseado: YearMonth
    ): InicioUiState.Cargado {
        val mesMaximo = YearMonth.from(hoy())
        val mesMinimo = minOf(YearMonth.from(saldo.fecha), mesMaximo)
        val mes = limitarMes(mesDeseado, mesMinimo, mesMaximo)
        return InicioUiState.Cargado(
            saldo = saldo,
            movimientos = movimientos,
            mesSeleccionado = mes,
            mesMinimo = mesMinimo,
            mesMaximo = mesMaximo,
            efectivoCentimos = calcularEfectivo(saldo, movimientos),
            resumenMensual = calcularResumenMensual(mes, movimientos)
        )
    }

    fun mesAnterior() {
        cambiarMes { it.minusMonths(1) }
    }

    fun mesSiguiente() {
        cambiarMes { it.plusMonths(1) }
    }

    private fun cambiarMes(transformar: (YearMonth) -> YearMonth) {
        _estado.update { actual ->
            if (actual !is InicioUiState.Cargado) return@update actual
            val nuevoMes = limitarMes(transformar(actual.mesSeleccionado), actual.mesMinimo, actual.mesMaximo)
            if (nuevoMes == actual.mesSeleccionado) return@update actual
            actual.copy(
                mesSeleccionado = nuevoMes,
                resumenMensual = calcularResumenMensual(nuevoMes, actual.movimientos)
            )
        }
    }

    fun cambiarImporte(valor: String) {
        _estado.update { actual ->
            if (actual !is InicioUiState.Formulario || actual.guardando) {
                return@update actual
            }
            val tieneSignoNegativo = valor.startsWith("-") && !valor.startsWith("--")
            val importeNormalizado = if (tieneSignoNegativo) valor.removePrefix("-") else valor
            actual.copy(
                importe = importeNormalizado,
                negativo = if (tieneSignoNegativo) true else actual.negativo,
                errorImporte = null,
                errorGuardado = null
            )
        }
    }

    fun cambiarSigno(negativo: Boolean) {
        _estado.update { actual ->
            if (actual !is InicioUiState.Formulario || actual.guardando) {
                return@update actual
            }
            actual.copy(negativo = negativo, errorImporte = null, errorGuardado = null)
        }
    }

    fun guardar(uid: String) {
        val formulario = _estado.value as? InicioUiState.Formulario ?: return
        if (formulario.guardando || uid != uidActual) {
            return
        }

        val errorImporte = validarImporte(formulario.importe)
        val centimos = parsearCentimos(formulario.importe)
        if (errorImporte != null || centimos == null) {
            _estado.value = formulario.copy(errorImporte = errorImporte)
            return
        }

        val centimosConSigno = when {
            centimos == 0L -> 0L
            formulario.negativo -> -abs(centimos)
            else -> abs(centimos)
        }

        _estado.value = formulario.copy(guardando = true, errorGuardado = null)
        trabajoGuardado = viewModelScope.launch {
            try {
                val confirmado = saldoRepository.crear(uid, SaldoInicial(centimosConSigno, hoy()))
                if (uid != uidActual) return@launch
                _estado.value = try {
                    val movimientos = movimientoRepository.listar(uid)
                    if (uid != uidActual) return@launch
                    construirEstadoCargado(confirmado, movimientos, YearMonth.from(hoy()))
                } catch (e: ErrorRemoto) {
                    if (uid != uidActual) return@launch
                    InicioUiState.ErrorCarga(e.mensaje)
                }
            } catch (e: ErrorRemoto) {
                if (uid != uidActual) return@launch
                _estado.update { actual ->
                    if (actual is InicioUiState.Formulario) {
                        actual.copy(guardando = false, errorGuardado = e.mensaje)
                    } else {
                        actual
                    }
                }
            }
        }
    }
}
