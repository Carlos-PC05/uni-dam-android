package com.example.aplicacion.data.repository

import com.example.aplicacion.domain.efectivo.Movimiento

interface MovimientosRepository {
    suspend fun cargar(uid: String): List<Movimiento>

    /** Devuelve el movimiento confirmado para el mismo identificador, incluso al reintentar. */
    suspend fun crear(uid: String, movimiento: Movimiento): Movimiento

    /** Reemplaza un movimiento existente; falla con [ErrorRemoto] si ya no existe. */
    suspend fun actualizar(uid: String, movimiento: Movimiento): Movimiento

    /** Elimina el movimiento; repetirlo no es un error aunque ya no exista. */
    suspend fun eliminar(uid: String, id: String)
}
