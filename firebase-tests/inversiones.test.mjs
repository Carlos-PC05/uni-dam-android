import { test } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { collection, deleteDoc, doc, getDoc, getDocs, setDoc, updateDoc, writeBatch } from 'firebase/firestore';
import { usarEntorno } from './entorno.mjs';

const { ana, beto, sinSesion } = usarEntorno();
const rutaInversiones = 'usuarios/ana/inversiones';
const inversionId = '11111111-2222-3333-4444-555555555555';
const valoracionId = 'aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee';
const hoy = Math.floor(Date.now() / 86400000);
const compra = hoy - 5;

const inversionBase = {
  nombre: 'ETF S&P 500',
  tipo: 'FONDOS',
  fechaCompraDia: compra,
  importeCompraCentimos: 100_000,
  descontarEfectivo: false,
};

test('solo el propietario puede crear, consultar y listar sus inversiones', async () => {
  const db = ana();
  const ref = doc(db, rutaInversiones, inversionId);
  await assertSucceeds(setDoc(ref, inversionBase));
  await assertSucceeds(getDoc(ref));
  await assertSucceeds(getDocs(collection(db, rutaInversiones)));

  for (const intruso of [beto(), sinSesion()]) {
    await assertFails(getDoc(doc(intruso, rutaInversiones, inversionId)));
    await assertFails(getDocs(collection(intruso, rutaInversiones)));
    await assertFails(setDoc(doc(intruso, rutaInversiones, '22222222-2222-3333-4444-555555555555'), inversionBase));
  }

  await assertFails(updateDoc(ref, { importeCompraCentimos: 200_000 }));
  await assertFails(deleteDoc(ref));
});

test('valida los campos de la inversión y restringe ticker a ACCIONES', async () => {
  const db = ana();
  const ref = doc(db, rutaInversiones, inversionId);

  for (const cambio of [
    { nombre: '' },
    { nombre: '   ' },
    { nombre: 'x'.repeat(81) },
    { tipo: 'CRIPTO' },
    { fechaCompraDia: hoy + 2 },
    { importeCompraCentimos: 0 },
    { importeCompraCentimos: -500 },
    { importeCompraCentimos: 10.5 },
    { descontarEfectivo: true },
    { ticker: 'SPY' }, // no permitido en FONDOS
    { extra: 1 },
  ]) {
    await assertFails(setDoc(ref, { ...inversionBase, ...cambio }));
  }

  await assertFails(setDoc(doc(db, rutaInversiones, 'id-no-uuid'), inversionBase));
  await assertSucceeds(setDoc(ref, {
    ...inversionBase,
    tipo: 'ACCIONES',
    ticker: 'AAPL',
  }));
});

test('permite crear valoración junto con la inversión en batch y valida fechas e importes', async () => {
  const db = ana();
  const invRef = doc(db, rutaInversiones, inversionId);
  const valRef = doc(db, `${rutaInversiones}/${inversionId}/valoraciones`, valoracionId);

  // Batch atómico: inversión + valoración inicial
  const lote = writeBatch(db);
  lote.set(invRef, inversionBase);
  lote.set(valRef, { dia: hoy, centimos: 112_500 });
  await assertSucceeds(lote.commit());
  await assertSucceeds(getDoc(valRef));

  // Rechaza valoración anterior a la fecha de compra o negativa
  await assertFails(setDoc(
    doc(db, `${rutaInversiones}/${inversionId}/valoraciones`, 'bbbbbbbb-bbbb-cccc-dddd-eeeeeeeeeeee'),
    { dia: compra - 1, centimos: 90_000 }
  ));
  await assertFails(setDoc(
    doc(db, `${rutaInversiones}/${inversionId}/valoraciones`, 'cccccccc-bbbb-cccc-dddd-eeeeeeeeeeee'),
    { dia: hoy, centimos: -1 }
  ));

  // Otro usuario no puede leer ni crear valoraciones ajenas
  for (const intruso of [beto(), sinSesion()]) {
    await assertFails(getDoc(doc(intruso, `${rutaInversiones}/${inversionId}/valoraciones`, valoracionId)));
    await assertFails(setDoc(
      doc(intruso, `${rutaInversiones}/${inversionId}/valoraciones`, 'dddddddd-bbbb-cccc-dddd-eeeeeeeeeeee'),
      { dia: hoy, centimos: 120_000 }
    ));
  }
});
