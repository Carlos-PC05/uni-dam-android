# Estadísticas de gastos y flujo mensual

Cubre **RF-24** (gastos por categoría del mes), **RF-25** (ingresos y gastos de
los últimos doce meses) y las comprobaciones de estado y accesibilidad
**RT-07**, **RT-08** y **RT-11**.

La pantalla se abre desde **Inicio** con **Ver estadísticas** y se apoya en los
movimientos cotidianos que ya gestiona la aplicación. No crea documentos ni
colecciones nuevas en Firestore.

## Solución de gráficos

Se reutiliza **compose-charts 1.0.0**, la dependencia que ya usaba el gráfico de
flujo de caja de Inicio. El componente `ColumnChart` permite:

- pintar una barra por categoría en el mes elegido;
- agrupar dos barras por mes (ingresos y gastos) en la serie de doce meses;
- mostrar etiquetas de mes o de categoría sin escribir un gráfico propio.

No se añade otra librería porque el MVP no necesita zoom, selección de rangos,
animaciones configurables ni exportación. Se desactivan las ayudas que no
aportan a esta pantalla (indicadores, rejilla, línea cero, popups y etiqueta
auxiliar) para dejar más espacio a las barras en el teléfono. Tampoco se usa
`Canvas` a medida porque habría que reimplementar etiquetas, animación y
accesibilidad sin mejorar el resultado.

## Cálculo

La lógica está en
`app/src/main/java/com/example/aplicacion/domain/efectivo/Estadisticas.kt`.

### Gastos por categoría

- Se usa el mes elegido con el selector.
- Se excluye `CategoriaMovimiento.INGRESO`: los ingresos no son gasto.
- Solo aparecen categorías con importe mayor que cero, ordenadas de mayor a
  menor gasto.
- Se suman todos los movimientos no-ingreso del mes elegido, igual que
  `resumirEfectivo`, aunque alguno esté fechado después de hoy: así ambos totales
  coinciden aunque haya un desfase de zona horaria entre dispositivos.
- `totalGastos` coincide con el campo `gastos` de `resumirEfectivo` para ese
  mismo mes.
- Si no hay gastos, la pantalla muestra un estado vacío legible en lugar de un
  gráfico con todas las barras a cero.

### Serie de doce meses

- Termina siempre en el mes de **hoy**: incluye el mes actual y los once
  anteriores, aunque el usuario esté consultando otro mes en la primera
  sección.
- Los meses sin movimientos se rellenan con `BigInteger.ZERO`.
- El mes actual es parcial: se ignoran los movimientos con fecha posterior a
  hoy. Este corte no se aplica al desglose por categorías, que suma el mes
  completo como el resumen de Inicio. La validación de movimientos ya impide
  fechas futuras, pero el cálculo no depende de esa regla.
- El cambio de año se resuelve con `YearMonth.minusMonths`, así que la serie
  atraviesa diciembre/enero sin casos especiales.

### Importes y flujo cotidiano

- Los importes se guardan en céntimos y se agregan con `BigInteger`, igual que
  el resto del efectivo. Solo se convierten a `Double` para la escala visual de
  las barras; las cifras exactas se muestran en euros en las listas y tablas.
- Inversiones, ajustes de efectivo y deuda no forman parte de esta pantalla:
  no son movimientos cotidianos de ingreso o gasto. Las compras de inversiones
  ya se descuentan del efectivo por otra vía y los ajustes corrigen el efectivo
  sin alterar el flujo.

## Interfaz, estados y accesibilidad

- Movimientos e inversiones se consultan por separado. Cada sección muestra su
  propio estado **Cargando**, **Error** con **Reintentar** o sus datos; si falla
  una consulta, la otra sigue visible.
- El selector de mes solo recalcula la sección de movimientos: no vuelve a
  consultar el servidor.
- Al volver a entrar en la pantalla se recargan los movimientos, de modo que
  los cambios hechos en Movimientos se reflejan sin reiniciar la aplicación.
- En teléfono se usa una columna; a partir de 720 dp (ajustados por el tamaño
  de letra del sistema) se usan dos columnas. Todo el contenido es desplazable.
- Cada gráfico lleva una descripción breve y los importes exactos están en
  listas o tablas accesibles. Las categorías se identifican por nombre y
  cantidad, no solo por color; la serie tiene leyenda **Ingresos/Gastos** y una
  tabla con los doce meses.
- Las etiquetas de ambos gráficos usan el color de texto del tema para no quedar
  en negro sobre la tarjeta oscura. La serie mensual reserva espacio para las
  doce etiquetas; con letra grande o una pantalla estrecha, el gráfico se puede
  desplazar en horizontal en lugar de amontonar o recortar los meses.
- Si no hay ingresos ni gastos en la serie, se mantiene el aviso y la tabla
  muestra igualmente las doce filas a cero, como pide RF-25.
- La pantalla explica que el flujo cotidiano no incluye inversiones, ajustes ni
  deuda, y que los ingresos no cuentan como gasto.

## Pruebas

`app/src/test/java/com/example/aplicacion/domain/efectivo/EstadisticasTest.kt`
comprueba:

- exclusión de ingresos y coincidencia del total con `resumirEfectivo`;
- coincidencia con Inicio aunque haya movimientos del mes posteriores a hoy,
  manteniendo el corte de la serie;
- doce meses, ceros, mes actual parcial y límites de año;
- estado vacío;
- precisión con importes mayores que `Long`;
- un mes elegido fuera de la serie.

`app/src/test/java/com/example/aplicacion/ui/estadisticas/EstadisticasViewModelTest.kt`
comprueba la carga conjunta, los errores independientes y el reintento de cada
sección, el cambio de mes sin nueva consulta y el cambio de usuario.

```powershell
.\gradlew.bat :app:testDebugUnitTest
```

## Demostración reproducible

Usa una cuenta de prueba nueva y las reglas de este repositorio.

1. En **Inicio**, guarda un saldo inicial de **1.000,00 €**.
2. Registra un ingreso de **500,00 €** y gastos de **200,00 €** en **Comida** y
   **50,00 €** en **Transporte**, todos con la fecha de hoy.
3. Pulsa **Ver estadísticas**:
   - **Gastos por categoría** muestra Comida **200,00 €**, Transporte
     **50,00 €** y total **250,00 €**. El ingreso no aparece.
   - **Ingresos y gastos** muestra el mes actual con **+500,00 €** de ingresos y
     **250,00 €** de gastos; los once meses anteriores están a cero.
4. Elige el mes anterior en el selector: la lista de categorías queda vacía y la
   serie de doce meses no cambia.
5. Vuelve a Inicio, abre **Movimientos**, edita el gasto de Comida a
   **250,00 €** y entra otra vez en **Estadísticas**: Comida muestra
   **250,00 €**, el total **300,00 €** y el mes actual de la serie pasa a
   **300,00 €** de gastos.
6. Con una cuenta sin movimientos, comprueba que **Gastos por categoría**
   muestra su estado vacío y que **Ingresos y gastos** mantiene el aviso pero
   muestra las doce filas a cero. En modo avión al abrir la pantalla aparecen
   los errores de movimientos e inversiones; **Reintentar movimientos** y
   **Reintentar inversiones** recuperan cada sección sin cerrar la sesión.
7. Prueba en el emulador de teléfono y en una ventana o tableta ancha: la
   pantalla pasa de una a dos columnas y no se cortan importes ni acciones.
