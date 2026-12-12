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
const otraCompraId = '22222222-3333-4444-8555-666666666666';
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
    valoracionesDias: [diaCompra],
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
    valoracionesDias: [diaCompra],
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
  lote.set(doc(db, rutaComprobanteOp('ana', opId1)), {
    version: 2,
    inversionId: compraId,
    delta: 10_000,
  });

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
    valoracionesDias: [diaCompra],
  });
  apagar.set(doc(db, rutaEstado('ana')), {
    version: 2,
    ajustes: 0,
    descuentos: 0,
    ultimaCompra: compraId,
    ultimaOperacionInversion: opId1,
  });
  apagar.set(doc(db, rutaComprobanteOp('ana', opId1)), {
    version: 2,
    inversionId: compraId,
    delta: -40_000,
  });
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
    valoracionesDias: [diaCompra],
  });
  encender.set(doc(db, rutaEstado('ana')), {
    version: 3,
    ajustes: 0,
    descuentos: 40_000,
    ultimaCompra: compraId,
    ultimaOperacionInversion: opId2,
  });
  encender.set(doc(db, rutaComprobanteOp('ana', opId2)), {
    version: 3,
    inversionId: compraId,
    delta: 40_000,
  });
  await assertSucceeds(encender.commit());
  assert.equal((await getDoc(doc(db, rutaEstado('ana')))).data().descuentos, 40_000);
});

test('actualizar fecha de compra mueve la valoración inicial y rechaza pisar o borrar valoraciones secundarias', async () => {
  const db = ana();
  await prepararCompraDescontada(db, { importe: 40_000, descontar: false });

  // Añadir una valoración posterior en hoy - 2
  const diaSecundaria = hoy - 2;
  const addSec = writeBatch(db);
  addSec.set(doc(db, `${rutaInversion('ana', compraId)}/valoraciones/${diaSecundaria}`), {
    dia: diaSecundaria,
    centimos: 45_000,
  });
  addSec.set(doc(db, rutaInversion('ana', compraId)), {
    nombre: 'ETF Mundial',
    tipo: 'FONDOS',
    fechaCompraDia: diaCompra,
    importeCompraCentimos: 40_000,
    descontarEfectivo: false,
    valoracionesDias: [diaCompra, diaSecundaria],
  });
  await assertSucceeds(addSec.commit());

  // Intentar pisar la valoración secundaria moviendo fechaCompraDia a diaSecundaria falla
  const pisarSecundaria = writeBatch(db);
  pisarSecundaria.set(doc(db, rutaInversion('ana', compraId)), {
    nombre: 'ETF Mundial',
    tipo: 'FONDOS',
    fechaCompraDia: diaSecundaria,
    importeCompraCentimos: 40_000,
    descontarEfectivo: false,
    valoracionesDias: [diaSecundaria],
  });
  pisarSecundaria.delete(doc(db, `${rutaInversion('ana', compraId)}/valoraciones/${diaCompra}`));
  pisarSecundaria.set(doc(db, `${rutaInversion('ana', compraId)}/valoraciones/${diaSecundaria}`), {
    dia: diaSecundaria,
    centimos: 40_000,
  });
  await assertFails(pisarSecundaria.commit());

  // Intentar borrar silenciosamente la valoración secundaria al editar la inversión falla
  const borrarSecundaria = writeBatch(db);
  borrarSecundaria.set(doc(db, rutaInversion('ana', compraId)), {
    nombre: 'Otro nombre',
    tipo: 'FONDOS',
    fechaCompraDia: diaCompra,
    importeCompraCentimos: 40_000,
    descontarEfectivo: false,
    valoracionesDias: [diaCompra],
  });
  borrarSecundaria.delete(doc(db, `${rutaInversion('ana', compraId)}/valoraciones/${diaSecundaria}`));
  await assertFails(borrarSecundaria.commit());

  // Mover fecha de compra a hoy - 8 sustituye la valoración inicial correctamente
  const nuevoDiaCompra = hoy - 8;
  const moverFecha = writeBatch(db);
  moverFecha.set(doc(db, rutaInversion('ana', compraId)), {
    nombre: 'ETF Mundial',
    tipo: 'FONDOS',
    fechaCompraDia: nuevoDiaCompra,
    importeCompraCentimos: 40_000,
    descontarEfectivo: false,
    valoracionesDias: [nuevoDiaCompra, diaSecundaria],
  });
  moverFecha.delete(doc(db, `${rutaInversion('ana', compraId)}/valoraciones/${diaCompra}`));
  moverFecha.set(doc(db, `${rutaInversion('ana', compraId)}/valoraciones/${nuevoDiaCompra}`), {
    dia: nuevoDiaCompra,
    centimos: 40_000,
  });
  await assertSucceeds(moverFecha.commit());

  assert.equal((await getDoc(doc(db, `${rutaInversion('ana', compraId)}/valoraciones/${diaCompra}`))).exists(), false);
  assert.equal((await getDoc(doc(db, `${rutaInversion('ana', compraId)}/valoraciones/${nuevoDiaCompra}`))).exists(), true);
  assert.equal((await getDoc(doc(db, `${rutaInversion('ana', compraId)}/valoraciones/${diaSecundaria}`))).exists(), true);
});

