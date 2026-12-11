// Entrar con Twitch desde la extensión (extension/fondo.js, con la lógica de extension/servidor.js): la parte interna
// entra en el servidor con la cookie de Twitch de Chrome, guarda su permiso y pide las grabaciones por la página, que
// nunca ve ni la dirección ni el permiso (S9). Chrome y el servidor son de mentira.
'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');

const DIR = path.join(__dirname, '..', '..', 'extension');
const plano = x => JSON.parse(JSON.stringify(x));
const VENTANA = { id: 'reswitch', url: 'chrome-extension://reswitch/popup.html' };

function servidorJs() {
  const ctx = vm.createContext({ btoa, atob, URL, Uint8Array, String, Math });
  vm.runInContext(fs.readFileSync(path.join(DIR, 'servidor.js'), 'utf8'), ctx);
  return ctx.ReswitchServidor;
}

// Chrome de mentira con el servidor de mentira detrás. `direccion`: la que trae la extensión (direccion.js, la pone
// publicar.yml); `cuenta`: la sesión de Twitch de la cookie (null, sin sesión).
function montar({ direccion = 'https://mi-servidor.org', cuenta = 'ses-yo', login = 'yo', guardado = {} } = {}) {
  const almacen = { ...guardado };
  const cookies = { 'auth-token': cuenta, login };
  const pedidos = [];
  // El reloj de fondo.js: lo mueve la prueba (un permiso caduca con el tiempo).
  const reloj = { ahora: 1_800_000_000_000 };
  class Fecha extends Date { static now() { return reloj.ahora; } }
  const servidor = {
    permisos: new Set(),
    entradas: 0,
    siguienteId: 1,
    caducar() { this.permisos.clear(); reloj.ahora += 2 * 60_000; },
  };
  const escuchas = { mensaje: null, instalada: [], arranque: [], almacen: [], cookies: [] };

  async function fetch(url, opciones = {}) {
    const cab = opciones.headers || {};
    pedidos.push({ url, metodo: opciones.method || 'GET', permiso: cab.Authorization || null, cuerpo: opciones.body || null,
      plazo: !!opciones.signal });
    const u = new URL(url);
    const json = (codigo, d) => ({ ok: codigo < 300, status: codigo, json: async () => d });
    if (u.pathname === '/entrar') {
      servidor.entradas++;
      if (servidor.caido) return json(servidor.caido, { error: 'caído' });
      const d = JSON.parse(opciones.body);
      if (d.twitch === 'ses-otro') return json(403, { error: 'esta cuenta no tiene acceso' });
      if (d.twitch !== 'ses-yo') return json(401, { error: 'Twitch no acepta la sesión' });
      const permiso = 'permiso-' + servidor.entradas;
      servidor.permisos.add(permiso);
      return json(200, { permiso, id: d.aparato.id || 'ap' + servidor.siguienteId++, cuenta: 'yo' });
    }
    if (!u.pathname.startsWith('/audio/')) return json(404, null);
    if (servidor.alPedirAudio) { const f = servidor.alPedirAudio; servidor.alPedirAudio = null; f(); }
    if (!servidor.permisos.has(String(cab.Authorization).replace('Bearer ', ''))) return json(401, null);
    if (u.pathname === '/audio/indice.json') return json(200, { grabaciones: [{ canal: 'canal', carpeta: 'c1', vod_id: '1' }] });
    if (u.pathname.endsWith('.aac')) return { ok: true, status: 200, arrayBuffer: async () => new Uint8Array([0, 1, 2, 250, 255]).buffer };
    return json(404, null);
  }

  const chrome = {
    storage: {
      local: {
        get: (claves, cb) => {
          const r = {};
          const def = typeof claves === 'string' ? { [claves]: undefined } : Array.isArray(claves) ? Object.fromEntries(claves.map(k => [k, undefined])) : claves || {};
          for (const k of Object.keys(def)) r[k] = k in almacen ? almacen[k] : def[k];
          if (cb) cb(r);
          return Promise.resolve(r);
        },
        set: (d, cb) => {
          const cambios = {};
          for (const [k, v] of Object.entries(d)) { cambios[k] = { oldValue: almacen[k], newValue: v }; almacen[k] = v; }
          escuchas.almacen.forEach(f => f(cambios, 'local'));
          if (cb) cb();
          return Promise.resolve();
        },
        remove: (k, cb) => { for (const c of [].concat(k)) delete almacen[c]; if (cb) cb(); return Promise.resolve(); },
      },
      onChanged: { addListener: f => escuchas.almacen.push(f) },
    },
    cookies: {
      get: async ({ name }) => (cookies[name] == null ? null : { name, value: cookies[name] }),
      remove: async ({ name }) => { delete cookies[name]; },
      onChanged: { addListener: f => escuchas.cookies.push(f) },
    },
    runtime: {
      onMessage: { addListener: f => { escuchas.mensaje = f; } },
      onInstalled: { addListener: f => escuchas.instalada.push(f) },
      onStartup: { addListener: f => escuchas.arranque.push(f) },
      getPlatformInfo: async () => ({ os: 'win' }),
      id: 'reswitch',
    },
    action: { setBadgeBackgroundColor() {}, setBadgeText() {}, setTitle() {} },
  };
  const ctx = vm.createContext({ chrome, fetch, console: { warn() {}, log() {}, error() {} }, URL, btoa, atob, Uint8Array,
    Promise, JSON, Object, String, Math, Array, Set, Map, Error, setTimeout, clearTimeout, Date: Fecha,
    crypto: globalThis.crypto, TextEncoder, AbortSignal });
  ctx.self = ctx;
  ctx.importScripts = (...archivos) => {
    for (const a of archivos) vm.runInContext(fs.readFileSync(path.join(DIR, a), 'utf8'), ctx, { filename: a });
    if (archivos.includes('direccion.js')) ctx.RESWITCH_DIRECCION = direccion;   // en git va vacía
  };
  vm.runInContext(fs.readFileSync(path.join(DIR, 'fondo.js'), 'utf8'), ctx, { filename: 'fondo.js' });

  // Un mensaje como los de content.js (de una pestaña de Twitch) o de la ventana de la extensión.
  const mandar = (msj, desde = { tab: { id: 1 }, id: 'reswitch', url: 'https://www.twitch.tv/videos/1' }) => new Promise(res => {
    const asincrono = escuchas.mensaje(msj, desde, res);
    if (asincrono !== true) res(undefined);
  });
  return { almacen, cookies, pedidos, servidor, mandar, escuchas, reloj };
}

