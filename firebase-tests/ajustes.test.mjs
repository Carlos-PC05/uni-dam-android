import assert from 'node:assert/strict';
import { test } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { deleteDoc, doc, getDoc, runTransaction, setDoc, writeBatch } from 'firebase/firestore';
import { usarEntorno } from './entorno.mjs';
import { rutaEstado } from './version.mjs';

const { ana, beto, sinSesion } = usarEntorno();
const intento = 'a1b2c3d4-e5f6-4a7b-8c9d-0e1f2a3b4c5d';
const otroIntento = 'b2c3d4e5-f6a7-4b8c-9d0e-1f2a3b4c5d6e';

const rutaComprobante = (uid, id) => `usuarios/${uid}/ajustes/${id}`;

// Igual que la app: el ajuste y su comprobante se escriben en la misma operación
function ajustar(db, uid, version, ajustes, id) {
  const lote = writeBatch(db);
  lote.set(doc(db, rutaEstado(uid)), { version, ajustes, ultimoAjuste: id });
  lote.set(doc(db, rutaComprobante(uid, id)), { version });
  return lote.commit();
}

test('solo el propietario lee y guarda su suma de ajustes', async () => {
  const db = ana();
  const estado = doc(db, rutaEstado('ana'));
  await assertSucceeds(ajustar(db, 'ana', 1, -5_000, intento));
  await assertSucceeds(getDoc(estado));
  await assertSucceeds(getDoc(doc(db, rutaComprobante('ana', intento))));

  for (const intruso of [beto(), sinSesion()]) {
    const ajeno = doc(intruso, rutaEstado('ana'));
    await assertFails(getDoc(ajeno));
    await assertFails(setDoc(ajeno, { version: 2, ajustes: 0 }));
    await assertFails(deleteDoc(ajeno));
    await assertFails(getDoc(doc(intruso, rutaComprobante('ana', intento))));
    await assertFails(ajustar(intruso, 'ana', 2, -1_000, otroIntento));
  }
  await assertFails(deleteDoc(estado));
  assert.deepEqual((await getDoc(estado)).data(), { version: 1, ajustes: -5_000, ultimoAjuste: intento });
});

test('cada escritura sube la versión exactamente en uno', async () => {
  const db = ana();
  const estado = doc(db, rutaEstado('ana'));
  await assertFails(setDoc(estado, { version: 0, ajustes: 0 }));
  await assertFails(setDoc(estado, { version: 2, ajustes: 0 }));
  await assertSucceeds(setDoc(estado, { version: 1, ajustes: 0 }));
  await assertFails(ajustar(db, 'ana', 1, -100, intento));
  await assertFails(ajustar(db, 'ana', 3, -100, intento));
  await assertSucceeds(ajustar(db, 'ana', 2, -100, intento));
});

test('cambiar la suma de ajustes exige crear a la vez su comprobante', async () => {
  const db = ana();
  const estado = doc(db, rutaEstado('ana'));
  await setDoc(estado, { version: 1, ajustes: 0 });

  // Sin comprobante, con el comprobante de otro id o con el comprobante solo
  await assertFails(setDoc(estado, { version: 2, ajustes: -5_000, ultimoAjuste: intento }));
  const cruzado = writeBatch(db);
  cruzado.set(estado, { version: 2, ajustes: -5_000, ultimoAjuste: intento });
  cruzado.set(doc(db, rutaComprobante('ana', otroIntento)), { version: 2 });
  await assertFails(cruzado.commit());
  await assertFails(setDoc(doc(db, rutaComprobante('ana', intento)), { version: 2 }));
  await assertFails(ajustar(db, 'ana', 2, -5_000, 'no-es-un-uuid'));

  await assertSucceeds(ajustar(db, 'ana', 2, -5_000, intento));
});

test('un ajuste aplicado no se repite aunque después llegue otro (A, B y reintento de A)', async () => {
  const db = ana();
  const estado = doc(db, rutaEstado('ana'));
  const comprobanteA = doc(db, rutaComprobante('ana', intento));
  await setDoc(estado, { version: 1, ajustes: 0 });

  // A ajusta a 850 € (−50 €) y pierde la respuesta; B ajusta después a 800 € (−100 € en total)
  await ajustar(db, 'ana', 2, -5_000, intento);
  await ajustar(db, 'ana', 3, -10_000, otroIntento);

  // Igual que la app: el reintento de A encuentra su comprobante y no escribe
  const aplicadoOtraVez = await runTransaction(db, async transaccion => {
    if ((await transaccion.get(comprobanteA)).exists()) return false;
    transaccion.set(estado, { version: 4, ajustes: -5_000, ultimoAjuste: intento });
    return true;
  });
  assert.equal(aplicadoOtraVez, false);

  // Y aunque un cliente lo intentara, las reglas no dejan reutilizar ni tocar el comprobante
  await assertFails(ajustar(db, 'ana', 4, -5_000, intento));
  await assertFails(setDoc(comprobanteA, { version: 4 }));
  await assertFails(deleteDoc(comprobanteA));

  assert.deepEqual((await getDoc(estado)).data(), { version: 3, ajustes: -10_000, ultimoAjuste: otroIntento });
});

test('los ajustes exigen céntimos enteros, un id de intento válido y ningún otro campo', async () => {
  const estado = doc(ana(), rutaEstado('ana'));
  for (const datos of [
    { version: 1, ajustes: 10.5 }, { version: 1, ajustes: '10' }, { version: 1 },
    { version: 1, ajustes: 0, ultimoAjuste: 'repetido' }, { version: 1, ajustes: 0, ultimoAjuste: 7 },
    { version: 1, ajustes: 0, nota: 'x' }, { version: '1', ajustes: 0 }
  ]) {
    await assertFails(setDoc(estado, datos));
  }
  await assertSucceeds(setDoc(estado, { version: 1, ajustes: 0 }));
});

test('un ajuste calculado con una versión antigua no se guarda', async () => {
  const db = ana();
  const estado = doc(db, rutaEstado('ana'));
  await setDoc(estado, { version: 1, ajustes: 0 });
  const leida = (await getDoc(estado)).data().version;

  // Otro dispositivo cambia el efectivo mientras tanto
  await setDoc(estado, { version: 2, ajustes: 0 });

  // Igual que la app: solo guarda si la versión sigue siendo la leída
  const guardado = await runTransaction(db, async transaccion => {
    const actual = (await transaccion.get(estado)).data();
    if (actual.version !== leida) return false;
    transaccion.set(estado, { version: actual.version + 1, ajustes: -5_000, ultimoAjuste: intento });
    return true;
  });
  assert.equal(guardado, false);
  assert.deepEqual((await getDoc(estado)).data(), { version: 2, ajustes: 0 });
});
