// Prueba de la extensión con una grabación con un hueco: carga el content.js de verdad en un navegador simulado
// (vídeo, audio, MediaSource y servidor de mentira) y comprueba que en el hueco suena el vídeo de Twitch y que al
// acabar vuelve la grabación, cada trozo en su segundo del VOD (marca − ancla).
//
//   node --test "tools/pruebas/*.test.js"      (lo lanza tools/check.ps1)

'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const { grabacion, arrancar, navegador } = require('./navegador-simulado');

test('en el hueco suena Twitch y al acabar vuelve la grabación, sincronizada', async () => {
  const n = await arrancar(grabacion());
  const audio = n.audios[0];
  const silenciado = () => n.ganancias[0] && n.ganancias[0].gain.value === 0;

  // Antes del hueco: suena la grabación y el vídeo de Twitch está en silencio.
  await n.irA(50);
  let e = n.estado();
  assert.equal(e.modo, 'propio');
  assert.ok(silenciado(), 'el sonido del vídeo se apaga');
  assert.equal(audio.paused, false);
  assert.equal(audio.currentTime, 50);

  // En el hueco: suena el vídeo de Twitch y el audio propio se para.
  await n.irA(70);
  e = n.estado();
  assert.equal(e.modo, 'original');
  assert.equal(e.cubierto, false);
  assert.ok(!silenciado(), 'el sonido del vídeo vuelve en el hueco');
  assert.equal(audio.paused, true);

  // Después del hueco: vuelve la grabación, en el segundo del vídeo.
  await n.irA(100);
  e = n.estado();
  assert.equal(e.modo, 'propio');
  assert.ok(silenciado());
  assert.equal(audio.paused, false);
  assert.equal(audio.currentTime, 100);

  // Cada trozo pedido (desde el del segundo 50) se colocó en su segundo del VOD, también los de después del hueco.
  const inicios = n.anexados.map(r => Math.round(r[0] * 1000) / 1000).sort((a, b) => a - b);
  assert.deepEqual(inicios, [32, 96, 128]);
  // El trozo que falta no se pide nunca.
  assert.ok(!n.pedidos.some(u => u.endsWith('/00002.aac')), 'no se pide el trozo que no existe');
});

test('al saltar dentro del hueco y salir hacia atrás, vuelve la grabación', async () => {
  const n = await arrancar(grabacion());
  await n.irA(80);
  assert.equal(n.estado().modo, 'original');
  await n.irA(10);
  assert.equal(n.estado().modo, 'propio');
  assert.equal(n.audios[0].currentTime, 10);
});

test('una grabación que empieza tarde: antes de su primer trozo suena Twitch', async () => {
  const info = grabacion([]);
  info.trozos = info.trozos.map(([f, m, k]) => [f, m + 20, k]);   // empieza en el segundo 20 del VOD
  const n = await arrancar(info);
  await n.irA(5);
  assert.equal(n.estado().modo, 'original');
  await n.irA(25);
  assert.equal(n.estado().modo, 'propio');
  assert.equal(n.audios[0].currentTime, 25);
});

// R31: si el navegador no puede con el formato de la grabación, el panel lo dice (antes se pisaba con «lista» y decía
// «Cargando audio…» para siempre).
test('sin el formato de la grabación, queda el error y no «lista»', async () => {
  const n = navegador(grabacion(), { sinFormato: true });
  for (let i = 0; i < 20; i++) await n.esperar();
  const e = n.estado();
  assert.equal(e.estado, 'error');
  assert.match(e.detalle, /no puede reproducir el formato/);
});
