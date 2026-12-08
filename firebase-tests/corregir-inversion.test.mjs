import assert from 'node:assert/strict';
import { test } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { doc, getDoc, writeBatch } from 'firebase/firestore';
import { usarEntorno } from './entorno.mjs';
import { rutaEstado } from './version.mjs';

const { ana, beto } = usarEntorno();
const hoy = Math.floor(Date.now() / 86400000);
const diaSaldo = hoy - 15;
const diaCompra = hoy - 10;
const compraId = '11111111-2222-4333-8444-555555555555';
const opId1 = 'aaaaaaaa-1111-4111-8111-111111111111';
const opId2 = 'bbbbbbbb-2222-4222-8222-222222222222';

const rutaInversion = (uid, id) => `usuarios/${uid}/inversiones/${id}`;
const rutaComprobanteOp = (uid, id) => `usuarios/${uid}/operacionesInversion/${id}`;

async function prepararCompraDescontada(db, { importe = 40_000, descontar = true } = {}) {
  const loteSaldo = writeBatch(db);
  loteSaldo.set(doc(db, 'usuarios/ana/efectivo/saldoInicial'), { centimos: 150_000, dia: diaSaldo });
  await assertSucceeds(loteSaldo.commit());

  const lote = writeBatch(db);
  lote.set(doc(db, rutaInversion('ana', compraId)), {
    nombre: 'ETF Mundial',
    tipo: 'FONDOS',
    fechaCompraDia: diaCompra,
    importeCompraCentimos: importe,
    descontarEfectivo: descontar,
  });
  lote.set(doc(db, `${rutaInversion('ana', compraId)}/valoraciones/${diaCompra}`), {
    dia: diaCompra,
    centimos: importe,
  });
  if (descontar) {
    lote.set(doc(db, rutaEstado('ana')), {
      version: 1,
      ajustes: 0,
      descuentos: importe,
      ultimaCompra: compraId,
    });
  }
  await assertSucceeds(lote.commit());
}

test('corregir importe descontado de 400 € a 500 € reduce efectivo solo 100 € y actualiza valoración inicial', async () => {
  const db = ana();
  await prepararCompraDescontada(db, { importe: 40_000, descontar: true });

  const lote = writeBatch(db);
  lote.set(doc(db, rutaInversion('ana', compraId)), {
    nombre: 'ETF Mundial',
    tipo: 'FONDOS',
    fechaCompraDia: diaCompra,
    importeCompraCentimos: 50_000,
    descontarEfectivo: true,
  });
  lote.set(doc(db, `${rutaInversion('ana', compraId)}/valoraciones/${diaCompra}`), {
    dia: diaCompra,
    centimos: 50_000,
  });
  lote.set(doc(db, rutaEstado('ana')), {
    version: 2,
    ajustes: 0,
    descuentos: 50_000,
    ultimaCompra: compraId,
    ultimaOperacionInversion: opId1,
  });
  lote.set(doc(db, rutaComprobanteOp('ana', opId1)), { version: 2 });

  await assertSucceeds(lote.commit());

  assert.equal((await getDoc(doc(db, rutaEstado('ana')))).data().descuentos, 50_000);
  assert.equal((await getDoc(doc(db, `${rutaInversion('ana', compraId)}/valoraciones/${diaCompra}`))).data().centimos, 50_000);
});

test('cambiar el interruptor aplica o revierte el descuento atómicamente', async () => {
  const db = ana();
  await prepararCompraDescontada(db, { importe: 40_000, descontar: true });

  // Apagar interruptor: revierte 400 €
  const apagar = writeBatch(db);
  apagar.set(doc(db, rutaInversion('ana', compraId)), {
    nombre: 'ETF Mundial',
    tipo: 'FONDOS',
    fechaCompraDia: diaCompra,
    importeCompraCentimos: 40_000,
    descontarEfectivo: false,
  });
  apagar.set(doc(db, rutaEstado('ana')), {
    version: 2,
    ajustes: 0,
    descuentos: 0,
    ultimaCompra: compraId,
    ultimaOperacionInversion: opId1,
  });
  apagar.set(doc(db, rutaComprobanteOp('ana', opId1)), { version: 2 });
  await assertSucceeds(apagar.commit());
  assert.equal((await getDoc(doc(db, rutaEstado('ana')))).data().descuentos, 0);

  // Encender interruptor: vuelve a descontar 400 €
  const encender = writeBatch(db);
  encender.set(doc(db, rutaInversion('ana', compraId)), {
    nombre: 'ETF Mundial',
    tipo: 'FONDOS',
    fechaCompraDia: diaCompra,
    importeCompraCentimos: 40_000,
    descontarEfectivo: true,
  });
  encender.set(doc(db, rutaEstado('ana')), {
    version: 3,
    ajustes: 0,
    descuentos: 40_000,
    ultimaCompra: compraId,
    ultimaOperacionInversion: opId2,
  });
  encender.set(doc(db, rutaComprobanteOp('ana', opId2)), { version: 3 });
  await assertSucceeds(encender.commit());
  assert.equal((await getDoc(doc(db, rutaEstado('ana')))).data().descuentos, 40_000);
});