test('con la cookie de una cuenta admitida, entra y pide el índice con su permiso', async () => {
  const m = montar();
  const r = await m.mandar({ tipo: 'pedir', ruta: 'indice.json' });
  assert.equal(r.ok, true);
  assert.equal(plano(r.json).grabaciones[0].canal, 'canal');
  const entrada = m.pedidos.find(p => p.url.endsWith('/entrar'));
  assert.equal(entrada.url, 'https://mi-servidor.org/entrar', 'a la dirección sin la clave vieja');
  assert.equal(entrada.metodo, 'POST');
  const cuerpo = JSON.parse(entrada.cuerpo);
  assert.equal(cuerpo.twitch, 'ses-yo');
  assert.equal(cuerpo.aparato.tipo, 'pc');
  assert.equal(cuerpo.aparato.nombre, 'Chrome · Windows');
  const pedido = m.pedidos.find(p => p.url.endsWith('/audio/indice.json'));
  assert.equal(pedido.permiso, 'Bearer permiso-1');
  assert.equal(m.almacen.acceso.estado, 'dentro');
  assert.equal(m.almacen.acceso.cuenta, 'yo');
});

test('la página no recibe ni la dirección, ni el permiso, ni la sesión de Twitch', async () => {
  const m = montar();
  const r = await m.mandar({ tipo: 'pedir', ruta: 'indice.json' });
  const texto = JSON.stringify(r);
  for (const secreto of ['mi-servidor', 'permiso-1', 'ses-yo', 'clave-vieja']) assert.ok(!texto.includes(secreto), secreto);
});

