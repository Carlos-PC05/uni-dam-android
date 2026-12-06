import { test } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { collection, deleteDoc, doc, getDoc, getDocs, runTransaction, setDoc, updateDoc } from 'firebase/firestore';
import { usarEntorno } from './entorno.mjs';

const { ana, beto, sinSesion } = usarEntorno();

const SALDO_ANA = 'usuarios/ana/efectivo/saldoInicial';
const COLECCION_ANA = 'usuarios/ana/movimientos';
const hoy = Math.floor(Date.now() / 86400000);
const fechaSaldo = hoy - 10;

async function prepararSaldoAna() {
  await assertSucceeds(setDoc(doc(ana(), SALDO_ANA), { centimos: 100000, dia: fechaSaldo }));
}

function movimientoValido(extra = {}) {
  return {
    centimos: 50000,
    dia: hoy,
    categoria: 'INGRESO',
    nota: 'Nómina',
    creadoEn: 1700000000000,
    ...extra,
  };
}

test('el propietario crea y lee sus movimientos dentro del rango válido de fechas', async () => {
  await prepararSaldoAna();
  const db = ana();

  await assertSucceeds(setDoc(doc(db, `${COLECCION_ANA}/m1`), movimientoValido({ dia: fechaSaldo })));
  await assertSucceeds(
    setDoc(
      doc(db, `${COLECCION_ANA}/m2`),
      movimientoValido({ centimos: 20000, dia: hoy, categoria: 'COMIDA', nota: '' })
    )
  );

  await assertSucceeds(getDoc(doc(db, `${COLECCION_ANA}/m1`)));
  await assertSucceeds(getDocs(collection(db, COLECCION_ANA)));
});

test('no permite crear movimientos sin saldo inicial configurado', async () => {
  await assertFails(setDoc(doc(ana(), `${COLECCION_ANA}/m1`), movimientoValido()));
});

test('rechaza fechas anteriores al saldo inicial o futuras', async () => {
  await prepararSaldoAna();
  const db = ana();

  await assertFails(setDoc(doc(db, `${COLECCION_ANA}/m-antiguo`), movimientoValido({ dia: fechaSaldo - 1 })));
  await assertFails(setDoc(doc(db, `${COLECCION_ANA}/m-futuro`), movimientoValido({ dia: hoy + 2 })));
});

test('valida importe positivo entero, categoría fija, nota hasta 200 y campos exactos', async () => {
  await prepararSaldoAna();
  const db = ana();

  await assertFails(setDoc(doc(db, `${COLECCION_ANA}/cero`), movimientoValido({ centimos: 0 })));
  await assertFails(setDoc(doc(db, `${COLECCION_ANA}/neg`), movimientoValido({ centimos: -100 })));
  await assertFails(setDoc(doc(db, `${COLECCION_ANA}/dec`), movimientoValido({ centimos: 10.5 })));
  await assertFails(setDoc(doc(db, `${COLECCION_ANA}/cat`), movimientoValido({ categoria: 'INVERSION' })));
  await assertFails(setDoc(doc(db, `${COLECCION_ANA}/larga`), movimientoValido({ nota: 'a'.repeat(201) })));
  await assertFails(setDoc(doc(db, `${COLECCION_ANA}/extra`), movimientoValido({ otro: 1 })));

  const sinNota = movimientoValido();
  delete sinNota.nota;
  await assertFails(setDoc(doc(db, `${COLECCION_ANA}/sin-nota`), sinNota));

  await assertSucceeds(setDoc(doc(db, `${COLECCION_ANA}/nota-max`), movimientoValido({ nota: 'a'.repeat(200) })));
});

test('aísla los movimientos entre usuarios y sin sesión', async () => {
  await prepararSaldoAna();
  await assertSucceeds(setDoc(doc(ana(), `${COLECCION_ANA}/m1`), movimientoValido()));

  await assertFails(getDoc(doc(beto(), `${COLECCION_ANA}/m1`)));
  await assertFails(getDocs(collection(beto(), COLECCION_ANA)));
  await assertFails(setDoc(doc(beto(), `${COLECCION_ANA}/m2`), movimientoValido()));

  await assertFails(getDoc(doc(sinSesion(), `${COLECCION_ANA}/m1`)));
  await assertFails(setDoc(doc(sinSesion(), `${COLECCION_ANA}/m2`), movimientoValido()));
});

test('no permite sobrescribir, editar ni eliminar movimientos en este ticket', async () => {
  await prepararSaldoAna();
  const ref = doc(ana(), `${COLECCION_ANA}/m1`);
  await assertSucceeds(setDoc(ref, movimientoValido()));

  await assertFails(setDoc(ref, movimientoValido({ centimos: 99999 })));
  await assertFails(updateDoc(ref, { centimos: 99999 }));
  await assertFails(deleteDoc(ref));
});

test('una transacción idempotente repetida no duplica ni altera el movimiento confirmado', async () => {
  await prepararSaldoAna();
  const db = ana();
  const ref = doc(db, `${COLECCION_ANA}/id-unico`);

  async function crearSiNoExiste(centimos) {
    return runTransaction(db, async (tx) => {
      const actual = await tx.get(ref);
      if (actual.exists()) {
        return actual.data().centimos;
      }
      tx.set(ref, movimientoValido({ centimos }));
      return centimos;
    });
  }

  await assertSucceeds(crearSiNoExiste(50000));
  const repetido = await crearSiNoExiste(99999);
  if (repetido !== 50000) {
    throw new Error(`se esperaba conservar 50000 y se obtuvo ${repetido}`);
  }
});
