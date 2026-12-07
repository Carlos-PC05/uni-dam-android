package com.example.aplicacion.ui.inicio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aplicacion.data.repository.ErrorRemoto
import com.example.aplicacion.data.repository.SaldoRepository
import com.example.aplicacion.domain.efectivo.parsearCentimos
import com.example.aplicacion.domain.efectivo.validarImporte
import com.example.aplicacion.domain.efectivo.SaldoInicial
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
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
    data class Cargado(val saldo: SaldoInicial) : InicioUiState
}

@HiltViewModel
class InicioViewModel internal constructor(
    private val repositorio: SaldoRepository,
    private val hoy: () -> LocalDate
) : ViewModel() {

    @Inject
    constructor(repositorio: SaldoRepository) : this(repositorio, { LocalDate.now() })

    private val _estado = MutableStateFlow<InicioUiState>(InicioUiState.Cargando)
    val estado: StateFlow<InicioUiState> = _estado.asStateFlow()

    private var uidActual: String? = null
    private var trabajoCarga: Job? = null
    private var trabajoGuardado: Job? = null

    /** Carga el saldo solo si aún no se ha iniciado para [uid], evitando recargas al rotar o cambiar de pestaña. */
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
                val saldo = repositorio.cargar(uid)
                if (uid != uidActual) return@launch
                _estado.value = if (saldo == null) {
                    InicioUiState.Formulario()
                } else {
                    InicioUiState.Cargado(saldo)
                }
            } catch (e: ErrorRemoto) {
                if (uid != uidActual) return@launch
                _estado.value = InicioUiState.ErrorCarga(e.mensaje)
            }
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
                val confirmado = repositorio.crear(uid, SaldoInicial(centimosConSigno, hoy()))
                if (uid != uidActual) return@launch
                _estado.value = InicioUiState.Cargado(confirmado)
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