test('el permiso no se guarda donde lo leen las páginas de Twitch', async () => {
  const m = montar();
  await m.mandar({ tipo: 'pedir', ruta: 'indice.json' });
  const texto = JSON.stringify(m.almacen.acceso);
  assert.ok(!texto.includes('permiso-1') && !texto.includes('ses-yo'), 'el estado que ve todo el mundo no lleva secretos');
});

test('al volver a entrar manda su id: el servidor no lo cuenta como otro aparato', async () => {
  const m = montar();
  await m.mandar({ tipo: 'pedir', ruta: 'indice.json' });
  m.servidor.caducar();
  await m.mandar({ tipo: 'pedir', ruta: 'indice.json' });
  const entradas = m.pedidos.filter(p => p.url.endsWith('/entrar')).map(p => JSON.parse(p.cuerpo).aparato.id);
  assert.deepEqual(entradas, [undefined, 'ap1']);
});

test('con el permiso caducado (401) vuelve a entrar una vez y repite el pedido', async () => {
  const m = montar();
  await m.mandar({ tipo: 'pedir', ruta: 'indice.json' });
  m.servidor.caducar();
  const r = await m.mandar({ tipo: 'pedir', ruta: 'indice.json' });
  assert.equal(r.ok, true);
  assert.equal(m.servidor.entradas, 2);
});

test('si tras volver a entrar sigue sin valer, no entra en bucle', async () => {
  const m = montar();
  await m.mandar({ tipo: 'pedir', ruta: 'indice.json' });
  m.servidor.permisos.add = () => {};   // el servidor da permisos que nunca valen
  m.servidor.caducar();
  const r = await m.mandar({ tipo: 'pedir', ruta: 'indice.json' });
  assert.equal(r.ok, false);
  assert.equal(m.servidor.entradas, 2);
});

test('muchos pedidos a la vez con el permiso caducado entran una sola vez', async () => {
  const m = montar();
  await m.mandar({ tipo: 'pedir', ruta: 'indice.json' });
  m.servidor.caducar();
  const r = await Promise.all([1, 2, 3, 4].map(() => m.mandar({ tipo: 'pedir', ruta: 'indice.json' })));
  assert.ok(r.every(x => x.ok));
  assert.equal(m.servidor.entradas, 2);
});

test('una cuenta sin acceso (403) queda como «sin acceso», con su nombre, y no pide grabaciones', async () => {
  const m = montar({ cuenta: 'ses-otro', login: 'otra_cuenta' });
  const r = await m.mandar({ tipo: 'pedir', ruta: 'indice.json' });
  assert.equal(r.ok, false);
  assert.equal(r.acceso, 'sin_acceso');
  assert.equal(m.almacen.acceso.estado, 'sin_acceso');
  assert.equal(m.almacen.acceso.cuenta, 'otra_cuenta');
  assert.ok(!m.pedidos.some(p => p.url.includes('/audio/')));
});

test('sin sesión de Twitch en Chrome no intenta entrar', async () => {
  const m = montar({ cuenta: null });
  const r = await m.mandar({ tipo: 'pedir', ruta: 'indice.json' });
  assert.equal(r.acceso, 'sin_sesion');
  assert.equal(m.pedidos.length, 0);
});

test('sin dirección del servidor no pide nada', async () => {
  const m = montar({ direccion: '' });
  const r = await m.mandar({ tipo: 'pedir', ruta: 'indice.json' });
  assert.equal(r.acceso, 'sin_servidor');
  assert.equal(m.pedidos.length, 0);
});

