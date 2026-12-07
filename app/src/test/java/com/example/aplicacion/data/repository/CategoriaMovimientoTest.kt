package com.example.aplicacion.data.repository

import com.example.aplicacion.domain.efectivo.CategoriaMovimiento
import org.junit.Assert.assertEquals
import org.junit.Test

class CategoriaMovimientoTest {
    @Test
    fun leeCategoriasActualesYAnteriores() {
        val anteriores = listOf("INCOME", "LEISURE", "HOUSING", "FOOD", "TRANSPORT", "HEALTH", "OTHER")
        CategoriaMovimiento.entries.forEachIndexed { indice, categoria ->
            assertEquals(categoria, leerCategoria(anteriores[indice]))
            assertEquals(categoria, leerCategoria(categoria.name))
        }
    }
}
