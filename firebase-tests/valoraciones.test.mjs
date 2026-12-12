import assert from 'node:assert/strict';
import { test } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { collection, deleteDoc, doc, getDoc, getDocs, setDoc, updateDoc, writeBatch } from 'firebase/firestore';
import { usarEntorno } from './entorno.mjs';

const { ana, beto } = usarEntorno();
const id = '11111111-2222-3333-4444-555555555555';
const marcaEliminada = (db) => doc(db, 'usuarios/ana/inversionesEliminadas', id);
const hoy = Math.floor(Date.now() / 86_400_000);
const compra = hoy - 7;
const ruta = `usuarios/ana/inversiones/${id}`;
const inversion = (db) => doc(db, ruta);
const valoracion = (db, dia) => doc(db, ruta, 'valoraciones', String(dia));

async function crear(db) {
  const lote = writeBatch(db);
  lote.set(inversion(db), {
    nombre: 'Fondo', tipo: 'FONDOS', fechaCompraDia: compra, importeCompraCentimos: 40_000,
    descontarEfectivo: false, valoracionesDias: [compra],
  });
  lote.set(valoracion(db, compra), { dia: compra, centimos: 40_000 });
  await assertSucceeds(lote.commit());
}

function anadir(db, dia, centimos, dias) {
  const lote = writeBatch(db);
  lote.update(inversion(db), { valoracionesDias: [...dias, dia] });
  lote.set(valoracion(db, dia), { dia, centimos });
  return lote.commit();
}

test('la inicial admite cero y se conserva al corregir solo la fecha de compra', async () => {
  const db = ana();
  await crear(db);
  await assertSucceeds(updateDoc(valoracion(db, compra), { centimos: 0 }));
  await assertFails(deleteDoc(valoracion(db, compra)));
  await assertFails(updateDoc(inversion(db), { importeCompraCentimos: 45_000 }));
  await assertSucceeds(updateDoc(inversion(db), { nombre: 'Fondo global' }));
  assert.equal((await getDoc(valoracion(db, compra))).data().centimos, 0);
  assert.equal((await getDoc(inversion(db))).data().importeCompraCentimos, 40_000);

  const diaNuevo = compra - 1;
  const mover = writeBatch(db);
  mover.update(inversion(db), { fechaCompraDia: diaNuevo, valoracionesDias: [diaNuevo] });
  mover.delete(valoracion(db, compra));
  mover.set(valoracion(db, diaNuevo), { dia: diaNuevo, centimos: 0 });
  await assertSucceeds(mover.commit());

  const corregir = writeBatch(db);
  corregir.update(inversion(db), { importeCompraCentimos: 45_000 });
  corregir.update(valoracion(db, diaNuevo), { centimos: 45_000 });
  await assertSucceeds(corregir.commit());
});

test('valida fechas, céntimos y propiedad, y permite editar y eliminar valoraciones posteriores', async () => {
  const db = ana();
  await crear(db);
  for (const [dia, centimos] of [[compra - 1, 100], [hoy + 2, 100], [hoy, -1], [hoy, 1.5]]) {
    await assertFails(anadir(db, dia, centimos, [compra]));
  }
  await assertFails(setDoc(doc(db, ruta, 'valoraciones', 'duplicada'), { dia: compra, centimos: 0 }));
  await assertFails(anadir(db, compra, 0, [compra]));
  assert.equal((await assertSucceeds(getDoc(valoracion(db, hoy)))).exists(), false);
  await assertFails(getDoc(valoracion(beto(), hoy)));
  await assertSucceeds(anadir(db, hoy, 0, [compra]));
  await assertSucceeds(updateDoc(valoracion(db, hoy), { centimos: 44_000 }));
  await assertFails(updateDoc(valoracion(beto(), hoy), { centimos: 0 }));
  await assertFails(deleteDoc(valoracion(beto(), hoy)));

  const mover = writeBatch(db);
  mover.update(inversion(db), { valoracionesDias: [compra, hoy - 1] });
  mover.delete(valoracion(db, hoy));
  mover.set(valoracion(db, hoy - 1), { dia: hoy - 1, centimos: 44_000 });
  await assertSucceeds(mover.commit());
  const borrar = writeBatch(db);
  borrar.update(inversion(db), { valoracionesDias: [compra] });
  borrar.delete(valoracion(db, hoy - 1));
  await assertSucceeds(borrar.commit());
});

test('permite eliminar una inversión con más de tres valoraciones', async () => {
  const db = ana();
  await crear(db);
  const dias = [compra];
  for (let dia = compra + 1; dia <= hoy; dia++) {
    await assertSucceeds(anadir(db, dia, 40_000, dias));
    dias.push(dia);
  }
  await assertFails(deleteDoc(inversion(db)));
  const borrar = writeBatch(db);
  for (const dia of dias) borrar.delete(valoracion(db, dia));
  borrar.set(marcaEliminada(db), { eliminada: true });
  borrar.delete(inversion(db));
  await assertSucceeds(borrar.commit());
  assert.equal((await getDoc(inversion(db))).exists(), false);
  await assertFails(getDocs(collection(db, ruta, 'valoraciones')));
});

test('una inversión eliminada no puede recuperar su identificador', async () => {
  const db = ana();
  await crear(db);
  await assertSucceeds(anadir(db, hoy, 0, [compra]));
  const parcial = writeBatch(db);
  parcial.delete(valoracion(db, compra));
  parcial.delete(inversion(db));
  await assertFails(parcial.commit());

  const borrar = writeBatch(db);
  borrar.delete(valoracion(db, compra));
  borrar.delete(valoracion(db, hoy));
  borrar.delete(inversion(db));
  borrar.set(marcaEliminada(db), { eliminada: true });
  await assertSucceeds(borrar.commit());

  const reutilizar = writeBatch(db);
  reutilizar.set(inversion(db), {
    nombre: 'Otro fondo', tipo: 'FONDOS', fechaCompraDia: hoy - 1, importeCompraCentimos: 40_000,
    descontarEfectivo: false, valoracionesDias: [hoy - 1],
  });
  reutilizar.set(valoracion(db, hoy - 1), { dia: hoy - 1, centimos: 40_000 });
  await assertFails(reutilizar.commit());
});
