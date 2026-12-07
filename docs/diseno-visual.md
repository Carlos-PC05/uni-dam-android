# Dirección visual de la app

## Acuerdos

- El tema de Material 3 en Jetpack Compose tendrá una paleta verde propia, inspirada en los billetes de dólar. La paleta de marca será independiente de los colores dinámicos del dispositivo.
- Inicio será la primera pantalla donde se validará el estilo. La variante A es el punto de partida, con una tarjeta de efectivo protagonista, formas redondeadas y un resumen mensual que muestra ingresos y gastos en dos bloques.
- El verde de marca y el verde de los importes positivos tendrán tonalidades distintas. Los importes conservarán sus signos y el resumen sus etiquetas para que el significado se entienda también sin el color.
- El tema seguirá el ajuste claro u oscuro de Android. Ambos modos conservarán la distribución y la jerarquía de la variante A, con tonos y contrastes adaptados a sus fondos.
- La rama `feat/mejorar-estilos` cubre el rediseño visual de toda la aplicación. Inicio sirve como referencia para aplicar el sistema al resto de pantallas existentes.
- El alcance incluye inicio de sesión, registro, Inicio y saldo inicial, Movimientos y su formulario, Inversiones, Ajustes, navegación y componentes compartidos. Las reglas compartidas servirán de referencia para futuras pantallas y componentes.

[Prototipo de Inicio, variante A](prototipo-inicio.html?variant=a)

## Reglas para nuevas pantallas

- Usa `MaterialTheme.colorScheme` para las superficies, la navegación y los controles. Reserva `primary` y `onPrimary` para la acción o el dato principal. Usa los contenedores suaves para agrupar contenido y sus roles `on…` para el texto.
- Usa `colorImportePositivo` para importes estrictamente positivos sobre fondos neutros. Muestra el signo y la etiqueta del importe. Usa `error` para fallos y validación de formularios.
- Usa `headlineMedium` para títulos de pantalla, `titleLarge` para secciones y `titleMedium` para encabezados dentro de ellas. Reserva `displaySmall` para la cifra protagonista.
- Usa las formas del tema. Las esquinas pequeñas, medianas y grandes son de 12, 16 y 24 dp. Como referencia, Inicio usa 24 dp de margen, 16 dp para separar secciones y 12 dp entre tarjetas relacionadas.
- Reutiliza los campos, botones y el selector de mes compartidos. Deja que el texto pueda saltar de línea y que la vista pueda desplazarse en formularios y estados largos.
- Comprueba cada vista con las dos paletas, texto ampliado y a ambos lados del umbral de navegación de 600 dp. Recorre los estados de carga, error y vacío que correspondan.

Los flujos actuales se conservan. Inversiones mantiene su estado pendiente dentro del tema común.