test('un trozo de audio llega entero a la página', async () => {
  const m = montar();
  const r = await m.mandar({ tipo: 'pedir', ruta: 'canal/c1/00001.aac', bytes: true });
  const S = servidorJs();
  assert.deepEqual([...S.deBase64(r.b64)], [0, 1, 2, 250, 255]);
});

test('solo se piden rutas de grabaciones: nada fuera de /audio/ ni a otra dirección', async () => {
  const m = montar();
  for (const ruta of ['../entrar', 'canal/../../aparatos', 'https://otro.org/x', '//otro.org/x', 'a?b=1', '']) {
    const r = await m.mandar({ tipo: 'pedir', ruta });
    assert.equal(r.ok, false, ruta);
  }
  assert.ok(!m.pedidos.some(p => p.url.includes('/audio/') && p.url.includes('..')));
  assert.ok(m.pedidos.every(p => p.url.startsWith('https://mi-servidor.org/')));
});

test('«entrar» desde la ventana vuelve a probar y dice cómo ha ido', async () => {
  const m = montar({ cuenta: 'ses-otro', login: 'otra_cuenta' });
  let r = await m.mandar({ tipo: 'entrar' }, VENTANA);
  assert.equal(r.estado, 'sin_acceso');
  m.cookies['auth-token'] = 'ses-yo';
  r = await m.mandar({ tipo: 'entrar' }, VENTANA);
  assert.equal(r.estado, 'dentro');
  assert.equal(r.cuenta, 'yo');
});

test('al cambiar la cuenta de Twitch en Chrome, vuelve a entrar con la nueva', async () => {
  const m = montar({ cuenta: 'ses-otro', login: 'otra_cuenta' });
  await m.mandar({ tipo: 'entrar' }, VENTANA);
  m.cookies['auth-token'] = 'ses-yo';
  m.escuchas.cookies.forEach(f => f({ removed: false, cookie: { name: 'auth-token', value: 'ses-yo', domain: '.twitch.tv' } }));
  await new Promise(r => setTimeout(r, 20));
  assert.equal(m.almacen.acceso.estado, 'dentro');
});

test('la dirección se lee como origen: con o sin clave, con o sin barra final', () => {
  const S = servidorJs();
  assert.equal(S.origen('https://mi-servidor.org/clave/'), 'https://mi-servidor.org');
  assert.equal(S.origen('http://localhost:8787'), 'http://localhost:8787');
  assert.equal(S.origen('no es una dirección'), '');
  assert.equal(S.origen(''), '');
});

test('la dirección de dentro, salvo la del modo de pruebas (como la app)', () => {
  const S = servidorJs();
  assert.equal(S.direccionEnUso('', 'https://dentro.org'), 'https://dentro.org');
  assert.equal(S.direccionEnUso(undefined, 'https://dentro.org/'), 'https://dentro.org');
  assert.equal(S.direccionEnUso('http://localhost:8787', 'https://dentro.org'), 'http://localhost:8787');
  assert.equal(S.direccionEnUso('basura', 'https://dentro.org'), 'https://dentro.org');
  assert.equal(S.direccionEnUso('', ''), '');
});

test('el estado del servidor se cuenta como en la propuesta de Design', () => {
  const S = servidorJs();
  const ahora = 1_000_000;
  const vivo = { latido: ahora - 20, canales: { illojuan: { en_directo: true, grabando: true } } };
  assert.deepEqual(plano(S.estadoServidor(vivo, 14, ahora)), { bien: true, titulo: 'Funcionando', detalle: 'Grabando illojuan ahora · 14 grabaciones' });
  const quieto = { latido: ahora - 20, canales: { illojuan: { en_directo: false, grabando: false } } };
  assert.equal(S.estadoServidor(quieto, 1, ahora).detalle, 'Esperando a que empiece un directo · 1 grabación');
  const parado = { latido: ahora - 900, canales: {} };
  assert.equal(S.estadoServidor(parado, 3, ahora).bien, false);
  assert.equal(S.estadoServidor(null, 3, ahora).titulo, 'Funcionando', 'sin estado.json (grabador viejo), basta con el índice');
});

