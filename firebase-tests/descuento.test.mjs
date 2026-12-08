import assert from 'node:assert/strict';
import { test } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { doc, getDoc, runTransaction, setDoc, writeBatch } from 'firebase/firestore';
import { usarEntorno } from './entorno.mjs';
import { rutaEstado } from './version.mjs';

const { ana, beto } = usarEntorno();
const hoy = Math.floor(Date.now() / 86400000);
const diaSaldo = hoy - 10;
const compraId = '11111111-2222-4333-8444-555555555555';
const otraId = '66666666-7777-4888-9999-000000000000';

const rutaInversion = (uid, id) => `usuarios/${uid}/inversiones/${id}`;

// Saldo inicial de 1.300 € y estado del efectivo en la versión 1
async function prepararAna(db) {
  await setDoc(doc(db, 'usuarios/ana/efectivo/saldoInicial'), { centimos: 130_000, dia: diaSaldo });
  await setDoc(doc(db, rutaEstado('ana')), { version: 1, ajustes: 0 });
}

// Igual que la app: inversión, valoración inicial y, si se indica, el estado del efectivo
function comprar(db, { uid = 'ana', id = compraId, dia = hoy - 5, importe = 40_000, descontar = true, estado }) {
  const lote = writeBatch(db);
  lote.set(doc(db, rutaInversion(uid, id)), {
    nombre: 'ETF', tipo: 'FONDOS', fechaCompraDia: dia, importeCompraCentimos: importe, descontarEfectivo: descontar,
  });
  lote.set(doc(db, `${rutaInversion(uid, id)}/valoraciones/${dia}`), { dia, centimos: importe });
  if (estado) lote.set(doc(db, rutaEstado(uid)), estado);
  return lote.commit();
}

const descontada = (descuentos, id = compraId, version = 2) =>
  ({ version, ajustes: 0, descuentos, ultimaCompra: id });

test('comprar por 400 € con descuento sube la versión y los descuentos en ese importe', async () => {
  const db = ana();
  await prepararAna(db);

  await assertSucceeds(comprar(db, { estado: descontada(40_000) }));

  assert.deepEqual((await getDoc(doc(db, rutaEstado('ana')))).data(), descontada(40_000));
  assert.equal((await getDoc(doc(db, rutaInversion('ana', compraId)))).data().descontarEfectivo, true);
});

test('sin descuento la compra no toca el efectivo', async () => {
  const db = ana();
  await prepararAna(db);

  await assertSucceeds(comprar(db, { descontar: false }));
  // Tampoco puede sumar descuentos por una compra que no descuenta
  await assertFails(comprar(db, { id: otraId, descontar: false, estado: descontada(40_000, otraId) }));

  assert.deepEqual((await getDoc(doc(db, rutaEstado('ana')))).data(), { version: 1, ajustes: 0 });
});

test('se descuenta desde el día del saldo inicial, pero no antes', async () => {
  const db = ana();
  await prepararAna(db);

  await assertFails(comprar(db, { dia: diaSaldo - 1, estado: descontada(40_000) }));
  await assertSucceeds(comprar(db, { dia: diaSaldo, estado: descontada(40_000) }));
});

test('un fallo parcial no guarda nada: inversión y descuento van juntos', async () => {
  const db = ana();
  await prepararAna(db);

  // Descuento sin estado, sin subir la versión, con otro importe o con otra compra
  await assertFails(comprar(db, {}));
  await assertFails(comprar(db, { estado: { ...descontada(40_000), version: 1 } }));
  await assertFails(comprar(db, { estado: descontada(30_000) }));
  await assertFails(comprar(db, { estado: descontada(40_000, otraId) }));
  // Descuentos en el estado sin crear la compra
  await assertFails(setDoc(doc(db, rutaEstado('ana')), descontada(40_000)));
  // Sin la valoración inicial
  const sinValoracion = writeBatch(db);
  sinValoracion.set(doc(db, rutaInversion('ana', compraId)), {
    nombre: 'ETF', tipo: 'FONDOS', fechaCompraDia: hoy - 5, importeCompraCentimos: 40_000, descontarEfectivo: true,
  });
  sinValoracion.set(doc(db, rutaEstado('ana')), descontada(40_000));
  await assertFails(sinValoracion.commit());

  assert.equal((await getDoc(doc(db, rutaInversion('ana', compraId)))).exists(), false);
  assert.deepEqual((await getDoc(doc(db, rutaEstado('ana')))).data(), { version: 1, ajustes: 0 });
});

test('repetir la compra no descuenta dos veces', async () => {
  const db = ana();
  await prepararAna(db);
  await comprar(db, { estado: descontada(40_000) });

  // Igual que la app: si la inversión ya existe, el reintento no escribe
  const otraVez = await runTransaction(db, async transaccion => {
    if ((await transaccion.get(doc(db, rutaInversion('ana', compraId)))).exists()) return false;
    return true;
  });
  assert.equal(otraVez, false);
  // Y las reglas tampoco dejan volver a crearla sumando otra vez
  await assertFails(comprar(db, { estado: descontada(80_000, compraId, 3) }));

  assert.deepEqual((await getDoc(doc(db, rutaEstado('ana')))).data(), descontada(40_000));
});

test('otro usuario no puede descontar compras en el efectivo ajeno', async () => {
  await prepararAna(ana());

  await assertFails(comprar(beto(), { estado: descontada(40_000) }));
});
