package com.example.aplicacion.data.repository

import com.example.aplicacion.domain.efectivo.SaldoInicial

interface SaldoRepository {

    // null si el usuario todavía no lo ha configurado
    suspend fun cargar(uid: String): SaldoInicial?

    // Devuelve el saldo confirmado; si ya existía, devuelve el existente sin sobrescribirlo
    suspend fun crear(uid: String, saldo: SaldoInicial): SaldoInicial
}
