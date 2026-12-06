package com.example.aplicacion.data.repository

import com.example.aplicacion.model.Movimiento
import kotlinx.coroutines.flow.SharedFlow

interface MovimientoRepository {

    val cambios: SharedFlow<String>

    suspend fun listar(uid: String): List<Movimiento>

    // Devuelve el movimiento confirmado; si ese id ya existía, devuelve el existente sin duplicar
    suspend fun crear(uid: String, movimiento: Movimiento): Movimiento
}
