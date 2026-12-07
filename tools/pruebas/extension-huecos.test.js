// Prueba de la extensión con una grabación con un hueco: carga el content.js de verdad en un navegador simulado
// (vídeo, audio, MediaSource y servidor de mentira) y comprueba que en el hueco suena el vídeo de Twitch y que al
// acabar vuelve la grabación, cada trozo en su segundo del VOD (marca − ancla).
//
//   node --test "tools/pruebas/*.test.js"      (lo lanza tools/check.ps1)

'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');

const CODIGO = fs.readFileSync(path.join(__dirname, '..', '..', 'extension', 'content.js'), 'utf8');
const DT = 1024 / 48000;
const ANCLA = 62.5;
const SERVIDOR = 'http://servidor-de-prueba/clave';
const VOD = '1234567890';

// Una grabación de 5 trozos de 32 s (1500 tramas) sin el tercero: hueco del segundo 64 al 96 del VOD.
function grabacion(faltan = [2]) {
  const trozos = [];
  for (let i = 0; i < 5; i++) {
    if (!faltan.includes(i)) trozos.push([String(i).padStart(5, '0') + '.aac', ANCLA + i * 32, 1500]);
  }
  return { v: 1, canal: 'canal', ancla: ANCLA, ancla_exacta: true, dt: DT, trozos, en_directo: false };
}

// Rangos de tiempo como los de <audio>.buffered.
function rangos(lista) {
  const r = lista.slice().sort((a, b) => a[0] - b[0]);
  const unidos = [];
  for (const [a, b] of r) {
    const u = unidos[unidos.length - 1];
    if (u && a <= u[1] + 0.001) u[1] = Math.max(u[1], b);
    else unidos.push([a, b]);
  }
  return { length: unidos.length, start: i => unidos[i][0], end: i => unidos[i][1] };
}

