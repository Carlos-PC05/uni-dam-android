package com.example.aplicacion.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

internal val PaletaClara = lightColorScheme(
    primary = Color(0xFF1C513F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE9DF),
    onPrimaryContainer = Color(0xFF202922),
    secondary = Color(0xFF5C6250),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE9E9DE),
    onSecondaryContainer = Color(0xFF202922),
    tertiary = Color(0xFF795521),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFF3E4C8),
    onTertiaryContainer = Color(0xFF382A12),
    background = Color(0xFFF6F3E8),
    onBackground = Color(0xFF202922),
    surface = Color(0xFFF6F3E8),
    onSurface = Color(0xFF202922),
    surfaceVariant = Color(0xFFE9E9DE),
    onSurfaceVariant = Color(0xFF4A544A),
    surfaceContainerLow = Color(0xFFFFFCF3),
    surfaceContainer = Color(0xFFEFECE0),
    surfaceContainerHigh = Color(0xFFE8E5D8),
    surfaceContainerHighest = Color(0xFFDFDDCF),
    outline = Color(0xFF6B7468),
    outlineVariant = Color(0xFFD4D5C7),
    surfaceTint = Color(0xFF1C513F),
    inverseSurface = Color(0xFF173C30),
    inverseOnSurface = Color(0xFFF8F3E6),
    inversePrimary = Color(0xFFB4DCBF)
)

internal val PaletaOscura = darkColorScheme(
    primary = Color(0xFFAFE2C1),
    onPrimary = Color(0xFF183C2E),
    primaryContainer = Color(0xFF254539),
    onPrimaryContainer = Color(0xFFDAF2E0),
    secondary = Color(0xFFC4CFB5),
    onSecondary = Color(0xFF303929),
    secondaryContainer = Color(0xFF333F35),
    onSecondaryContainer = Color(0xFFF0EFE5),
    tertiary = Color(0xFFE6C68E),
    onTertiary = Color(0xFF3F2B09),
    tertiaryContainer = Color(0xFF4B381A),
    onTertiaryContainer = Color(0xFFF3E4C8),
    background = Color(0xFF181F1B),
    onBackground = Color(0xFFF0EFE5),
    surface = Color(0xFF181F1B),
    onSurface = Color(0xFFF0EFE5),
    surfaceVariant = Color(0xFF29332C),
    onSurfaceVariant = Color(0xFFC5CCBF),
    surfaceContainerLow = Color(0xFF202A24),
    surfaceContainer = Color(0xFF263129),
    surfaceContainerHigh = Color(0xFF2D3830),
    surfaceContainerHighest = Color(0xFF333F35),
    outline = Color(0xFFA5B1A5),
    outlineVariant = Color(0xFF414F45),
    surfaceTint = Color(0xFFAFE2C1),
    inverseSurface = Color(0xFFF0EFE5),
    inverseOnSurface = Color(0xFF173C30),
    inversePrimary = Color(0xFF225540)
)

// El saldo mantiene un panel verde también con el sistema en modo oscuro.
internal val FondoSaldo = Color(0xFF173C30)
internal val TextoSaldo = Color(0xFFF8F3E6)
internal val BordeSaldo = Color(0xFF709780)
