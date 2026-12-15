# practica-moviles_android
Práctica final android para Desarrollo de Aplicaciones Móviles UCAM

## Configuración de Firebase

Antes de compilar, descarga `google-services.json` desde la configuración del
proyecto Firebase para la app Android `com.example.aplicacion` y colócalo en
`app/google-services.json`. Este archivo se mantiene local y no se sube a Git.

En la consola del proyecto Firebase deben estar activados Authentication con
**Correo electrónico/contraseña** y Firestore Database. Las reglas de
`firestore.rules` se prueban con el emulador; antes de publicarlas en el proyecto
compartido hay que coordinarlo con el equipo para no sobrescribir las de otras ramas.

## Acceso y perfil

- Registro con nombre completo, correo y contraseña (mínimo 6 caracteres).
- Authentication gestiona el correo y la contraseña. Firestore guarda el perfil en
  `usuarios/{uid}` con un único campo, `nombreCompleto`.
- Las reglas solo dejan leer y escribir el perfil propio y exigen un nombre no
  vacío de hasta 100 caracteres. El perfil no se puede borrar desde la app.
- Si cualquier paso del login o del registro falla o se cancela, no queda ninguna
  sesión abierta. Si la cuenta se creó pero el perfil no llegó a guardarse, volver a
  registrarse con el mismo correo y contraseña completa el registro.
- «¿Has olvidado tu contraseña?» envía el correo de recuperación de Authentication
  al correo escrito, sin revelar si existe una cuenta con él.
- Si al abrir la app no se puede comprobar la sesión, se ofrece reintentar o volver
  a iniciar sesión con otra cuenta.
- «Cerrar sesión» (en Ajustes) cierra la sesión de Authentication y vuelve al login.
  La parte privada tiene su propia navegación, así que Atrás no vuelve a ella, y sus
  ViewModel se descartan. Firestore no guarda caché en disco y los datos se leen
  siempre del servidor, de modo que otra cuenta no ve nada de la anterior.

### Demostración

1. Registrar una cuenta: se abre Inicio con el nombre y Ajustes muestra nombre y correo.
2. Cerrar la app y volver a abrirla: la sesión sigue abierta.
3. Borrar los datos de la app e iniciar sesión con la misma cuenta: se recupera el perfil.
4. Contraseña incorrecta o correo ya registrado: aparece el mensaje y el formulario se conserva.
   «¿Has olvidado tu contraseña?» con el correo escrito muestra el aviso de envío.
5. Modo avión al registrarse, entrar o recuperar la contraseña: aviso de conexión
   sin dar el acceso por bueno y sin perder el formulario.
6. Ajustes → Cerrar sesión: vuelve al login y Atrás sale de la app. Entrar con una
   segunda cuenta muestra solo sus datos; la primera recupera su perfil en otro dispositivo.

## Pruebas

- Unitarias: `./gradlew :app:testDebugUnitTest`.
- Reglas de Firestore con dos usuarios, contra el emulador local (necesita Node 22 y Java 21):

  ```
  cd firebase-tests
  npm install
  npm test
  ```

## Saldo inicial

- Antes de operar con el efectivo, Inicio pide el importe inicial con un selector
  de signo (`+`/`−`) que admite cero y negativos con hasta dos decimales.
- Al guardar, la aplicación registra automáticamente la fecha actual como fecha de
  inicio; el saldo representa el efectivo al comienzo de ese día. Se guarda en
  `usuarios/{uid}/efectivo/saldoInicial` con `centimos` y `dia` (días desde 1970-01-01).
- Hay un único saldo por usuario. Se crea con una transacción: si ya existe, se
  devuelve el guardado y no se sobrescribe, así que repetir el guardado no lo duplica.
- Mientras no hay movimientos, el efectivo de Inicio coincide con el saldo inicial.

### Demostración del saldo inicial

1. Con una cuenta nueva, Inicio pide el saldo inicial: probar un importe negativo
   mediante el selector de signo y uno con tres decimales (rechazado).