test('tras quedarse sin acceso, las páginas no vuelven a intentar entrar en un rato (cuenta en el límite del servidor)', async () => {
  const m = montar({ cuenta: 'ses-otro', login: 'otra_cuenta' });
  for (let i = 0; i < 5; i++) await m.mandar({ tipo: 'pedir', ruta: 'indice.json' });
  assert.equal(m.servidor.entradas, 1);
});

test('si se queda sin acceso con un permiso viejo, lo olvida y no repite la entrada en cada trozo', async () => {
  const m = montar();
  await m.mandar({ tipo: 'pedir', ruta: 'indice.json' });
  m.servidor.caducar();
  m.cookies['auth-token'] = 'ses-otro';
  for (let i = 0; i < 4; i++) await m.mandar({ tipo: 'pedir', ruta: 'canal/c1/00001.aac', bytes: true });
  assert.equal(m.servidor.entradas, 2);
  assert.equal(m.almacen.acceso.estado, 'sin_acceso');
  const puerta = m.almacen.puertas['https://mi-servidor.org'];
  assert.equal(puerta.permiso, undefined);
  assert.equal(puerta.id, 'ap1', 'el id del aparato se queda');
});

test('al cambiar de servidor no se usa ni el permiso ni el aparato del anterior', async () => {
  const m = montar();
  await m.mandar({ tipo: 'pedir', ruta: 'indice.json' });
  m.almacen.servidorAMano = 'https://otro-servidor.org';
  await m.mandar({ tipo: 'pedir', ruta: 'indice.json' });
  const ultima = m.pedidos.filter(p => p.url.endsWith('/entrar')).pop();
  assert.equal(ultima.url, 'https://otro-servidor.org/entrar');
  assert.equal(JSON.parse(ultima.cuerpo).aparato.id, undefined);
  assert.ok(m.pedidos.filter(p => p.url.startsWith('https://otro-servidor.org/audio/')).every(p => p.permiso === 'Bearer permiso-2'));
});

test('una página de Twitch no puede pedir que se vuelva a entrar', async () => {
  const m = montar({ cuenta: 'ses-otro', login: 'otra_cuenta' });
  const r = await m.mandar({ tipo: 'entrar' });
  assert.equal(r, undefined);
  assert.equal(m.servidor.entradas, 0);
});

test('un fallo pasajero al volver a entrar no tira el permiso que aún vale', async () => {
  const m = montar();
  await m.mandar({ tipo: 'pedir', ruta: 'indice.json' });
  m.servidor.caido = 502;
  m.cookies['auth-token'] = 'ses-yo-renovada';
  await m.mandar({ tipo: 'entrar' }, VENTANA);
  assert.equal(m.almacen.puertas['https://mi-servidor.org'].permiso, 'permiso-1');
  assert.equal(m.almacen.acceso.estado, 'dentro');
  const r = await m.mandar({ tipo: 'pedir', ruta: 'indice.json' });
  assert.equal(r.ok, true);
});

test('si Twitch reescribe la cookie con la misma sesión, no vuelve a entrar', async () => {
  const m = montar();
  await m.mandar({ tipo: 'pedir', ruta: 'indice.json' });
  for (let i = 0; i < 3; i++) m.escuchas.cookies.forEach(f => f({ removed: false, cookie: { name: 'auth-token', value: 'ses-yo', domain: '.twitch.tv' } }));
  await new Promise(r => setTimeout(r, 30));
  assert.equal(m.servidor.entradas, 1);
});

test('tras «demasiados intentos» ni la ventana ni un cambio de cookie insisten', async () => {
  const m = montar({ cuenta: 'ses-yo' });
  m.servidor.caido = 429;
  await m.mandar({ tipo: 'entrar' }, VENTANA);
  await m.mandar({ tipo: 'entrar' }, VENTANA);
  assert.equal(m.servidor.entradas, 1);
});

