# Distribución y evolución de inversiones

Cubre **RF-20** (detalle con evolución), **RF-21** (valor total y distribución
por tipo), **RF-26** (distribución actual), **RF-27** (evolución mensual) y
**RF-28** (significado del histórico), junto con las comprobaciones de
adaptación y accesibilidad **RT-08** y **RT-11**.

La información se obtiene de las inversiones y valoraciones que ya gestiona la
aplicación. No se crean documentos ni colecciones nuevas en Firestore.

## Dónde se muestra

- **Inversiones** incluye la **distribución actual** por tipo de activo, con el
  importe y el porcentaje de cada tipo y el valor total.
- **Detalle de una inversión** muestra la **evolución de ese registro** desde su
  primer mes de compra.
- **Estadísticas** añade la **evolución global**, que suma todas las inversiones
  en cada mes.

## Gráficos compartidos con las estadísticas de movimientos

Se reutiliza **compose-charts 1.0.0**, la misma dependencia que usan el gráfico
de Inicio y las estadísticas de gastos. La configuración común de las barras se
extrajo a `ui/componentes/GraficoColumnas.kt`, y la tarjeta de sección a
`ui/componentes/TarjetaSeccion.kt`, para que las pantallas de movimientos e
inversiones no mantengan dos versiones del mismo gráfico.

El componente `ColumnChart` permite pintar una barra por tipo de activo y una
barra por mes. Se desactivan indicadores, rejilla, línea cero, popups y etiqueta
auxiliar, igual que en las estadísticas de movimientos. No se añade otra
librería ni un `Canvas` a medida porque el MVP no necesita zoom, selección de
rangos ni exportación, y los importes exactos se muestran siempre en listas o
tablas.

## Cálculo

La lógica está en
`app/src/main/java/com/example/aplicacion/domain/inversiones/EstadisticasInversiones.kt`.

### Distribución actual

- Se usa la **última valoración registrada** de cada inversión, igual que el
  listado y la ficha; si no hay valoraciones, se usa el importe de compra.
- La distribución **no recorta por la fecha local**: si el dispositivo está en
  otra zona horaria y aún no es el día de la última valoración, la ficha y la
  distribución siguen mostrando el mismo importe. El corte en hoy se reserva para
  la evolución mensual, que necesita cerrar cada mes.
- Las inversiones se agrupan por `TipoActivo`; no se agrupan los registros
  individuales.
- Los porcentajes se calculan con `BigDecimal` y un decimal, redondeando al
  más cercano. Los importes siguen siendo exactos en céntimos.
- Si el total es **cero**, no se calcula ningún porcentaje: la lista de
  distribución queda vacía y la interfaz muestra un estado sin distribución.
  Así nunca se divide por cero.
- Los tipos con valor cero se incluyen con un 0,0 % cuando el total global no
  es cero, para que el usuario vea que el tipo existe pero no aporta valor.
- Se ignoran las valoraciones anteriores a la compra.

### Evolución mensual

- La serie empieza en el **primer mes de compra** registrado y termina en el mes
  actual. No se limita a doce meses.
- En cada mes se aplica la **última valoración conocida al cierre**:
  - antes de la compra, esa inversión aporta cero;
  - desde la compra, aporta la última valoración con fecha igual o anterior al
    último día del mes;
  - el **mes actual** se corta en hoy, porque está en curso.
- Si una inversión todavía no tiene valoraciones, aporta su importe de compra.
- Varias inversiones se suman mes a mes. Un mes sin cambios repite el último
  valor conocido; no se rellena con cero.
- Los importes se agregan con `BigInteger` en céntimos. Solo se convierten a
  `Double` para la escala visual de las barras.
- El gráfico pinta como máximo los últimos doce meses para no saturar las
  etiquetas. La tabla situada debajo recoge **todo** el histórico, desde el
  primer mes de compra.
- Si todos los meses valen cero, no se dibuja un gráfico degenerado: se avisa y
  la tabla muestra los ceros.

### Significado del histórico

- Las valoraciones son **manuales**: las introduce el usuario y no proceden de
  una cotización automática.
- El valor total también aumenta al **registrar nuevas inversiones**, aunque no
  haya ninguna revalorización. Por eso la interfaz no llama rentabilidad al
  crecimiento ni presenta la serie como patrimonio neto histórico.
