---
name: "Mis finanzas"
description: "Cuaderno financiero editorial, con marfil, tinta verde y tablas claras."
colors:
  primary: "#1C513F"
  on-primary: "#FFFFFF"
  selection: "#DCE9DF"
  secondary: "#5C6250"
  secondary-container: "#E9E9DE"
  amber: "#795521"
  amber-container: "#F3E4C8"
  paper: "#F6F3E8"
  paper-raised: "#FFFCF3"
  paper-container: "#EFECE0"
  paper-container-high: "#E8E5D8"
  paper-container-highest: "#DFDDCF"
  ink: "#202922"
  ink-muted: "#4A544A"
  rule: "#6B7468"
  rule-soft: "#D4D5C7"
  balance: "#173C30"
  balance-ink: "#F8F3E6"
  balance-rule: "#709780"
  positive: "#007248"
  dark-primary: "#AFE2C1"
  dark-on-primary: "#183C2E"
  dark-selection: "#254539"
  dark-secondary: "#C4CFB5"
  dark-secondary-container: "#333F35"
  dark-amber: "#E6C68E"
  dark-amber-container: "#4B381A"
  dark-paper: "#181F1B"
  dark-paper-raised: "#202A24"
  dark-paper-container: "#263129"
  dark-paper-container-high: "#2D3830"
  dark-ink: "#F0EFE5"
  dark-ink-muted: "#C5CCBF"
  dark-rule: "#A5B1A5"
  dark-rule-soft: "#414F45"
  dark-positive: "#A8E6AD"
typography:
  display-small:
    fontFamily: "Source Serif 4, Georgia, serif"
    fontSize: "42px"
    fontWeight: 400
    lineHeight: "50px"
    letterSpacing: "-0.8px"
  headline-large:
    fontFamily: "Source Serif 4, Georgia, serif"
    fontSize: "46px"
    fontWeight: 400
    lineHeight: "52px"
    letterSpacing: "-0.9px"
  headline-medium:
    fontFamily: "Source Serif 4, Georgia, serif"
    fontSize: "34px"
    fontWeight: 400
    lineHeight: "40px"
    letterSpacing: "-0.6px"
  title-large:
    fontFamily: "Source Serif 4, Georgia, serif"
    fontSize: "22px"
    fontWeight: 400
    lineHeight: "28px"
  title-medium:
    fontFamily: "Roboto, system-ui, sans-serif"
    fontSize: "16px"
    fontWeight: 600
    lineHeight: "24px"
    letterSpacing: "0.15px"
  body-large:
    fontFamily: "Roboto, system-ui, sans-serif"
    fontSize: "16px"
    fontWeight: 400
    lineHeight: "24px"
    letterSpacing: "0.5px"
  body-medium:
    fontFamily: "Roboto, system-ui, sans-serif"
    fontSize: "14px"
    fontWeight: 400
    lineHeight: "20px"
    letterSpacing: "0.25px"
  body-small:
    fontFamily: "Roboto, system-ui, sans-serif"
    fontSize: "12px"
    fontWeight: 400
    lineHeight: "16px"
    letterSpacing: "0.4px"
  label-small:
    fontFamily: "Roboto, system-ui, sans-serif"
    fontSize: "11px"
    fontWeight: 500
    lineHeight: "16px"
    letterSpacing: "0px"
  label-large:
    fontFamily: "Roboto, system-ui, sans-serif"
    fontSize: "14px"
    fontWeight: 600
    lineHeight: "20px"
    letterSpacing: "0.1px"
rounded:
  small: "8px"
  medium: "12px"
  large: "16px"
spacing:
  tight: "4px"
  compact: "8px"
  inline: "12px"
  row: "16px"
  panel: "20px"
  gutter: "24px"
components:
  balance-panel:
    backgroundColor: "{colors.balance}"
    textColor: "{colors.balance-ink}"
    typography: "{typography.display-small}"
    rounded: "{rounded.large}"
    padding: "{spacing.panel}"
  button-balance:
    backgroundColor: "{colors.balance-ink}"
    textColor: "{colors.balance}"
    typography: "{typography.label-large}"
    rounded: "{rounded.small}"
  button-primary:
    backgroundColor: "{colors.primary}"
    textColor: "{colors.on-primary}"
    typography: "{typography.label-large}"
    rounded: "{rounded.small}"
  button-outlined:
    textColor: "{colors.primary}"
    typography: "{typography.label-large}"
    rounded: "{rounded.small}"
  button-text:
    textColor: "{colors.primary}"
    typography: "{typography.label-large}"
  input-outlined:
    textColor: "{colors.ink}"
    typography: "{typography.body-large}"
    rounded: "{rounded.small}"
  navigation:
    backgroundColor: "{colors.paper-raised}"
    typography: "{typography.label-small}"
  sign-chip-selected:
    backgroundColor: "{colors.secondary-container}"
    textColor: "{colors.ink}"
  statistics-section:
    backgroundColor: "{colors.paper-raised}"
    rounded: "{rounded.large}"
    padding: "{spacing.panel}"
  table-heading:
    textColor: "{colors.ink-muted}"
    typography: "{typography.label-large}"
---

## Overview

