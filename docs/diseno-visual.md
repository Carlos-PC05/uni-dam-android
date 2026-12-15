# Dirección visual de la app

La interfaz usa Material 3 en Jetpack Compose. El diseño combina la jerarquía editorial de NerdWallet con la identidad verde acordada para la app. La paleta de marca es fija y el tema sigue el modo claro u oscuro de Android.

## Reglas para nuevas pantallas

- Centra el contenido en una columna con márgenes simétricos. Usa 24 dp de margen como punto de partida y limita el ancho de formularios y listas. En Inicio, el saldo y el resumen aparecen en paralelo cuando hay espacio suficiente para ambos.
- Usa `headlineMedium` para títulos, `titleLarge` para secciones y `titleMedium` para datos destacados. Reserva `displaySmall` para cifras protagonistas. Usa las formas del tema en botones y contenedores.
- Usa `MaterialTheme.colorScheme` para superficies y controles y acompaña cada fondo con su rol de texto. La tarjeta de efectivo usa verde bosque y lima. Emplea `colorImportePositivo` para importes positivos sobre fondos compatibles y `error` para fallos. Mantén visibles los signos y etiquetas.
- Reutiliza campos, botones y el selector mensual. El selector muestra el mes elegido y permite recorrer los años anteriores. Verifica los estados de carga, error y vacío y revisa que el contenido pueda ajustarse con texto ampliado.
- Conserva la barra inferior en pantallas compactas y la navegación lateral desde 600 dp. La etiqueta de Perfil acompaña siempre al icono de persona.

## Flujos aplicados

- Bienvenida ofrece iniciar sesión o crear cuenta y se descarta al continuar. La recuperación de contraseña parte de Inicio de sesión. El ojo dentro de los campos permite mostrar u ocultar el valor.
- Inicio muestra el efectivo disponible y el flujo de caja de un mes. ComposeCharts representa ingresos y gastos en la misma escala. Las cantidades exactas se leen debajo de las barras.
- Movimientos sitúa el botón de alta junto al encabezado y abre el formulario en una vista propia. Las filas alinean la categoría y fecha a la izquierda y el importe a la derecha.
- Inversiones reúne la distribución por tipo, el listado de registros y su detalle con historial de valoraciones y evolución mensual. Perfil agrupa los datos de cuenta, el recordatorio diario local y el cierre de sesión.

## Prototipo y referencias

El recorrido de revisión se abre localmente en `docs/agents/prototipos/index.html`. La composición se apoya en [NerdWallet en getdesign.md](https://getdesign.md/nerdwallet/design-md) y en patrones de las [plantillas de apps de Design.md Pro](https://getdesign.md/design-md-pro?start=app).
