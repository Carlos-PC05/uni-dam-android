# Mis finanzas

**Mis finanzas** es una aplicación Android de finanzas personales. Permite llevar
las cuentas en euros y distinguir cuánto dinero tienes disponible, cuánto has
ahorrado este mes y cuánto vale tu patrimonio.

Práctica final de **Aplicaciones para dispositivos móviles** del Grado en Ingeniería
Informática de la **UCAM**. Desarrollada en Kotlin con Jetpack Compose y Firebase.

[Instalación](#instalación) · [Ejemplo de uso](#ejemplo-de-uso) · [Arquitectura](#arquitectura) · [Pruebas](#pruebas) · [Documentación](#documentación)

<p align="center">
  <img src="https://raw.githubusercontent.com/Carlos-PC05/uni-dam-android/acdc5eb31a5d92ade09f2d20e63cdb395819113f/docs/capturas-2.3/01-inicio-patrimonio.png" width="28%" alt="Inicio con el patrimonio neto, el efectivo disponible y el flujo de caja mensual">
  <img src="https://raw.githubusercontent.com/Carlos-PC05/uni-dam-android/acdc5eb31a5d92ade09f2d20e63cdb395819113f/docs/capturas-2.3/03-inversiones.png" width="28%" alt="Distribución de la cartera entre fondos, acciones y otros activos">
  <img src="https://raw.githubusercontent.com/Carlos-PC05/uni-dam-android/acdc5eb31a5d92ade09f2d20e63cdb395819113f/docs/capturas-2.3/06-estadisticas-gastos.png" width="28%" alt="Gastos del mes agrupados por vivienda, comida, transporte y ocio">
</p>

## Qué puedes hacer

- **Inicio** reúne el efectivo disponible, el valor de las inversiones y la deuda total.
  Desde aquí puedes ajustar el efectivo y abrir **Estadísticas** para consultar los gastos
  por categoría, los ingresos y gastos de los últimos doce meses y la evolución de la cartera.
- **Movimientos** permite registrar, editar y eliminar ingresos y gastos, añadir notas
  y filtrar por mes y categoría.
- **Inversiones** muestra la distribución por tipo de activo. Cada inversión tiene un
  historial de valoraciones manuales. La más reciente determina su valor actual.
- **Perfil** permite consultar la cuenta, cerrar sesión y programar un recordatorio
  diario para anotar los movimientos. Android puede retrasar el aviso.

Cada cuenta se identifica con un correo y una contraseña que puedes restablecer por
correo electrónico. La aplicación necesita conexión para consultar y guardar los datos.
Los movimientos y las valoraciones se introducen a mano, sin conexión a bancos ni a
servicios de cotización.

## Instalación

Para compilar necesitas **JDK 25** y **Android SDK 37**. El repositorio incluye el
wrapper de Gradle. Para ejecutar la aplicación necesitas un emulador o dispositivo
con **Android 10 (API 29) o posterior**.

```bash
git clone https://github.com/Carlos-PC05/uni-dam-android.git
cd uni-dam-android
```

Si solo quieres compilar y ejecutar las [pruebas](#pruebas), puedes usar la configuración
de demostración. Para crear una cuenta y guardar datos, configura un proyecto de Firebase.

### Configurar Firebase

1. Crea un proyecto de pruebas en la [consola de Firebase](https://console.firebase.google.com/)
   y registra una aplicación Android con el identificador `com.example.aplicacion`.
2. Descarga `google-services.json` y guárdalo en `app/google-services.json`.
   Git ignora este archivo.
3. En **Authentication**, habilita el acceso por **Correo electrónico/contraseña**.
4. Crea la base de datos predeterminada de **Cloud Firestore**. En **Reglas**, pega
   el contenido de [firestore.rules](firestore.rules) y pulsa **Publicar**.
   Si el proyecto es compartido, coordina antes el cambio con el equipo para evitar
   sobrescribir sus reglas.

### Ejecutar la aplicación

Abre la raíz del proyecto en Android Studio, sincroniza Gradle, selecciona el dispositivo
y ejecuta el módulo `app`. También puedes instalar la versión de depuración desde la terminal
con el dispositivo conectado y el SDK configurado.

```bash
./gradlew :app:installDebug
```

## Ejemplo de uso

¿Qué ocurre si inviertes parte del dinero que tienes disponible? Crea una cuenta de
prueba, usa la fecha de hoy en todas las operaciones y comprueba los resultados en **Inicio**.

| Paso | Efectivo | Flujo del mes | Patrimonio neto |
| --- | ---: | ---: | ---: |
| Guarda un saldo inicial de 1.000 €. | 1.000 € | 0 € | 1.000 € |
| En **Movimientos**, registra un ingreso de 500 € y un gasto de 200 € en **Comida**. | 1.300 € | +300 € | 1.300 € |
| En **Inversiones**, registra un fondo de 400 € y activa **Descontar del saldo líquido**. | 900 € | +300 € | 1.300 € |
| Abre el fondo y edita su **valoración inicial** a 450 €. Mantén el importe de compra en 400 €. | 900 € | +300 € | 1.350 € |
| En **Inicio → Actualizar deuda**, guarda 100 €. | 900 € | +300 € | 1.250 € |

La compra traslada 400 € del efectivo a la cartera. El flujo mensual sigue en **+300 €**
porque solo cuenta los ingresos y gastos cotidianos. La nueva valoración aumenta el
patrimonio en 50 € sin cambiar el efectivo disponible.

**Patrimonio neto** = 900 € de efectivo + 450 € en inversiones − 100 € de deuda = **1.250 €**.

## Arquitectura

El proyecto sigue el patrón **MVVM**. Las pantallas de Jetpack Compose y Material 3
observan el estado que publica cada `ViewModel` mediante `StateFlow`. Los repositorios
se encargan del acceso a los datos y Hilt proporciona sus implementaciones.

| Código | Responsabilidad |
| --- | --- |
| [Interfaz y navegación](app/src/main/java/com/example/aplicacion/ui) | Navigation Compose pasa el identificador de cada movimiento o inversión a su pantalla de detalle. A partir de 600 dp de ancho, la barra inferior pasa al lateral. |
| [Dominio](app/src/main/java/com/example/aplicacion/domain) | Valida importes y fechas y calcula el efectivo, el patrimonio y las estadísticas. Los importes se expresan en céntimos enteros para evitar errores de redondeo. |
| [Repositorios](app/src/main/java/com/example/aplicacion/data/repository) | Firebase Authentication gestiona el acceso. Firestore guarda el perfil y los datos financieros bajo `usuarios/{uid}`. Las reglas restringen el acceso a la cuenta propietaria. |
| [Recordatorio local](app/src/main/java/com/example/aplicacion/data/local) | Guarda la preferencia por cuenta y dispositivo en SharedPreferences y programa los avisos con WorkManager. Al cerrar sesión se cancela el recordatorio. |
| [Inyección de dependencias](app/src/main/java/com/example/aplicacion/di) | Los módulos de Hilt vinculan los repositorios con Firebase y los servicios de Android. |

Una decisión importante es cómo evitar que un reintento modifique dos veces el saldo.
Al [ajustar el efectivo](app/src/main/java/com/example/aplicacion/data/repository/FirebaseEfectivoRepository.kt),
la aplicación comprueba la versión del saldo y guarda el ajuste y su comprobante en
una misma transacción de Firestore. Si se pierde la respuesta, el comprobante permite
reconocer que la operación ya se aplicó.

## Pruebas

Ejecuta los comandos desde la raíz del proyecto. Si todavía no tienes
`app/google-services.json`, usa el archivo de demostración de la integración continua.
Sirve para compilar y probar la aplicación, pero no permite iniciar sesión en Firebase.

```bash
if [ ! -f app/google-services.json ]; then
  cp .github/ci/google-services.json app/google-services.json
fi
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

Las [pruebas unitarias](app/src/test) cubren los cálculos, las validaciones y los
estados de los `ViewModel`. El [caso integrado](app/src/test/java/com/example/aplicacion/ValidacionIntegradaSrsTest.kt)
comprueba, entre otros, los importes del ejemplo anterior.

Para comprobar el [aislamiento entre cuentas y las reglas de escritura](firebase-tests), instala
**Node.js 22** y ejecuta estos comandos. La suite arranca y detiene los emuladores
locales de Authentication y Firestore.

```bash
npm --prefix firebase-tests ci
npm --prefix firebase-tests test
```

Con las dependencias anteriores instaladas, un dispositivo o emulador Android en marcha
y `adb` en el `PATH`, ejecuta las [pruebas instrumentadas](app/src/androidTest) de
navegación, formularios, gráficos y recordatorios.

```bash
bash .github/ci/android-tests.sh
```

## Documentación

- [Enunciado de la práctica](docs/enunciado.md) y [especificación de requisitos](docs/SRS.md).
- [Diseño visual](docs/diseno-visual.md) y [guion de validación de principio a fin](docs/validacion-integrada.md).
- [Estadísticas de movimientos](docs/estadisticas.md) y [evolución de inversiones](docs/inversiones-estadisticas.md).
- [Recordatorio diario y permisos](docs/recordatorio-diario.md).
- [Integración continua y pruebas en Android 10](docs/ci.md).
