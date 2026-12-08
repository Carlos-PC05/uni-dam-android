package com.example.aplicacion.ui.inversiones

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aplicacion.data.repository.ErrorRemoto
import com.example.aplicacion.domain.efectivo.SaldoInicial
import com.example.aplicacion.domain.inversiones.Inversion
import com.example.aplicacion.domain.inversiones.InversionesRepository
import com.example.aplicacion.domain.inversiones.LIMITE_NOMBRE_INVERSION
import com.example.aplicacion.domain.inversiones.LIMITE_TICKER_INVERSION
import com.example.aplicacion.domain.inversiones.MOTIVO_SIN_DESCUENTO
import com.example.aplicacion.domain.inversiones.MOTIVO_SIN_SALDO
import com.example.aplicacion.domain.inversiones.ResultadoValidacionInversion
import com.example.aplicacion.domain.inversiones.TipoActivo
import com.example.aplicacion.domain.inversiones.Valoracion
import com.example.aplicacion.domain.inversiones.puedeDescontar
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

data class InversionesUiState(
    val formulario: FormularioInversion,
    val carga: CargaInversiones = CargaInversiones.Cargando,
    val confirmada: Inversion? = null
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
    private var idBorrador = UUID.randomUUID().toString()

    fun cargarSiHaceFalta(uid: String) {
        if (uid == uidActual && _estado.value.carga !is CargaInversiones.Error) return
        if (uid != uidActual) {
            trabajoCarga?.cancel()
            trabajoGuardado?.cancel()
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

                _estado.value = actual.copy(
                    formulario = formulario.copy(guardando = true, errorGuardado = null),
                    confirmada = null
                )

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

                        val listaActualizada = carga.inversiones.filterNot { it.id == confirmada.id } + confirmada
                        _estado.value = InversionesUiState(
                            formulario = siguienteFormulario,
                            carga = CargaInversiones.Cargada(listaActualizada),
                            confirmada = confirmada
                        )
                    } catch (e: ErrorRemoto) {
                        _estado.update {
                            it.copy(formulario = formulario.copy(guardando = false, errorGuardado = e.mensaje))
                        }
                    }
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