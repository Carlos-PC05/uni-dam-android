package com.example.aplicacion.ui.estadisticas

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aplicacion.data.repository.ErrorRemoto
import com.example.aplicacion.data.repository.MovimientosRepository
import com.example.aplicacion.domain.efectivo.Movimiento
import com.example.aplicacion.domain.efectivo.ResumenEstadisticas
import com.example.aplicacion.domain.efectivo.calcularEstadisticas
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface EstadisticasUiState {
    data object Cargando : EstadisticasUiState
    data class Error(val mensaje: String) : EstadisticasUiState
    data class Cargada(val resumen: ResumenEstadisticas) : EstadisticasUiState
}

@HiltViewModel
class EstadisticasViewModel internal constructor(
    private val repositorio: MovimientosRepository,
    private val hoy: () -> LocalDate
) : ViewModel() {
    @Inject
    constructor(repositorio: MovimientosRepository) : this(repositorio, LocalDate::now)

    private val _estado = MutableStateFlow<EstadisticasUiState>(EstadisticasUiState.Cargando)
    val estado = _estado.asStateFlow()

    private var uidActual: String? = null
    private var movimientosCargados: List<Movimiento>? = null
    private var mesSeleccionado = YearMonth.from(hoy())
    private var trabajoCarga: Job? = null

    /** Recarga los movimientos del usuario; el mes elegido se conserva al reintentar. */
    fun cargar(uid: String) {
        if (uid != uidActual) {
            uidActual = uid
            movimientosCargados = null
            mesSeleccionado = YearMonth.from(hoy())
        }
        trabajoCarga?.cancel()
        _estado.value = EstadisticasUiState.Cargando
        trabajoCarga = viewModelScope.launch {
            try {
                val movimientos = repositorio.cargar(uid)
                movimientosCargados = movimientos
                _estado.value = EstadisticasUiState.Cargada(
                    calcularEstadisticas(movimientos, mesSeleccionado, hoy())
                )
            } catch (e: ErrorRemoto) {
                _estado.value = EstadisticasUiState.Error(e.mensaje)
            }
        }
    }

    fun reintentar(uid: String) = cargar(uid)

    /** Recalcula el mes elegido sin volver a consultar el servidor. */
    fun cambiarMes(mes: YearMonth) {
        mesSeleccionado = mes
        if (_estado.value !is EstadisticasUiState.Cargada) return
        val movimientos = movimientosCargados ?: return
        _estado.value = EstadisticasUiState.Cargada(
            calcularEstadisticas(movimientos, mes, hoy())
        )
    }
}