test('probar una dirección que no responde no pierde el permiso ni el aparato del servidor bueno', async () => {
  const m = montar();
  await m.mandar({ tipo: 'pedir', ruta: 'indice.json' });
  m.almacen.servidorAMano = 'https://mala.invalid';
  m.servidor.caido = 502;
  await m.mandar({ tipo: 'entrar' }, VENTANA);
  delete m.almacen.servidorAMano;   // de vuelta a la de dentro
  m.servidor.caido = 0;
  const r = await m.mandar({ tipo: 'pedir', ruta: 'indice.json' });
  assert.equal(r.ok, true);
  assert.equal(m.servidor.entradas, 2, 'ninguna entrada más en el bueno');
});

test('la dirección que trae la extensión: sin escribir nada, entra en ella', async () => {
  const m = montar();
  const r = await m.mandar({ tipo: 'entrar' }, VENTANA);
  assert.equal(r.estado, 'dentro');
  assert.equal(m.pedidos[0].url, 'https://mi-servidor.org/entrar');
});

test('la dirección vieja que guardaba cada Chrome (con la clave) se olvida al instalarse la versión nueva', async () => {
  const m = montar({ guardado: { servidor: 'https://viejo.duckdns.org/clave' } });
  await Promise.all(m.escuchas.instalada.map(f => f()));
  assert.equal(m.almacen.servidor, undefined);
  assert.ok(m.pedidos.every(p => p.url.startsWith('https://mi-servidor.org/')), 'nada a la dirección vieja');
  assert.equal(m.almacen.acceso.estado, 'dentro');
});

test('modo de pruebas: al dar Chrome el permiso para la dirección pendiente, se guarda y entra', async () => {
  const m = montar({ direccion: '', guardado: { servidorPendiente: 'https://mi-servidor.org' } });
  const r = await m.mandar({ tipo: 'entrar' }, VENTANA);
  assert.equal(r.estado, 'dentro');
  assert.equal(m.almacen.servidorAMano, 'https://mi-servidor.org');
  assert.equal(m.almacen.servidorPendiente, undefined);
});

// R18: si el servidor rechaza un permiso que acaba de dar (la puerta y Caddy no se entienden, la hora mal…), volver a
// entrar no lo arregla y cada entrada cuenta en el límite de toda la casa. La regla de la app: un 401 a un permiso de
// menos de un minuto cuenta como fallo.
test('con un servidor que rechaza todo permiso, cinco pedidos seguidos entran una sola vez', async () => {
  const m = montar();
  m.servidor.permisos.add = () => {};   // el servidor da permisos que nunca valen
  for (let i = 0; i < 5; i++) {
    const r = await m.mandar({ tipo: 'pedir', ruta: 'canal/c1/00001.aac', bytes: true });
    assert.equal(r.ok, false);
  }
  assert.equal(m.servidor.entradas, 1);
  assert.equal(m.almacen.acceso.estado, 'error');
  assert.equal(m.almacen.puertas['https://mi-servidor.org'].permiso, undefined, 'el permiso que no vale se olvida');
});

test('un 401 a un permiso de hace más de un minuto sí vuelve a entrar', async () => {
  const m = montar();
  await m.mandar({ tipo: 'pedir', ruta: 'indice.json' });
  m.servidor.permisos.clear();
  m.reloj.ahora += 61_000;
  const r = await m.mandar({ tipo: 'pedir', ruta: 'indice.json' });
  assert.equal(r.ok, true);
  assert.equal(m.servidor.entradas, 2);
});

