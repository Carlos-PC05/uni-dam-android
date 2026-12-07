import assert from 'node:assert/strict';
import { test } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { collection, deleteDoc, doc, getDoc, getDocs, runTransaction, setDoc, updateDoc, writeBatch } from 'firebase/firestore';
import { usarEntorno } from './entorno.mjs';
import { conVersion, rutaEstado } from './version.mjs';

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

// Escrituras de Ana como las hace la app: siempre subiendo la versión del efectivo
const guardar = (db, referencia, datos) => conVersion(db, 'ana', t => t.set(referencia, datos));
const modificar = (db, referencia, cambios) => conVersion(db, 'ana', t => t.update(referencia, cambios));
const borrar = (db, referencia) => conVersion(db, 'ana', t => t.delete(referencia));

test('solo el propietario puede crear, consultar y listar movimientos', async () => {
  const db = ana();
  await crearSaldo(db);
  await assertSucceeds(guardar(db, doc(db, ruta, id), ingreso));
  await assertSucceeds(getDoc(doc(db, ruta, id)));
  await assertSucceeds(getDocs(collection(db, ruta)));

  for (const intruso of [beto(), sinSesion()]) {
    await assertFails(getDoc(doc(intruso, ruta, id)));
    await assertFails(getDocs(collection(intruso, ruta)));
    // Aunque intente subir la versión de Ana en el mismo lote
    const lote = writeBatch(intruso);
    lote.set(doc(intruso, ruta, '755705da-0907-41e0-bdd4-ec34d2709900'), ingreso);
    lote.set(doc(intruso, rutaEstado('ana')), { version: 2, ajustes: 0 });
    await assertFails(lote.commit());
  }
});

test('valida saldo previo, fechas inclusivas, céntimos, categorías y nota', async () => {
  const db = ana();
  const movimiento = doc(db, ruta, id);
  await assertFails(guardar(db, movimiento, ingreso));
  await crearSaldo(db);
  for (const cambio of cambiosInvalidos) {
    await assertFails(guardar(db, movimiento, { ...ingreso, ...cambio }));
  }
  await assertFails(guardar(db, doc(db, ruta, 'sin-id-de-intento'), ingreso));
  await assertSucceeds(guardar(db, movimiento, { centimos: 20_000, dia: hoy, categoria: 'COMIDA', nota: 'Compra' }));
});

test('crear, editar o borrar sin subir la versión del efectivo se rechaza', async () => {
  const db = ana();
  await crearSaldo(db);
  const movimiento = doc(db, ruta, id);
  await assertFails(setDoc(movimiento, ingreso));

  // Saltarse una versión tampoco vale
  const lote = writeBatch(db);
  lote.set(movimiento, ingreso);
  lote.set(doc(db, rutaEstado('ana')), { version: 2, ajustes: 0 });
  await assertFails(lote.commit());

  await assertSucceeds(guardar(db, movimiento, ingreso));
  await assertFails(updateDoc(movimiento, { centimos: 1 }));
  await assertFails(deleteDoc(movimiento));
  assert.deepEqual((await getDoc(doc(db, rutaEstado('ana')))).data(), { version: 1, ajustes: 0 });
});

test('repetir el mismo guardado conserva un único movimiento y sube la versión una vez', async () => {
  const db = ana();
  await crearSaldo(db);
  const movimiento = doc(db, ruta, id);
  const estado = doc(db, rutaEstado('ana'));

  // Igual que la app: si ya existe, no escribe nada
  function guardarSiNoExiste() {
    return runTransaction(db, async transaccion => {
      const actual = await transaccion.get(movimiento);
      const version = await transaccion.get(estado);
      if (actual.exists()) return actual.data();
      transaccion.set(movimiento, ingreso);
      transaccion.set(estado, { version: (version.data()?.version ?? 0) + 1, ajustes: 0 });
      return ingreso;
    });
  }

  // En secuencia, el segundo intento ve el movimiento y no escribe nada
  assert.deepEqual([await guardarSiNoExiste(), await guardarSiNoExiste()], [ingreso, ingreso]);

  // En paralelo, el emulador puede rechazar el intento perdedor por permisos en vez de
  // reintentarlo: la regla de versión se evalúa con la versión ya subida por el ganador.
  // Lo que importa se mantiene: nunca se duplica el movimiento ni la subida de versión.
  await borrar(db, movimiento);
  const resultados = await Promise.allSettled([guardarSiNoExiste(), guardarSiNoExiste()]);
  assert.ok(resultados.some(r => r.status === 'fulfilled'));
  for (const r of resultados.filter(r => r.status === 'rejected')) {
    assert.equal(r.reason.code, 'permission-denied');
  }
  assert.equal((await getDocs(collection(db, ruta))).size, 1);
  assert.equal((await getDoc(estado)).data().version, 3);
});

test('solo el propietario puede editar y eliminar sus movimientos', async () => {
  const db = ana();
  await crearSaldo(db);
  const movimiento = doc(db, ruta, id);
  await assertSucceeds(guardar(db, movimiento, { ...ingreso, nota: 'Nómina' }));

  for (const intruso of [beto(), sinSesion()]) {
    const ajeno = doc(intruso, ruta, id);
    await assertFails(setDoc(ajeno, { ...ingreso, centimos: 1 }));
    await assertFails(updateDoc(ajeno, { centimos: 1 }));
    await assertFails(deleteDoc(ajeno));
  }
  assert.deepEqual((await getDoc(movimiento)).data(), { ...ingreso, nota: 'Nómina' });

  // Reemplazar sin nota la elimina; una actualización parcial también se valida entera
  await assertSucceeds(guardar(db, movimiento, { centimos: 2_000, dia: hoy, categoria: 'COMIDA' }));
  await assertSucceeds(modificar(db, movimiento, { centimos: 2_500 }));
  assert.deepEqual((await getDoc(movimiento)).data(), { centimos: 2_500, dia: hoy, categoria: 'COMIDA' });

  await assertSucceeds(borrar(db, movimiento));
  assert.equal((await getDoc(movimiento)).exists(), false);
  assert.equal((await getDoc(doc(db, rutaEstado('ana')))).data().version, 4);
});

test('editar aplica las mismas validaciones que crear', async () => {
  const db = ana();
  await crearSaldo(db);
  const movimiento = doc(db, ruta, id);
  await assertSucceeds(guardar(db, movimiento, ingreso));

  for (const cambio of cambiosInvalidos) {
    await assertFails(guardar(db, movimiento, { ...ingreso, ...cambio }));
    await assertFails(modificar(db, movimiento, cambio));
  }
  assert.deepEqual((await getDoc(movimiento)).data(), ingreso);
});
