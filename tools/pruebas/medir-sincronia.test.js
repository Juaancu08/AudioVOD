// Prueba de tools/medir-sincronia.js con registros de mentira como los de Depuracion.kt (Audio 9).
//
// En los VOD en fMP4, cada carga del vídeo cuenta el tiempo desde su propia base, que cambia entre 16 y 32 ms según el
// trozo por el que empieza. La medida de antes comparaba el mismo sonido en dos cargas y daba ese cambio como desfase
// (los «30 ms»). La herramienta mide cada sonido desde el primer fotograma de su carga.
//
//   node --test "tools/pruebas/*.test.js"      (lo lanza tools/check.ps1)

'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const { medir } = require('../medir-sincronia');

const PV = 1e6 / 60;                 // un fotograma a 60 por segundo, en µs
const PA = 1024 / 48000 * 1e6;       // una trama de audio AAC, en µs

// Una carga desde el principio: el vídeo empieza en base + 16 ms y el sonido en base + retraso (µs).
// [desde] es el segundo del VOD por el que empieza la carga; los fotogramas que el emulador no enseña se saltan.
function carga(modo, base, retraso = 0, desde = 0, segundos = 3, fotograma = PV) {
  const l = [];
  const i0 = Math.ceil(desde * 1e6 / PA);
  for (let i = i0; (i - i0) * PA < segundos * 1e6; i++) {
    l.push(`1.0 1 2 D AudioVODsync: ${modo} ${1e12 + Math.round(base + retraso + i * PA)} 4096 huella${i}`);
  }
  for (let n = Math.ceil(desde * 1e6 / fotograma); (n * fotograma) - desde * 1e6 < segundos * 1e6; n += (n % 3 === 0 ? 2 : 1)) {
    l.push(`1.0 1 2 D AudioVODsync: ${modo} V ${Math.round(base + 16000 + n * fotograma)}`);
  }
  return l;
}

test('dos cargas con distinta base pero en sincronía dan 0 ms, no el cambio de base', () => {
  // La carga de Twitch tiene la base 16 ms antes, para el vídeo y el sonido a la vez (como en la tele virtual).
  const registro = [...carga('PISTA', 0), ...carga('TWITCH', -16000)].join('\n');
  const { resultados } = medir(registro);
  assert.equal(resultados.length, 1);
  assert.equal(resultados[0].exacto, true);
  assert.ok(Math.abs(resultados[0].cambioBase - 16000) <= 1, 'la forma de antes habría dado 16 ms');
  assert.ok(Math.abs(resultados[0].desfaseUs) <= 1, `desfase ${resultados[0].desfaseUs} µs`);
});

test('si la grabación suena 5 ms tarde respecto al vídeo, da 5 ms', () => {
  const registro = [...carga('PISTA', 0, 5000), ...carga('TWITCH', -26667)].join('\n');
  const { resultados } = medir(registro);
  assert.equal(resultados.length, 1);
  assert.ok(Math.abs(resultados[0].desfaseUs - 5000) <= 1, `desfase ${resultados[0].desfaseUs} µs`);
});

test('cargas que no empiezan en el principio se alinean por los fotogramas', () => {
  // Como en el móvil o al cambiar de audio a mitad: las dos empiezan en el segundo 40, con bases 26,7 ms distintas.
  const registro = [...carga('SERVIDOR', 0, 0, 40), ...carga('TWITCH', -26667, 0, 40.3)].join('\n');
  const { resultados } = medir(registro);
  assert.equal(resultados.length, 1);
  assert.equal(resultados[0].exacto, false);
  assert.ok(Math.abs(resultados[0].desfaseUs) <= 50, `desfase ${resultados[0].desfaseUs} µs`);
  const tarde = medir([...carga('SERVIDOR', 0, 3000, 40), ...carga('TWITCH', -26667, 0, 40.3)].join('\n'));
  assert.ok(Math.abs(tarde.resultados[0].desfaseUs - 3000) <= 50, `desfase ${tarde.resultados[0].desfaseUs} µs`);
});

test('con vídeo a 50 por segundo, la rejilla no vale y lo avisa', () => {
  const registro = [...carga('SERVIDOR', 0, 0, 40, 3, 20000), ...carga('TWITCH', -26667, 0, 40.3, 3, 20000)].join('\n');
  const { resultados } = medir(registro);
  assert.equal(resultados.length, 1);
  assert.ok(resultados[0].avisos.some(a => a.includes('rejilla')), 'avisa');
});

test('a 60 por segundo no hay avisos', () => {
  const { resultados } = medir([...carga('PISTA', 0), ...carga('TWITCH', -16000)].join('\n'));
  assert.deepEqual(resultados[0].avisos, []);
});
