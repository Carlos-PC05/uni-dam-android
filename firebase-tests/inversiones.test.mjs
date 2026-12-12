import { test } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { collection, deleteDoc, doc, getDoc, getDocs, setDoc, updateDoc, writeBatch } from 'firebase/firestore';
import { usarEntorno } from './entorno.mjs';

const { ana, beto, sinSesion } = usarEntorno();
const rutaInversiones = 'usuarios/ana/inversiones';
const inversionId = '11111111-2222-3333-4444-555555555555';
const hoy = Math.floor(Date.now() / 86400000);
const compra = hoy - 5;

const inversionBase = {
  nombre: 'ETF S&P 500',
  tipo: 'FONDOS',
  fechaCompraDia: compra,
  importeCompraCentimos: 100_000,
  descontarEfectivo: false,
};

function crearConInicial(db, id, datosInversion, datosInicial = null) {
  const lote = writeBatch(db);
  const invRef = doc(db, rutaInversiones, id);
  const inicial = datosInicial ?? {
    dia: datosInversion.fechaCompraDia,
    centimos: datosInversion.importeCompraCentimos,
  };
  const valRef = doc(db, `${rutaInversiones}/${id}/valoraciones`, String(inicial.dia));
  lote.set(invRef, datosInversion);
  lote.set(valRef, inicial);
  return lote.commit();
}

test('solo el propietario puede crear, consultar y listar sus inversiones', async () => {
  const db = ana();
  const ref = doc(db, rutaInversiones, inversionId);
  await assertSucceeds(crearConInicial(db, inversionId, inversionBase));
  await assertSucceeds(getDoc(ref));
  await assertSucceeds(getDocs(collection(db, rutaInversiones)));

  for (const intruso of [beto(), sinSesion()]) {
    await assertFails(getDoc(doc(intruso, rutaInversiones, inversionId)));
    await assertFails(getDocs(collection(intruso, rutaInversiones)));
    await assertFails(crearConInicial(intruso, '22222222-2222-3333-4444-555555555555', inversionBase));
  }

  await assertFails(updateDoc(ref, { importeCompraCentimos: 200_000 }));
  await assertFails(deleteDoc(doc(beto(), rutaInversiones, inversionId)));
  const loteBorrado = writeBatch(db);
  loteBorrado.delete(doc(db, `${rutaInversiones}/${inversionId}/valoraciones/${compra}`));
  loteBorrado.set(doc(db, "usuarios/ana/inversionesEliminadas", inversionId), { eliminada: true });
  loteBorrado.delete(ref);
  await assertSucceeds(loteBorrado.commit());
});

test('exige valoración inicial exacta al crear la inversión y valida sus campos', async () => {
  const db = ana();
  const ref = doc(db, rutaInversiones, inversionId);

  // Sin valoración inicial en el lote debe fallar
  await assertFails(setDoc(ref, inversionBase));

  // Valoración inicial con importe distinto o fecha distinta a la de compra debe fallar
  await assertFails(crearConInicial(db, inversionId, inversionBase, {
    dia: compra,
    centimos: 99_999,
  }));
  await assertFails(crearConInicial(db, inversionId, inversionBase, {
    dia: hoy,
    centimos: 100_000,
  }));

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
    await assertFails(crearConInicial(db, inversionId, { ...inversionBase, ...cambio }));
  }

  await assertFails(crearConInicial(db, 'id-no-uuid', inversionBase));
  await assertSucceeds(crearConInicial(db, inversionId, {
    ...inversionBase,
    tipo: 'ACCIONES',
    ticker: 'AAPL',
  }));
});

test('garantiza una única valoración por día e impide fechas anteriores o importes negativos', async () => {
  const db = ana();
  const invRef = doc(db, rutaInversiones, inversionId);
  const valInicialRef = doc(db, `${rutaInversiones}/${inversionId}/valoraciones`, String(compra));
  const valActualRef = doc(db, `${rutaInversiones}/${inversionId}/valoraciones`, String(hoy));

  // Batch atómico: inversión + valoración inicial + valoración actual
  const lote = writeBatch(db);
  lote.set(invRef, inversionBase);
  lote.set(valInicialRef, { dia: compra, centimos: 100_000 });
  lote.set(valActualRef, { dia: hoy, centimos: 112_500 });
  await assertSucceeds(lote.commit());
  await assertSucceeds(getDoc(valInicialRef));
  await assertSucceeds(getDoc(valActualRef));

  // La edición actualiza el único documento del día. Un ID distinto se rechaza.
  await assertSucceeds(updateDoc(valActualRef, { centimos: 115_000 }));
  await assertFails(setDoc(
    doc(db, `${rutaInversiones}/${inversionId}/valoraciones`, String(hoy - 1)),
    { dia: hoy - 2, centimos: 105_000 }
  ));

  // Rechaza valoración anterior a la fecha de compra o negativa
  await assertFails(setDoc(
    doc(db, `${rutaInversiones}/${inversionId}/valoraciones`, String(compra - 1)),
    { dia: compra - 1, centimos: 90_000 }
  ));
  await assertFails(setDoc(
    doc(db, `${rutaInversiones}/${inversionId}/valoraciones`, String(hoy - 1)),
    { dia: hoy - 1, centimos: -1 }
  ));

  // Otro usuario no puede leer ni crear valoraciones ajenas
  for (const intruso of [beto(), sinSesion()]) {
    await assertFails(getDoc(doc(intruso, `${rutaInversiones}/${inversionId}/valoraciones`, String(hoy))));
    await assertFails(setDoc(
      doc(intruso, `${rutaInversiones}/${inversionId}/valoraciones`, String(hoy - 2)),
      { dia: hoy - 2, centimos: 120_000 }
    ));
  }
});