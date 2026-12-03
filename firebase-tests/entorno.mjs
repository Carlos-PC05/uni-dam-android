import { readFileSync } from 'node:fs';
import { after, before, beforeEach } from 'node:test';
import { initializeTestEnvironment } from '@firebase/rules-unit-testing';

export function usarEntorno() {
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

  return {
    ana: () => entorno.authenticatedContext('ana', { email: 'ana@example.com' }).firestore(),
    beto: () => entorno.authenticatedContext('beto', { email: 'beto@example.com' }).firestore(),
    sinSesion: () => entorno.unauthenticatedContext().firestore(),
    limpiar: () => entorno.clearFirestore(),
  };
}
