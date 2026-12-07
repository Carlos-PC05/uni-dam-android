package com.example.aplicacion.ui.movimientos

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aplicacion.data.repository.ErrorRemoto
import com.example.aplicacion.data.repository.MovimientosRepository
import com.example.aplicacion.domain.efectivo.LIMITE_NOTA_MOVIMIENTO
import com.example.aplicacion.domain.efectivo.fechaMovimientoValida
import com.example.aplicacion.domain.efectivo.parsearCentimos
import com.example.aplicacion.domain.efectivo.CategoriaMovimiento
import com.example.aplicacion.domain.efectivo.Movimiento
import com.example.aplicacion.domain.efectivo.SaldoInicial
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.Serializable
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface CargaMovimientos {
    data object Cargando : CargaMovimientos
    data class Error(val mensaje: String) : CargaMovimientos
    data class Cargada(val movimientos: List<Movimiento>) : CargaMovimientos
}

data class FormularioMovimiento(
    val fecha: LocalDate,
    val importe: String = "",
    val categoria: CategoriaMovimiento? = null,
    val nota: String = "",
    val guardando: Boolean = false,
    val errorImporte: String? = null,
    val errorFecha: String? = null,
    val errorCategoria: String? = null,
    val errorNota: String? = null,
    val errorGuardado: String? = null
)

data class MovimientosUiState(
    val formulario: FormularioMovimiento,
    val carga: CargaMovimientos = CargaMovimientos.Cargando,
    val confirmado: Movimiento? = null
)

private const val BORRADOR = "borradorMovimiento"
private const val LIMITE_TEXTO_IMPORTE = 128

private data class BorradorMovimiento(
    val uid: String,
    val id: String,
    val importe: String,
    val fecha: LocalDate,
    val categoria: CategoriaMovimiento?,
    val nota: String
) : Serializable {
    fun formulario() = FormularioMovimiento(fecha, importe, categoria, nota)
}

@HiltViewModel
class MovimientosViewModel internal constructor(
    private val repositorio: MovimientosRepository,
    private val estadoGuardado: SavedStateHandle,
    private val hoy: () -> LocalDate
) : ViewModel() {
    @Inject
    constructor(repositorio: MovimientosRepository, estadoGuardado: SavedStateHandle) :
        this(repositorio, estadoGuardado, LocalDate::now)

    private val _estado = MutableStateFlow(MovimientosUiState(FormularioMovimiento(hoy())))
    val estado = _estado.asStateFlow()

    private var uidActual: String? = null
    private var trabajoCarga: Job? = null
    private var trabajoGuardado: Job? = null
    private var idBorrador = UUID.randomUUID().toString()

    fun cargarSiHaceFalta(uid: String) {
        if (uid == uidActual && _estado.value.carga !is CargaMovimientos.Error) return
        if (uid != uidActual) {
            trabajoCarga?.cancel()
            trabajoGuardado?.cancel()
            uidActual = uid
            val borrador = estadoGuardado.get<BorradorMovimiento>(BORRADOR)?.takeIf { it.uid == uid }
            if (borrador == null) estadoGuardado.remove<BorradorMovimiento>(BORRADOR)
            idBorrador = borrador?.id ?: UUID.randomUUID().toString()
            _estado.value = MovimientosUiState(borrador?.formulario() ?: FormularioMovimiento(hoy()))
        }
        actualizarCarga(CargaMovimientos.Cargando)
        trabajoCarga = viewModelScope.launch {
            try {
                actualizarCarga(CargaMovimientos.Cargada(repositorio.cargar(uid)))
            } catch (e: ErrorRemoto) {
                actualizarCarga(CargaMovimientos.Error(e.mensaje))
            }
        }
    }

    fun cambiarImporte(importe: String) = editar { copy(importe = importe, errorImporte = null) }
    fun cambiarFecha(fecha: LocalDate) = editar { copy(fecha = fecha, errorFecha = null) }
    fun cambiarCategoria(categoria: CategoriaMovimiento) = editar { copy(categoria = categoria, errorCategoria = null) }
    fun cambiarNota(nota: String) = editar { copy(nota = nota, errorNota = null) }

    fun guardar(uid: String, saldo: SaldoInicial) {
        val actual = _estado.value
        val carga = actual.carga as? CargaMovimientos.Cargada ?: return
        val formulario = actual.formulario
        if (uid != uidActual || formulario.guardando) return

        val centimos = parsearCentimos(formulario.importe)?.takeIf { it > 0 }
        val categoria = formulario.categoria
        val fechaValida = fechaMovimientoValida(formulario.fecha, saldo, hoy())
        if (centimos == null || categoria == null || !fechaValida || formulario.nota.length > LIMITE_NOTA_MOVIMIENTO) {
            _estado.value = actual.copy(formulario = formulario.copy(
                errorImporte = if (centimos == null) "Introduce un importe positivo con hasta dos decimales." else null,
                errorFecha = if (fechaValida) null else "Elige una fecha entre el saldo inicial y hoy.",
                errorCategoria = if (categoria == null) "Elige una categoría." else null,
                errorNota = if (formulario.nota.length > LIMITE_NOTA_MOVIMIENTO) {
                    "La nota admite hasta $LIMITE_NOTA_MOVIMIENTO caracteres."
                } else null
            ))
            return
        }

        val movimiento = Movimiento(idBorrador, centimos, formulario.fecha, categoria, formulario.nota.trim().ifEmpty { null })
        _estado.value = actual.copy(formulario = formulario.copy(guardando = true, errorGuardado = null), confirmado = null)
        trabajoGuardado = viewModelScope.launch {
            try {
                val confirmado = repositorio.crear(uid, movimiento)
                idBorrador = UUID.randomUUID().toString()
                val siguienteFormulario = if (confirmado == movimiento) {
                    estadoGuardado.remove<BorradorMovimiento>(BORRADOR)
                    FormularioMovimiento(hoy())
                } else {
                    guardarBorrador(uid, formulario)
                    formulario.copy(errorGuardado = "El intento anterior se guardó. Revisa los cambios antes de guardarlos como otro movimiento.")
                }
                _estado.value = MovimientosUiState(
                    formulario = siguienteFormulario,
                    carga = CargaMovimientos.Cargada(carga.movimientos.filterNot { it.id == confirmado.id } + confirmado),
                    confirmado = confirmado
                )
            } catch (e: ErrorRemoto) {
                _estado.update { it.copy(formulario = formulario.copy(errorGuardado = e.mensaje)) }
            }
        }
    }

    private fun actualizarCarga(carga: CargaMovimientos) = _estado.update { it.copy(carga = carga) }

    private fun editar(cambio: FormularioMovimiento.() -> FormularioMovimiento) {
        val uid = uidActual ?: return
        val actual = _estado.value
        if (actual.formulario.guardando) return
        val formulario = actual.formulario.cambio()
        guardarBorrador(uid, formulario)
        _estado.value = actual.copy(formulario = formulario, confirmado = null)
    }

    private fun guardarBorrador(uid: String, formulario: FormularioMovimiento) {
        // Una entrada pegada muy larga puede exceder el límite del estado de Android.
        val importe = if (formulario.importe.length <= LIMITE_TEXTO_IMPORTE) {
            formulario.importe
        } else {
            formulario.importe.take(LIMITE_TEXTO_IMPORTE) + "…"
        }
        estadoGuardado[BORRADOR] = BorradorMovimiento(
            uid = uid,
            id = idBorrador,
            importe = importe,
            fecha = formulario.fecha,
            categoria = formulario.categoria,
            nota = formulario.nota.take(LIMITE_NOTA_MOVIMIENTO + 1)
        )
    }
}
