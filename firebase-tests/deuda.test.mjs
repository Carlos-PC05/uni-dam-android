import { after, beforeEach, test } from 'node:test';
import assert from 'node:assert/strict';
import { deleteDoc, doc, getDoc, setDoc, updateDoc } from 'firebase/firestore';
import { assertFails, assertSucceeds, cerrar, limpiar, sesionDe } from './entorno.mjs';

beforeEach(limpiar);
after(cerrar);

const ana = () => sesionDe('ana');
const beto = () => sesionDe('beto');

test('solo el propietario lee y guarda su deuda total', async () => {
  const refAna = doc(ana(), 'usuarios/ana/deuda/total');
  const inexistente = await assertSucceeds(getDoc(refAna));
  assert.equal(inexistente.exists(), false);

  await assertSucceeds(setDoc(refAna, { centimos: 10000 }));
  const leida = await assertSucceeds(getDoc(refAna));
  assert.deepEqual(leida.data(), { centimos: 10000 });

  await assertSucceeds(updateDoc(refAna, { centimos: 0 }));
  const actualizada = await assertSucceeds(getDoc(refAna));
  assert.deepEqual(actualizada.data(), { centimos: 0 });

  const refBetoEnAna = doc(beto(), 'usuarios/ana/deuda/total');
  await assertFails(getDoc(refBetoEnAna));
  await assertFails(setDoc(refBetoEnAna, { centimos: 5000 }));
  await assertFails(updateDoc(refBetoEnAna, { centimos: 5000 }));
});

test('la deuda exige céntimos enteros cero o positivos, ningún otro campo y no se borra', async () => {
  const refAna = doc(ana(), 'usuarios/ana/deuda/total');

  await assertFails(setDoc(refAna, { centimos: -1 }));
  await assertFails(setDoc(refAna, { centimos: 12.5 }));
  await assertFails(setDoc(refAna, { centimos: '100' }));
  await assertFails(setDoc(refAna, {}));
  await assertFails(setDoc(refAna, { centimos: 1000, extra: true }));

  await assertSucceeds(setDoc(refAna, { centimos: 25000 }));
  await assertFails(deleteDoc(refAna));
});