- La aplicación no calcula plusvalías, rentabilidades ni patrimonios pasados.

## Interfaz, estados y accesibilidad

- Movimientos e inversiones se consultan por separado: cada sección tiene su
  propio estado **Cargando**, **Error** con **Reintentar** o sus datos. Si falla
  una consulta, la otra sigue visible.
- Sin inversiones se muestran estados vacíos legibles. Con total cero, la
  distribución explica que no hay porcentajes que mostrar.
- En teléfono se usa una columna; a partir de 720 dp (ajustados por el tamaño de
  letra del sistema) las dos secciones de movimientos pasan a dos columnas. La
  evolución de inversiones ocupa el ancho completo.
- En el detalle, **Editar**, **Eliminar** y el historial de valoraciones están
  antes de la evolución para no quedar detrás de una tabla de varios años. Si el
  histórico supera doce meses, la tabla usa una lista perezosa con altura
  limitada y desplazamiento propio, y solo compone las filas visibles.
- Cada gráfico lleva una descripción breve y las cifras exactas están en listas
  o tablas accesibles. Los tipos se identifican por nombre, importe y
  porcentaje, no solo por color. Las etiquetas del gráfico mensual de
  inversiones usan el mismo desplazamiento horizontal que el de movimientos
  cuando no caben con letra grande o en pantallas estrechas.
- Los textos explican que las valoraciones son manuales, que las nuevas
  inversiones afectan al total y que la serie no es una medida de rentabilidad.

## Pruebas

`app/src/test/java/com/example/aplicacion/domain/inversiones/EstadisticasInversionesTest.kt`
comprueba:

- compra en enero de 1.000 € y valoración en marzo de 1.100 €: enero y febrero
  valen 1.000 € y marzo 1.100 €;
- agrupación por tipo, suma de varias inversiones y porcentajes;
- total cero sin distribución ni división por cero;
- ceros antes de cada compra y series con varias inversiones;
- distribución con la última valoración aunque sea posterior a hoy, manteniendo
  el corte de la evolución mensual;
- cuenta sin inversiones;
- importes mayores que `Long` sin perder precisión.

`app/src/test/java/com/example/aplicacion/ui/estadisticas/EstadisticasViewModelTest.kt`
comprueba la carga conjunta de movimientos e inversiones, los errores
independientes de cada repositorio, el reintento de una sola sección, el cambio
de mes sin nueva consulta y el cambio de usuario.

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug
```

## Demostración reproducible

Usa una cuenta de prueba nueva y fechas pasadas del año actual.

1. En **Inversiones**, registra **1.000,00 €** en **Acciones** con fecha de
   compra del **10 de enero de 2026**. La compra crea la valoración inicial.
2. Abre su detalle, añade una valoración de **1.100,00 €** con fecha del
   **15 de marzo de 2026** y comprueba:
   - enero y febrero muestran **1.000,00 €**;
   - marzo y los meses siguientes muestran **1.100,00 €**.
3. Vuelve a **Inversiones**: la distribución muestra **Acciones** con
   **1.100,00 €**, **100,0 %** y el total **1.100,00 €**.
4. Registra otra inversión de **500,00 €** en **Fondos** el **10 de abril de
   2026** y añade una valoración de **550,00 €** el **10 de mayo de 2026**.
   La distribución pasa a **Acciones 1.100,00 € (66,7 %)** y **Fondos
   550,00 € (33,3 %)**, con un total de **1.650,00 €**.
5. Abre **Inicio → Ver estadísticas** y comprueba la evolución global:
   - enero: **1.000,00 €**;
   - febrero: **1.000,00 €**;
   - marzo: **1.100,00 €**;
   - abril: **1.600,00 €**;
   - mayo y siguientes: **1.650,00 €**.
6. Edita temporalmente las dos valoraciones a **0,00 €**: Inversiones muestra
   el estado sin distribución porque el total es cero. Restaura después los
   importes.
7. Con una cuenta sin inversiones comprueba los estados vacíos de Inversiones,
   del detalle y de Estadísticas. En modo avión al abrir Estadísticas aparecen
   los errores de movimientos e inversiones; **Reintentar movimientos** y
   **Reintentar inversiones** recuperan cada sección sin cerrar la sesión.
8. Prueba en el emulador de teléfono y en una ventana ancha: la distribución y
   la evolución se adaptan y no se cortan importes, porcentajes ni acciones.
