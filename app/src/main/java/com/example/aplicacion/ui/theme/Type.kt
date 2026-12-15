package com.example.aplicacion.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.aplicacion.R

private val Base = Typography()
private val SerifEditorial = FontFamily(Font(R.font.source_serif_4_regular))

internal val Tipografia = Base.copy(
    displaySmall = Base.displaySmall.copy(
        fontFamily = SerifEditorial,
        fontSize = 42.sp,
        lineHeight = 50.sp,
        letterSpacing = (-0.8).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineLarge = Base.headlineLarge.copy(
        fontFamily = SerifEditorial,
        fontSize = 46.sp,
        lineHeight = 52.sp,
        letterSpacing = (-0.9).sp
    ),
    headlineMedium = Base.headlineMedium.copy(
        fontFamily = SerifEditorial,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.6).sp
    ),
    titleLarge = Base.titleLarge.copy(fontFamily = SerifEditorial),
    titleMedium = Base.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
    labelLarge = Base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    bodyLarge = Base.bodyLarge.copy(fontFeatureSettings = "tnum"),
    bodyMedium = Base.bodyMedium.copy(fontFeatureSettings = "tnum"),
    bodySmall = Base.bodySmall.copy(fontFeatureSettings = "tnum")
)
