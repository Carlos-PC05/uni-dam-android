import { doc, runTransaction } from 'firebase/firestore';

export function rutaEstado(uid) {
  return `usuarios/${uid}/efectivo/estado`;
}

// Escribe como la app: en una transacción que además sube la versión del efectivo.
// `escribir` recibe la transacción después de leer el estado (primero lecturas, luego escrituras).
export function conVersion(db, uid, escribir) {
  const estado = doc(db, rutaEstado(uid));
  return runTransaction(db, async transaccion => {
    const actual = await transaccion.get(estado);
    const datos = actual.exists() ? actual.data() : { version: 0, ajustes: 0 };
    await escribir(transaccion);
    transaccion.set(estado, { ...datos, version: datos.version + 1 });
  });
}
