package com.example.aplicacion.ui.inversiones

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aplicacion.data.repository.ConflictoValoracion
import com.example.aplicacion.data.repository.ErrorRemoto
import com.example.aplicacion.data.repository.INVERSION_NO_EXISTE
import com.example.aplicacion.data.repository.InversionNoEncontrada
import com.example.aplicacion.domain.efectivo.SaldoInicial
import com.example.aplicacion.domain.efectivo.parsearCentimos
import com.example.aplicacion.domain.efectivo.textoImporte
import com.example.aplicacion.domain.inversiones.CambioValoracion
import com.example.aplicacion.domain.inversiones.Inversion
import com.example.aplicacion.domain.inversiones.InversionesRepository
import com.example.aplicacion.domain.inversiones.LIMITE_NOMBRE_INVERSION
import com.example.aplicacion.domain.inversiones.LIMITE_TICKER_INVERSION
import com.example.aplicacion.domain.inversiones.MOTIVO_SIN_DESCUENTO
import com.example.aplicacion.domain.inversiones.MOTIVO_SIN_SALDO
import com.example.aplicacion.domain.inversiones.ResultadoValidacionEdicion
import com.example.aplicacion.domain.inversiones.ResultadoValidacionInversion
import com.example.aplicacion.domain.inversiones.TipoActivo
import com.example.aplicacion.domain.inversiones.Valoracion
import com.example.aplicacion.domain.inversiones.puedeDescontar
import com.example.aplicacion.domain.inversiones.validarEdicionInversion
import com.example.aplicacion.domain.inversiones.validarNuevaInversion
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

sealed interface CargaInversiones {
    data object Cargando : CargaInversiones
    data class Error(val mensaje: String) : CargaInversiones
    data class Cargada(val inversiones: List<Inversion>) : CargaInversiones
}

data class FormularioInversion(
    val nombre: String = "",
    val tipo: TipoActivo? = null,
    val fechaCompra: LocalDate,
    val importeCompra: String = "",
    val ticker: String = "",
    val incluirValoracionActual: Boolean = false,
    val importeActual: String = "",
    val fechaActual: LocalDate,
    // Apagado por defecto: solo se descuenta del efectivo si el usuario lo pide
    val descontarEfectivo: Boolean = false,
    val guardando: Boolean = false,
    val errorNombre: String? = null,
    val errorTipo: String? = null,
    val errorFechaCompra: String? = null,
    val errorImporteCompra: String? = null,
    val errorTicker: String? = null,
    val errorImporteActual: String? = null,
    val errorFechaActual: String? = null,
    val errorDescuento: String? = null,
    val errorGuardado: String? = null
)

data class EdicionInversion(
    val id: String,
    val original: Inversion,
    val idOperacion: String,
    val formulario: FormularioInversion
) {
    val cambiaValoracionInicial: Boolean
        get() = parsearCentimos(formulario.importeCompra)?.let { it > 0 && it != original.importeCompraCentimos } == true
}

sealed interface EliminacionInversion {
    val id: String

    data class EnCurso(override val id: String) : EliminacionInversion
    data class Fallida(override val id: String, val mensaje: String) : EliminacionInversion
    data class Hecha(override val id: String) : EliminacionInversion
}

/**
 * Lo que Inversiones sabe del saldo inicial para decidir si una compra puede descontarse.
 * Distingue la carga y el error de la ausencia confirmada de saldo.
 */
sealed interface SaldoParaDescuento {
    data object Cargando : SaldoParaDescuento
    data class Error(val mensaje: String) : SaldoParaDescuento
    data object SinSaldo : SaldoParaDescuento
    data class Disponible(val saldo: SaldoInicial) : SaldoParaDescuento
}

const val COMPROBANDO_SALDO = "Comprobando tu saldo inicial…"
const val SALDO_NO_COMPROBADO = "No se pudo comprobar tu saldo inicial. Reinténtalo para poder descontar."

