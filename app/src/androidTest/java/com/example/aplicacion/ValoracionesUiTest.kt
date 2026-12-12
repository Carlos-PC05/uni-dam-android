package com.example.aplicacion

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.aplicacion.domain.inversiones.Inversion
import com.example.aplicacion.domain.inversiones.TipoActivo
import com.example.aplicacion.domain.inversiones.Valoracion
import com.example.aplicacion.ui.componentes.formatearFecha
import com.example.aplicacion.ui.inversiones.DialogoValoracion
import com.example.aplicacion.ui.inversiones.FormularioValoracion
import com.example.aplicacion.ui.inversiones.HistorialValoraciones
import com.example.aplicacion.ui.theme.AplicacionTheme
import java.time.LocalDate
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ValoracionesUiTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun laInicialSeEditaConFechaFijaYSoloLaPosteriorSePuedeBorrar() {
        val compra = LocalDate.now().minusDays(2)
        val inicial = Valoracion(compra.toEpochDay().toString(), compra, 40_000L)
        val posterior = Valoracion("posterior", compra.plusDays(1), 45_000L)
        val inversion = Inversion("id", "Fondo", TipoActivo.FONDOS, compra, 40_000L,
            valoraciones = listOf(inicial, posterior))
        compose.setContent {
            var formulario by remember { mutableStateOf<FormularioValoracion?>(null) }
            AplicacionTheme {
                HistorialValoraciones(
                    inversion = inversion,
                    habilitado = true,
                    onAnadir = {},
                    onEditar = { formulario = FormularioValoracion(inversion.id, it, it.fecha, "400,00", false) },
                    onEliminar = {}
                )
                formulario?.let {
                    DialogoValoracion(it, compra, {}, {}, { formulario = null }, {})
                }
            }
        }

        val fechaCompra = formatearFecha(compra)
        compose.onNodeWithContentDescription("Eliminar valoración del $fechaCompra").assertDoesNotExist()
        compose.onNodeWithContentDescription("Eliminar valoración del ${formatearFecha(posterior.fecha)}")
            .assertIsDisplayed()
        compose.onNodeWithContentDescription("Editar valoración del $fechaCompra").performClick()
        compose.onNodeWithText("Editar valoración inicial").assertIsDisplayed()
        compose.onNodeWithText("Fecha de compra · $fechaCompra").assertIsDisplayed()
        compose.onNodeWithText("Fecha · $fechaCompra").assertDoesNotExist()
    }
}
