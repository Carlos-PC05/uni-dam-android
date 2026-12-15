import assert from 'node:assert/strict';
import { test } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import {
  collection,
  deleteDoc,
  doc,
  getDoc,
  getDocs,
  setDoc,
  updateDoc,
  writeBatch,
} from 'firebase/firestore';
import { usarEntorno } from './entorno.mjs';
import { rutaEstado } from './version.mjs';

const { ana, beto, sinSesion } = usarEntorno();
const hoy = Math.floor(Date.now() / 86_400_000);
const diaSaldo = hoy - 10;
const diaCompra = hoy - 5;

const movIngresoId = '11111111-1111-4111-8111-111111111111';
const movGastoId = '22222222-2222-4222-8222-222222222222';
const movBetoId = '33333333-3333-4333-8333-333333333333';
const invId = '44444444-4444-4444-8444-444444444444';
const invBetoId = '55555555-5555-4555-8555-555555555555';
const ajusteId = '66666666-6666-4666-8666-666666666666';
const opEditarId = '77777777-7777-4777-8777-777777777777';
const opEliminarId = '88888888-8888-4888-8888-888888888888';

test('recorrido integrado completo mantiene aislamiento estricto entre dos usuarios y sin sesión', async () => {
  const dbAna = ana();
  const dbBeto = beto();
  const dbAnon = sinSesion();

  // 1. Perfil y saldo inicial de Ana
  await assertSucceeds(setDoc(doc(dbAna, 'usuarios/ana'), { nombreCompleto: 'Ana López' }));
  await assertSucceeds(
    setDoc(doc(dbAna, 'usuarios/ana/efectivo/saldoInicial'), { centimos: 100_000, dia: diaSaldo })
  );

  // 2. Movimientos (ingreso 500 € y gasto 200 € → edición a 250 €) subiendo versión
  const crearIngreso = writeBatch(dbAna);
  crearIngreso.set(doc(dbAna, `usuarios/ana/movimientos/${movIngresoId}`), {
    centimos: 50_000,
    dia: diaSaldo,
    categoria: 'INGRESO',
    nota: 'Nómina',
  });
  crearIngreso.set(doc(dbAna, rutaEstado('ana')), { version: 1, ajustes: 0 });
  await assertSucceeds(crearIngreso.commit());

  const crearGasto = writeBatch(dbAna);
  crearGasto.set(doc(dbAna, `usuarios/ana/movimientos/${movGastoId}`), {
    centimos: 20_000,
    dia: diaCompra,
    categoria: 'COMIDA',
  });
  crearGasto.set(doc(dbAna, rutaEstado('ana')), { version: 2, ajustes: 0 });
  await assertSucceeds(crearGasto.commit());

  const editarGasto = writeBatch(dbAna);
  editarGasto.set(doc(dbAna, `usuarios/ana/movimientos/${movGastoId}`), {
    centimos: 25_000,
    dia: diaCompra,
    categoria: 'COMIDA',
  });
  editarGasto.set(doc(dbAna, rutaEstado('ana')), { version: 3, ajustes: 0 });
  await assertSucceeds(editarGasto.commit());

  // 3. Inversión descontada de 400 € + valoración posterior de 450 €
  const crearInversion = writeBatch(dbAna);
  crearInversion.set(doc(dbAna, `usuarios/ana/inversiones/${invId}`), {
    nombre: 'ETF S&P 500',
    tipo: 'FONDOS',
    fechaCompraDia: diaCompra,
    importeCompraCentimos: 40_000,
    descontarEfectivo: true,
    valoracionesDias: [diaCompra],
  });
  crearInversion.set(doc(dbAna, `usuarios/ana/inversiones/${invId}/valoraciones/${diaCompra}`), {
    dia: diaCompra,
    centimos: 40_000,
  });
  crearInversion.set(doc(dbAna, rutaEstado('ana')), {
    version: 4,
    ajustes: 0,
    descuentos: 40_000,
    ultimaCompra: invId,
  });
  await assertSucceeds(crearInversion.commit());

  const anadirValoracion = writeBatch(dbAna);
  anadirValoracion.update(doc(dbAna, `usuarios/ana/inversiones/${invId}`), {
    valoracionesDias: [diaCompra, hoy],
  });
  anadirValoracion.set(doc(dbAna, `usuarios/ana/inversiones/${invId}/valoraciones/${hoy}`), {
    dia: hoy,
    centimos: 45_000,
  });
  await assertSucceeds(anadirValoracion.commit());

  // 4. Ajuste de efectivo (−50 €) con comprobante y deuda (100 €)
  const ajustarEfectivo = writeBatch(dbAna);
  ajustarEfectivo.set(doc(dbAna, rutaEstado('ana')), {
    version: 5,
    ajustes: -5_000,
    ultimoAjuste: ajusteId,
    descuentos: 40_000,
    ultimaCompra: invId,
  });
  ajustarEfectivo.set(doc(dbAna, `usuarios/ana/ajustes/${ajusteId}`), { version: 5 });
  await assertSucceeds(ajustarEfectivo.commit());

  await assertSucceeds(setDoc(doc(dbAna, 'usuarios/ana/deuda/total'), { centimos: 10_000 }));

  // 5. Beto y sinSesion no pueden leer, listar, modificar ni borrar ningún dato de Ana
  for (const intruso of [dbBeto, dbAnon]) {
    await assertFails(getDoc(doc(intruso, 'usuarios/ana')));
    await assertFails(getDoc(doc(intruso, 'usuarios/ana/efectivo/saldoInicial')));
    await assertFails(getDoc(doc(intruso, rutaEstado('ana'))));
    await assertFails(getDoc(doc(intruso, 'usuarios/ana/deuda/total')));
    await assertFails(getDoc(doc(intruso, `usuarios/ana/ajustes/${ajusteId}`)));
    await assertFails(getDoc(doc(intruso, `usuarios/ana/movimientos/${movIngresoId}`)));
    await assertFails(getDocs(collection(intruso, 'usuarios/ana/movimientos')));
    await assertFails(getDoc(doc(intruso, `usuarios/ana/inversiones/${invId}`)));
    await assertFails(getDocs(collection(intruso, 'usuarios/ana/inversiones')));
    await assertFails(getDocs(collection(intruso, `usuarios/ana/inversiones/${invId}/valoraciones`)));

    await assertFails(setDoc(doc(intruso, 'usuarios/ana/deuda/total'), { centimos: 0 }));
    await assertFails(updateDoc(doc(intruso, 'usuarios/ana/efectivo/saldoInicial'), { centimos: 0 }));
    await assertFails(deleteDoc(doc(intruso, `usuarios/ana/movimientos/${movIngresoId}`)));
    await assertFails(deleteDoc(doc(intruso, `usuarios/ana/inversiones/${invId}`)));
  }

  // 6. Corregir compra descontada de 400 € a 500 € y verificar delta +100 € y comprobante
  const editarInversion = writeBatch(dbAna);
  editarInversion.set(doc(dbAna, `usuarios/ana/inversiones/${invId}`), {
    nombre: 'ETF S&P 500',
    tipo: 'FONDOS',
    fechaCompraDia: diaCompra,
    importeCompraCentimos: 50_000,
    descontarEfectivo: true,
    valoracionesDias: [diaCompra, hoy],
  });
  editarInversion.set(doc(dbAna, `usuarios/ana/inversiones/${invId}/valoraciones/${diaCompra}`), {
    dia: diaCompra,
    centimos: 50_000,
  });
  editarInversion.set(doc(dbAna, rutaEstado('ana')), {
    version: 6,
    ajustes: -5_000,
    ultimoAjuste: ajusteId,
    descuentos: 50_000,
    ultimaCompra: invId,
    ultimaOperacionInversion: opEditarId,
  });
  editarInversion.set(doc(dbAna, `usuarios/ana/operacionesInversion/${opEditarId}`), {
    version: 6,
    inversionId: invId,
    delta: 10_000,
  });
  await assertSucceeds(editarInversion.commit());
  await assertFails(getDoc(doc(dbBeto, `usuarios/ana/operacionesInversion/${opEditarId}`)));

  // 7. Eliminar movimiento y luego inversión descontada de Ana (revierte descuentos a 0)
  const borrarMov = writeBatch(dbAna);
  borrarMov.delete(doc(dbAna, `usuarios/ana/movimientos/${movGastoId}`));
  borrarMov.set(doc(dbAna, rutaEstado('ana')), {
    version: 7,
    ajustes: -5_000,
    ultimoAjuste: ajusteId,
    descuentos: 50_000,
    ultimaCompra: invId,
    ultimaOperacionInversion: opEditarId,
  });
  await assertSucceeds(borrarMov.commit());

  const borrarInv = writeBatch(dbAna);
  borrarInv.delete(doc(dbAna, `usuarios/ana/inversiones/${invId}/valoraciones/${diaCompra}`));
  borrarInv.delete(doc(dbAna, `usuarios/ana/inversiones/${invId}/valoraciones/${hoy}`));
  borrarInv.set(doc(dbAna, `usuarios/ana/inversionesEliminadas/${invId}`), { eliminada: true });
  borrarInv.delete(doc(dbAna, `usuarios/ana/inversiones/${invId}`));
  borrarInv.set(doc(dbAna, rutaEstado('ana')), {
    version: 8,
    ajustes: -5_000,
    ultimoAjuste: ajusteId,
    descuentos: 0,
    ultimaCompra: invId,
    ultimaOperacionInversion: opEliminarId,
  });
  borrarInv.set(doc(dbAna, `usuarios/ana/operacionesInversion/${opEliminarId}`), {
    version: 8,
    inversionId: invId,
    delta: -50_000,
  });
  await assertSucceeds(borrarInv.commit());

  assert.equal((await getDoc(doc(dbAna, rutaEstado('ana')))).data().descuentos, 0);
  assert.equal((await getDoc(doc(dbAna, `usuarios/ana/inversiones/${invId}`))).exists(), false);

  // 8. Beto opera de forma independiente con sus propios datos; Ana no puede leerlos
  await assertSucceeds(setDoc(doc(dbBeto, 'usuarios/beto'), { nombreCompleto: 'Beto Ruiz' }));
  await assertSucceeds(
    setDoc(doc(dbBeto, 'usuarios/beto/efectivo/saldoInicial'), { centimos: 20_000, dia: hoy })
  );
  const movBeto = writeBatch(dbBeto);
  movBeto.set(doc(dbBeto, `usuarios/beto/movimientos/${movBetoId}`), {
    centimos: 1_500,
    dia: hoy,
    categoria: 'TRANSPORTE',
  });
  movBeto.set(doc(dbBeto, rutaEstado('beto')), { version: 1, ajustes: 0 });
  await assertSucceeds(movBeto.commit());

  const invBeto = writeBatch(dbBeto);
  invBeto.set(doc(dbBeto, `usuarios/beto/inversiones/${invBetoId}`), {
    nombre: 'Oro físico',
    tipo: 'ORO',
    fechaCompraDia: hoy,
    importeCompraCentimos: 15_000,
    descontarEfectivo: false,
    valoracionesDias: [hoy],
  });
  invBeto.set(doc(dbBeto, `usuarios/beto/inversiones/${invBetoId}/valoraciones/${hoy}`), {
    dia: hoy,
    centimos: 15_000,
  });
  await assertSucceeds(invBeto.commit());
  await assertSucceeds(setDoc(doc(dbBeto, 'usuarios/beto/deuda/total'), { centimos: 5_000 }));

  await assertFails(getDoc(doc(dbAna, 'usuarios/beto')));
  await assertFails(getDoc(doc(dbAna, `usuarios/beto/movimientos/${movBetoId}`)));
  await assertFails(getDoc(doc(dbAna, `usuarios/beto/inversiones/${invBetoId}`)));
  await assertFails(getDoc(doc(dbAna, 'usuarios/beto/deuda/total')));
});
