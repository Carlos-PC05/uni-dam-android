package com.example.aplicacion.data.repository

import com.example.aplicacion.domain.efectivo.resumirEfectivo
import com.example.aplicacion.domain.efectivo.totalAjustesTras
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import java.time.YearMonth
import kotlinx.coroutines.tasks.await

private const val INTENTOS_AJUSTE = 3
internal const val AJUSTE_FUERA_DE_RANGO = "El ajuste resultante es demasiado grande para guardarlo."
internal const val EFECTIVO_CAMBIANDO = "El efectivo está cambiando desde otro dispositivo. Vuelve a intentarlo."

class FirebaseEfectivoRepository(
    private val firestore: FirebaseFirestore,
    private val saldos: SaldoRepository,
    private val movimientos: MovimientosRepository
) : EfectivoRepository {

    override suspend fun cargarTotales(uid: String): TotalesEfectivo = llamadaRemota {
        val estado = leerEstado(referenciaEstado(firestore, uid).get(Source.SERVER).await())
        TotalesEfectivo(estado.ajustes, estado.descuentos)
    }

    override suspend fun ajustar(uid: String, real: Long, idIntento: String): EfectivoConfirmado {
        val referencia = referenciaEstado(firestore, uid)
        val comprobante = referenciaComprobante(firestore, uid, idIntento)
        repeat(INTENTOS_AJUSTE) {
            // 1. La versión se lee ANTES que los datos: si alguien escribe mientras tanto, la
            //    transacción verá otra versión y no se guardará un ajuste calculado con datos viejos
            val leido = llamadaRemota { leerEstado(referencia.get(Source.SERVER).await()) }
            // Si ya hay comprobante, este intento se aplicó (aunque otro ajuste llegara después)
            if (llamadaRemota { comprobante.get(Source.SERVER).await().exists() }) return leerConfirmado(uid)

            // 2. Efectivo calculado justo antes de guardar (el mes no influye en el efectivo)
            val saldo = saldos.cargar(uid) ?: throw ErrorRemoto(SIN_SALDO_INICIAL)
            val lista = movimientos.cargar(uid)
            val calculado = resumirEfectivo(saldo, lista, YearMonth.now(), leido.ajustes, leido.descuentos).efectivo
            val total = totalAjustesTras(real, calculado, leido.ajustes) ?: throw ErrorRemoto(AJUSTE_FUERA_DE_RANGO)

            // 3. Solo se guarda si nadie ha cambiado el efectivo desde el paso 1; el comprobante
            //    se crea en la misma transacción, así que existe si y solo si el ajuste se aplicó
            val decision = llamadaRemota {
                firestore.runTransaction { transaccion ->
                    val actual = leerEstado(transaccion.get(referencia))
                    val yaExiste = transaccion.get(comprobante).exists()
                    decidirAjuste(actual, yaExiste, leido.version, total, idIntento).also {
                        if (it is DecisionAjuste.Aplicar) {
                            transaccion.guardarEstado(referencia, it.estado)
                            transaccion.set(comprobante, mapOf("version" to it.estado.version))
                        }
                    }
                }.await()
            }
            when (decision) {
                // La versión no cambió entre el paso 1 y la escritura: saldo y lista son de esa versión
                is DecisionAjuste.Aplicar -> return EfectivoConfirmado(saldo, lista, total, leido.descuentos)
                DecisionAjuste.YaAplicado -> return leerConfirmado(uid)
                DecisionAjuste.VersionCambiada -> Unit
            }
        }
        throw ErrorRemoto(EFECTIVO_CAMBIANDO)
    }

    // Lee saldo, movimientos y ajustes; solo los da por buenos si la versión no cambió entre medias
    private suspend fun leerConfirmado(uid: String): EfectivoConfirmado {
        val referencia = referenciaEstado(firestore, uid)
        repeat(INTENTOS_AJUSTE) {
            val antes = llamadaRemota { leerEstado(referencia.get(Source.SERVER).await()) }
            val saldo = saldos.cargar(uid) ?: throw ErrorRemoto(SIN_SALDO_INICIAL)
            val lista = movimientos.cargar(uid)
            val despues = llamadaRemota { leerEstado(referencia.get(Source.SERVER).await()) }
            if (antes.version == despues.version) {
                return EfectivoConfirmado(saldo, lista, despues.ajustes, despues.descuentos)
            }
        }
        throw ErrorRemoto(EFECTIVO_CAMBIANDO)
    }
}
