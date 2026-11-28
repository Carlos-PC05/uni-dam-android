# Inversiones manuales

## Recorrido de demostración

1. Entra con una cuenta de prueba en un entorno que tenga aplicadas las reglas de
   `firestore.rules`. Abre **Inversiones** y comprueba el estado vacío.
2. Pulsa **Registrar inversión**. Escribe «Fondo de prueba», elige **Fondos**,
   indica ayer como fecha de compra y escribe `100,25`. En la valoración
   opcional, indica hoy y escribe `0`.
3. Guarda. Tras la confirmación remota se abre el detalle por identificador:
   compra de 100,25 € y valoración más reciente de 0,00 €. Vuelve al listado y
   comprueba que indica 0,00 €.
4. Registra otra compra con el mismo nombre, pero con ambas fechas iguales y
   un valor actual de 80 €. Comprueba el aviso antes de guardar. En el detalle
   verás una sola valoración, la de compra. En el listado deben aparecer las
   dos compras por separado.
5. Prueba una fecha futura y un importe con tres decimales. El formulario
   muestra el error y conserva los datos. Prueba también a guardar sin conexión
   y, tras el mensaje de error, restablécela y pulsa **Reintentar guardado**.
   El detalle se abre al confirmar el mismo envío. Puedes volver a abrir el
   formulario para recuperar el envío pendiente de esa cuenta.
6. Comprueba en **Inicio** que el efectivo no ha variado. Entra con otra cuenta
   y comprueba que las compras anteriores no aparecen en su listado.

## Qué ocurre entre Compose y Firebase

- `VestaApp` enlaza listado, formulario y detalle. El detalle recibe un
  identificador en la ruta y el repositorio lo busca bajo el usuario autenticado.
  La pantalla distingue la carga, un fallo con opción de reintentar y un
  registro inexistente en la cuenta.
- `InvestmentsViewModel` publica el estado que recoge Compose y valida el
  borrador con `InvestmentForm`. Los importes se convierten a céntimos enteros.
  La compra representa la valoración inicial. Solo se guarda una segunda
  valoración si tiene una fecha posterior.
- El envío se conserva cifrado por cuenta hasta obtener confirmación.
  `FirebaseInvestmentRepository` guarda compra y valoraciones en un documento
  de `usuarios/{uid}/inversiones/{id}`. En una transacción, un reintento con
  el mismo identificador y contenido confirma el documento ya guardado.
  Las reglas validan la propiedad y el documento completo. Como en el efectivo,
  la app valida el día local y Firestore usa UTC+14 como límite de calendario
  porque las reglas desconocen la zona horaria del dispositivo.
- Tras confirmar, el ViewModel publica el identificador y Compose navega al
  detalle. El detalle y el listado leen del servidor. Si falla el guardado se
  conserva el envío y se puede reintentar. Si Firestore rechaza la escritura y
  confirma la ausencia del documento, el borrador vuelve a ser editable.

## Comprobaciones automatizadas

`./gradlew :app:testDebugUnitTest --tests '*InvestmentFormTest'` comprueba la
conversión, las fechas y la valoración del día de compra.
`cd firebase-tests && npm test` comprueba los datos admitidos y denegados,
incluido el acceso a las valoraciones con una segunda cuenta y sin sesión.
Con un emulador Android conectado, `bash .github/ci/android-tests.sh`
comprueba el repositorio real, el reintento y el aislamiento de cuentas.