function navegador(info) {
  const pedidos = [];
  const anexados = [];          // [inicio, fin] de cada trozo puesto en el audio, en segundos del VOD
  const escuchasVideo = {};
  let alMensaje = null;
  const relojes = [];

  const video = {
    currentTime: 0, paused: false, seeking: false, ended: false, readyState: 4, playbackRate: 1,
    volume: 1, muted: false, isConnected: true, parentElement: null, duration: 160,
    addEventListener(ev, fn) { (escuchasVideo[ev] = escuchasVideo[ev] || []).push(fn); },
    removeEventListener() {},
  };

  class SourceBuffer {
    constructor() { this.updating = false; this.timestampOffset = 0; this.escuchas = {}; }
    addEventListener(ev, fn) { (this.escuchas[ev] = this.escuchas[ev] || []).push(fn); }
    removeEventListener(ev, fn) { this.escuchas[ev] = (this.escuchas[ev] || []).filter(x => x !== fn); }
    appendBuffer(datos) {
      // Cada «byte» de los trozos de mentira es una trama AAC: así se sabe cuánto dura lo anexado.
      const inicio = this.timestampOffset;
      const fin = inicio + datos.byteLength * DT;
      anexados.push([inicio, fin]);
      this.timestampOffset = fin;
      this.updating = true;
      queueMicrotask(() => { this.updating = false; (this.escuchas.updateend || []).forEach(f => f()); });
    }
    remove(a, b) {
      for (let i = anexados.length - 1; i >= 0; i--) if (anexados[i][0] >= a && anexados[i][1] <= b) anexados.splice(i, 1);
      this.updating = true;
      queueMicrotask(() => { this.updating = false; (this.escuchas.updateend || []).forEach(f => f()); });
    }
  }

  class MediaSource {
    static isTypeSupported() { return true; }
    constructor() { this.readyState = 'open'; }
    addEventListener(ev, fn) { if (ev === 'sourceopen') queueMicrotask(fn); }
    addSourceBuffer() { return new SourceBuffer(); }
  }

  const audios = [];
  class Audio {
    constructor() {
      this.currentTime = 0; this.paused = true; this.playbackRate = 1; this.volume = 1; this.muted = false;
      this.readyState = 4; this.error = null; audios.push(this);
    }
    get buffered() { return rangos(anexados); }
    play() { this.paused = false; return Promise.resolve(); }
    pause() { this.paused = true; }
    removeAttribute() {}
    load() {}
  }

  const ganancias = [];
  class AudioContext {
    constructor() { this.state = 'running'; this.destination = {}; }
    resume() { return Promise.resolve(); }
    createMediaElementSource() { return { connect: g => g }; }
    createGain() { const g = { gain: { value: 1 }, connect: () => g }; ganancias.push(g); return g; }
  }

  async function fetch(url) {
    pedidos.push(url);
    const nombre = url.slice(url.lastIndexOf('/') + 1);
    if (url === SERVIDOR + '/indice.json') {
      return respuesta({ grabaciones: [{ canal: 'canal', carpeta: '2026-12-07', vod_id: VOD, en_directo: false }] });
    }
    if (nombre === 'info.json') return respuesta(info);
    const trozo = info.trozos.find(t => t[0] === nombre);
    if (!trozo) return { ok: false, status: 404 };
    return { ok: true, status: 200, arrayBuffer: async () => new ArrayBuffer(trozo[2]) };
  }
  const respuesta = j => ({ ok: true, status: 200, json: async () => JSON.parse(JSON.stringify(j)) });

  const documento = {
    hidden: false,
    head: { appendChild() {} },
    querySelector: sel => (sel.includes('video-ad') ? null : video),
    getElementById: () => null,
    createElement: () => ({ querySelector: () => ({}), remove() {} }),
    addEventListener() {},
  };

  const contexto = {
    console: { warn() {}, log() {} },
    document: documento,
    location: { pathname: '/videos/' + VOD },
    fetch, Audio, MediaSource, AudioContext, AbortController,
    URL: { createObjectURL: () => 'blob:audio', revokeObjectURL() {} },
    setTimeout, clearTimeout,
    // Los relojes de la extensión no corren solos: la prueba la mueve a mano, paso a paso.
    setInterval: fn => { relojes.push(fn); return relojes.length; }, clearInterval() {},
    Promise, Date, Math, JSON, Map, WeakMap, Number, String, ArrayBuffer, Error,
    chrome: {
      storage: {
        local: { get: (cfg, cb) => cb({ ...cfg, servidor: SERVIDOR, activo: true, ajusteMs: 0, indicador: false }) },
        onChanged: { addListener() {} },
      },
      runtime: { onMessage: { addListener: f => { alMensaje = f; } } },
    },
  };
  contexto.window = contexto;
  contexto.addEventListener = () => {};
  vm.createContext(contexto);
  vm.runInContext(CODIGO, contexto, { filename: 'content.js' });

  const esperar = () => new Promise(r => setImmediate(r));
  const estado = () => { let e; alMensaje({ tipo: 'estado' }, null, r => { e = r; }); return e; };
  // Un paso del reloj de la extensión (cada 200 ms en Chrome), con tiempo para que acaben las descargas.
  async function tic() {
    for (const f of relojes.slice()) f();
    for (let i = 0; i < 20; i++) await esperar();
  }
  // El vídeo suena en el segundo t; el audio propio, si suena, avanza con él.
  async function irA(t) {
    video.currentTime = t;
    const a = audios[audios.length - 1];
    if (a && !a.paused) a.currentTime = t;
    for (let i = 0; i < 5; i++) await tic();
  }
  return { video, audios, anexados, pedidos, ganancias, estado, irA, esperar };
}

async function arrancar(info) {
  const n = navegador(info);
  for (let i = 0; i < 20; i++) await n.esperar();
  assert.equal(n.estado().estado, 'lista', 'la extensión encuentra la grabación');
  return n;
}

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