**Creative North Star: "Cuaderno financiero editorial, con marfil, tinta verde y tablas claras."**

El diseño toma del cuaderno financiero el papel cálido, los filetes y la lectura por columnas. En Inicio, un panel verde reúne el efectivo disponible y el acceso al registro. Debajo, el patrimonio y el flujo mensual ocupan zonas propias.

La serif da peso a títulos e importes destacados. La tipografía del sistema mantiene la lectura ágil en tablas, formularios y navegación. Las superficies planas y las separaciones cortas sostienen la jerarquía entre secciones.

**Key Characteristics:**

- Marfil de día, fondo verde carbón de noche y panel de efectivo verde profundo en ambos modos.
- Títulos en serif, cifras tabulares e importes alineados con el borde final de las tablas.
- Controles nativos de Material 3 y marca vectorial propia.

## Colors

- **Primary.** Verde tinta para acciones y enlaces, y un verde más suave en el indicador de la sección activa. En modo oscuro, el verde claro mantiene legibles las acciones.
- **Balance.** El verde profundo identifica el efectivo y la tarjeta de bienvenida. El marfil de la numeración se convierte en el fondo del botón de registro dentro del panel.
- **Neutral.** El fondo marfil y la superficie clara elevada un tono construyen las capas de papel. En modo oscuro se usan fondos verdosos y texto marfil. Los filetes se ajustan a cada paleta.
- **Secondary.** El oliva y sus fondos acompañan selecciones de apoyo, como el selector de signo.
- **Tertiary.** El ocre distingue los gastos en el flujo y aporta un segundo tono a los gráficos.
- **Datos y estados.** Los importes positivos usan su propio verde. La deuda y los errores usan el color de error de Material. La interfaz mantiene signos, etiquetas y mensajes junto al color.

**Regla de la tinta verde.** Reserva el panel verde profundo para la apertura de la app y el efectivo disponible.

## Typography

Source Serif 4 Regular va incluida en la aplicación bajo SIL Open Font License. Los controles y el texto secundario heredan la tipografía sans serif de Material 3. En los tokens de vista web, los píxeles representan el valor nominal que Compose expresa en sp para tipos y en dp para geometría.

- El estilo headlineLarge presenta el nombre en Bienvenida, headlineMedium encabeza pantallas y titleLarge identifica secciones.
- El estilo displaySmall destaca el importe del efectivo. titleMedium, los estilos de cuerpo y esa cifra destacada activan números tabulares.
- El estilo labelLarge da énfasis a encabezados de tabla y acciones. Conserva la escritura natural en las etiquetas.

**Regla de las cifras alineadas.** Usa números tabulares y alinea los importes al borde final en filas comparables.

## Layout

La navegación se sitúa abajo en ventanas compactas y pasa al lateral desde 600 dp de ancho. Conserva icono y etiqueta en ambos formatos y usa las transiciones nativas de navegación. Las etiquetas usan una línea para mantener estable la barra inferior. El contenido de Inicio se centra con un máximo de 760 dp y márgenes laterales de 24 dp. Patrimonio y flujo mensual se disponen en columnas hermanas cuando su contenedor alcanza 640 dp multiplicados por el factor de escala de fuente. Las vistas de formulario y detalle usan límites de ancho más estrechos.

## Elevation & Depth

Los cambios de superficie y los filetes de un dp separan bloques y filas. La navegación inferior usa elevación tonal cero. Los cuadros de diálogo conservan la presentación de Material 3.

## Shapes

Los radios de 8 dp en controles y de 12–16 dp en superficies dejan área para los datos. Los indicadores y controles con formas propias de Material conservan su silueta nativa. La aplicación incluye una marca vectorial propia, su versión para el lanzador y una familia de iconos vectoriales para destinos y acciones.

## Components

- **Panel de efectivo.** Superficie verde, etiqueta breve, cifra serif, filete y un botón marfil que ocupa todo el ancho. El botón conserva un alto mínimo de 48 dp.
- **Botones.** El botón relleno sostiene la acción principal, el contorneado ofrece una segunda opción en Bienvenida y el botón de texto enlaza con otras consultas. Durante el guardado, el botón compartido muestra progreso y deshabilita la acción.
- **Campos y selector de signo.** Los campos contorneados mantienen una etiqueta visible y muestran ayuda o error junto al campo. Los chips Material explicitan «Positivo (+)» y «Negativo (−)».
- **Navegación.** Las cuatro secciones principales conservan icono y etiqueta. Un indicador de color identifica la sección activa.
- **Tablas y secciones.** Las tablas separan encabezados y filas con filetes. Las secciones de estadísticas usan una superficie clara con borde fino y espacio interior para el título y el dato o gráfico.

## Do's and Don'ts

- Usa el panel de efectivo y su botón como primer punto de lectura en Inicio.
- Mantén visibles los signos y las etiquetas que explican cada importe.
- Conserva las etiquetas de campo y los mensajes de ayuda o error cerca de la entrada.

- Evita convertir las filas de datos en tarjetas independientes.
- Evita usar solo el color para comunicar el signo o un estado financiero.
- Evita aplicar la serif a todos los controles y textos de apoyo.
