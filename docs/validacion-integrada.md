# Validación integrada del MVP

Cierra el ticket [15 — Validar navegación, adaptación e integridad del MVP completo](agents/tickets/15-validacion-integrada.md)
(issue #24) cubriendo los requisitos funcionales **RF-01 a RF-31** y técnicos **RT-01 a RT-11** del
[SRS del MVP](SRS.md). Ninguna mejora futura de la sección 8 del SRS se exige como criterio de
aceptación.

## 1. Navegación y paso de parámetros (RT-02)

La aplicación separa la navegación sin sesión (`NavegacionAcceso`) de la navegación autenticada
(`NavegacionPrincipal`), de modo que cerrar sesión descarta la pila privada y sus `ViewModel`, y
pulsar **Atrás** no vuelve a pantallas privadas.

| Ámbito | Destino / Ruta | Parámetros | Vuelta / Comportamiento de Atrás |
| --- | --- | --- | --- |
| Acceso | `login` | — | Inicio del grafo sin sesión. |
| Acceso | `registro` | — | Vuelve a `login` (`popBackStack(Rutas.LOGIN, false)`). |
| Principal | `inicio` | — | Destino raíz del grafo autenticado. |
| Principal | `estadisticas` | — | Vuelve a `inicio` mediante `popBackStack(Rutas.INICIO, false)`. |
| Principal | `movimientos` | — | Pestaña principal de movimientos. |
| Principal | `movimientos/{idMovimiento}` | `idMovimiento` (`String`, codificado con `Uri.encode`) | Vuelve a `movimientos`; pulsar la pestaña activa `Movimientos` también regresa a la lista. |
| Principal | `inversiones` | — | Pestaña principal de inversiones. |
| Principal | `inversiones/{idInversion}` | `idInversion` (`String`, codificado con `Uri.encode`) | Vuelve a `inversiones`; pulsar la pestaña activa `Inversiones` también regresa a la lista. |
| Principal | `ajustes` | — | Pestaña **Perfil** con datos de cuenta, recordatorio diario y cierre de sesión. |

### Defectos de integración y adaptación corregidos

1. **Eliminación de pantalla muerta**: se retiró `PendienteScreen.kt`, ya sin uso tras completar Inversiones.
2. **Re-selección de pestaña y accesos desde Inicio**: pulsar una pestaña activa desde una pantalla hija (`DETALLE_MOVIMIENTO`, `DETALLE_INVERSION` o `ESTADISTICAS`) ahora hace `popBackStack` hasta la raíz de esa sección; los accesos directos desde Inicio (**Ver movimientos**, **Ver inversiones**) navegan a la lista principal (`restaurarEstado = false`).
3. **Vuelta idempotente y parámetros codificados**: los enlaces a detalle usan `Rutas.detalleMovimiento(id)` y `Rutas.detalleInversion(id)` con `Uri.encode`, y `onVolver` usa `popBackStack(rutaPadre, inclusive = false)` para evitar retrocesos dobles ante pulsaciones rápidas o borrado simultáneo.
4. **Sincronización multidispositivo**:
   - `InicioViewModel.guardar` recarga ajustes y descuentos si `SaldoRepository.crear` devuelve un saldo previamente creado por otro dispositivo.
   - `InversionesViewModel.guardarEdicion` notifica `onDatosCambiados()` al retirar una inversión descontada que otro dispositivo haya eliminado (`InversionNoEncontrada`).
5. **Adaptación y accesibilidad (RT-08)**:
   - `PantallaErrorSesion` y el diálogo `TimePicker` de `AjustesScreen` pasan a ser desplazables (`verticalScroll`) para pantallas pequeñas u horizontales.
   - `GraficoGastos` (`EstadisticasScreen`) y `GraficoDistribucion` (`GraficosInversiones`) usan `GraficoColumnasDesplazable` para evitar recortes con letra ampliada o pantallas estrechas.
   - `FilaDistribucion` apila importe y porcentaje a la derecha para no comprimir la etiqueta del tipo de activo.
   - `GraficoFlujo` (`Inicio`) añade `contentDescription` accesible.
   - Los botones **Editar** / **Eliminar** de detalle de movimiento, detalle de inversión e historial de valoraciones pasan a `FlowRow` para adaptarse sin recortes con fuentes grandes.

## 2. Verificación de cálculos del SRS (RF-06 a RF-28, §4.3)

Todos los cálculos de efectivo, flujo cotidiano, compras descontadas, valoraciones, ajustes, deuda,
patrimonio neto, estadísticas mensuales y evolución de inversiones operan con aritmética entera en
céntimos (`Long` / `BigInteger`) y fechas de calendario (`LocalDate` / `YearMonth`), sin contaminar
el flujo de caja cotidiano con compras de inversiones, ajustes de efectivo ni deuda.

La suite unitaria [ValidacionIntegradaSrsTest](file:///home/carlos/Universidad/1Cuatri/Moviles/uni-dam-android/app/src/test/java/com/example/aplicacion/ValidacionIntegradaSrsTest.kt)
verifica en un recorrido continuo los casos de §4.3 del SRS, la actualización tras ediciones y
eliminaciones, el flujo de ViewModels entre pantallas, el cierre de sesión sin datos residuales para un
segundo usuario y la recuperación en otro dispositivo.

## 3. Reglas de Firestore y aislamiento entre usuarios (RF-05, RT-05, RT-11)

`firestore.rules` exige `request.auth.uid == uid` en todas las rutas bajo `usuarios/{uid}` y valida
tipos, rangos, fechas, subidas de versión atómicas y comprobantes únicos para ajustes y operaciones
de inversión.

La suite [validacion-integrada.test.mjs](file:///home/carlos/Universidad/1Cuatri/Moviles/uni-dam-android/firebase-tests/validacion-integrada.test.mjs)
y [deuda.test.mjs](file:///home/carlos/Universidad/1Cuatri/Moviles/uni-dam-android/firebase-tests/deuda.test.mjs)
comprueban contra el emulador local el recorrido completo de `ana`, el rechazo total de lecturas,
listados, escrituras y borrados por parte de `beto` y usuarios sin sesión, y el aislamiento inverso.

## 4. Adaptación, formularios y red (RT-07, RT-08, RT-10)

La suite instrumentada [ValidacionIntegradaUiTest](file:///home/carlos/Universidad/1Cuatri/Moviles/uni-dam-android/app/src/androidTest/java/com/example/aplicacion/ValidacionIntegradaUiTest.kt)
ejercita `NavegacionPrincipal` con:

- **Teléfono (`360 × 640 dp`)**: barra inferior (`NavigationBar`), alta de saldo, movimientos,
  navegación a detalle con `idMovimiento`, retorno con pestaña activa, compra descontada e
  inversión, detalle con `idInversion`, actualización de efectivo y patrimonio en Inicio, acceso a
  Estadísticas y diálogo de hora en Perfil.
- **Pantalla grande (`840 × 900 dp`)**: barra lateral (`NavigationRail`), distribución en paralelo
  de patrimonio y flujo mensual en Inicio y secciones completas en Estadísticas.
- **Fallo de red**: conserva lo escrito en el formulario, muestra el error y no anuncia ni muestra
  guardado confirmado.

## 5. Guion reproducible de extremo a extremo

Usa dos cuentas nuevas (`ana@ejemplo.com` y `beto@ejemplo.com`) en un proyecto Firebase con las
reglas de `firestore.rules`:

1. **Registro y acceso**: crea la cuenta de Ana en **Crear cuenta**. Se abre **Inicio** pidiendo el
   saldo inicial.
2. **Saldo inicial**: introduce **1.000,00 €** y guarda. Comprueba el efectivo de **1.000,00 €** y la
   fecha actual.
3. **Movimientos y filtro/edición**: en **Movimientos**, registra un ingreso de **500,00 €** (nota
   «Nómina») y un gasto en **Comida** de **200,00 €**. En **Inicio**, verifica efectivo
   **1.300,00 €** y flujo **+300,00 €**. Edita el gasto a **250,00 €** y vuelve a dejarlo en
   **200,00 €**.
4. **Inversión descontada y valoraciones**: en **Inversiones**, registra «ETF S&P 500» (**Fondos**)
   por **400,00 €** con fecha de hoy y **Descontar del saldo líquido** activado. Abre su detalle y
   edita la valoración a **450,00 €** (o añade una valoración posterior). En **Inicio**, comprueba
   efectivo **900,00 €**, inversiones **450,00 €** y flujo intacto en **+300,00 €**.
5. **Deuda y patrimonio neto**: en **Inicio → Actualizar deuda**, guarda **100,00 €**. Comprueba
   patrimonio neto **1.250,00 €**.
6. **Ajuste de efectivo**: en **Inicio → Ajustar efectivo**, introduce **850,00 €** y guarda.
   Comprueba efectivo **850,00 €** y flujo **+300,00 €**. Registra un gasto de **20,00 €**: efectivo
   **830,00 €** y flujo **+280,00 €**.
7. **Gráficos**: en **Inicio → Ver estadísticas**, comprueba gastos por categoría (**220,00 €**
   totales), serie de doce meses (**+500,00 €** ingresos / **220,00 €** gastos en el mes actual) y
   evolución de inversiones (**450,00 €**).
8. **Recordatorio**: en **Perfil**, activa **Recordatorio diario**, concede el permiso de
   notificaciones y cambia la hora a unos minutos después; verifica que no se duplica.
9. **Cierre de sesión, segundo usuario y recuperación**: pulsa **Cerrar sesión** y confirma. Entra
   con Beto y comprueba que sus datos y su recordatorio están vacíos/desactivados. Cierra sesión y
   vuelve a entrar con Ana (o inicia sesión con Ana en otro dispositivo/tras borrar datos de la app):
   recupera su perfil, saldo, movimientos, inversiones, deuda y patrimonio neto.
10. **Fallo de red y adaptación**: activa el modo avión antes de guardar un formulario (saldo,
    movimiento, inversión o deuda); comprueba el mensaje de error y la conservación del formulario.
    Prueba en teléfono y en ventana/tableta ≥ 600 dp y con tamaño de fuente ampliado.

## 6. Resultados de verificación ejecutados

Ejecución realizada el 15 de diciembre de 2026 en la rama `feat/15-validacion-integrada`:

| Comprobación | Comando | Resultado observado |
| --- | --- | --- |
| Script CI Python | `python3 -B -m unittest discover -s .github/ci -p 'test_*.py' -v` | 3/3 pruebas superadas (`OK`) |
| Pruebas unitarias JVM | `./gradlew --no-daemon :app:testDebugUnitTest` | 179/179 pruebas superadas (0 fallos, 0 errores, 0 omitidas) |
| Android Lint | `./gradlew --no-daemon :app:lintDebug` | `BUILD SUCCESSFUL` (0 errores de lint) |
| Compilación APK app y test | `./gradlew --no-daemon :app:assembleDebug :app:assembleDebugAndroidTest` | `BUILD SUCCESSFUL` (ambos APK compilados) |
| Reglas de Firestore (emuladores Auth + Firestore) | `npm --prefix firebase-tests test` | 48/48 pruebas superadas (0 fallos, 0 omitidas) |
| Pruebas instrumentadas en dispositivo (`connectedDebugAndroidTest`) | `adb devices` | Sin emulador ni dispositivo conectado en este entorno local; la compilación de `:app:assembleDebugAndroidTest` es correcta y el job `Android` de CI ejecuta `:app:connectedDebugAndroidTest` en API 29. |

