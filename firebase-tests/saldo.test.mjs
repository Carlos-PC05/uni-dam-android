import { readFileSync } from 'node:fs';
import { after, before, beforeEach, test } from 'node:test';
import {
  assertFails,
  assertSucceeds,
  initializeTestEnvironment,
} from '@firebase/rules-unit-testing';
import { deleteDoc, doc, getDoc, runTransaction, setDoc, updateDoc } from 'firebase/firestore';

let entorno;

before(async () => {
  entorno = await initializeTestEnvironment({
    projectId: 'demo-vesta',
    firestore: {
      rules: readFileSync(new URL('../firestore.rules', import.meta.url), 'utf8'),
    },
  });
});

after(async () => {
  await entorno.cleanup();
});

beforeEach(async () => {
  await entorno.clearFirestore();
});

// USUARIOS DE PRUEBA
function ana() {
  return entorno.authenticatedContext('ana', { email: 'ana@example.com' }).firestore();
}

function beto() {
  return entorno.authenticatedContext('beto', { email: 'beto@example.com' }).firestore();
}

function sinSesion() {
  return entorno.unauthenticatedContext().firestore();
}

const RUTA = 'usuarios/ana/efectivo/saldoInicial';
const hoy = Math.floor(Date.now() / 86400000);

test('el saldo admite importes positivos, cero y negativos hasta hoy', async () => {
  for (const centimos of [150000, 0, -2550]) {
    await entorno.clearFirestore();
    await assertSucceeds(setDoc(doc(ana(), RUTA), { centimos, dia: hoy }));
  }
  await entorno.clearFirestore();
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

test('el saldo no se puede sobrescribir, modificar ni borrar', async () => {
  await assertSucceeds(setDoc(doc(ana(), RUTA), { centimos: 1000, dia: hoy }));
  await assertFails(setDoc(doc(ana(), RUTA), { centimos: 2000, dia: hoy }));
  await assertFails(updateDoc(doc(ana(), RUTA), { centimos: 2000 }));
  await assertFails(deleteDoc(doc(ana(), RUTA)));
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
