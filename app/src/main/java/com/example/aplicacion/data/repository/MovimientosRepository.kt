package com.example.aplicacion.data.repository

import com.example.aplicacion.domain.efectivo.Movimiento

interface MovimientosRepository {
    suspend fun cargar(uid: String): List<Movimiento>

    /** Devuelve el movimiento confirmado para el mismo identificador, incluso al reintentar. */
    suspend fun crear(uid: String, movimiento: Movimiento): Movimiento
}