test('actualizar fecha de compra mueve la valoración inicial y rechaza borrar valoraciones secundarias', async () => {
  const db = ana();
  await prepararCompraDescontada(db, { importe: 40_000, descontar: false });

  // Añadir una valoración posterior en hoy - 2
  const diaSecundaria = hoy - 2;
  const addSec = writeBatch(db);
  addSec.set(doc(db, `${rutaInversion('ana', compraId)}/valoraciones/${diaSecundaria}`), {
    dia: diaSecundaria,
    centimos: 45_000,
  });
  await assertSucceeds(addSec.commit());

  // Intentar borrar silenciosamente la valoración secundaria al editar la inversión falla
  const borrarSecundaria = writeBatch(db);
  borrarSecundaria.set(doc(db, rutaInversion('ana', compraId)), {
    nombre: 'ETF Mundial',
    tipo: 'FONDOS',
    fechaCompraDia: diaCompra,
    importeCompraCentimos: 40_000,
    descontarEfectivo: false,
  });
  borrarSecundaria.delete(doc(db, `${rutaInversion('ana', compraId)}/valoraciones/${diaSecundaria}`));
  await assertFails(borrarSecundaria.commit());

  // Mover fecha de compra a hoy - 8 (anterior a diaSecundaria) sustituye la valoración inicial correctamente
  const nuevoDiaCompra = hoy - 8;
  const moverFecha = writeBatch(db);
  moverFecha.set(doc(db, rutaInversion('ana', compraId)), {
    nombre: 'ETF Mundial',
    tipo: 'FONDOS',
    fechaCompraDia: nuevoDiaCompra,
    importeCompraCentimos: 40_000,
    descontarEfectivo: false,
  });
  moverFecha.delete(doc(db, `${rutaInversion('ana', compraId)}/valoraciones/${diaCompra}`));
  moverFecha.set(doc(db, `${rutaInversion('ana', compraId)}/valoraciones/${nuevoDiaCompra}`), {
    dia: nuevoDiaCompra,
    centimos: 40_000,
  });
  await assertSucceeds(moverFecha.commit());

  assert.equal((await getDoc(doc(db, `${rutaInversion('ana', compraId)}/valoraciones/${diaCompra}`))).exists(), false);
  assert.equal((await getDoc(doc(db, `${rutaInversion('ana', compraId)}/valoraciones/${nuevoDiaCompra}`))).exists(), true);
});

test('eliminar inversión descontada borra valoraciones, revierte descuento una vez y bloquea reintento duplicado', async () => {
  const db = ana();
  await prepararCompraDescontada(db, { importe: 40_000, descontar: true });

  const eliminar = writeBatch(db);
  eliminar.delete(doc(db, `${rutaInversion('ana', compraId)}/valoraciones/${diaCompra}`));
  eliminar.delete(doc(db, rutaInversion('ana', compraId)));
  eliminar.set(doc(db, rutaEstado('ana')), {
    version: 2,
    ajustes: 0,
    descuentos: 0,
    ultimaCompra: compraId,
    ultimaOperacionInversion: opId1,
  });
  eliminar.set(doc(db, rutaComprobanteOp('ana', opId1)), { version: 2 });

  await assertSucceeds(eliminar.commit());

  assert.equal((await getDoc(doc(db, rutaInversion('ana', compraId)))).exists(), false);
  assert.equal((await getDoc(doc(db, `${rutaInversion('ana', compraId)}/valoraciones/${diaCompra}`))).exists(), false);
  assert.equal((await getDoc(doc(db, rutaEstado('ana')))).data().descuentos, 0);

  // Reintentar con el mismo comprobante falla porque ya existe
  const repetir = writeBatch(db);
  repetir.set(doc(db, rutaComprobanteOp('ana', opId1)), { version: 3 });
  await assertFails(repetir.commit());
});

test('rechaza cambios parciales o sin comprobante o de otro usuario', async () => {
  const db = ana();
  await prepararCompraDescontada(db, { importe: 40_000, descontar: true });

  // Editar importe descontado sin actualizar estado falla
  const sinEstado = writeBatch(db);
  sinEstado.set(doc(db, rutaInversion('ana', compraId)), {
    nombre: 'ETF Mundial',
    tipo: 'FONDOS',
    fechaCompraDia: diaCompra,
    importeCompraCentimos: 50_000,
    descontarEfectivo: true,
  });
  sinEstado.set(doc(db, `${rutaInversion('ana', compraId)}/valoraciones/${diaCompra}`), {
    dia: diaCompra,
    centimos: 50_000,
  });
  await assertFails(sinEstado.commit());

  // Otro usuario no puede editar ni eliminar
  const dbBeto = beto();
  await assertFails(
    writeBatch(dbBeto)
      .delete(doc(dbBeto, rutaInversion('ana', compraId)))
      .commit()
  );
});