/** Por qué no se puede descontar una compra de [fechaCompra], o null si se puede. */
fun SaldoParaDescuento.motivoSinDescuento(fechaCompra: LocalDate): String? = when (this) {
    SaldoParaDescuento.Cargando -> COMPROBANDO_SALDO
    is SaldoParaDescuento.Error -> SALDO_NO_COMPROBADO
    SaldoParaDescuento.SinSaldo -> MOTIVO_SIN_SALDO
    is SaldoParaDescuento.Disponible -> if (puedeDescontar(fechaCompra, saldo)) null else MOTIVO_SIN_DESCUENTO
}

data class FormularioValoracion(
    val inversionId: String,
    val original: Valoracion?,
    val fecha: LocalDate,
    val importe: String,
    val eliminando: Boolean,
    val idOperacion: String = UUID.randomUUID().toString(),
    val guardando: Boolean = false,
    val error: String? = null
)

data class InversionesUiState(
    val formulario: FormularioInversion,
    val carga: CargaInversiones = CargaInversiones.Cargando,
    val confirmada: Inversion? = null,
    val edicion: EdicionInversion? = null,
    val actualizada: Inversion? = null,
    val eliminacion: EliminacionInversion? = null,
    val retirada: String? = null,
    val valoracion: FormularioValoracion? = null
)

private const val BORRADOR_INVERSION = "borradorInversion"
private const val LIMITE_TEXTO_IMPORTE = 128

private data class BorradorInversion(
    val uid: String,
    val id: String,
    val nombre: String,
    val tipo: TipoActivo?,
    val fechaCompra: LocalDate,
    val importeCompra: String,
    val ticker: String,
    val incluirValoracionActual: Boolean,
    val importeActual: String,
    val fechaActual: LocalDate,
    val descontarEfectivo: Boolean = false
) : Serializable {
    fun formulario() = FormularioInversion(
        nombre = nombre,
        tipo = tipo,
        fechaCompra = fechaCompra,
        importeCompra = importeCompra,
        ticker = ticker,
        incluirValoracionActual = incluirValoracionActual,
        importeActual = importeActual,
        fechaActual = fechaActual,
        descontarEfectivo = descontarEfectivo
    )
}

