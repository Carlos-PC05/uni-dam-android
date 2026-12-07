import assert from 'node:assert/strict';
import { test } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { collection, deleteDoc, doc, getDoc, getDocs, runTransaction, setDoc, updateDoc } from 'firebase/firestore';
import { usarEntorno } from './entorno.mjs';

const { ana, beto, sinSesion } = usarEntorno();
const ruta = 'usuarios/ana/movimientos';
const id = '05abe3a6-dfa4-41fb-8eac-fa2aaa075147';
const hoy = Math.floor(Date.now() / 86400000);
const hoyRemoto = Math.floor((Date.now() + 14 * 3600000) / 86400000);
const inicio = hoy - 2;
const ingreso = { centimos: 50_001, dia: inicio, categoria: 'INGRESO' };
const cambiosInvalidos = [
  { dia: inicio - 1 }, { dia: hoyRemoto + 1 }, { dia: hoy - 0.5 },
  { centimos: 0 }, { centimos: -1 }, { centimos: 10.001 }, { centimos: '10' },
  { categoria: 'SALARIO' }, { nota: 10 }, { nota: 'a'.repeat(501) }, { signo: '+' }
];

function crearSaldo(db) {
  return setDoc(doc(db, 'usuarios/ana/efectivo/saldoInicial'), { centimos: 100_000, dia: inicio });
}

test('solo el propietario puede crear, consultar y listar movimientos', async () => {
  const db = ana();
  await crearSaldo(db);
  await assertSucceeds(setDoc(doc(db, ruta, id), ingreso));
  await assertSucceeds(getDoc(doc(db, ruta, id)));
  await assertSucceeds(getDocs(collection(db, ruta)));

  for (const intruso of [beto(), sinSesion()]) {
    await assertFails(getDoc(doc(intruso, ruta, id)));
    await assertFails(getDocs(collection(intruso, ruta)));
    await assertFails(setDoc(doc(intruso, ruta, '755705da-0907-41e0-bdd4-ec34d2709900'), ingreso));
  }
});

test('valida saldo previo, fechas inclusivas, céntimos, categorías y nota', async () => {
  const db = ana();
  const movimiento = doc(db, ruta, id);
  await assertFails(setDoc(movimiento, ingreso));
  await crearSaldo(db);
  for (const cambio of cambiosInvalidos) {
    await assertFails(setDoc(movimiento, { ...ingreso, ...cambio }));
  }
  await assertFails(setDoc(doc(db, ruta, 'sin-id-de-intento'), ingreso));
  await assertSucceeds(setDoc(movimiento, { centimos: 20_000, dia: hoy, categoria: 'COMIDA', nota: 'Compra' }));
});

test('repetir el mismo guardado conserva un único movimiento confirmado', async () => {
  const db = ana();
  await crearSaldo(db);
  const movimiento = doc(db, ruta, id);

  function guardar() {
    return runTransaction(db, async transaccion => {
      const actual = await transaccion.get(movimiento);
      if (actual.exists()) return actual.data();
      transaccion.set(movimiento, ingreso);
      return ingreso;
    });
  }

  assert.deepEqual(await Promise.all([guardar(), guardar()]), [ingreso, ingreso]);
  assert.equal((await getDocs(collection(db, ruta))).size, 1);
});

test('solo el propietario puede editar y eliminar sus movimientos', async () => {
  const db = ana();
  await crearSaldo(db);
  const movimiento = doc(db, ruta, id);
  await assertSucceeds(setDoc(movimiento, { ...ingreso, nota: 'Nómina' }));

  for (const intruso of [beto(), sinSesion()]) {
    const ajeno = doc(intruso, ruta, id);
    await assertFails(setDoc(ajeno, { ...ingreso, centimos: 1 }));
    await assertFails(updateDoc(ajeno, { centimos: 1 }));
    await assertFails(deleteDoc(ajeno));
  }
  assert.deepEqual((await getDoc(movimiento)).data(), { ...ingreso, nota: 'Nómina' });

  // Reemplazar sin nota la elimina; una actualización parcial también se valida entera
  await assertSucceeds(setDoc(movimiento, { centimos: 2_000, dia: hoy, categoria: 'COMIDA' }));
  await assertSucceeds(updateDoc(movimiento, { centimos: 2_500 }));
  assert.deepEqual((await getDoc(movimiento)).data(), { centimos: 2_500, dia: hoy, categoria: 'COMIDA' });

  await assertSucceeds(deleteDoc(movimiento));
  await assertSucceeds(deleteDoc(movimiento));
  assert.equal((await getDoc(movimiento)).exists(), false);
});

test('editar aplica las mismas validaciones que crear', async () => {
  const db = ana();
  await crearSaldo(db);
  const movimiento = doc(db, ruta, id);
  await assertSucceeds(setDoc(movimiento, ingreso));

  for (const cambio of cambiosInvalidos) {
    await assertFails(setDoc(movimiento, { ...ingreso, ...cambio }));
    await assertFails(updateDoc(movimiento, cambio));
  }
  assert.deepEqual((await getDoc(movimiento)).data(), ingreso);
});
