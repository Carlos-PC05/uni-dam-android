package com.example.aplicacion

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.aplicacion.domain.efectivo.ResumenEfectivo
import com.example.aplicacion.domain.inversiones.Inversion
import com.example.aplicacion.domain.inversiones.TipoActivo
import com.example.aplicacion.domain.inversiones.Valoracion
import com.example.aplicacion.ui.componentes.CampoContrasena
import com.example.aplicacion.ui.componentes.SeccionDistribucionInversiones
import com.example.aplicacion.ui.componentes.SelectorMes
import com.example.aplicacion.ui.componentes.formatearEurosConSigno
import com.example.aplicacion.ui.inicio.GraficoFlujo
import com.example.aplicacion.ui.theme.AplicacionTheme
import java.math.BigInteger
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DisenoFinanzasTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun laDistribucionDibujaSectoresYSeOcultaSiElTotalEsCero() {
        val fecha = LocalDate.of(2025, 12, 1)
        val acciones = Inversion("acciones", "Acciones", TipoActivo.ACCIONES, fecha, 15_000)
        val fondos = Inversion("fondos", "Fondos", TipoActivo.FONDOS, fecha, 5_000)
        val inversiones = mutableStateOf(listOf(acciones, fondos))

        compose.setContent {
            AplicacionTheme {
                SeccionDistribucionInversiones(inversiones.value)
            }
        }

        val grafico = compose.onNodeWithContentDescription("Gráfico circular del valor actual por tipo de activo")
        val imagen = grafico.captureToImage().toPixelMap()
        val izquierda = imagen.width / 4
        val derecha = imagen.width * 3 / 4
        val arriba = imagen.height / 4
        val abajo = imagen.height * 3 / 4
        assertEquals(imagen[derecha, arriba], imagen[izquierda, abajo])
        assertNotEquals(imagen[derecha, arriba], imagen[izquierda, arriba])
        compose.onNodeWithText("75,0 %").assertIsDisplayed()
        compose.onNodeWithText("25,0 %").assertIsDisplayed()

        compose.runOnIdle {
            inversiones.value = listOf(acciones.copy(valoraciones = listOf(Valoracion("cero", fecha, 0))))
        }
        grafico.assertDoesNotExist()
        compose.onNodeWithText("El valor actual total es 0,00 €", substring = true).assertIsDisplayed()
    }

    @Test
    fun muestraYOcultaLaContrasena() {
        compose.setContent {
            AplicacionTheme {
                CampoContrasena("ejemplo", {}, "Contraseña", error = null, habilitado = true)
            }
        }

        compose.onNodeWithContentDescription("Mostrar: Contraseña").performClick()
        compose.onNodeWithContentDescription("Ocultar: Contraseña").performClick()
        compose.onNodeWithContentDescription("Mostrar: Contraseña").assertIsDisplayed()
    }

    @Test
    fun cambiaElMesYActualizaLosImportesDelGrafico() {
        val diciembre = YearMonth.of(2025, 12)
        val noviembre = diciembre.minusMonths(1)
        val ingresos = BigInteger.valueOf(184000)
        val gastos = BigInteger.valueOf(121000)
        compose.setContent {
            var mes by remember { mutableStateOf(diciembre) }
            val hayDatos = mes == diciembre
            AplicacionTheme {
                Column {
                    SelectorMes(mes) { mes = it }
                    GraficoFlujo(
                        ResumenEfectivo(
                            efectivo = BigInteger.ZERO,
                            ingresos = if (hayDatos) ingresos else BigInteger.ZERO,
                            gastos = if (hayDatos) gastos else BigInteger.ZERO
                        )
                    )
                }
            }
        }

        compose.onNodeWithText(formatearEurosConSigno(ingresos)).assertIsDisplayed()
        compose.onNodeWithText(formatearEurosConSigno(gastos.negate())).assertIsDisplayed()
        compose.onNodeWithText("Diciembre 2025").performClick()
        compose.onNodeWithText("Noviembre 2025").performClick()
        compose.onNodeWithText("Noviembre 2025").assertIsDisplayed()
        compose.onNodeWithText(formatearEurosConSigno(ingresos)).assertDoesNotExist()
    }
}
