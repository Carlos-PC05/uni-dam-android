# Integración continua

El [workflow CI](../.github/workflows/ci.yml) se ejecuta al abrir, reabrir o
actualizar un PR hacia `main`, también si un PR existente cambia su destino a
esa rama. Una actualización cancela la ejecución anterior del mismo PR.

Cada ejecución contiene cuatro jobs independientes y cada uno tiene un límite
de 30 minutos. GitHub muestra sus resultados en el PR y permite reintentar un
job fallido por separado.

| Job | Comprobaciones |
| --- | --- |
| **Pruebas unitarias** | Ejecuta `:app:testDebugUnitTest` y comprueba el script de pruebas Android con `unittest` de Python. |
| **Android** | Compila ambos APK de depuración y ejecuta las pruebas instrumentadas en Android 10, API 29 x86_64, el mínimo soportado. |
| **Android Lint** | Ejecuta `:app:lintDebug`. Los errores hacen fallar el job y las advertencias aparecen en el log. |
| **Reglas de Firebase** | Ejecuta `npm --prefix firebase-tests test` con Node 22 y los emuladores locales de Auth y Firestore. |

Cada job usa un ejecutor estándar `ubuntu-24.04`. Los jobs de Gradle usan JDK 25
según la configuración versionada del daemon. La compatibilidad del código Java
es 11. Las acciones externas están fijadas por SHA. Los logs se consultan en
GitHub. Los dos APK del job Android se reutilizan en el mismo ejecutor para las
pruebas instrumentadas.

## Firebase y coste

Los jobs de Gradle copian [.github/ci/google-services.json](../.github/ci/google-services.json)
a `app/google-services.json`. La configuración corresponde al proyecto de
demostración `demo-vesta`. El job de reglas ejecuta la suite contra emuladores
locales. Por su parte, [el script Android](../.github/ci/android-tests.sh) arranca
sus propios emuladores cuando encuentra la suite Firebase, redirige los puertos
9099 y 8080 desde el dispositivo y pasa `firebaseEmulators=true` al runner de
instrumentación.

El repositorio público usa ejecutores estándar, cuyo cómputo es gratuito. Los
jobs preparan su entorno local y guardan sus resultados en los logs de GitHub.

[Coste de GitHub Actions](https://docs.github.com/en/actions/concepts/billing-and-usage) ·
[Proyectos de demostración Firebase](https://firebase.google.com/docs/emulator-suite/connect_auth#choose_a_firebase_project)

## Protección de `main`

La regla de CI debe aplicarse a `refs/heads/main` con los cuatro checks de la
tabla, emitidos por GitHub Actions, sin actores con bypass. Si falla cualquiera,
GitHub bloquea el merge. Los nombres de los jobs son los que se seleccionan en
la regla, así que cualquier cambio de nombre debe coordinarse con GitHub.

El bypass por PR de los administradores se configura en el ruleset que contiene
las revisiones. Carlos puede usarlo para fusionar sus propios PR sin otra
aprobación cuando los cuatro checks de CI han pasado.

Al introducir o renombrar checks, primero hay que comprobar que GitHub Actions
los emite con los nombres esperados y luego exigirlos en el ruleset de CI.

[Creación de rulesets y bypass por PR](https://docs.github.com/en/repositories/configuring-branches-and-merges-in-your-repository/managing-rulesets/creating-rulesets-for-a-repository)

## Verificación local

La comprobación del script Android se puede ejecutar sin SDK ni emuladores:

```bash
python3 -B -m unittest discover -s .github/ci -p 'test_*.py' -v
```