// R31: al cerrar la sesión de Twitch en este Chrome se olvida el permiso, como en la app. Chrome avisa con «removed»
// también cuando reescribe la cookie: entonces la cookie sigue ahí y no se olvida nada.
test('al cerrar la sesión de Twitch se olvida el permiso; al reescribir la cookie, no', async () => {
  const m = montar();
  await m.mandar({ tipo: 'pedir', ruta: 'indice.json' });
  const avisar = removed => m.escuchas.cookies.forEach(f => f({ removed, cookie: { name: 'auth-token', value: 'ses-yo', domain: '.twitch.tv' } }));
  avisar(true);
  await new Promise(r => setTimeout(r, 20));
  assert.equal(m.almacen.puertas['https://mi-servidor.org'].permiso, 'permiso-1', 'la cookie sigue: era una reescritura');
  delete m.cookies['auth-token'];
  avisar(true);
  await new Promise(r => setTimeout(r, 20));
  assert.equal(m.almacen.puertas['https://mi-servidor.org'].permiso, undefined);
  assert.equal(m.almacen.acceso.estado, 'sin_sesion');
  const r = await m.mandar({ tipo: 'pedir', ruta: 'indice.json' });
  assert.equal(r.ok, false);
  assert.equal(m.servidor.entradas, 1, 'sin sesión no entra');
});

// R31: entrar y las listas también tienen plazo (antes, solo los trozos): un servidor que acepta y no contesta no deja
// la ventana en «Conectando…» ni el VOD en «Buscando la grabación…» hasta que Chrome para la parte interna.
test('entrar, las listas y los trozos van con plazo', async () => {
  const m = montar();
  await m.mandar({ tipo: 'pedir', ruta: 'indice.json' });
  await m.mandar({ tipo: 'pedir', ruta: 'canal/c1/00001.aac', bytes: true });
  assert.equal(m.pedidos.length, 3);
  assert.ok(m.pedidos.every(p => p.plazo), JSON.stringify(m.pedidos.map(p => [p.url, p.plazo])));
});

test('con un servidor que rechaza todo permiso, cinco pedidos a la vez entran una sola vez', async () => {
  const m = montar();
  m.servidor.permisos.add = () => {};
  const r = await Promise.all([1, 2, 3, 4, 5].map(() => m.mandar({ tipo: 'pedir', ruta: 'canal/c1/00001.aac', bytes: true })));
  assert.ok(r.every(x => !x.ok));
  assert.equal(m.servidor.entradas, 1);
});

test('la regla del minuto no borra un permiso nuevo que trajo otra entrada mientras tanto', async () => {
  const m = montar();
  await m.mandar({ tipo: 'pedir', ruta: 'indice.json' });
  m.servidor.permisos.clear();   // el permiso-1, recién dado, deja de valer
  // Mientras el servidor contesta 401 al viejo, una entrada por cambio de sesión deja otro permiso que sí vale.
  m.servidor.alPedirAudio = () => {
    const p = m.almacen.puertas;
    m.almacen.puertas = { ...p, 'https://mi-servidor.org': { ...p['https://mi-servidor.org'], permiso: 'permiso-9', dado: m.reloj.ahora } };
    m.servidor.permisos.add('permiso-9');
  };
  await m.mandar({ tipo: 'pedir', ruta: 'indice.json' });
  assert.equal(m.almacen.puertas['https://mi-servidor.org'].permiso, 'permiso-9');
});

test('al reescribir Chrome la cookie (cause «overwrite») no se olvida el permiso aunque aún no esté la nueva', async () => {
  const m = montar();
  await m.mandar({ tipo: 'pedir', ruta: 'indice.json' });
  delete m.cookies['auth-token'];   // entre el aviso de quitar y el de poner
  m.escuchas.cookies.forEach(f => f({ removed: true, cause: 'overwrite', cookie: { name: 'auth-token', value: 'ses-yo', domain: '.twitch.tv' } }));
  await new Promise(r => setTimeout(r, 20));
  assert.equal(m.almacen.puertas['https://mi-servidor.org'].permiso, 'permiso-1');
});