2. Guardar el saldo: Inicio muestra el efectivo y la fecha de registro. Al reabrir la app se mantiene.
3. Modo avión al guardar: aviso de conexión y el formulario se conserva incluso al rotar o cambiar de pestaña.

## Demostración de T04

Usa una cuenta de prueba nueva en un proyecto Firebase con las reglas de este
repositorio. Elige la fecha de hoy para los movimientos de la demostración.

1. En **Inicio**, guarda un saldo inicial de **1.000,00 €**.
2. En **Movimientos**, pulsa **Registrar movimiento** y guarda **500,00 €** como
   **Ingreso**. Añade la nota «Nómina» y comprueba que la fila muestra **+500,00 €**.
   Pulsa la fila para ver la nota en el detalle.
3. Registra **200,00 €** en **Comida**. La lista muestra **-200,00 €**.
4. Vuelve a **Inicio**. Comprueba el efectivo de **1.300,00 €**, ingresos de
   **500,00 €**, gastos de **200,00 €** y flujo de **+300,00 €**. Elige el mes
   anterior para ver los tres totales mensuales a cero y el mismo efectivo.
5. Abre otra vez el formulario. Comprueba que el calendario deshabilita las
   fechas anteriores al saldo inicial y posteriores a hoy, y que se rechaza
   `0,001`. El importe `0,01` sí se admite.
6. Desconecta la red antes de guardar el céntimo. Comprueba que aparece un error
   y se conserva el formulario. Recupera la conexión y pulsa **Guardar movimiento**.
   Debe aparecer una sola fila por ese céntimo, también al reabrir la app.

Las pruebas unitarias cubren cálculo, precisión y pérdida de respuesta. Las
pruebas del emulador de Firestore en `firebase-tests` cubren validación remota,
aislamiento entre cuentas y guardados repetidos.

El calendario usa la fecha local del dispositivo. Firestore aplica el límite
de la fecha actual en UTC+14 para admitir registros desde cualquier huso horario.

## Demostración de T05

Continúa con la cuenta y los movimientos de la demostración de T04.

1. En **Movimientos**, elige la categoría **Comida** junto al mes: solo aparece el
   gasto de **200,00 €**. Elige **Salud**: aparece «No hay movimientos de Salud en…».
   Vuelve a **Todas las categorías**.
2. Abre el gasto de **Comida** y pulsa **Editar**. El formulario es el mismo que al
   registrar y llega relleno con **200,00**. Prueba `0` y `12,345`: aparecen los
   mismos errores que al crear y no se guarda nada.
3. Cambia el importe a **250,00** y pulsa **Guardar cambios**. Aparece «Cambios
   guardados.». En **Inicio**, los gastos pasan a **250,00 €** y el efectivo baja
   **50,00 €**; la lista sigue teniendo una sola fila para ese gasto.
4. Desconecta la red, edita el gasto y guarda: aparece el error, el formulario
   conserva lo escrito y no se anuncia ningún cambio. Recupera la conexión y guarda.
5. Pulsa **Eliminar** y después **Cancelar**: el movimiento sigue ahí. Pulsa
   **Eliminar** y confirma: se vuelve a la lista con «Movimiento eliminado.» y los
   gastos y el efectivo de **Inicio** dejan de contarlo.

Las reglas de Firestore permiten editar y eliminar solo los movimientos propios, y
una edición tiene que cumplir las mismas validaciones que la creación. Las pruebas
unitarias cubren el filtro, la edición sin duplicados, las validaciones, el borrado
y los errores remotos; las del emulador, la edición y el borrado entre dos cuentas.

## Demostración de T06

Continúa con la cuenta de la demostración de T05. **Inicio** muestra un efectivo
de **1.500,00 €** y un flujo de **+500,00 €**.

1. Pulsa **Corregir saldo inicial**. El formulario llega relleno con **1000,00** y
   muestra la fecha del saldo, que no cambia. Guarda **1.100,00**: aparece «Saldo
   inicial corregido.», el efectivo sube **100,00 €** hasta **1.600,00 €** y el flujo
   sigue en **+500,00 €**.
