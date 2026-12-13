# Recordatorio diario local

Cubre **RF-04** (recordatorio en Ajustes), **RF-29** (recordatorio diario
configurable), **RF-30** (permiso de notificaciones), **RF-31** (preferencia por
dispositivo y sesión) y **RT-09** (permisos Android apropiados).

El recordatorio invita a registrar los movimientos del día. No crea ni modifica
documentos de Firestore, no envía datos a ningún servidor y no necesita una API
externa.

## Mecanismo elegido

Se usa **WorkManager 2.12.0** con un trabajo periódico único por usuario:

- Android puede retrasar la ejecución si el dispositivo está en reposo, sin
  batería o con ahorro de energía. Por eso la interfaz habla de **hora
  aproximada** y no promete puntualidad exacta.
- WorkManager conserva el trabajo después de cerrar la aplicación y de reiniciar
  el dispositivo, sin un receptor de `BOOT_COMPLETED` propio.
- No se usa `AlarmManager` exacto: exigiría permisos de alarmas exactas y no
  aporta nada al MVP, que solo necesita un aviso aproximado.
- No se usa `AlarmManager` inexacto repetido: habría que añadir un receptor de
  arranque y cancelar y volver a programar manualmente tras cada reinicio.
- El intervalo periódico es de **24 horas**. WorkManager garantiza que no se
  ejecute más de una vez por intervalo; el primer aviso se programa con un
  retraso inicial hasta la próxima hora elegida.
- WorkManager declara sus propios permisos de manifiesto (por ejemplo,
  `WAKE_LOCK` y `RECEIVE_BOOT_COMPLETED`). No se solicitan al usuario y no
  incluyen alarmas exactas.

La lógica de la próxima ejecución está en
`app/src/main/java/com/example/aplicacion/domain/recordatorio/Recordatorio.kt`.
`proximoRecordatorio` devuelve hoy si la hora aún no ha pasado y mañana si ya
pasó o es exactamente la hora actual. Así se resuelven también los cambios de
día, mes y año sin casos especiales.

## Persistencia local por usuario

`RecordatorioPreferencias` guarda la configuración en
`SharedPreferences("recordatorio_diario")`, con claves que incluyen el `uid`:

- `uid.activo`
- `uid.hora`
- `uid.minuto`

No se guarda en Firestore y no se sincroniza entre dispositivos. La configuración
inicial es **desactivada** y **20:00**. Si otra cuenta inicia sesión en el mismo
dispositivo, lee sus propias claves y no hereda el estado de la anterior. El
archivo `recordatorio_diario.xml` se excluye de la copia en la nube y de la
transferencia entre dispositivos para no restaurar un estado activo sin su
trabajo de WorkManager.

El repositorio
`app/src/main/java/com/example/aplicacion/data/repository/AndroidRecordatorioRepository.kt`
centraliza la lectura, el guardado, la programación y la cancelación.

## Programación sin duplicados

Cada usuario tiene un nombre de trabajo único:
`recordatorio-diario-<uid>`. Al activar el recordatorio, cambiar la hora o
volver a activarlo se usa `ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE`, de
modo que WorkManager sustituye el trabajo anterior en lugar de acumular copias.

Guardar una hora con el recordatorio desactivado solo actualiza la preferencia:
no lo activa ni programa nada. Desactivar cancela el trabajo único y descarta la
notificación visible.

## Notificación y permiso

El canal `recordatorio_diario` se crea al arrancar la aplicación (y antes de
publicar cada aviso). La notificación muestra:

- **Recordatorio diario**.
- «Es hora de registrar tus movimientos de hoy.».
- Al pulsarla se abre la aplicación.

En Android 13 o superior se declara y solicita `POST_NOTIFICATIONS` desde el
interruptor de Ajustes:

- Si se concede, el recordatorio se activa.
- Si se rechaza, el interruptor queda desactivado, la aplicación sigue siendo
  utilizable y un diálogo explica que sin permiso no pueden mostrarse avisos,
  con acceso a los ajustes de notificaciones del sistema.
- Si el permiso o las notificaciones se desactivan después con el recordatorio
  activo, la tarjeta muestra un aviso y un botón para abrir los ajustes.
- El trabajador vuelve a comprobar el permiso, el estado del canal y que el
  recordatorio siga activo antes de publicar nada.

## Cierre de sesión y cambio de cuenta

`SesionViewModel.salir` pide al repositorio que cancele el recordatorio de la
cuenta conectada antes de volver al login:

1. Marca la preferencia de ese `uid` como desactivada.
2. Cancela todos los trabajos de recordatorio etiquetados en este dispositivo.
3. Descarta la notificación visible.

