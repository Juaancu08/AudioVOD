// Pruebas de la extensión con Chrome minimizado o en otra pestaña (Audio 1).
//
// Para silenciar el vídeo de Twitch, la extensión pasa su sonido por Web Audio con volumen 0. Si esa salida queda en
// silencio absoluto, Chrome la cambia a un reloj de ahorro que, con la ventana minimizada, va al 65 %: el vídeo se
// frena y el audio recuperado se recoloca cada 2 s (se corta). Medido en un Chrome aparte el 2026-12-07.
//
//   node --test "tools/pruebas/*.test.js"      (lo lanza tools/check.ps1)

'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const { grabacion, arrancar } = require('./navegador-simulado');

test('la salida de sonido nunca queda en silencio absoluto (una señal mínima, inaudible)', async () => {
  const n = await arrancar(grabacion());
  await n.irA(50);
  assert.equal(n.estado().modo, 'propio');
  assert.equal(n.ganancias[0].gain.value, 0, 'el sonido del vídeo está apagado');
  const k = n.constantes.find(x => x.sonando && x.destinos.includes(x.salida));
  assert.ok(k, 'hay una señal constante conectada a la salida y sonando');
  assert.ok(k.offset.value !== 0, 'la señal no es cero');
  assert.ok(Math.abs(k.offset.value) <= 1e-5, 'la señal es inaudible (una cienmilésima o menos)');
  // Al seguir reproduciendo (y al pasar por un hueco y volver) no se añaden más señales.
  await n.irA(70);
  await n.irA(100);
  assert.equal(n.constantes.length, 1, 'una sola señal');
});

test('con la ventana minimizada se sigue corrigiendo la deriva fina, como con ella a la vista', async () => {
  const n = await arrancar(grabacion());
  await n.irA(50);
  const audio = n.audios[0];
  n.documento.hidden = true;
  // El audio va 50 ms adelantado: se frena un pelín, sin saltar (un salto se oye como un corte).
  audio.currentTime = 50.05;
  await n.tic();
  assert.equal(audio.currentTime, 50.05, 'no se recoloca');
  assert.ok(audio.playbackRate < 1, 'se frena un pelín para recuperar');
  assert.equal(n.estado().modo, 'propio');
});