2. Pulsa **Ajustar efectivo**. El formulario muestra el efectivo calculado de
   **1.600,00 €**. Escribe el efectivo real, **1.550,00**, y guarda: aparece
   «Efectivo ajustado.» y el efectivo pasa a **1.550,00 €**. La diferencia de
   **−50,00 €** se guarda como ajuste; el flujo sigue en **+500,00 €** y no
   aparece ningún movimiento nuevo.
3. Registra un gasto de **20,00 €** en **Comida**. En **Inicio**, el efectivo baja a
   **1.530,00 €** y el flujo, a **+480,00 €**: el ajuste se mantiene.
4. Ajusta el efectivo a **0** y después a **−10,00** con el selector de signo: ambos
   se admiten. Vuelve a ajustarlo a **1.530,00**.
5. Desconecta la red y guarda un ajuste: aparece el error y el formulario conserva
   lo escrito. Recupera la conexión y pulsa otra vez **Guardar ajuste**: la
   diferencia se aplica una sola vez.

Los ajustes no tienen historial visible. Se guardan como un único total en
`usuarios/{uid}/efectivo/estado`, junto a una `version` que sube en cada cambio
del efectivo (saldo, movimientos o ajustes). Un ajuste solo se guarda si la
versión no ha cambiado desde que se calculó; si otro dispositivo cambia el
efectivo a la vez, se recalcula y, tras tres intentos, se muestra un aviso. Al
confirmar, Inicio muestra el saldo, los movimientos y los ajustes con los que se
calculó, así que el efectivo mostrado es el importe indicado aunque otro
dispositivo haya cambiado los movimientos. Cada ajuste lleva un identificador y
crea en la misma operación un comprobante en `usuarios/{uid}/ajustes/{id}`, que no
se modifica ni se borra: repetirlo tras perder la respuesta no lo aplica dos veces,
aunque otro dispositivo haya ajustado después. Las reglas de Firestore exigen subir
la versión en cada escritura y crear el comprobante al cambiar la suma de ajustes,
por lo que una versión anterior de la aplicación ya no puede guardar movimientos.

Las pruebas unitarias cubren el cálculo de la diferencia, los ejemplos anteriores,
el flujo sin cambios, la doble pulsación, el reintento sin duplicados y los
errores remotos, también con dos dispositivos; las del emulador, la versión
obligatoria, el comprobante de cada ajuste, el rechazo de un ajuste calculado con
una versión antigua o ya aplicado y que solo el propietario puede corregir
su saldo y ajustar su efectivo.

## Demostración de T08

Usa una cuenta de prueba nueva y repite los pasos 1 a 3 de la demostración de T04:
**Inicio** muestra un efectivo de **1.300,00 €** y un flujo de **+300,00 €**.

1. En **Inversiones**, pulsa **Registrar inversión**. El interruptor **Descontar del
   saldo líquido** aparece apagado.
2. Elige como fecha de compra el día anterior al saldo inicial: el interruptor se
   deshabilita y explica que el saldo inicial ya refleja el efectivo de ese día.
   Una compra anterior ya estaba pagada con dinero que no se contó en el saldo, así
   que descontarla la restaría dos veces. Vuelve a la fecha de hoy, el mismo día
   del saldo: el interruptor se puede encender.
3. Registra **ETF S&P 500**, tipo **Fondos**, por **400,00 €**, con el interruptor
   encendido, y guarda. En **Inicio**, el efectivo pasa a **900,00 €**; el flujo
   sigue en **+300,00 €** y en **Movimientos** no aparece ningún gasto nuevo.
4. Registra otra inversión con el interruptor apagado: el efectivo no cambia.
5. Desconecta la red y guarda una compra con el interruptor encendido: aparece el
   error y el formulario se conserva. Recupera la conexión y guarda otra vez: la
   compra aparece una sola vez y el efectivo baja una sola vez.

