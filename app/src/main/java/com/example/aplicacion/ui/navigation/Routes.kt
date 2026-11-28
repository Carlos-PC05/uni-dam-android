package com.example.aplicacion.ui.navigation

import kotlinx.serialization.Serializable

/** Destinos tipados del acceso y de la navegación principal. */
@Serializable object Login
@Serializable object Register
@Serializable object Home
@Serializable object Movements
@Serializable object Investments
@Serializable object Settings
@Serializable object NewMovement
@Serializable data class EditMovement(val id: String)
@Serializable object NewInvestment
@Serializable data class InvestmentDetail(val id: String)
