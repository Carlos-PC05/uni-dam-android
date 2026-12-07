package com.example.aplicacion.data.repository

interface EfectivoRepository {

    // Suma de todos los ajustes guardados, en céntimos; 0 si nunca se ha ajustado
    suspend fun cargarAjustes(uid: String): Long

    /**
     * Guarda como ajuste la diferencia entre [real] y el efectivo calculado justo antes de guardar.
     * Devuelve la nueva suma de ajustes. Reintentar con el mismo [idIntento] no lo aplica dos veces.
     */
    suspend fun ajustar(uid: String, real: Long, idIntento: String): Long
}
