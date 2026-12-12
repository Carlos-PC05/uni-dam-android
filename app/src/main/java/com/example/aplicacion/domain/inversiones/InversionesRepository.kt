package com.example.aplicacion.domain.inversiones

interface InversionesRepository {
    suspend fun cargar(uid: String): List<Inversion>
    suspend fun crear(uid: String, inversion: Inversion): Inversion
    suspend fun actualizar(uid: String, inversion: Inversion, idOperacion: String): Inversion
    suspend fun cambiarValoracion(uid: String, inversionId: String, cambio: CambioValoracion): Inversion
    suspend fun eliminar(uid: String, inversion: Inversion, idOperacion: String)
}
