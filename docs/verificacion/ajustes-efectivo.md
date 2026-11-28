# Corrección del saldo inicial y ajuste del efectivo

1. Configura en Inicio un saldo inicial de 1.000 € y registra un gasto de 200 €. En el mes del gasto verás 800 € de efectivo, 200 € de gastos y −200 € de flujo.
2. En Inicio, pulsa «Corregir saldo inicial», introduce 1.100 € y guarda. Comprueba que la fecha sigue igual, el efectivo sube a 900 € y el resumen mensual conserva sus cifras.
3. Pulsa «Ajustar efectivo», introduce 850 € y guarda. El efectivo debe quedar en 850 €, con un ajuste de −5.000 céntimos en Firestore y el mismo flujo mensual.
4. Registra otro gasto de 20 € y vuelve a Inicio. Comprueba que quedan 830 €. Corrige ese gasto de 20 € a 25 € y comprueba que quedan 825 €. Prueba también ajustar a 0 € y después a un importe negativo.
5. Abre «Ajustar efectivo» con conexión y corta la red antes de guardar. Tras el error, comprueba que el formulario conserva los datos. Cierra por completo la aplicación. Recupera la conexión, abre Inicio con la misma cuenta y pulsa «Reintentar guardado». El cambio se confirma una sola vez.
6. Abre otra cuenta. Comprueba que sus saldos y sus movimientos son independientes.

Inicio muestra el formulario y observa el estado del ViewModel. El ViewModel convierte el importe a céntimos, bloquea el envío mientras espera y guarda la operación por cuenta en el almacenamiento cifrado para recuperar el mismo intento si la app se cierra. El repositorio corrige únicamente el importe de la revisión inicial o guarda la diferencia entre el efectivo leído y el importe indicado. Firestore confirma la diferencia y la nueva versión del efectivo en una transacción. Si otro dispositivo cambia los datos durante el cálculo, la transacción conserva los datos y la pantalla permite reintentar. Al confirmar, Inicio recarga el saldo, los movimientos y los ajustes y comprueba que pertenecen a la misma versión. El flujo mensual sigue calculándose con los movimientos.

La prueba Android con Firebase local fuerza un movimiento entre la lectura y la transacción y comprueba que el intento concurrente no guarda un ajuste. La suite de reglas comprueba escritura atómica, privacidad e inmutabilidad. Los comandos para ambas suites están en el [README](../../README.md).

Las reglas requieren que altas, correcciones y borrados de movimientos actualicen el documento de versión en la misma escritura. Coordina el despliegue de las reglas con la actualización de los clientes Android. Los saldos y movimientos ya guardados se pueden leer y la versión se crea en la primera escritura con el cliente actualizado.
