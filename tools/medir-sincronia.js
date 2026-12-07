// Mide la sincronía del audio de la app (tele o móvil) a partir del registro de Depuracion.kt.
//
//   adb -s <serie> logcat -v epoch -s AudioVODsync:D > sync.log
//   node tools/medir-sincronia.js sync.log
//
// Hacen falta dos cargas del mismo VOD que hayan sonado el mismo tramo: una con el audio del servidor y otra con el de
// Twitch (ver docs/HERRAMIENTAS.md, «Medir la sincronía»). Cada carga del vídeo cuenta el tiempo desde su propia base, y
// en los VOD en fMP4 esa base cambia entre 16 y 32 ms según el trozo por el que empieza: comparar el mismo sonido en dos
// cargas, sin más, da un desfase falso. Por eso el sonido se mide contra los fotogramas de su propia carga. Desfase
// positivo: la grabación suena tarde respecto a Twitch.
'use strict';

// El reproductor suma esta cantidad a los tiempos del sonido (no a los del vídeo).
const DESPLAZAMIENTO_AUDIO = 1_000_000_000_000;
const SALTO_US = 1_500_000;          // un salto mayor en el vídeo es otra carga (o un salto de posición)

function leer(texto) {
  const filas = [];
  for (const l of texto.split(/\r?\n/)) {
    const i = l.indexOf('AudioVODsync:');
    if (i < 0) continue;
    const p = l.slice(i + 13).trim().split(/\s+/);
    if (p[1] === 'V' && p.length >= 3) filas.push({ modo: p[0], tipo: 'V', t: Number(p[2]) });
    else if (p.length >= 4) {
      let t = Number(p[1]);
      if (t >= DESPLAZAMIENTO_AUDIO) t -= DESPLAZAMIENTO_AUDIO;
      filas.push({ modo: p[0], tipo: 'A', t, huella: p[3] });
    }
  }
  return filas;
}

// Parte el registro en cargas: empieza una nueva cuando cambia el modo o el vídeo salta.
function cargas(filas) {
  const res = [];
  let actual = null;
  let ultimoV = null;
  for (const f of filas) {
    const nueva = !actual || f.modo !== actual.modo ||
      (f.tipo === 'V' && ultimoV !== null && Math.abs(f.t - ultimoV) > SALTO_US);
    if (nueva) {
      actual = { modo: f.modo, v: [], a: [] };
      res.push(actual);
      ultimoV = null;
    }
    if (f.tipo === 'V') { actual.v.push(f.t); ultimoV = f.t; } else actual.a.push(f);
  }
  return res;
}

const deServidor = modo => modo !== 'TWITCH';

function mediana(xs) {
  const s = xs.slice().sort((a, b) => a - b);
  return s[Math.floor(s.length / 2)];
}

const PV = 1e6 / 60;                 // un fotograma a 60 por segundo (los de 30 caen en la misma rejilla)

// Posición media de los fotogramas dentro de la rejilla de 1/60 s (media circular, en µs) y cuánto se agrupan ahí
// (1: todos en el mismo punto; cerca de 0: el vídeo no va a 30 ni a 60 por segundo y la rejilla no sirve).
function fase(ts) {
  let s = 0, c = 0;
  for (const t of ts) { const a = 2 * Math.PI * (t % PV) / PV; s += Math.sin(a); c += Math.cos(a); }
  return { fase: (Math.atan2(s, c) / (2 * Math.PI) * PV + PV) % PV, agrupados: Math.hypot(s, c) / ts.length };
}
const envolver = x => x - PV * Math.round(x / PV);     // al valor más cercano a 0, entre −PV/2 y PV/2

// Para cada pareja de cargas (servidor y Twitch) con el mismo sonido, el desfase en µs.
//  - cambioBase: cuánto más tarde cuenta la carga del servidor ese mismo sonido (lo que medía la forma de antes).
//  - Si las dos empiezan desde el principio, su primer fotograma es el mismo (el primero del VOD) y el desfase es exacto.
//  - Si no, se alinean los fotogramas de las dos por la rejilla de 1/60 s: vale mientras el desfase real sea menor de
//    8 ms (medio fotograma), que es lo que se espera.
function medir(texto) {
  const todas = cargas(leer(texto)).filter(c => c.v.length >= 10 && c.a.length >= 10);
  const sonidos = c => {
    const m = new Map();
    for (const a of c.a) if (!m.has(a.huella)) m.set(a.huella, a.t);
    return m;
  };
  const resultados = [];
  for (const s of todas.filter(c => deServidor(c.modo))) {
    for (const t of todas.filter(c => !deServidor(c.modo))) {
      const ms = sonidos(s), mt = sonidos(t);
      const difs = [];
      for (const [h, ts] of ms) if (mt.has(h)) difs.push(ts - mt.get(h));
      if (difs.length < 20) continue;
      const cambioBase = mediana(difs);
      const fs = fase(s.v), ft = fase(t.v);
      const porRejilla = envolver(cambioBase - (fs.fase - ft.fase));
      const exacto = s.v[0] < PV && t.v[0] < PV;
      const desfaseUs = exacto ? cambioBase - (s.v[0] - t.v[0]) : porRejilla;
      const avisos = [];
      if (Math.min(fs.agrupados, ft.agrupados) < 0.9) {
        avisos.push('los fotogramas no caen en la rejilla de 1/60 s (¿vídeo a 25, 50 o 59,94 por segundo?): el número no vale');
      }
      if (exacto && Math.abs(desfaseUs - porRejilla) > 1000) {
        avisos.push(`por la rejilla sale ${(porRejilla / 1000).toFixed(2)} ms: una de las dos cargas se saltó su primer fotograma`);
      }
      resultados.push({ servidor: s, twitch: t, comunes: difs.length, cambioBase, exacto, desfaseUs, avisos });
    }
  }
  return { cargas: todas, resultados };
}

module.exports = { leer, cargas, medir };

if (require.main === module) {
  const archivo = process.argv[2];
  if (!archivo) { console.error('Uso: node tools/medir-sincronia.js <registro de logcat>'); process.exit(2); }
  const { cargas: todas, resultados } = medir(require('fs').readFileSync(archivo, 'utf8'));
  console.log(`${todas.length} cargas con vídeo y sonido en el registro.`);
  if (!resultados.length) {
    console.log('Falta una carga con el servidor y otra con Twitch que hayan sonado el mismo tramo.');
    process.exit(1);
  }
  for (const r of resultados) {
    console.log(`Servidor (${r.servidor.modo}, desde ${(r.servidor.v[0] / 1e6).toFixed(1)} s) frente a Twitch (desde ` +
      `${(r.twitch.v[0] / 1e6).toFixed(1)} s): desfase ${(r.desfaseUs / 1000).toFixed(2)} ms ` +
      `${r.exacto ? '(exacto: las dos desde el principio)' : '(por la rejilla de fotogramas)'}; ` +
      `cambio de base ${(r.cambioBase / 1000).toFixed(2)} ms; ${r.comunes} sonidos iguales. Positivo = la grabación suena tarde.`);
    for (const a of r.avisos) console.log(`  AVISO: ${a}`);
  }
}
