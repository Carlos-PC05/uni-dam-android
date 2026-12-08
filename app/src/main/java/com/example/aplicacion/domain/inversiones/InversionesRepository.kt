package com.example.aplicacion.domain.inversiones

interface InversionesRepository {
    suspend fun cargar(uid: String): List<Inversion>
    suspend fun crear(uid: String, inversion: Inversion): Inversion
}
