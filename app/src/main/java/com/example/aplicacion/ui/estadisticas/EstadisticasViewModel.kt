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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Estado de una de las dos consultas independientes de la pantalla. */
sealed interface CargaEstadisticas<out T> {
    data object Cargando : CargaEstadisticas<Nothing>
    data class Error(val mensaje: String) : CargaEstadisticas<Nothing>
    data class Cargada<T>(val datos: T) : CargaEstadisticas<T>
}

data class EstadisticasUiState(
    val movimientos: CargaEstadisticas<ResumenEstadisticas> = CargaEstadisticas.Cargando,
    val inversiones: CargaEstadisticas<List<MesValorInversiones>> = CargaEstadisticas.Cargando
)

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

    private val _estado = MutableStateFlow(EstadisticasUiState())
    val estado = _estado.asStateFlow()

    private var uidActual: String? = null
    private var movimientosCargados: List<Movimiento>? = null
    private var mesSeleccionado = YearMonth.from(hoy())
    private var trabajoMovimientos: Job? = null
    private var trabajoInversiones: Job? = null

    /**
     * Carga movimientos e inversiones por separado. Si una consulta falla, la
     * otra sección sigue mostrando los datos que sí se hayan cargado.
     */
    fun cargar(uid: String) {
        if (uid != uidActual) {
            uidActual = uid
            movimientosCargados = null
            mesSeleccionado = YearMonth.from(hoy())
            _estado.value = EstadisticasUiState()
        }
        cargarMovimientos(uid)
        cargarInversiones(uid)
    }

    fun reintentarMovimientos(uid: String) = cargarMovimientos(uid)

    fun reintentarInversiones(uid: String) = cargarInversiones(uid)

    private fun cargarMovimientos(uid: String) {
        trabajoMovimientos?.cancel()
        _estado.update { it.copy(movimientos = CargaEstadisticas.Cargando) }
        trabajoMovimientos = viewModelScope.launch {
            try {
                val movimientos = repositorio.cargar(uid)
                movimientosCargados = movimientos
                _estado.update {
                    it.copy(
                        movimientos = CargaEstadisticas.Cargada(
                            calcularEstadisticas(movimientos, mesSeleccionado, hoy())
                        )
                    )
                }
            } catch (e: ErrorRemoto) {
                _estado.update { it.copy(movimientos = CargaEstadisticas.Error(e.mensaje)) }
            }
        }
    }

    private fun cargarInversiones(uid: String) {
        trabajoInversiones?.cancel()
        _estado.update { it.copy(inversiones = CargaEstadisticas.Cargando) }
        trabajoInversiones = viewModelScope.launch {
            try {
                val inversiones = inversionesRepositorio.cargar(uid)
                _estado.update {
                    it.copy(
                        inversiones = CargaEstadisticas.Cargada(
                            calcularEvolucionInversiones(inversiones, hoy())
                        )
                    )
                }
            } catch (e: ErrorRemoto) {
                _estado.update { it.copy(inversiones = CargaEstadisticas.Error(e.mensaje)) }
            }
        }
    }

    /** Recalcula el mes elegido sin volver a consultar el servidor. */
    fun cambiarMes(mes: YearMonth) {
        mesSeleccionado = mes
        val movimientos = movimientosCargados ?: return
        if (_estado.value.movimientos !is CargaEstadisticas.Cargada) return
        _estado.update {
            it.copy(
                movimientos = CargaEstadisticas.Cargada(
                    calcularEstadisticas(movimientos, mes, hoy())
                )
            )
        }
    }
}
