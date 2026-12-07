import assert from 'node:assert/strict';
import { test } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { deleteDoc, doc, getDoc, runTransaction, setDoc } from 'firebase/firestore';
import { usarEntorno } from './entorno.mjs';
import { rutaEstado } from './version.mjs';

const { ana, beto, sinSesion } = usarEntorno();
const intento = 'a1b2c3d4-e5f6-4a7b-8c9d-0e1f2a3b4c5d';

test('solo el propietario lee y guarda su suma de ajustes', async () => {
  const db = ana();
  const estado = doc(db, rutaEstado('ana'));
  await assertSucceeds(setDoc(estado, { version: 1, ajustes: -5_000, ultimoAjuste: intento }));
  await assertSucceeds(getDoc(estado));

  for (const intruso of [beto(), sinSesion()]) {
    const ajeno = doc(intruso, rutaEstado('ana'));
    await assertFails(getDoc(ajeno));
    await assertFails(setDoc(ajeno, { version: 2, ajustes: 0 }));
    await assertFails(deleteDoc(ajeno));
  }
  await assertFails(deleteDoc(estado));
  assert.deepEqual((await getDoc(estado)).data(), { version: 1, ajustes: -5_000, ultimoAjuste: intento });
});

test('cada escritura sube la versión exactamente en uno', async () => {
  const estado = doc(ana(), rutaEstado('ana'));
  await assertFails(setDoc(estado, { version: 0, ajustes: 0 }));
  await assertFails(setDoc(estado, { version: 2, ajustes: 0 }));
  await assertSucceeds(setDoc(estado, { version: 1, ajustes: 0 }));
  await assertFails(setDoc(estado, { version: 1, ajustes: -100 }));
  await assertFails(setDoc(estado, { version: 3, ajustes: -100 }));
  await assertSucceeds(setDoc(estado, { version: 2, ajustes: -100 }));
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
