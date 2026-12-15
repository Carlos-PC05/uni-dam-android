package com.example.aplicacion.ui.inicio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aplicacion.data.repository.DeudaRepository
import com.example.aplicacion.data.repository.EfectivoRepository
import com.example.aplicacion.data.repository.ErrorRemoto
import com.example.aplicacion.data.repository.SaldoRepository
import com.example.aplicacion.data.repository.TotalesEfectivo
import com.example.aplicacion.domain.efectivo.Movimiento
import com.example.aplicacion.domain.efectivo.SaldoInicial
import com.example.aplicacion.domain.efectivo.parsearCentimos
import com.example.aplicacion.domain.efectivo.textoImporte
import com.example.aplicacion.domain.efectivo.validarImporte
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import kotlin.math.abs
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class OperacionEfectivo { CORREGIR_SALDO, AJUSTAR_EFECTIVO, ACTUALIZAR_DEUDA }

// Formulario con importe y signo para corregir el saldo inicial, ajustar el efectivo o actualizar la deuda
data class FormularioEfectivo(
    val operacion: OperacionEfectivo,
    val importe: String = "",
    val negativo: Boolean = false,
    val errorImporte: String? = null,
    val guardando: Boolean = false,
    val errorGuardado: String? = null
)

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
        // Suma de ajustes en céntimos: cuenta en el efectivo, no en el flujo
        val ajustes: Long = 0,
        // Compras de inversiones descontadas, en céntimos: restan del efectivo, no del flujo
        val descuentos: Long = 0,
        // Deuda total manual en céntimos (>= 0): resta del patrimonio neto, no toca el efectivo
        val deudaCentimos: Long = 0,
        val cargandoDeuda: Boolean = false,
        val errorDeuda: String? = null,
        // true mientras se releen los totales tras una compra descontada (evita mostrar patrimonio inflado)
        val recargandoTotales: Boolean = false,
        // true si falló la relectura del efectivo tras una compra descontada: se avisa y se reintenta
        val totalesPendientes: Boolean = false,
        val formulario: FormularioEfectivo? = null,
        val confirmada: OperacionEfectivo? = null
    ) : InicioUiState
}

