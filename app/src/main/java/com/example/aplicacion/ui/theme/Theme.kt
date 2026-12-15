package com.example.aplicacion.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val Formas = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp)
)

private val ImportePositivoClaro = Color(0xFF007248)
private val ImportePositivoOscuro = Color(0xFFA8E6AD)
private val LocalImportePositivo = staticCompositionLocalOf { ImportePositivoClaro }

internal val colorImportePositivo: Color
    @Composable get() = LocalImportePositivo.current

@Composable
fun AplicacionTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(
        LocalImportePositivo provides if (darkTheme) ImportePositivoOscuro else ImportePositivoClaro
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) PaletaOscura else PaletaClara,
            typography = Tipografia,
            shapes = Formas,
            content = content
        )
    }
}
