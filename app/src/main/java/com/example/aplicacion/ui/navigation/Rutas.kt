package com.example.aplicacion.ui.navigation

import android.net.Uri
import com.example.aplicacion.R

object Rutas {
    const val LOGIN = "login"
    const val REGISTRO = "registro"
    const val INICIO = "inicio"
    const val ESTADISTICAS = "estadisticas"
    const val MOVIMIENTOS = "movimientos"
    const val ID_MOVIMIENTO = "idMovimiento"
    const val DETALLE_MOVIMIENTO = "$MOVIMIENTOS/{$ID_MOVIMIENTO}"
    const val INVERSIONES = "inversiones"
    const val ID_INVERSION = "idInversion"
    const val DETALLE_INVERSION = "$INVERSIONES/{$ID_INVERSION}"
    const val AJUSTES = "ajustes"

    fun detalleMovimiento(id: String): String = "$MOVIMIENTOS/${Uri.encode(id)}"
    fun detalleInversion(id: String): String = "$INVERSIONES/${Uri.encode(id)}"
}

data class Seccion(
    val ruta: String,
    val titulo: String,
    val icono: Int
)

// BARRA DE NAVEGACIÓN
val SECCIONES = listOf(
    Seccion(Rutas.INICIO, "Inicio", R.drawable.ic_inicio),
    Seccion(Rutas.MOVIMIENTOS, "Movimientos", R.drawable.ic_movimientos),
    Seccion(Rutas.INVERSIONES, "Inversiones", R.drawable.ic_inversiones),
    Seccion(Rutas.AJUSTES, "Perfil", R.drawable.ic_perfil)
)
