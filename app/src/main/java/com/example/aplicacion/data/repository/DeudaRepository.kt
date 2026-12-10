package com.example.aplicacion.data.repository

interface DeudaRepository {
    suspend fun cargar(uid: String): Long
    suspend fun guardar(uid: String, centimos: Long): Long
}