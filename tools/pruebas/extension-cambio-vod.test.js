// La extensión al pasar de un VOD a otro sin recargar la página (R26) y con el vídeo a otra velocidad: carga el
// content.js de verdad en el navegador simulado.
//
//   node --test "tools/pruebas/*.test.js"      (lo lanza tools/check.ps1)

'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const { grabacion, arrancar } = require('./navegador-simulado');

test('al pasar a otro VOD sin recargar, no suena nada del anterior ni se piden sus trozos', async () => {
  const n = await arrancar(grabacion([]));
  await n.irA(50);
  assert.equal(n.estado().modo, 'propio');
  const silenciado = () => n.ganancias[0] && n.ganancias[0].gain.value === 0;
  assert.ok(silenciado());
  const antes = n.pedidos.length;

  // El VOD nuevo sigue en el minuto 2: la grabación vieja tiene audio ahí, pero no es la suya.
  await n.cambiarDeVod(n.OTRO_VOD, 120);
  assert.ok(!silenciado(), 'el vídeo nuevo suena con su audio de Twitch');
  assert.equal(n.audios[0].paused, true, 'la grabación del VOD anterior se para');
  const nuevos = n.pedidos.slice(antes);
  assert.ok(!nuevos.some(u => u.includes('/2026-12-07/')), 'nada de la grabación anterior: ' + nuevos.join(' '));
  assert.equal(n.estado().vodId, n.OTRO_VOD);
});

test('con el vídeo a 1,5× la grabación conserva el tono; a 1×, la corrección fina va sin estirar', async () => {
  const n = await arrancar(grabacion([]));
  n.video.playbackRate = 1.5;
  await n.irA(50);
  const a = n.audios[0];
  assert.equal(n.estado().modo, 'propio');
  assert.equal(a.playbackRate, 1.5);
  assert.equal(a.preservesPitch, true, 'a 1,5× sin conservar el tono las voces suenan agudas');
  n.video.playbackRate = 1;
  await n.irA(60);
  assert.equal(a.playbackRate, 1);
  assert.equal(a.preservesPitch, false, 'a 1× el ±3 % de la corrección fina no lleva estirado (deja eco)');
});