@HiltViewModel
class InicioViewModel internal constructor(
    private val repositorio: SaldoRepository,
    private val efectivo: EfectivoRepository,
    private val deuda: DeudaRepository,
    private val hoy: () -> LocalDate
) : ViewModel() {

    @Inject
    constructor(
        repositorio: SaldoRepository,
        efectivo: EfectivoRepository,
        deuda: DeudaRepository
    ) : this(repositorio, efectivo, deuda, { LocalDate.now() })

    private val _estado = MutableStateFlow<InicioUiState>(InicioUiState.Cargando)
    val estado: StateFlow<InicioUiState> = _estado.asStateFlow()

    private var uidActual: String? = null
    private var trabajoCarga: Job? = null
    private var trabajoGuardado: Job? = null
    private var trabajoTotales: Job? = null
    private var trabajoDeuda: Job? = null

    // Se conserva entre reintentos del mismo ajuste para no aplicarlo dos veces
    private var idAjuste = UUID.randomUUID().toString()

    /** Carga el saldo solo si aún no se ha iniciado para [uid], evitando recargas al rotar o cambiar de pestaña. */
    fun cargarSiHaceFalta(uid: String) {
        if (uid == uidActual) {
            val cargado = _estado.value as? InicioUiState.Cargado
            // Al volver a Inicio se reintenta la lectura que quedó pendiente tras una compra
            if (cargado?.totalesPendientes == true) recargarTotales(uid)
            if (cargado?.errorDeuda != null) reintentarDeuda(uid)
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

    /** Reintenta únicamente la consulta de la deuda total sin bloquear ni recargar el efectivo. */
    fun reintentarDeuda(uid: String) {
        if (uid != uidActual || _estado.value !is InicioUiState.Cargado) return
        trabajoDeuda?.cancel()
        _estado.update {
            (it as? InicioUiState.Cargado)?.copy(cargandoDeuda = true, errorDeuda = null) ?: it
        }
        trabajoDeuda = viewModelScope.launch {
            try {
                val deudaGuardada = deuda.cargar(uid)
                if (uid != uidActual) return@launch
                _estado.update {
                    (it as? InicioUiState.Cargado)?.copy(
                        deudaCentimos = deudaGuardada,
                        cargandoDeuda = false,
                        errorDeuda = null
                    ) ?: it
                }
            } catch (e: ErrorRemoto) {
                if (uid != uidActual) return@launch
                _estado.update {
                    (it as? InicioUiState.Cargado)?.copy(
                        cargandoDeuda = false,
                        errorDeuda = e.mensaje
                    ) ?: it
                }
            }
        }
    }

    private fun iniciarCarga(uid: String) {
        trabajoCarga?.cancel()
        trabajoGuardado?.cancel()
        trabajoTotales?.cancel()
        trabajoDeuda?.cancel()
        uidActual = uid
        _estado.value = InicioUiState.Cargando
        trabajoCarga = viewModelScope.launch {
            try {
                val saldo = repositorio.cargar(uid)
                val totales = if (saldo == null) TotalesEfectivo() else efectivo.cargarTotales(uid)
                if (uid != uidActual) return@launch
                if (saldo == null) {
                    _estado.value = InicioUiState.Formulario()
                } else {
                    _estado.value = InicioUiState.Cargado(
                        saldo = saldo,
                        ajustes = totales.ajustes,
                        descuentos = totales.descuentos,
                        cargandoDeuda = true
                    )
                    reintentarDeuda(uid)
                }
            } catch (e: ErrorRemoto) {
                if (uid != uidActual) return@launch
                _estado.value = InicioUiState.ErrorCarga(e.mensaje)
            }
        }
    }

    /**
     * Vuelve a leer ajustes y descuentos del servidor tras una compra descontada en Inversiones.
     * No pasa por Cargando. Mientras dura la consulta (o si falla), Inicio marca el patrimonio
     * como pendiente de actualizar para no mostrar el efectivo antiguo junto a la inversión nueva.
     */
    fun recargarTotales(uid: String) {
        if (uid != uidActual || _estado.value !is InicioUiState.Cargado) return
        trabajoTotales?.cancel()
        _estado.update {
            (it as? InicioUiState.Cargado)?.copy(recargandoTotales = true) ?: it
        }
        trabajoTotales = viewModelScope.launch {
            try {
                val totales = efectivo.cargarTotales(uid)
                if (uid != uidActual) return@launch
                _estado.update {
                    (it as? InicioUiState.Cargado)?.copy(
                        ajustes = totales.ajustes,
                        descuentos = totales.descuentos,
                        recargandoTotales = false,
                        totalesPendientes = false
                    ) ?: it
                }
            } catch (e: ErrorRemoto) {
                if (uid != uidActual) return@launch
                _estado.update {
                    (it as? InicioUiState.Cargado)?.copy(
                        recargandoTotales = false,
                        totalesPendientes = true
                    ) ?: it
                }
            }
        }
    }

    fun cambiarImporte(valor: String) {
        val tieneSignoNegativo = valor.startsWith("-") && !valor.startsWith("--")
        val importe = if (tieneSignoNegativo) valor.removePrefix("-") else valor
        _estado.update { actual ->
            when {
                actual is InicioUiState.Formulario && !actual.guardando -> actual.copy(
                    importe = importe,
                    negativo = tieneSignoNegativo || actual.negativo,
                    errorImporte = null,
                    errorGuardado = null
                )
                actual is InicioUiState.Cargado -> actual.conFormulario {
                    if (operacion == OperacionEfectivo.ACTUALIZAR_DEUDA) {
                        copy(
                            importe = valor,
                            negativo = false,
                            errorImporte = null,
                            errorGuardado = null
                        )
                    } else {
                        copy(
                            importe = importe,
                            negativo = tieneSignoNegativo || negativo,
                            errorImporte = null,
                            errorGuardado = null
                        )
                    }
                }
                else -> actual
            }
        }
    }

    fun cambiarSigno(negativo: Boolean) {
        _estado.update { actual ->
            when {
                actual is InicioUiState.Formulario && !actual.guardando ->
                    actual.copy(negativo = negativo, errorImporte = null, errorGuardado = null)
                actual is InicioUiState.Cargado -> actual.conFormulario {
                    if (operacion == OperacionEfectivo.ACTUALIZAR_DEUDA) {
                        this
                    } else {
                        copy(negativo = negativo, errorImporte = null, errorGuardado = null)
                    }
                }
                else -> actual
            }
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

        val centimosConSigno = conSigno(centimos, formulario.negativo)
        val solicitado = SaldoInicial(centimosConSigno, hoy())

        _estado.value = formulario.copy(guardando = true, errorGuardado = null)
        trabajoGuardado = viewModelScope.launch {
            try {
                val confirmado = repositorio.crear(uid, solicitado)
                if (uid != uidActual) return@launch
                // Confirmar el saldo en cuanto termina su escritura; la deuda se carga aparte
                _estado.value = InicioUiState.Cargado(confirmado, cargandoDeuda = true)
                if (confirmado != solicitado) recargarTotales(uid)
                reintentarDeuda(uid)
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

    // CORREGIR SALDO INICIAL, AJUSTAR EFECTIVO Y ACTUALIZAR DEUDA

    /** Abre la corrección con el importe actual, el ajuste vacío o la deuda con su valor actual. */
    fun abrir(operacion: OperacionEfectivo) {
        val actual = _estado.value as? InicioUiState.Cargado ?: return
        if (actual.formulario?.guardando == true) return
        val formulario = when (operacion) {
            OperacionEfectivo.CORREGIR_SALDO -> FormularioEfectivo(
                operacion = operacion,
                importe = textoImporte(abs(actual.saldo.centimos)),
                negativo = actual.saldo.centimos < 0
            )
            OperacionEfectivo.AJUSTAR_EFECTIVO -> FormularioEfectivo(operacion)
            OperacionEfectivo.ACTUALIZAR_DEUDA -> FormularioEfectivo(
                operacion = operacion,
                importe = textoImporte(actual.deudaCentimos),
                negativo = false
            )
        }
        idAjuste = UUID.randomUUID().toString()
        _estado.value = actual.copy(formulario = formulario, confirmada = null)
    }

    fun cancelar() {
        val actual = _estado.value as? InicioUiState.Cargado ?: return
        if (actual.formulario?.guardando == true) return
        _estado.value = actual.copy(formulario = null)
    }

    /**
     * [onMovimientosConfirmados] recibe la lista con la que se confirmó un ajuste, para que la
     * pantalla muestre saldo, movimientos y ajustes de la misma versión.
     */
    fun guardarOperacion(uid: String, onMovimientosConfirmados: (List<Movimiento>) -> Unit = {}) {
        val actual = _estado.value as? InicioUiState.Cargado ?: return
        val formulario = actual.formulario ?: return
        if (formulario.guardando || uid != uidActual) return

        val errorImporte = validarImporte(formulario.importe)
        val centimos = parsearCentimos(formulario.importe)
        if (errorImporte != null || centimos == null) {
            _estado.value = actual.copy(formulario = formulario.copy(errorImporte = errorImporte))
            return
        }
        if (formulario.operacion == OperacionEfectivo.ACTUALIZAR_DEUDA && (centimos < 0L || formulario.negativo)) {
            _estado.value = actual.copy(
                formulario = formulario.copy(errorImporte = "La deuda debe ser cero o un importe positivo.")
            )
            return
        }
        val centimosConSigno = conSigno(centimos, formulario.negativo)
        val intento = idAjuste

        _estado.value = actual.copy(formulario = formulario.copy(guardando = true, errorGuardado = null))
        trabajoGuardado = viewModelScope.launch {
            try {
                when (formulario.operacion) {
                    OperacionEfectivo.CORREGIR_SALDO -> {
                        val corregido = repositorio.corregir(uid, centimosConSigno)
                        if (uid != uidActual) return@launch
                        _estado.update { (it as? InicioUiState.Cargado)?.copy(saldo = corregido).confirmar(formulario.operacion) ?: it }
                    }
                    OperacionEfectivo.AJUSTAR_EFECTIVO -> {
                        val confirmado = efectivo.ajustar(uid, centimosConSigno, intento)
                        if (uid != uidActual) return@launch
                        idAjuste = UUID.randomUUID().toString()
                        // Primero la lista y después Inicio, en el mismo paso: nunca se dibuja una mezcla
                        onMovimientosConfirmados(confirmado.movimientos)
                        _estado.update {
                            (it as? InicioUiState.Cargado)
                                ?.copy(
                                    saldo = confirmado.saldo,
                                    ajustes = confirmado.ajustes,
                                    descuentos = confirmado.descuentos,
                                    // El ajuste trae del servidor los descuentos al día
                                    recargandoTotales = false,
                                    totalesPendientes = false
                                )
                                .confirmar(formulario.operacion) ?: it
                        }
                    }
                    OperacionEfectivo.ACTUALIZAR_DEUDA -> {
                        val deudaConfirmada = deuda.guardar(uid, centimos)
                        if (uid != uidActual) return@launch
                        trabajoDeuda?.cancel()
                        _estado.update {
                            (it as? InicioUiState.Cargado)
                                ?.copy(
                                    deudaCentimos = deudaConfirmada,
                                    cargandoDeuda = false,
                                    errorDeuda = null
                                )
                                .confirmar(formulario.operacion) ?: it
                        }
                    }
                }
            } catch (e: ErrorRemoto) {
                if (uid != uidActual) return@launch
                // Se conserva lo escrito y el mismo id: reintentar no duplica el ajuste
                _estado.update { estado ->
                    (estado as? InicioUiState.Cargado)?.conFormulario(permitirGuardando = true) {
                        copy(guardando = false, errorGuardado = e.mensaje)
                    } ?: estado
                }
            }
        }
    }

    private fun InicioUiState.Cargado.conFormulario(
        permitirGuardando: Boolean = false,
        cambio: FormularioEfectivo.() -> FormularioEfectivo
    ): InicioUiState.Cargado {
        val formulario = formulario ?: return this
        if (formulario.guardando && !permitirGuardando) return this
        val cambiado = formulario.cambio()
        // Otro importe u otro signo es otro ajuste: deja de ser un reintento del anterior
        if (cambiado.importe != formulario.importe || cambiado.negativo != formulario.negativo) {
            idAjuste = UUID.randomUUID().toString()
        }
        return copy(formulario = cambiado)
    }

    private fun InicioUiState.Cargado?.confirmar(operacion: OperacionEfectivo): InicioUiState.Cargado? {
        return this?.copy(formulario = null, confirmada = operacion)
    }
}

private fun conSigno(centimos: Long, negativo: Boolean): Long = when {
    centimos == 0L -> 0L
    negativo -> -abs(centimos)
    else -> abs(centimos)
}