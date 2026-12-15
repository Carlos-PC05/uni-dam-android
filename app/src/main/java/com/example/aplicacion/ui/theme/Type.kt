package com.example.aplicacion.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val Base = Typography()

internal val Tipografia = Base.copy(
    displaySmall = Base.displaySmall.copy(
        fontSize = 40.sp,
        lineHeight = 48.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineMedium = Base.headlineMedium.copy(fontWeight = FontWeight.Medium),
    titleLarge = Base.titleLarge.copy(fontWeight = FontWeight.Medium),
    titleMedium = Base.titleMedium.copy(fontFeatureSettings = "tnum"),
    bodyLarge = Base.bodyLarge.copy(fontFeatureSettings = "tnum"),
    bodyMedium = Base.bodyMedium.copy(fontFeatureSettings = "tnum"),
    bodySmall = Base.bodySmall.copy(fontFeatureSettings = "tnum")
)
