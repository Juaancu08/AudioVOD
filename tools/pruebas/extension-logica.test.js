// La lógica de lo que la extensión pinta en Twitch (extension/logica.js): los tramos que Twitch silenció cruzados con
// lo grabado, lo que dice el panel del botón en cada estado y qué VOD es cada miniatura.
const test = require('node:test');
const assert = require('node:assert');
const fs = require('fs');
const path = require('path');
const vm = require('vm');

const ctx = vm.createContext({});
vm.runInContext(fs.readFileSync(path.join(__dirname, '..', '..', 'extension', 'logica.js'), 'utf8'), ctx);
const L = ctx.ReswitchLogica;
const plano = x => JSON.parse(JSON.stringify(x));

test('un tramo silenciado con grabación es «recuperado»; sin ella, «sin»', () => {
  const c = L.cruzar([[100, 60], [500, 120]], [[0, 300], [400, 1000]]);
  assert.deepStrictEqual(plano(c), { rec: [[100, 160], [500, 620]], sin: [] });
});

test('si el tramo silenciado cae en un hueco de la grabación, esa parte va en rojo', () => {
  const c = L.cruzar([[7740, 180]], [[0, 7800], [7860, 13200]]);
  assert.deepStrictEqual(plano(c), { rec: [[7740, 7800], [7860, 7920]], sin: [[7800, 7860]] });
});

test('sin grabación, todo lo silenciado va en rojo', () => {
  assert.deepStrictEqual(plano(L.cruzar([[10, 20]], [])), { rec: [], sin: [[10, 30]] });
});

test('la leyenda cuenta tramos y minutos, en singular y plural', () => {
  const l = L.leyenda({ rec: [[0, 180], [500, 680], [900, 1080]], sin: [[2000, 2060]] });
  assert.strictEqual(l.recuperados, '3 tramos silenciados por Twitch, con tu grabación');
  assert.strictEqual(l.sinRecuperar, '1 minuto silenciado que tu servidor no grabó');
  const u = L.leyenda({ rec: [[0, 180]], sin: [[0, 300]] });
  assert.strictEqual(u.recuperados, '1 tramo silenciado por Twitch, con tu grabación');
  assert.strictEqual(u.sinRecuperar, '5 minutos silenciados que tu servidor no grabó');
  const n = L.leyenda({ rec: [], sin: [] });
  assert.strictEqual(n.recuperados, null);
  assert.strictEqual(n.sinRecuperar, null);
});

test('el panel: apagado, sin servidor y sonando la grabación', () => {
  const a = L.panel({ estado: 'apagado' }, { activo: false, servidor: 'x' });
  assert.strictEqual(a.titular, 'Suena el audio de Twitch');
  // Apagado no se cruza nada con la grabación: no se puede culpar al servidor de lo que sí grabó.
  assert.strictEqual(a.conTramos, false);
  const s = L.panel({ estado: 'sin_servidor' }, { activo: true, servidor: '' });
  assert.strictEqual(s.titular, 'Falta conectar el servidor');
  assert.strictEqual(s.tono, 'mal');
  const p = L.panel({ estado: 'lista', modo: 'propio', pausado: false, exacta: true }, { activo: true, servidor: 'x' });
  assert.strictEqual(p.titular, 'Suena tu grabación');
  assert.strictEqual(p.tono, 'bien');
  assert.strictEqual(p.suena, true);
  assert.strictEqual(p.propio, true);
});

test('el panel: en pausa, tramo sin grabación, falta un clic y reintentando', () => {
  const cfg = { activo: true, servidor: 'x' };
  assert.strictEqual(L.panel({ estado: 'lista', modo: 'propio', pausado: true, exacta: true }, cfg).titular, 'Tu grabación, en pausa');
  assert.strictEqual(L.panel({ estado: 'lista', modo: 'original', exacta: true }, cfg).titular, 'Tramo sin grabación');
  assert.strictEqual(L.panel({ estado: 'lista', faltaClic: true, exacta: true }, cfg).titular, 'Falta un clic en la página');
  const r = L.panel({ estado: 'lista', reintentando: true, ultimoError: 'HTTP 503', exacta: true }, cfg);
  assert.strictEqual(r.titular, 'Reintentando la descarga…');
  assert.ok(r.detalle.includes('HTTP 503'));
  assert.strictEqual(r.propio, false);
});

test('el panel: los demás estados de content.js y las notas de directo y sincronía', () => {
  const cfg = { activo: true, servidor: 'x' };
  assert.strictEqual(L.panel({ estado: 'buscando' }, cfg).titular, 'Buscando la grabación…');
  assert.strictEqual(L.panel({ estado: 'sin_grabacion' }, cfg).titular, 'Sin grabación de este VOD');
  assert.strictEqual(L.panel({ estado: 'sin_desfase' }, cfg).titular, 'Preparando la grabación…');
  assert.strictEqual(L.panel({ estado: 'error', detalle: 'HTTP 404' }, cfg).detalle, 'HTTP 404');
  const d = L.panel({ estado: 'lista', modo: 'propio', pausado: false, enDirecto: true, exacta: false }, cfg);
  assert.ok(d.detalle.includes('El directo se sigue grabando.'));
  assert.ok(d.detalle.includes('Sincronía aproximada por ahora.'));
});

test('el VOD de cada miniatura sale de su enlace', () => {
  assert.strictEqual(L.idDeEnlace('/videos/2290418813'), '2290418813');
  assert.strictEqual(L.idDeEnlace('https://www.twitch.tv/videos/2290418813?t=1h'), '2290418813');
  assert.strictEqual(L.idDeEnlace('/nocheslargas/clip/Algo'), null);
  assert.strictEqual(L.idDeEnlace(null), null);
});
