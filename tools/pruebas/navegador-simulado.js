// Un navegador simulado (vídeo, audio, MediaSource, Web Audio y servidor de mentira) que carga el content.js de verdad.
// Lo usan las pruebas de la extensión (tools/pruebas/*.test.js).

'use strict';
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');

const CODIGO = fs.readFileSync(path.join(__dirname, '..', '..', 'extension', 'content.js'), 'utf8');
const SERVIDOR_JS = fs.readFileSync(path.join(__dirname, '..', '..', 'extension', 'servidor.js'), 'utf8');
const LOGICA_JS = fs.readFileSync(path.join(__dirname, '..', '..', 'extension', 'logica.js'), 'utf8');
const DT = 1024 / 48000;
const ANCLA = 62.5;
// Lo que pide la parte interna de la extensión (fondo.js) por la página: la página manda solo la ruta.
const SERVIDOR = 'http://servidor-de-prueba/audio';
const VOD = '1234567890';
const OTRO_VOD = '1234567891';   // otro VOD del mismo canal, con su grabación en otra carpeta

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

// `opciones.retener`: los trozos no llegan hasta que la prueba los suelta (`soltar(nombre)`), como con un servidor lejos.
// `opciones.sinFormato`: el navegador no puede reproducir AAC.
function navegador(info, opciones = {}) {
  const pedidos = [];
  const retenidos = new Map();  // nombre del trozo -> lo que lo entrega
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
    static isTypeSupported() { return !opciones.sinFormato; }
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
  const constantes = [];        // fuentes de señal constante, con lo que llevan a la salida
  class AudioContext {
    constructor() { this.state = 'running'; this.destination = { nombre: 'salida' }; }
    resume() { return Promise.resolve(); }
    createMediaElementSource() { return { connect: g => g }; }
    createGain() { const g = { gain: { value: 1 }, connect: () => g }; ganancias.push(g); return g; }
    createConstantSource() {
      const k = { offset: { value: 1 }, destinos: [], sonando: false };
      k.connect = d => { k.destinos.push(d); return d; };
      k.start = () => { k.sonando = true; };
      k.salida = this.destination;
      constantes.push(k);
      return k;
    }
  }

  async function fetch(url) {
    pedidos.push(url);
    const nombre = url.slice(url.lastIndexOf('/') + 1);
    if (url === SERVIDOR + '/indice.json') {
      return respuesta({ grabaciones: [{ canal: 'canal', carpeta: '2026-12-07', vod_id: VOD, en_directo: false },
        { canal: 'canal', carpeta: '2026-12-08', vod_id: OTRO_VOD, en_directo: false }] });
    }
    if (nombre === 'info.json') return respuesta(info);
    if (url.includes('/2026-12-08/')) return new Promise(() => {});   // la del otro VOD tarda: no llega en la prueba
    const trozo = info.trozos.find(t => t[0] === nombre);
    if (!trozo) return { ok: false, status: 404 };
    const r = { ok: true, status: 200, arrayBuffer: async () => new ArrayBuffer(trozo[2]) };
    if (!opciones.retener) return r;
    return new Promise(entregar => retenidos.set(nombre, () => entregar(r)));
  }

  // Entrega un trozo retenido y deja correr lo que dispara (sin mover el reloj de la extensión).
  async function soltar(nombre) {
    const entregar = retenidos.get(nombre);
    if (!entregar) throw new Error('no se ha pedido ' + nombre);
    retenidos.delete(nombre);
    entregar();
    for (let i = 0; i < 20; i++) await esperar();
  }
  const respuesta = j => ({ ok: true, status: 200, json: async () => JSON.parse(JSON.stringify(j)) });

  // fondo.js: recibe la ruta y devuelve el JSON o los bytes en base64, como en Chrome.
  function sendMessage(msj, responder) {
    fetch(SERVIDOR + '/' + msj.ruta).then(async r => {
      if (!r.ok) return responder({ ok: false, error: 'el servidor respondió ' + r.status });
      if (msj.bytes) return responder({ ok: true, b64: Buffer.from(await r.arrayBuffer()).toString('base64') });
      responder({ ok: true, json: await r.json() });
    });
  }

  const documento = {
    hidden: false,
    head: { appendChild() {} },
    querySelector: sel => (sel.includes('video-ad') ? null : video),
    getElementById: () => null,
    createElement: () => ({ querySelector: () => ({}), remove() {} }),
    addEventListener() {},
  };

  const lugar = { pathname: '/videos/' + VOD };
  const contexto = {
    console: { warn() {}, log() {} },
    document: documento,
    location: lugar,
    fetch: () => { throw new Error('la página no pide nada al servidor: lo pide fondo.js'); }, Audio, MediaSource, AudioContext, AbortController,
    URL: { createObjectURL: () => 'blob:audio', revokeObjectURL() {} },
    // Los plazos de las descargas retenidas no deben dejar la prueba abierta al acabar.
    setTimeout: (f, ms) => { const r = setTimeout(f, ms); if (r.unref) r.unref(); return r; }, clearTimeout,
    // Los relojes de la extensión no corren solos: la prueba la mueve a mano, paso a paso.
    setInterval: fn => { relojes.push(fn); return relojes.length; }, clearInterval() {},
    Promise, Date, Math, JSON, Map, WeakMap, Number, String, ArrayBuffer, Error, Object, Uint8Array, atob, btoa,
    chrome: {
      storage: {
        local: { get: (cfg, cb) => cb({ ...cfg, activo: true, ajusteMs: 0, indicador: false }) },
        onChanged: { addListener() {} },
      },
      runtime: { onMessage: { addListener: f => { alMensaje = f; } }, getURL: r => 'chrome-extension://prueba/' + r,
        sendMessage, lastError: undefined },
    },
  };
  contexto.window = contexto;
  contexto.addEventListener = () => {};
  vm.createContext(contexto);
  vm.runInContext(SERVIDOR_JS, contexto, { filename: 'servidor.js' });   // en el orden del manifiesto
  vm.runInContext(LOGICA_JS, contexto, { filename: 'logica.js' });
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
  // Un salto del vídeo como en Chrome: avisa con «seeking» y «seeked» (la extensión los escucha), sin mover el reloj.
  async function saltarA(t) {
    video.currentTime = t;
    for (const ev of ['seeking', 'seeked']) {
      for (const f of escuchasVideo[ev] || []) f();
      for (let i = 0; i < 20; i++) await esperar();
    }
  }
  // Pulsaciones seguidas: el vídeo sigue buscando («seeking» sin «seeked») mientras llegan más.
  async function buscando(t) {
    video.currentTime = t;
    video.seeking = true;
    for (const f of escuchasVideo.seeking || []) f();
    for (let i = 0; i < 20; i++) await esperar();
  }
  async function encontrado() {
    video.seeking = false;
    for (const f of escuchasVideo.seeked || []) f();
    for (let i = 0; i < 20; i++) await esperar();
  }
  const retenidosAhora = () => [...retenidos.keys()];
  // Twitch pasa a otro VOD sin recargar la página y con el mismo <video>: cambia la dirección y el vídeo avisa (sin
  // mover el reloj de la extensión, que es lo que tarda hasta 1 s).
  async function cambiarDeVod(id, t) {
    lugar.pathname = '/videos/' + id;
    video.currentTime = t;
    for (const ev of ['play', 'playing']) {
      for (const f of escuchasVideo[ev] || []) f();
      for (let i = 0; i < 20; i++) await esperar();
    }
  }
  return { video, audios, anexados, pedidos, ganancias, constantes, documento, estado, irA, tic, esperar, soltar, saltarA,
    buscando, encontrado, retenidosAhora, cambiarDeVod, OTRO_VOD };
}

async function arrancar(info, opciones) {
  const n = navegador(info, opciones);
  for (let i = 0; i < 20; i++) await n.esperar();
  assert.equal(n.estado().estado, 'lista', 'la extensión encuentra la grabación');
  return n;
}

module.exports = { grabacion, navegador, arrancar };