El efectivo admite quedar en negativo si la compra supera el saldo. La suma de las
compras descontadas se guarda en `usuarios/{uid}/efectivo/estado` (`descuentos`),
junto a la `version` y al identificador de la última compra descontada
(`ultimaCompra`). La inversión, sus valoraciones y el descuento se guardan en una
única transacción: o se guarda todo o no se guarda nada, y si la inversión ya
existía se devuelve la guardada sin volver a descontar. Las reglas de Firestore
exigen que la compra sea del día del saldo inicial o posterior, que el descuento
sea exactamente el importe de compra de esa inversión y que suba la versión del
efectivo.

Las pruebas unitarias cubren el interruptor, el rechazo por fecha, el reintento sin
duplicados y el efectivo de **900,00 €** con el flujo sin cambios; las del
emulador, la compra con y sin descuento, las fechas, los guardados parciales
rechazados (compra con descuento sin tocar el efectivo, descuento sin la compra, con
otro importe o sin subir la versión, compra sin su valoración inicial),
el reintento y que otra cuenta no pueda descontar.

## Demostración de T11 (deuda y patrimonio neto)

Usa una cuenta de prueba nueva y repite los pasos de la demostración de T08 para
tener **900,00 €** de efectivo disponible (saldo inicial de **1.000,00 €**,
ingresos de **500,00 €**, gastos de **200,00 €** y una inversión descontada de
**400,00 €**).

1. En **Inversiones**, actualiza la valoración de la inversión a **450,00 €** (o
   registra una segunda inversión sin descontar por **50,00 €**) para que el
   valor total de inversiones sea **450,00 €**.
2. En **Inicio**, pulsa **Actualizar deuda**, introduce **100,00** y guarda.
   Comprueba en el desglose y en la tarjeta superior que:
   - Efectivo disponible: **900,00 €**
   - Valor de inversiones: **450,00 €**
   - Deuda total: **100,00 €**
   - Patrimonio neto: **1.250,00 €** ($900 + 450 - 100$).
3. En **Movimientos**, registra un gasto de **40,00 €** (por ejemplo, pago de
   una cuota). Vuelve a **Inicio** y comprueba que el efectivo disponible baja a
   **860,00 €** y el patrimonio neto a **1.210,00 €**, mientras la deuda total
   conserva **100,00 €** hasta editarla manualmente con **Actualizar deuda** (por
   ejemplo, a **60,00 €** o **0,00 €**).
4. Desconecta la red, abre **Actualizar deuda**, escribe un importe nuevo y
   pulsa **Guardar deuda**: aparece el error de conexión sin quedarse la
   escritura en cola al reconectar tras pulsar **Cancelar**.

## Demostración del historial de valoraciones

1. Crea una inversión de 400 € con fecha de compra de hace tres días y activa el
   descuento si tienes saldo inicial anterior a la compra. Abre su detalle.
2. Añade 450 € con fecha de ayer y 0 € con fecha de hoy. Comprueba que hoy muestra
   el valor más reciente y que el valor actual es 0 €. Intenta añadir otra
   valoración para hoy y comprueba que se conserva el formulario con el error.
3. Edita el importe de ayer a 460 € y elimina la valoración de hoy. Comprueba que
   el detalle y el listado muestran 460 €. En Inicio, comprueba el patrimonio y
   verifica que el efectivo sigue mostrando la misma cantidad.
4. Edita la valoración inicial a 410 €. Desde la compra, adelanta su fecha un día
   sin alcanzar la valoración de ayer y comprueba que la inicial conserva los
   410 €. Corrige el importe de compra a 420 € y comprueba el aviso y el nuevo
   importe de la valoración inicial. La fila inicial solo ofrece edición.

Publica las reglas de Firestore al distribuir esta versión. Los borrados incluyen
una marca permanente que reserva el identificador de la inversión eliminada.
La aplicación borra los documentos del historial en la misma transacción.
Firestore limita el tamaño de esa transacción y sus reglas no pueden verificar
todos los documentos de una subcolección arbitraria.

## Estadísticas de gastos y flujo mensual

- **Inicio → Ver estadísticas** muestra los gastos por categoría del mes elegido
  y los ingresos/gastos de los últimos doce meses.
- Los ingresos no cuentan como gasto. La serie termina en el mes actual, rellena
  con cero los meses sin movimientos y trata el mes en curso como parcial.
