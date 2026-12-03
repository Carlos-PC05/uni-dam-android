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
7. Movimientos e Inversiones aparecen como secciones pendientes.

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

## Integración continua

Los PR hacia `main` ejecutan compilación, pruebas unitarias, Android Lint y
pruebas instrumentadas en API 29. Cuando el PR incluye la suite Firebase,
también ejecutan sus pruebas de reglas e integración contra emuladores locales.
CI utiliza configuración ficticia y no necesita credenciales Firebase reales.

Consulta [la configuración y las protecciones acordadas](docs/ci.md).
