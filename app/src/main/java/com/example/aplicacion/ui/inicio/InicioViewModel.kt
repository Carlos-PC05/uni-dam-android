package com.example.aplicacion.ui.inicio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aplicacion.data.repository.ErrorRemoto
import com.example.aplicacion.data.repository.SaldoRepository
import com.example.aplicacion.domain.validarFechaInicial
import com.example.aplicacion.domain.validarImporte
import com.example.aplicacion.model.SaldoInicial
import com.example.aplicacion.model.parsearCentimos
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class InicioUiState(
    val cargando: Boolean = true,
    val errorCarga: String? = null,
    val saldo: SaldoInicial? = null,
    val importe: String = "",
    val fecha: LocalDate = LocalDate.now(),
    val errorImporte: String? = null,
    val errorFecha: String? = null,
    val guardando: Boolean = false,
    val errorGuardado: String? = null
)

@HiltViewModel
class InicioViewModel @Inject constructor(
    private val repositorio: SaldoRepository
) : ViewModel() {

    private val _estado = MutableStateFlow(InicioUiState())
    val estado: StateFlow<InicioUiState> = _estado.asStateFlow()

    private var consultando = false

    // FORMULARIO SOLO SI EL SERVIDOR CONFIRMA QUE NO HAY SALDO
    fun cargar(uid: String) {
        if (consultando || _estado.value.saldo != null) {
            return
        }
        consultando = true
        _estado.update { it.copy(cargando = true, errorCarga = null) }
        viewModelScope.launch {
            try {
                val saldo = repositorio.cargar(uid)
                _estado.update { it.copy(cargando = false, saldo = saldo) }
            } catch (e: ErrorRemoto) {
                _estado.update { it.copy(cargando = false, errorCarga = e.mensaje) }
            } finally {
                consultando = false
            }
        }
    }

    fun cambiarImporte(valor: String) {
        _estado.update { it.copy(importe = valor, errorImporte = null, errorGuardado = null) }
    }

    fun cambiarFecha(valor: LocalDate) {
        _estado.update { it.copy(fecha = valor, errorFecha = null, errorGuardado = null) }
    }

    fun guardar(uid: String) {
        val formulario = _estado.value
        if (formulario.guardando || formulario.cargando || formulario.saldo != null) {
            return
        }

        val errorImporte = validarImporte(formulario.importe)
        val errorFecha = validarFechaInicial(formulario.fecha, LocalDate.now())
        val centimos = parsearCentimos(formulario.importe)
        if (errorImporte != null || errorFecha != null || centimos == null) {
            _estado.update { it.copy(errorImporte = errorImporte, errorFecha = errorFecha) }
            return
        }

        _estado.update { it.copy(guardando = true, errorGuardado = null) }
        viewModelScope.launch {
            try {
                val confirmado = repositorio.crear(uid, SaldoInicial(centimos, formulario.fecha))
                _estado.update { it.copy(guardando = false, saldo = confirmado) }
            } catch (e: ErrorRemoto) {
                _estado.update { it.copy(guardando = false, errorGuardado = e.mensaje) }
            }
        }
    }
}