- Las inversiones, los ajustes de efectivo y la deuda no forman parte del flujo
  cotidiano y no se incluyen. Los importes se agregan en céntimos con precisión
  entera y se muestran en euros.
- Cada gráfico se acompaña de una lista o tabla con las cifras exactas, de modo
  que la información no depende solo del color. La pantalla usa una columna en
  teléfono y dos en pantallas anchas.
- Se reutiliza `compose-charts`, la misma librería del gráfico de Inicio, sin
  añadir configuraciones ajenas al MVP. La decisión y el cálculo están
  documentados en [docs/estadisticas.md](docs/estadisticas.md).

### Demostración de las estadísticas

Continúa con la cuenta de la demostración de T04 (ingreso de **500,00 €**,
gasto de **200,00 €** en Comida y saldo de **1.000,00 €**).

1. Registra un gasto de **50,00 €** en **Transporte** con la fecha de hoy.
2. En **Inicio**, pulsa **Ver estadísticas**: Comida muestra **200,00 €**,
   Transporte **50,00 €** y el total **250,00 €**; el ingreso no aparece.
3. La serie de doce meses muestra el mes actual con **+500,00 €** de ingresos y
   **250,00 €** de gastos; los meses anteriores aparecen a cero.
4. Elige el mes anterior: las categorías quedan vacías y la serie no cambia.
5. Edita el gasto de Comida a **250,00 €** y vuelve a abrir Estadísticas: el
   total pasa a **300,00 €**, tanto en la categoría como en el mes actual.
6. Con una cuenta sin movimientos se muestran estados vacíos; en modo avión al
   abrir la pantalla aparece el error y **Reintentar** recupera los datos.

Las pruebas unitarias cubren agregaciones, exclusión de ingresos, doce meses,
ceros, cambio de año, importes grandes y los estados de la pantalla.

## Distribución y evolución de inversiones

- **Inversiones** muestra la distribución actual por tipo de activo, con el
  importe y el porcentaje de cada tipo y el valor total. Si el total es cero, no
  se calculan porcentajes y se muestra un estado sin distribución.
- La distribución usa la última valoración registrada, igual que la ficha, sin
  depender de la zona horaria del dispositivo.
- El **detalle** de cada inversión muestra su evolución mensual desde el mes de
  compra; **Estadísticas** muestra la suma global de todas las inversiones. Las
  acciones y el historial de valoraciones quedan antes de la evolución.
- La evolución usa la última valoración conocida al cierre de cada mes, aporta
  cero antes de la compra y corta el mes actual en hoy. Las valoraciones son
  manuales: el crecimiento también refleja nuevas inversiones y no se etiqueta
  como rentabilidad ni patrimonio neto histórico.
- Movimientos e inversiones cargan por separado: un error en una consulta no
  oculta la otra sección, que conserva su propio reintento.
- Se reutilizan `compose-charts` y los componentes de gráficos y tarjetas de las
  estadísticas de movimientos. No se crean colecciones nuevas. La decisión y el
  cálculo están documentados en
  [docs/inversiones-estadisticas.md](docs/inversiones-estadisticas.md).

### Demostración de la evolución de inversiones

1. Crea una inversión de **1.000,00 €** en **Acciones** con fecha de compra del
   **10 de enero de 2026**. Abre su detalle y añade una valoración de
   **1.100,00 €** con fecha del **15 de marzo de 2026**.
2. Comprueba que enero y febrero muestran **1.000,00 €** y que desde marzo el
   valor es **1.100,00 €**. En **Inversiones**, Acciones aparece con
   **1.100,00 €**, **100,0 %** y el total **1.100,00 €**.
3. Registra **500,00 €** en **Fondos** el **10 de abril de 2026** y añade una
   valoración de **550,00 €** el **10 de mayo de 2026**. La distribución pasa a
   Acciones **1.100,00 € (66,7 %)** y Fondos **550,00 € (33,3 %)**, total
   **1.650,00 €**.