@HiltViewModel
class InversionesViewModel internal constructor(
    private val repositorio: InversionesRepository,
    private val estadoGuardado: SavedStateHandle,
    private val hoy: () -> LocalDate
) : ViewModel() {

    @Inject
    constructor(repositorio: InversionesRepository, estadoGuardado: SavedStateHandle) :
        this(repositorio, estadoGuardado, LocalDate::now)

    private val _estado = MutableStateFlow(InversionesUiState(formularioVacio()))
    val estado = _estado.asStateFlow()

    private var uidActual: String? = null
    private var trabajoCarga: Job? = null
    private var trabajoGuardado: Job? = null
    private var trabajoEdicion: Job? = null
    private var trabajoEliminacion: Job? = null
    private var trabajoValoracion: Job? = null
    private var idBorrador = UUID.randomUUID().toString()
    private val operacionesEliminacion = mutableMapOf<String, String>()

    fun cargarSiHaceFalta(uid: String) {
        if (uid == uidActual && _estado.value.carga !is CargaInversiones.Error) return
        if (uid != uidActual) {
            trabajoCarga?.cancel()
            trabajoGuardado?.cancel()
            trabajoEdicion?.cancel()
            trabajoEliminacion?.cancel()
            trabajoValoracion?.cancel()
            operacionesEliminacion.clear()
            uidActual = uid
            val borrador = estadoGuardado.get<BorradorInversion>(BORRADOR_INVERSION)?.takeIf { it.uid == uid }
            if (borrador == null) estadoGuardado.remove<BorradorInversion>(BORRADOR_INVERSION)
            idBorrador = borrador?.id ?: UUID.randomUUID().toString()
            _estado.value = InversionesUiState(borrador?.formulario() ?: formularioVacio())
        }
        actualizarCarga(CargaInversiones.Cargando)
        trabajoCarga = viewModelScope.launch {
            try {
                actualizarCarga(CargaInversiones.Cargada(repositorio.cargar(uid)))
            } catch (e: ErrorRemoto) {
                actualizarCarga(CargaInversiones.Error(e.mensaje))
            }
        }
    }

    fun cambiarNombre(nombre: String) = editar { copy(nombre = nombre, errorNombre = null) }

    fun cambiarTipo(tipo: TipoActivo) = editar {
        copy(
            tipo = tipo,
            ticker = if (tipo.admiteTicker) ticker else "",
            errorTipo = null,
            errorTicker = null
        )
    }

    fun cambiarFechaCompra(fecha: LocalDate) = editar {
        val fechaAct = if (fechaActual.isBefore(fecha)) fecha else fechaActual
        copy(
            fechaCompra = fecha,
            fechaActual = fechaAct,
            errorFechaCompra = null,
            errorFechaActual = null,
            errorDescuento = null
        )
    }

    fun cambiarImporteCompra(importe: String) = editar { copy(importeCompra = importe, errorImporteCompra = null) }
    fun cambiarTicker(ticker: String) = editar { copy(ticker = ticker, errorTicker = null) }

    fun cambiarIncluirValoracionActual(incluir: Boolean) = editar {
        copy(
            incluirValoracionActual = incluir,
            errorImporteActual = if (incluir) errorImporteActual else null,
            errorFechaActual = if (incluir) errorFechaActual else null
        )
    }

    fun cambiarImporteActual(importe: String) = editar { copy(importeActual = importe, errorImporteActual = null) }
    fun cambiarFechaActual(fecha: LocalDate) = editar { copy(fechaActual = fecha, errorFechaActual = null) }

    fun cambiarDescontarEfectivo(descontar: Boolean) = editar {
        copy(descontarEfectivo = descontar, errorDescuento = null)
    }

    /**
     * [saldo] es lo que se sabe del saldo inicial de Inicio: decide si la compra puede
     * descontarse. [onDescontada] avisa a Inicio cuando se confirma una compra descontada.
     */
    fun guardar(
        uid: String,
        saldo: SaldoParaDescuento = SaldoParaDescuento.Cargando,
        onDescontada: () -> Unit = {}
    ) {
        val actual = _estado.value
        val carga = actual.carga as? CargaInversiones.Cargada ?: return
        val formulario = actual.formulario
        if (uid != uidActual || formulario.guardando) return

        val validacion = validarNuevaInversion(
            nombre = formulario.nombre,
            tipo = formulario.tipo,
            fechaCompra = formulario.fechaCompra,
            importeCompraTexto = formulario.importeCompra,
            ticker = formulario.ticker,
            incluirValoracionActual = formulario.incluirValoracionActual,
            importeActualTexto = formulario.importeActual,
            fechaActual = formulario.fechaActual,
            hoy = hoy()
        )
        val errorDescuento = if (formulario.descontarEfectivo) saldo.motivoSinDescuento(formulario.fechaCompra) else null

        when (validacion) {
            is ResultadoValidacionInversion.Invalida -> {
                _estado.value = actual.copy(
                    formulario = formulario.copy(
                        errorNombre = validacion.errorNombre,
                        errorTipo = validacion.errorTipo,
                        errorFechaCompra = validacion.errorFechaCompra,
                        errorImporteCompra = validacion.errorImporteCompra,
                        errorTicker = validacion.errorTicker,
                        errorImporteActual = validacion.errorImporteActual,
                        errorFechaActual = validacion.errorFechaActual,
                        errorDescuento = errorDescuento
                    )
                )
            }
            is ResultadoValidacionInversion.Valida -> {
                if (errorDescuento != null) {
                    _estado.value = actual.copy(formulario = formulario.copy(errorDescuento = errorDescuento))
                    return
                }
                val valoraciones = buildList {
                    add(
                        Valoracion(
                            id = validacion.fechaCompra.toEpochDay().toString(),
                            fecha = validacion.fechaCompra,
                            centimos = validacion.importeCompraCentimos
                        )
                    )
                    validacion.valoracionActual?.let { (fechaVal, centimosVal) ->
                        add(
                            Valoracion(
                                id = fechaVal.toEpochDay().toString(),
                                fecha = fechaVal,
                                centimos = centimosVal
                            )
                        )
                    }
                }
                val inversion = Inversion(
                    id = idBorrador,
                    nombre = validacion.nombre,
                    tipo = validacion.tipo,
                    fechaCompra = validacion.fechaCompra,
                    importeCompraCentimos = validacion.importeCompraCentimos,
                    ticker = validacion.ticker,
                    descontarEfectivo = formulario.descontarEfectivo,
                    valoraciones = valoraciones
                )

                _estado.update {
                    it.copy(
                        formulario = formulario.copy(guardando = true, errorGuardado = null),
                        confirmada = null
                    )
                }

                trabajoGuardado = viewModelScope.launch {
                    try {
                        val confirmada = repositorio.crear(uid, inversion)
                        idBorrador = UUID.randomUUID().toString()
                        // Lo que cuenta es lo guardado: si un intento anterior ya descontó, también avisa
                        if (confirmada.descontarEfectivo) onDescontada()

                        val coincideConEnviada = coincideConEnviada(confirmada, inversion)
                        val siguienteFormulario = if (coincideConEnviada) {
                            estadoGuardado.remove<BorradorInversion>(BORRADOR_INVERSION)
                            formularioVacio()
                        } else {
                            guardarBorrador(uid, formulario)
                            formulario.copy(
                                guardando = false,
                                errorGuardado = "El intento anterior ya estaba guardado. Revisa los datos antes de registrar otra inversión."
                            )
                        }

                        _estado.update { estadoVigente ->
                            val inversionesVigentes = (estadoVigente.carga as? CargaInversiones.Cargada)?.inversiones
                                ?: carga.inversiones
                            val listaActualizada = inversionesVigentes.filterNot { it.id == confirmada.id } + confirmada
                            estadoVigente.copy(
                                formulario = siguienteFormulario,
                                carga = CargaInversiones.Cargada(listaActualizada),
                                confirmada = confirmada
                            )
                        }
                    } catch (e: ErrorRemoto) {
                        _estado.update {
                            it.copy(formulario = formulario.copy(guardando = false, errorGuardado = e.mensaje))
                        }
                    }
                }
            }
        }
    }

    // EDICIÓN DE INVERSIÓN EXISTENTE
    fun abrirValoracion(inversion: Inversion, original: Valoracion? = null, eliminar: Boolean = false) {
        if (_estado.value.valoracion != null) return
        if (eliminar && (original == null || original.fecha == inversion.fechaCompra)) return
        _estado.update {
            it.copy(valoracion = FormularioValoracion(
                inversionId = inversion.id,
                original = original,
                fecha = original?.fecha ?: hoy(),
                importe = original?.let { valor -> textoImporte(valor.centimos) }.orEmpty(),
                eliminando = eliminar
            ))
        }
    }

    fun cambiarFechaValoracion(fecha: LocalDate) = editarValoracion { copy(fecha = fecha, idOperacion = UUID.randomUUID().toString(), error = null) }

    fun cambiarImporteValoracion(importe: String) = editarValoracion {
        copy(importe = importe.take(LIMITE_TEXTO_IMPORTE), idOperacion = UUID.randomUUID().toString(), error = null)
    }

    fun cerrarValoracion() {
        _estado.update { if (it.valoracion?.guardando == true) it else it.copy(valoracion = null) }
    }

    fun guardarValoracion(uid: String, onEfectivoCambiado: () -> Unit) {
        val actual = _estado.value
        val formulario = actual.valoracion ?: return
        if (uid != uidActual || formulario.guardando) return
        val carga = actual.carga as? CargaInversiones.Cargada ?: return
        val inversion = carga.inversiones.find { it.id == formulario.inversionId } ?: return
        val nueva = if (formulario.eliminando) null else {
            val centimos = parsearCentimos(formulario.importe)?.takeIf { it >= 0 }
            if (centimos == null) {
                editarValoracion { copy(error = "Introduce un valor igual o superior a cero con hasta dos decimales.") }
                return
            }
            Valoracion(formulario.fecha.toEpochDay().toString(), formulario.fecha, centimos)
        }
        val cambio = CambioValoracion(formulario.original, nueva)
        val error = cambio.error(inversion, hoy())
        if (error != null) {
            editarValoracion { copy(error = error) }
            return
        }

        editarValoracion { copy(guardando = true, error = null) }
        trabajoValoracion = viewModelScope.launch {
            try {
                val confirmada = repositorio.cambiarValoracion(uid, inversion.id, cambio, formulario.idOperacion)
                _estado.update { vigente ->
                    val inversiones = (vigente.carga as? CargaInversiones.Cargada)?.inversiones ?: carga.inversiones
                    vigente.copy(
                        carga = CargaInversiones.Cargada(inversiones.map { if (it.id == confirmada.id) confirmada else it }),
                        valoracion = null
                    )
                }
            } catch (e: ConflictoValoracion) {
                _estado.update { vigente ->
                    val inversiones = (vigente.carga as? CargaInversiones.Cargada)?.inversiones ?: carga.inversiones
                    vigente.copy(
                        carga = CargaInversiones.Cargada(inversiones.map {
                            if (it.id == e.inversion.id) e.inversion else it
                        }),
                        valoracion = formulario.copy(guardando = false, error = e.mensaje)
                    )
                }
            } catch (_: InversionNoEncontrada) {
                _estado.update { vigente ->
                    val inversiones = (vigente.carga as? CargaInversiones.Cargada)?.inversiones ?: carga.inversiones
                    vigente.copy(
                        carga = CargaInversiones.Cargada(inversiones.filterNot { it.id == inversion.id }),
                        retirada = inversion.id,
                        valoracion = null
                    )
                }
                if (inversion.descontarEfectivo) onEfectivoCambiado()
            } catch (e: ErrorRemoto) {
                _estado.update { it.copy(valoracion = formulario.copy(guardando = false, error = e.mensaje)) }
            }
        }
    }

    private fun editarValoracion(cambio: FormularioValoracion.() -> FormularioValoracion) {
        _estado.update { estado ->
            val formulario = estado.valoracion?.takeUnless { it.guardando } ?: return@update estado
            estado.copy(valoracion = formulario.cambio())
        }
    }

    fun empezarEdicion(inversion: Inversion) {
        if (uidActual == null) return
        val actual = _estado.value
        if (actual.edicion?.formulario?.guardando == true || actual.eliminacion is EliminacionInversion.EnCurso) return
        _estado.value = actual.copy(
            edicion = EdicionInversion(
                id = inversion.id,
                original = inversion,
                idOperacion = UUID.randomUUID().toString(),
                formulario = FormularioInversion(
                    nombre = inversion.nombre,
                    tipo = inversion.tipo,
                    fechaCompra = inversion.fechaCompra,
                    importeCompra = textoImporte(inversion.importeCompraCentimos),
                    ticker = inversion.ticker.orEmpty(),
                    fechaActual = inversion.fechaCompra,
                    descontarEfectivo = inversion.descontarEfectivo
                )
            ),
            actualizada = null,
            eliminacion = null
        )
    }

    fun cancelarEdicion() {
        val actual = _estado.value
        if (actual.edicion?.formulario?.guardando == true) return
        _estado.value = actual.copy(edicion = null)
    }

    fun cambiarNombreEdicion(nombre: String) = editarEdicion { copy(nombre = nombre, errorNombre = null) }

    fun cambiarTipoEdicion(tipo: TipoActivo) = editarEdicion {
        copy(
            tipo = tipo,
            ticker = if (tipo.admiteTicker) ticker else "",
            errorTipo = null,
            errorTicker = null
        )
    }

    fun cambiarFechaCompraEdicion(fecha: LocalDate) = editarEdicion {
        copy(fechaCompra = fecha, fechaActual = fecha, errorFechaCompra = null, errorDescuento = null)
    }

    fun cambiarImporteCompraEdicion(importe: String) = editarEdicion {
        copy(importeCompra = importe, errorImporteCompra = null)
    }

    fun cambiarTickerEdicion(ticker: String) = editarEdicion { copy(ticker = ticker, errorTicker = null) }

    fun cambiarDescontarEfectivoEdicion(descontar: Boolean) = editarEdicion {
        copy(descontarEfectivo = descontar, errorDescuento = null)
    }

    fun guardarEdicion(
        uid: String,
        saldo: SaldoParaDescuento = SaldoParaDescuento.Cargando,
        onDatosCambiados: () -> Unit = {}
    ) {
        val actual = _estado.value
        val edicion = actual.edicion ?: return
        val carga = actual.carga as? CargaInversiones.Cargada ?: return
        val formulario = edicion.formulario
        if (uid != uidActual || formulario.guardando) return

        val validacion = validarEdicionInversion(
            nombre = formulario.nombre,
            tipo = formulario.tipo,
            fechaCompra = formulario.fechaCompra,
            importeCompraTexto = formulario.importeCompra,
            ticker = formulario.ticker,
            fechaCompraOriginal = edicion.original.fechaCompra,
            valoracionesExistentes = edicion.original.valoraciones,
            hoy = hoy()
        )
        val errorDescuento = if (formulario.descontarEfectivo) saldo.motivoSinDescuento(formulario.fechaCompra) else null

        when (validacion) {
            is ResultadoValidacionEdicion.Invalida -> {
                _estado.value = actual.copy(
                    edicion = edicion.copy(
                        formulario = formulario.copy(
                            errorNombre = validacion.errorNombre,
                            errorTipo = validacion.errorTipo,
                            errorFechaCompra = validacion.errorFechaCompra,
                            errorImporteCompra = validacion.errorImporteCompra,
                            errorTicker = validacion.errorTicker,
                            errorDescuento = errorDescuento
                        )
                    )
                )
            }
            is ResultadoValidacionEdicion.Valida -> {
                if (errorDescuento != null) {
                    _estado.value = actual.copy(
                        edicion = edicion.copy(formulario = formulario.copy(errorDescuento = errorDescuento))
                    )
                    return
                }

                val corregida = edicion.original.copy(
                    nombre = validacion.nombre,
                    tipo = validacion.tipo,
                    fechaCompra = validacion.fechaCompra,
                    importeCompraCentimos = validacion.importeCompraCentimos,
                    ticker = validacion.ticker,
                    descontarEfectivo = formulario.descontarEfectivo
                )

                _estado.update {
                    it.copy(
                        edicion = edicion.copy(formulario = formulario.copy(guardando = true, errorGuardado = null)),
                        actualizada = null
                    )
                }

                trabajoEdicion = viewModelScope.launch {
                    try {
                        val confirmada = repositorio.actualizar(uid, corregida, edicion.idOperacion)
                        val descuentoAntes = if (edicion.original.descontarEfectivo) edicion.original.importeCompraCentimos else 0L
                        val descuentoDespues = if (confirmada.descontarEfectivo) confirmada.importeCompraCentimos else 0L
                        if (descuentoAntes != descuentoDespues ||
                            edicion.original.valorActualCentimos != confirmada.valorActualCentimos
                        ) {
                            onDatosCambiados()
                        }

                        _estado.update { estadoVigente ->
                            val inversionesVigentes = (estadoVigente.carga as? CargaInversiones.Cargada)?.inversiones
                                ?: carga.inversiones
                            val listaActualizada = inversionesVigentes.map { if (it.id == confirmada.id) confirmada else it }
                            estadoVigente.copy(
                                carga = CargaInversiones.Cargada(listaActualizada),
                                edicion = null,
                                actualizada = confirmada
                            )
                        }
                    } catch (_: InversionNoEncontrada) {
                        _estado.update { estadoVigente ->
                            val inversionesVigentes = (estadoVigente.carga as? CargaInversiones.Cargada)?.inversiones
                                ?: carga.inversiones
                            val listaActualizada = inversionesVigentes.filterNot { it.id == edicion.id }
                            estadoVigente.copy(
                                carga = CargaInversiones.Cargada(listaActualizada),
                                edicion = null,
                                retirada = edicion.id
                            )
                        }
                        if (edicion.original.descontarEfectivo) onDatosCambiados()
                    } catch (e: ErrorRemoto) {
                        _estado.update {
                            it.copy(
                                edicion = edicion.copy(
                                    formulario = formulario.copy(guardando = false, errorGuardado = e.mensaje)
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    // ELIMINACIÓN DE INVERSIÓN
    fun eliminar(
        uid: String,
        id: String,
        onDatosCambiados: () -> Unit = {}
    ) {
        val actual = _estado.value
        val carga = actual.carga as? CargaInversiones.Cargada ?: return
        if (uid != uidActual) return
        if (actual.eliminacion is EliminacionInversion.EnCurso || actual.edicion?.formulario?.guardando == true) return
        if (actual.valoracion?.let { it.inversionId == id && it.guardando } == true) return
        val inversion = carga.inversiones.find { it.id == id } ?: return

        val idOperacion = operacionesEliminacion.getOrPut(id) { UUID.randomUUID().toString() }
        _estado.update { it.copy(eliminacion = EliminacionInversion.EnCurso(id), actualizada = null) }

        trabajoEliminacion = viewModelScope.launch {
            try {
                repositorio.eliminar(uid, inversion, idOperacion)
                operacionesEliminacion.remove(id)
                onDatosCambiados()

                _estado.update { estadoVigente ->
                    val inversionesVigentes = (estadoVigente.carga as? CargaInversiones.Cargada)?.inversiones
                        ?: carga.inversiones
                    val listaActualizada = inversionesVigentes.filterNot { it.id == id }
                    estadoVigente.copy(
                        carga = CargaInversiones.Cargada(listaActualizada),
                        edicion = estadoVigente.edicion?.takeUnless { ed -> ed.id == id },
                        valoracion = estadoVigente.valoracion?.takeUnless { it.inversionId == id },
                        eliminacion = EliminacionInversion.Hecha(id)
                    )
                }
            } catch (e: ErrorRemoto) {
                _estado.update {
                    it.copy(eliminacion = EliminacionInversion.Fallida(id, e.mensaje))
                }
            }
        }
    }

    private fun coincideConEnviada(confirmada: Inversion, enviada: Inversion): Boolean {
        val valoracionesConfirmadas = confirmada.valoraciones
            .map { it.fecha to it.centimos }
            .sortedBy { it.first }
        val valoracionesEnviadas = enviada.valoraciones
            .map { it.fecha to it.centimos }
            .sortedBy { it.first }
        return confirmada.id == enviada.id &&
            confirmada.nombre == enviada.nombre &&
            confirmada.tipo == enviada.tipo &&
            confirmada.fechaCompra == enviada.fechaCompra &&
            confirmada.importeCompraCentimos == enviada.importeCompraCentimos &&
            confirmada.ticker == enviada.ticker &&
            confirmada.descontarEfectivo == enviada.descontarEfectivo &&
            valoracionesConfirmadas == valoracionesEnviadas
    }

    private fun formularioVacio(): FormularioInversion {
        val fechaHoy = hoy()
        return FormularioInversion(fechaCompra = fechaHoy, fechaActual = fechaHoy)
    }

    private fun actualizarCarga(carga: CargaInversiones) = _estado.update { it.copy(carga = carga) }

    private fun editar(cambio: FormularioInversion.() -> FormularioInversion) {
        val uid = uidActual ?: return
        val actual = _estado.value
        if (actual.formulario.guardando) return
        val formulario = actual.formulario.cambio()
        guardarBorrador(uid, formulario)
        _estado.value = actual.copy(formulario = formulario, confirmada = null)
    }

    private fun editarEdicion(cambio: FormularioInversion.() -> FormularioInversion) {
        val actual = _estado.value
        val edicion = actual.edicion ?: return
        if (edicion.formulario.guardando) return
        _estado.value = actual.copy(
            // Nuevo idOperacion si el usuario cambia datos tras un fallo previo distinto
            edicion = edicion.copy(
                idOperacion = UUID.randomUUID().toString(),
                formulario = edicion.formulario.cambio()
            )
        )
    }

    private fun guardarBorrador(uid: String, formulario: FormularioInversion) {
        estadoGuardado[BORRADOR_INVERSION] = BorradorInversion(
            uid = uid,
            id = idBorrador,
            nombre = formulario.nombre.take(LIMITE_NOMBRE_INVERSION + 1),
            tipo = formulario.tipo,
            fechaCompra = formulario.fechaCompra,
            importeCompra = formulario.importeCompra.take(LIMITE_TEXTO_IMPORTE),
            ticker = formulario.ticker.take(LIMITE_TICKER_INVERSION + 1),
            incluirValoracionActual = formulario.incluirValoracionActual,
            importeActual = formulario.importeActual.take(LIMITE_TEXTO_IMPORTE),
            fechaActual = formulario.fechaActual,
            descontarEfectivo = formulario.descontarEfectivo
        )
    }
}
