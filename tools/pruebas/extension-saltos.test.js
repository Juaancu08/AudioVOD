// Prueba de la extensión al saltar a un punto del VOD sin audio cargado, con el servidor lejos (los trozos tardan en
// llegar): carga el content.js de verdad en el navegador simulado. Lo primero que se pide es el trozo de ese segundo,
// solo, para que no comparta la conexión con los de después; en cuanto llega, suena (sin esperar al reloj de la
// extensión), y después se piden los siguientes.
//
//   node --test "tools/pruebas/*.test.js"      (lo lanza tools/check.ps1)

'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const { grabacion, arrancar } = require('./navegador-simulado');

// Diez trozos seguidos de 32 s: del segundo 0 al 320 del VOD.
const DIEZ = () => {
  const info = grabacion([]);
  info.trozos = Array.from({ length: 10 }, (_, i) => [String(i).padStart(5, '0') + '.aac', info.ancla + i * 32, 1500]);
  return info;
};

async function soltarTodo(n) {
  for (let vuelta = 0; vuelta < 10 && n.retenidosAhora().length; vuelta++) {
    for (const f of n.retenidosAhora()) await n.soltar(f);
  }
}

test('al saltar lejos, primero se pide solo el trozo de ese segundo y suena en cuanto llega', async () => {
  const n = await arrancar(DIEZ(), { retener: true });
  await n.irA(10);
  await soltarTodo(n);
  await n.tic();
  assert.equal(n.estado().modo, 'propio', 'antes del salto suena la grabación');

  // Salto al segundo 200 (trozo 6), que no está cargado.
  await n.saltarA(200);
  assert.deepEqual(n.retenidosAhora(), ['00006.aac'], 'solo se pide el trozo del segundo al que se salta');

  // Llega el trozo: suena ya, sin esperar al siguiente paso del reloj de la extensión.
  await n.soltar('00006.aac');
  const e = n.estado();
  assert.equal(e.modo, 'propio', 'suena la grabación en cuanto llega su trozo');
  assert.equal(n.audios[0].paused, false);
  assert.equal(n.audios[0].currentTime, 200);

  // Y entonces se piden los siguientes, para seguir sin cortes.
  await n.tic();
  assert.deepEqual(n.retenidosAhora().sort(), ['00007.aac', '00008.aac']);
});

test('si el trozo del salto falla, los de después se precargan igual', async () => {
  const info = DIEZ();
  info.trozos.splice(6, 1, ['roto.aac', info.ancla + 6 * 32, 1500]);
  const n = await arrancar(info, { retener: true });
  info.trozos[6][0] = 'otro.aac';   // la extensión ya lo conoce como «roto.aac», que el servidor no tiene: 404
  await n.irA(10);
  await soltarTodo(n);
  await n.saltarA(200);
  await n.tic();
  assert.deepEqual(n.retenidosAhora().sort(), ['00007.aac', '00008.aac']);
});

test('reproduciendo sin saltos se siguen precargando los trozos de después', async () => {
  const n = await arrancar(DIEZ(), { retener: true });
  await n.irA(10);
  assert.deepEqual(n.retenidosAhora(), ['00000.aac'], 'al empezar, primero el trozo del segundo actual');
  await n.soltar('00000.aac');
  await n.tic();
  assert.deepEqual(n.retenidosAhora().sort(), ['00001.aac', '00002.aac']);
});