4. En **Inicio → Ver estadísticas**, la evolución global muestra enero
   **1.000,00 €**, marzo **1.100,00 €**, abril **1.600,00 €** y desde mayo
   **1.650,00 €**.
5. Edita ambas valoraciones a **0,00 €** y comprueba el estado sin distribución.
   Con una cuenta sin inversiones se muestran estados vacíos; en modo avión al
   abrir Estadísticas aparecen los errores de movimientos e inversiones y cada
   **Reintentar** recupera su sección.

## Recordatorio diario

- **Ajustes** permite activar o desactivar un recordatorio diario, elegir la hora
  y consultar su estado. La configuración inicial es **desactivada** y **20:00**.
- Se guarda solo en el dispositivo y separada por `uid`: otra cuenta no hereda la
  preferencia de la anterior. No crea escrituras en Firestore.
- Usa **WorkManager** con una cadena de trabajos de una sola ejecución por
  usuario: cada aviso calcula y encadena la siguiente ocurrencia desde la hora
  elegida, así un retraso del sistema no desplaza los avisos posteriores. Cambiar
  la hora o reactivar sustituye la programación anterior, sin duplicados, y el
  trabajo sobrevive al cierre de la app y al reinicio del dispositivo.
- La preferencia solo pasa a activa cuando WorkManager confirma el alta; si falla
  la programación, Ajustes mantiene el estado anterior y muestra un error. Al
  cargar la tarjeta se recupera la programación si estaba activa pero había
  perdido su trabajo.
- En Android 13+ solicita `POST_NOTIFICATIONS` al activarlo. Si se rechaza, la
  aplicación sigue funcionando, el interruptor queda apagado y se explica cómo
  concederlo. La hora es aproximada: el sistema puede retrasar el aviso.
- Al cerrar sesión se espera a marcar el recordatorio como desactivado, cancelar
  el trabajo y descartar la notificación. La comprobación y la publicación del
  aviso comparten un bloqueo con esa limpieza, y el trabajador comprueba además
  que el `uid` coincide con la sesión actual, así que no avisa de una cuenta
  anterior.
- La decisión, el cálculo, las pruebas y la comprobación manual están
  documentados en [docs/recordatorio-diario.md](docs/recordatorio-diario.md).

### Demostración del recordatorio

1. En **Ajustes**, comprueba que el recordatorio está **Desactivado** a las
   **20:00**. Actívalo, acepta el permiso y elige una hora unos minutos posterior.
2. Pasa la app a segundo plano o bloquea el emulador: llega la notificación
   **Recordatorio diario**, que invita a registrar los movimientos. Pulsarla abre
   la aplicación. WorkManager puede retrasarla unos minutos.
3. Cambia la hora con el recordatorio activo y comprueba que no se duplica el
   aviso anterior. Desactívalo y comprueba que ya no llega.
4. Rechaza el permiso de notificaciones en una instalación limpia: el interruptor
   queda apagado, aparece la explicación y la app sigue siendo utilizable.
5. Reinicia el emulador con el recordatorio activo: el trabajo sigue programado.
6. Fuerza la detención de la app y vuelve a abrir Ajustes: la configuración sigue
   activa y la programación se recupera si el sistema había retirado el trabajo.
7. Cierra sesión y entra con otra cuenta: su recordatorio está desactivado y no
   llega ningún aviso pendiente de la cuenta anterior.

## Validación integrada del MVP

La validación integrada del recorrido completo del SRS (`RF-01` a `RF-31` y
`RT-01` a `RT-11`), el mapa de destinos de Navigation Compose, las correcciones
de integración y adaptación, la auditoría de reglas de Firestore con dos usuarios
y el guion reproducible de extremo a extremo están documentados en
[docs/validacion-integrada.md](docs/validacion-integrada.md).

## Integración continua

Los PR hacia `main` ejecutan cuatro jobs en paralelo: **Pruebas unitarias**,
**Android** (compilación y pruebas instrumentadas en API 29), **Android Lint** y
**Reglas de Firebase**. CI usa emuladores locales y una configuración ficticia
para Firebase.

Consulta [la configuración y las protecciones acordadas](docs/ci.md).