test('eliminar inversión descontada borra valoraciones, rechaza borrado parcial y bloquea reintento duplicado', async () => {
  const db = ana();
  await prepararCompraDescontada(db, { importe: 40_000, descontar: true });

  // Intentar borrar el documento padre dejando la valoración inicial huérfana falla
  const borradoParcial = writeBatch(db);
  borradoParcial.set(doc(db, "usuarios/ana/inversionesEliminadas", compraId), { eliminada: true });
  borradoParcial.delete(doc(db, rutaInversion('ana', compraId)));
  borradoParcial.set(doc(db, rutaEstado('ana')), {
    version: 2,
    ajustes: 0,
    descuentos: 0,
    ultimaCompra: compraId,
    ultimaOperacionInversion: opId1,
  });
  borradoParcial.set(doc(db, rutaComprobanteOp('ana', opId1)), {
    version: 2,
    inversionId: compraId,
    delta: -40_000,
  });
  await assertFails(borradoParcial.commit());

  // Borrar inversión y todas sus valoraciones junto con el comprobante funciona
  const eliminar = writeBatch(db);
  eliminar.delete(doc(db, `${rutaInversion('ana', compraId)}/valoraciones/${diaCompra}`));
  eliminar.set(doc(db, "usuarios/ana/inversionesEliminadas", compraId), { eliminada: true });
  eliminar.delete(doc(db, rutaInversion('ana', compraId)));
  eliminar.set(doc(db, rutaEstado('ana')), {
    version: 2,
    ajustes: 0,
    descuentos: 0,
    ultimaCompra: compraId,
    ultimaOperacionInversion: opId1,
  });
  eliminar.set(doc(db, rutaComprobanteOp('ana', opId1)), {
    version: 2,
    inversionId: compraId,
    delta: -40_000,
  });

  await assertSucceeds(eliminar.commit());

  assert.equal((await getDoc(doc(db, rutaInversion('ana', compraId)))).exists(), false);
  assert.equal((await getDoc(doc(db, `${rutaInversion('ana', compraId)}/valoraciones/${diaCompra}`))).exists(), false);
  assert.equal((await getDoc(doc(db, rutaEstado('ana')))).data().descuentos, 0);

  // Reintentar con el mismo comprobante falla porque ya existe
  const repetir = writeBatch(db);
  repetir.set(doc(db, rutaComprobanteOp('ana', opId1)), {
    version: 3,
    inversionId: compraId,
    delta: -40_000,
  });
  await assertFails(repetir.commit());
});

test('rechaza cambios parciales, comprobantes con delta o inversión falsa, o acceso de otro usuario', async () => {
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
    valoracionesDias: [diaCompra],
  });
  sinEstado.set(doc(db, `${rutaInversion('ana', compraId)}/valoraciones/${diaCompra}`), {
    dia: diaCompra,
    centimos: 50_000,
  });
  await assertFails(sinEstado.commit());

  // Intentar alterar descuentos en estado sin modificar la inversión (comprobante falso) falla
  const deltaFalso = writeBatch(db);
  deltaFalso.set(doc(db, rutaEstado('ana')), {
    version: 2,
    ajustes: 0,
    descuentos: 0,
    ultimaCompra: compraId,
    ultimaOperacionInversion: opId1,
  });
  deltaFalso.set(doc(db, rutaComprobanteOp('ana', opId1)), {
    version: 2,
    inversionId: compraId,
    delta: -40_000,
  });
  await assertFails(deltaFalso.commit());

  // Apuntar el comprobante a una inversión inexistente falla
  const inversionInexistente = writeBatch(db);
  inversionInexistente.set(doc(db, rutaEstado('ana')), {
    version: 2,
    ajustes: 0,
    descuentos: 0,
    ultimaCompra: compraId,
    ultimaOperacionInversion: opId2,
  });
  inversionInexistente.set(doc(db, rutaComprobanteOp('ana', opId2)), {
    version: 2,
    inversionId: otraCompraId,
    delta: -40_000,
  });
  await assertFails(inversionInexistente.commit());

  // Otro usuario no puede editar ni eliminar
  const dbBeto = beto();
  await assertFails(
    writeBatch(dbBeto)
      .delete(doc(dbBeto, rutaInversion('ana', compraId)))
      .commit()
  );
});