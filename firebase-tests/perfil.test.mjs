import { readFileSync } from 'node:fs';
import { after, before, beforeEach, test } from 'node:test';
import {
  assertFails,
  assertSucceeds,
  initializeTestEnvironment,
} from '@firebase/rules-unit-testing';
import { deleteDoc, doc, getDoc, setDoc, updateDoc } from 'firebase/firestore';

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

const perfilAna = { nombreCompleto: 'Ana López' };

test('cada usuario crea, lee y actualiza su propio perfil', async () => {
  const db = ana();
  await assertSucceeds(setDoc(doc(db, 'usuarios/ana'), perfilAna));
  await assertSucceeds(getDoc(doc(db, 'usuarios/ana')));
  await assertSucceeds(updateDoc(doc(db, 'usuarios/ana'), { nombreCompleto: 'Ana López García' }));
});

test('otro usuario no puede leer, crear ni modificar un perfil ajeno', async () => {
  await assertSucceeds(setDoc(doc(ana(), 'usuarios/ana'), perfilAna));

  const db = beto();
  await assertFails(getDoc(doc(db, 'usuarios/ana')));
  await assertFails(updateDoc(doc(db, 'usuarios/ana'), { nombreCompleto: 'Intruso' }));
  await assertFails(setDoc(doc(db, 'usuarios/ana'), { nombreCompleto: 'Beto' }));
});

test('sin sesión no se puede leer ni escribir', async () => {
  await assertSucceeds(setDoc(doc(ana(), 'usuarios/ana'), perfilAna));

  const db = sinSesion();
  await assertFails(getDoc(doc(db, 'usuarios/ana')));
  await assertFails(setDoc(doc(db, 'usuarios/nadie'), { nombreCompleto: 'Nadie' }));
});

test('el perfil exige un nombre completo de hasta 100 caracteres', async () => {
  const perfil = doc(ana(), 'usuarios/ana');
  await assertFails(setDoc(perfil, { nombreCompleto: '' }));
  await assertFails(setDoc(perfil, { nombreCompleto: '   ' }));
  await assertFails(setDoc(perfil, { nombreCompleto: 'x'.repeat(101) }));
  await assertFails(setDoc(perfil, { nombreCompleto: 42 }));
  await assertFails(setDoc(perfil, {}));
  await assertSucceeds(setDoc(perfil, { nombreCompleto: 'x'.repeat(100) }));
});

test('el perfil no admite otros campos como la contraseña o el correo', async () => {
  const perfil = doc(ana(), 'usuarios/ana');
  await assertFails(setDoc(perfil, { ...perfilAna, contrasena: '123456' }));
  await assertFails(setDoc(perfil, { ...perfilAna, correo: 'ana@example.com' }));
});

test('el perfil no se puede borrar desde la app', async () => {
  await assertSucceeds(setDoc(doc(ana(), 'usuarios/ana'), perfilAna));
  await assertFails(deleteDoc(doc(ana(), 'usuarios/ana')));
});
