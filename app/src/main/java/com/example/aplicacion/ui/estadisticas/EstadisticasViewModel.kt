package com.example.aplicacion.ui.estadisticas

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aplicacion.data.repository.ErrorRemoto
import com.example.aplicacion.data.repository.MovimientosRepository
import com.example.aplicacion.domain.efectivo.Movimiento
import com.example.aplicacion.domain.efectivo.ResumenEstadisticas
import com.example.aplicacion.domain.efectivo.calcularEstadisticas
import com.example.aplicacion.domain.inversiones.InversionesRepository
import com.example.aplicacion.domain.inversiones.MesValorInversiones
import com.example.aplicacion.domain.inversiones.calcularEvolucionInversiones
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
    data class Cargada(
        val resumen: ResumenEstadisticas,
        val evolucionInversiones: List<MesValorInversiones>
    ) : EstadisticasUiState
}

@HiltViewModel
class EstadisticasViewModel internal constructor(
    private val repositorio: MovimientosRepository,
    private val inversionesRepositorio: InversionesRepository,
    private val hoy: () -> LocalDate
) : ViewModel() {
    @Inject
    constructor(
        repositorio: MovimientosRepository,
        inversionesRepositorio: InversionesRepository
    ) : this(repositorio, inversionesRepositorio, LocalDate::now)

    private val _estado = MutableStateFlow<EstadisticasUiState>(EstadisticasUiState.Cargando)
    val estado = _estado.asStateFlow()

    private var uidActual: String? = null
    private var movimientosCargados: List<Movimiento>? = null
    private var evolucionInversiones: List<MesValorInversiones> = emptyList()
    private var mesSeleccionado = YearMonth.from(hoy())
    private var trabajoCarga: Job? = null

    /**
     * Recarga movimientos e inversiones del usuario. El mes elegido se conserva
     * al reintentar y la evolución de inversiones no depende de ese mes.
     */
    fun cargar(uid: String) {
        if (uid != uidActual) {
            uidActual = uid
            movimientosCargados = null
            evolucionInversiones = emptyList()
            mesSeleccionado = YearMonth.from(hoy())
        }
        trabajoCarga?.cancel()
        _estado.value = EstadisticasUiState.Cargando
        trabajoCarga = viewModelScope.launch {
            try {
                val movimientos = repositorio.cargar(uid)
                val inversiones = inversionesRepositorio.cargar(uid)
                movimientosCargados = movimientos
                evolucionInversiones = calcularEvolucionInversiones(inversiones, hoy())
                _estado.value = EstadisticasUiState.Cargada(
                    resumen = calcularEstadisticas(movimientos, mesSeleccionado, hoy()),
                    evolucionInversiones = evolucionInversiones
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
            resumen = calcularEstadisticas(movimientos, mes, hoy()),
            evolucionInversiones = evolucionInversiones
        )
    }
}
