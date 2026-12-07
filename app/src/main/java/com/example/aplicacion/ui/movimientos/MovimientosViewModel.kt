package com.example.aplicacion.ui.movimientos

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aplicacion.data.repository.ErrorRemoto
import com.example.aplicacion.data.repository.MovimientoNoEncontrado
import com.example.aplicacion.data.repository.MovimientosRepository
import com.example.aplicacion.domain.efectivo.LIMITE_NOTA_MOVIMIENTO
import com.example.aplicacion.domain.efectivo.fechaMovimientoValida
import com.example.aplicacion.domain.efectivo.parsearCentimos
import com.example.aplicacion.domain.efectivo.textoImporte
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

// Formulario de edición, separado del borrador de creación
data class EdicionMovimiento(
    val id: String,
    val formulario: FormularioMovimiento
)

sealed interface Eliminacion {
    val id: String

    data class EnCurso(override val id: String) : Eliminacion
    data class Fallida(override val id: String, val mensaje: String) : Eliminacion
    data class Hecha(override val id: String) : Eliminacion
}

data class MovimientosUiState(
    val formulario: FormularioMovimiento,
    val carga: CargaMovimientos = CargaMovimientos.Cargando,
    val confirmado: Movimiento? = null,
    val edicion: EdicionMovimiento? = null,
    val actualizado: Movimiento? = null,
    val eliminacion: Eliminacion? = null,
    // Id del movimiento retirado al descubrir que ya no existía en Firestore
    val retirado: String? = null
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

private val FormularioMovimiento.valido: Boolean
    get() = errorImporte == null && errorFecha == null && errorCategoria == null && errorNota == null

// Solo tras validar: importe y categoría ya están comprobados
private fun FormularioMovimiento.movimiento(id: String) = Movimiento(
    id = id,
    centimos = checkNotNull(parsearCentimos(importe)),
    fecha = fecha,
    categoria = checkNotNull(categoria),
    nota = nota.trim().ifEmpty { null }
)

private fun Movimiento.formulario() = FormularioMovimiento(fecha, textoImporte(centimos), categoria, nota.orEmpty())

// Cambia la lista solo si ya está cargada
private fun CargaMovimientos.conMovimientos(cambio: (List<Movimiento>) -> List<Movimiento>): CargaMovimientos {
    return if (this is CargaMovimientos.Cargada) CargaMovimientos.Cargada(cambio(movimientos)) else this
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
    private var trabajoEdicion: Job? = null
    private var trabajoEliminacion: Job? = null
    private var idBorrador = UUID.randomUUID().toString()

    /** Sustituye la lista por la confirmada en el servidor (por ejemplo, al ajustar el efectivo en Inicio). */
    fun sustituirMovimientos(uid: String, movimientos: List<Movimiento>) {
        if (uid != uidActual) return
        // Una carga en curso podría traer una lista anterior y pisar esta
        trabajoCarga?.cancel()
        actualizarCarga(CargaMovimientos.Cargada(movimientos))
    }

    fun cargarSiHaceFalta(uid: String) {
        if (uid == uidActual && _estado.value.carga !is CargaMovimientos.Error) return
        if (uid != uidActual) {
            trabajoCarga?.cancel()
            trabajoGuardado?.cancel()
            trabajoEdicion?.cancel()
            trabajoEliminacion?.cancel()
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
        if (actual.carga !is CargaMovimientos.Cargada) return
        val formulario = validar(actual.formulario, saldo)
        if (uid != uidActual || formulario.guardando) return
        if (!formulario.valido) {
            _estado.value = actual.copy(formulario = formulario)
            return
        }

        val movimiento = formulario.movimiento(idBorrador)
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
                // Se parte del estado actual para no perder una edición o un borrado hechos mientras tanto
                _estado.update {
                    it.copy(
                        formulario = siguienteFormulario,
                        carga = it.carga.conMovimientos { lista -> lista.filterNot { m -> m.id == confirmado.id } + confirmado },
                        confirmado = confirmado
                    )
                }
            } catch (e: ErrorRemoto) {
                _estado.update { it.copy(formulario = formulario.copy(errorGuardado = e.mensaje)) }
            }
        }
    }

    // EDICIÓN
    fun empezarEdicion(movimiento: Movimiento) {
        val actual = _estado.value
        if (actual.edicion?.formulario?.guardando == true || actual.eliminacion is Eliminacion.EnCurso) return
        _estado.value = actual.copy(
            edicion = EdicionMovimiento(movimiento.id, movimiento.formulario()),
            actualizado = null,
            eliminacion = null
        )
    }

    fun cambiarImporteEdicion(importe: String) = editarEdicion { copy(importe = importe, errorImporte = null) }
    fun cambiarFechaEdicion(fecha: LocalDate) = editarEdicion { copy(fecha = fecha, errorFecha = null) }
    fun cambiarCategoriaEdicion(categoria: CategoriaMovimiento) = editarEdicion { copy(categoria = categoria, errorCategoria = null) }
    fun cambiarNotaEdicion(nota: String) = editarEdicion { copy(nota = nota, errorNota = null) }

    fun cancelarEdicion() {
        val actual = _estado.value
        if (actual.edicion?.formulario?.guardando == true) return
        _estado.value = actual.copy(edicion = null)
    }

    fun guardarEdicion(uid: String, saldo: SaldoInicial) {
        val actual = _estado.value
        val edicion = actual.edicion ?: return
        if (actual.carga !is CargaMovimientos.Cargada || uid != uidActual || edicion.formulario.guardando) return
        if (actual.eliminacion is Eliminacion.EnCurso) return
        val formulario = validar(edicion.formulario, saldo)
        if (!formulario.valido) {
            _estado.value = actual.copy(edicion = edicion.copy(formulario = formulario))
            return
        }

        val movimiento = formulario.movimiento(edicion.id)
        _estado.value = actual.copy(
            edicion = edicion.copy(formulario = formulario.copy(guardando = true, errorGuardado = null)),
            actualizado = null
        )
        trabajoEdicion = viewModelScope.launch {
            try {
                val confirmado = repositorio.actualizar(uid, movimiento)
                // Sustituir por id: el resumen y el gráfico se recalculan sin duplicar el importe
                _estado.update {
                    it.copy(
                        carga = it.carga.conMovimientos { lista -> lista.map { m -> if (m.id == confirmado.id) confirmado else m } },
                        edicion = null,
                        actualizado = confirmado
                    )
                }
            } catch (e: MovimientoNoEncontrado) {
                // Borrado desde otro dispositivo: deja de contar en el efectivo, el resumen y el gráfico
                _estado.update {
                    it.copy(
                        carga = it.carga.conMovimientos { lista -> lista.filterNot { m -> m.id == edicion.id } },
                        edicion = null,
                        retirado = edicion.id
                    )
                }
            } catch (e: ErrorRemoto) {
                _estado.update { it.copy(edicion = edicion.copy(formulario = formulario.copy(errorGuardado = e.mensaje))) }
            }
        }
    }

    // BORRADO
    fun eliminar(uid: String, id: String) {
        val actual = _estado.value
        if (actual.carga !is CargaMovimientos.Cargada || uid != uidActual) return
        if (actual.eliminacion is Eliminacion.EnCurso || actual.edicion?.formulario?.guardando == true) return
        _estado.value = actual.copy(eliminacion = Eliminacion.EnCurso(id), actualizado = null)
        trabajoEliminacion = viewModelScope.launch {
            try {
                repositorio.eliminar(uid, id)
                _estado.update {
                    it.copy(
                        carga = it.carga.conMovimientos { lista -> lista.filterNot { m -> m.id == id } },
                        edicion = it.edicion?.takeIf { e -> e.id != id },
                        eliminacion = Eliminacion.Hecha(id)
                    )
                }
            } catch (e: ErrorRemoto) {
                _estado.update { it.copy(eliminacion = Eliminacion.Fallida(id, e.mensaje)) }
            }
        }
    }

    private fun editarEdicion(cambio: FormularioMovimiento.() -> FormularioMovimiento) {
        val actual = _estado.value
        val edicion = actual.edicion ?: return
        if (edicion.formulario.guardando) return
        _estado.value = actual.copy(edicion = edicion.copy(formulario = edicion.formulario.cambio()), actualizado = null)
    }

    // MISMAS VALIDACIONES AL CREAR Y AL EDITAR
    private fun validar(formulario: FormularioMovimiento, saldo: SaldoInicial): FormularioMovimiento {
        val centimos = parsearCentimos(formulario.importe)?.takeIf { it > 0 }
        return formulario.copy(
            errorImporte = if (centimos == null) "Introduce un importe positivo con hasta dos decimales." else null,
            errorFecha = if (fechaMovimientoValida(formulario.fecha, saldo, hoy())) null
            else "Elige una fecha entre el saldo inicial y hoy.",
            errorCategoria = if (formulario.categoria == null) "Elige una categoría." else null,
            errorNota = if (formulario.nota.length > LIMITE_NOTA_MOVIMIENTO) {
                "La nota admite hasta $LIMITE_NOTA_MOVIMIENTO caracteres."
            } else null
        )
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
