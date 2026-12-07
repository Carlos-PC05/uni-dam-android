import assert from 'node:assert/strict';
import { test } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { deleteDoc, doc, getDoc, runTransaction, setDoc, updateDoc, writeBatch } from 'firebase/firestore';
import { usarEntorno } from './entorno.mjs';
import { conVersion, rutaEstado } from './version.mjs';

const { ana, beto, sinSesion, limpiar } = usarEntorno();

const RUTA = 'usuarios/ana/efectivo/saldoInicial';
const hoy = Math.floor(Date.now() / 86400000);

test('el saldo admite importes positivos, cero y negativos hasta hoy', async () => {
  for (const centimos of [150000, 0, -2550]) {
    await limpiar();
    await assertSucceeds(setDoc(doc(ana(), RUTA), { centimos, dia: hoy }));
  }
  await limpiar();
  await assertSucceeds(setDoc(doc(ana(), RUTA), { centimos: 1000, dia: hoy - 400 }));
});

test('solo el propietario lee y crea su saldo', async () => {
  await assertSucceeds(setDoc(doc(ana(), RUTA), { centimos: 1000, dia: hoy }));
  await assertSucceeds(getDoc(doc(ana(), RUTA)));

  await assertFails(getDoc(doc(beto(), RUTA)));
  await assertFails(getDoc(doc(sinSesion(), RUTA)));
  await assertFails(setDoc(doc(beto(), 'usuarios/ana/efectivo/otro'), { centimos: 1, dia: hoy }));
});

test('otro usuario o sin sesión no pueden crear el saldo ajeno', async () => {
  await assertFails(setDoc(doc(beto(), RUTA), { centimos: 1000, dia: hoy }));
  await assertFails(setDoc(doc(sinSesion(), RUTA), { centimos: 1000, dia: hoy }));
});

test('el saldo no se puede borrar ni modificar sin subir la versión del efectivo', async () => {
  await assertSucceeds(setDoc(doc(ana(), RUTA), { centimos: 1000, dia: hoy }));
  await assertFails(setDoc(doc(ana(), RUTA), { centimos: 2000, dia: hoy }));
  await assertFails(updateDoc(doc(ana(), RUTA), { centimos: 2000 }));
  await assertFails(deleteDoc(doc(ana(), RUTA)));
  const db = ana();
  await assertFails(conVersion(db, 'ana', t => t.delete(doc(db, RUTA))));
});

test('corregir el saldo cambia el importe, incluso a cero o negativo, pero nunca la fecha', async () => {
  const db = ana();
  const saldo = doc(db, RUTA);
  await assertSucceeds(setDoc(saldo, { centimos: 100_000, dia: hoy - 3 }));

  for (const centimos of [110_000, 0, -2_550]) {
    await assertSucceeds(conVersion(db, 'ana', t => t.update(saldo, { centimos })));
  }
  assert.deepEqual((await getDoc(saldo)).data(), { centimos: -2_550, dia: hoy - 3 });

  for (const cambio of [{ dia: hoy - 2 }, { centimos: 10.5 }, { centimos: '1000' }, { nota: 'x' }]) {
    await assertFails(conVersion(db, 'ana', t => t.update(saldo, cambio)));
  }
  assert.deepEqual((await getDoc(saldo)).data(), { centimos: -2_550, dia: hoy - 3 });
});

test('otro usuario no puede corregir el saldo ajeno', async () => {
  await setDoc(doc(ana(), RUTA), { centimos: 1000, dia: hoy });
  for (const intruso of [beto(), sinSesion()]) {
    const lote = writeBatch(intruso);
    lote.update(doc(intruso, RUTA), { centimos: 5000 });
    lote.set(doc(intruso, rutaEstado('ana')), { version: 1, ajustes: 0 });
    await assertFails(lote.commit());
  }
});

test('el saldo exige céntimos enteros, día válido y ningún otro campo', async () => {
  const saldo = doc(ana(), RUTA);
  await assertFails(setDoc(saldo, { centimos: 10.5, dia: hoy }));
  await assertFails(setDoc(saldo, { centimos: '1000', dia: hoy }));
  await assertFails(setDoc(saldo, { centimos: 1000 }));
  await assertFails(setDoc(saldo, { dia: hoy }));
  await assertFails(setDoc(saldo, { centimos: 1000, dia: hoy, nota: 'x' }));
  await assertFails(setDoc(saldo, { centimos: 1000, dia: -719163 }));
});

test('el saldo no admite fechas futuras', async () => {
  await assertFails(setDoc(doc(ana(), RUTA), { centimos: 1000, dia: hoy + 2 }));
});

test('una transacción repetida no cambia el saldo ya guardado', async () => {
  const db = ana();
  const referencia = doc(db, RUTA);
  async function crearSiNoExiste(centimos) {
    return runTransaction(db, async (transaccion) => {
      const actual = await transaccion.get(referencia);
      if (actual.exists()) {
        return actual.data().centimos;
      }
      transaccion.set(referencia, { centimos, dia: hoy });
      return centimos;
    });
  }

  await assertSucceeds(crearSiNoExiste(1000));
  const segunda = await crearSiNoExiste(5000);
  if (segunda !== 1000) {
    throw new Error(`se esperaba conservar 1000 y se obtuvo ${segunda}`);
  }
});