Además, `RecordatorioWorker` comprueba que el `uid` del trabajo coincide con el
usuario actual de Firebase Authentication. Si la sesión se cerró o cambió
mientras el aviso estaba en cola, no publica nada. La cuenta nueva empieza con su
propia configuración, desactivada por defecto. Si la app no puede identificar la
cuenta al comprobar la sesión, el cierre de sesión de respaldo cancela todos los
trabajos etiquetados y desactiva las preferencias locales conocidas.

## Interfaz y accesibilidad

Ajustes muestra una tarjeta de **Recordatorio diario** con:

- interruptor de activación con descripción accesible;
- estado textual («Activo · cada día a las 20:00» o «Desactivado»);
- botón para elegir la hora con un selector Material 3 en formato de 24 horas;
- explicación de que la hora es aproximada y de que la configuración es local y
  se cancela al cerrar sesión.

La información no depende solo del color y la hora se muestra siempre como
texto. No se añaden permisos ajenos al MVP.

## Pruebas

`app/src/test/java/com/example/aplicacion/domain/recordatorio/RecordatorioTest.kt`
comprueba:

- programación para hoy si la hora aún no pasó;
- programación para mañana si ya pasó o es exactamente la hora actual;
- cambio de año;
- formato de hora con dos dígitos;
- rechazo de horas y minutos fuera de rango.

`app/src/test/java/com/example/aplicacion/ui/ajustes/AjustesViewModelTest.kt`
comprueba el estado inicial, la activación con la hora elegida, el cambio de hora
sin desactivar, la desactivación conservando la hora y la separación entre
usuarios.

`app/src/test/java/com/example/aplicacion/ui/navigation/SesionViewModelTest.kt`
comprueba que cerrar sesión cancela el recordatorio de la cuenta actual.

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:compileDebugAndroidTestKotlin
```

## Demostración reproducible

Usa un emulador con Android 13 o superior y una cuenta de prueba. Para no esperar
24 horas, elige una hora unos minutos posterior al momento de la prueba. Mantén
el emulador despierto y sin ahorro de energía extremo.

1. Entra en **Ajustes**. Comprueba que **Recordatorio diario** aparece
   **Desactivado** y que la hora inicial es **20:00**.
2. Activa el interruptor. Acepta el permiso de notificaciones. El estado pasa a
   **Activo · cada día a la hora elegida**.
3. Pulsa **Hora del recordatorio**, elige una hora unos minutos posterior y
   guarda. Comprueba que el estado muestra la nueva hora.
4. Pasa la aplicación a segundo plano o bloquea el emulador. Cuando llegue la
   hora, aparece la notificación **Recordatorio diario**. WorkManager puede
   retrasarla unos minutos; es el comportamiento aproximado esperado.
5. Pulsa la notificación: se abre la aplicación. Vuelve a Ajustes y cambia la
   hora otra vez; no debe aparecer un segundo aviso duplicado por el horario
   anterior.
6. Reinicia el emulador sin borrar datos y espera a la hora programada (o elige
   una hora unos minutos posterior al reinicio). El trabajo sigue programado y
   entrega el aviso tras el arranque.
7. Desactiva el interruptor. Comprueba que no llega ningún aviso a esa hora y que
   la hora elegida se conserva.
8. Vuelve a activarlo y, cuando esté activo, desactiva las notificaciones de la
   aplicación desde los ajustes del sistema. Al volver a Ajustes aparece el aviso
   de que el recordatorio no puede mostrarse y el botón para abrir los ajustes.
9. Con una instalación limpia o revocando el permiso, intenta activarlo y
   rechaza el permiso: el interruptor sigue apagado, aparece la explicación y la
   aplicación continúa funcionando con normalidad.
10. Con el recordatorio activo, pulsa **Cerrar sesión** y confirma. Entra con una
    segunda cuenta: su recordatorio aparece desactivado y no se recibe ningún
    aviso pendiente de la cuenta anterior. La preferencia de la primera cuenta
    queda desactivada en este dispositivo.

## Limitaciones

- WorkManager no garantiza la hora exacta: Doze, el ahorro de batería o la carga
  del sistema pueden retrasar el aviso.
- La hora se calcula con la zona horaria del dispositivo al programar. Un cambio
  manual de zona horaria o el horario de verano puede desplazar el aviso.
- La preferencia es local. Si se borran los datos de la aplicación o se instala
  en otro dispositivo, el recordatorio vuelve a estar desactivado.
- No hay sincronización entre dispositivos ni historial de avisos.
