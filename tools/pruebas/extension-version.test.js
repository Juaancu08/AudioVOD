// Buscar la última versión desde la extensión (extension/version.js) aunque la consulta de GitHub falle: su cupo sin
// sesión (60 por hora) es de toda la conexión de casa. Entonces se mira la página releases/latest, que lleva a
// /releases/tag/vX.Y.Z; si tampoco, se dice por qué.
const test = require('node:test');
const assert = require('node:assert');
const fs = require('fs');
const path = require('path');
const vm = require('vm');

const ctx = vm.createContext({});
vm.runInContext(fs.readFileSync(path.join(__dirname, '..', '..', 'extension', 'version.js'), 'utf8'), ctx);
const V = ctx.ReswitchVersion;
const plano = x => JSON.parse(JSON.stringify(x));

// Un GitHub de mentira: `respuestas` dice qué contesta cada dirección (o que no contesta, con `null`).
function github(respuestas) {
  const pedidas = [];
  const pedir = async (url, opciones) => {
    pedidas.push([url, (opciones && opciones.method) || 'GET']);
    const r = respuestas[url];
    if (r === null || r === undefined) throw new TypeError('Failed to fetch');
    return { ok: r.estado >= 200 && r.estado < 300, status: r.estado, url: r.final || url, json: async () => r.json };
  };
  return { pedir, pedidas };
}

const API = 'https://api/latest';
const WEB = 'https://web/Mvrex/Reswitch/releases/latest';

test('con la consulta de GitHub, la versión y su página', async () => {
  const g = github({ [API]: { estado: 200, json: { tag_name: 'v0.4.1', html_url: 'https://web/tag/v0.4.1' } } });
  assert.deepStrictEqual(plano(await V.buscar(g.pedir, API, WEB)), { numero: '0.4.1', url: 'https://web/tag/v0.4.1' });
  assert.strictEqual(g.pedidas.length, 1);
});

test('con el cupo gastado (403), mira la página de la última, que lleva a la de su versión', async () => {
  const g = github({
    [API]: { estado: 403 },
    [WEB]: { estado: 200, final: 'https://web/Mvrex/Reswitch/releases/tag/v0.4.2' },
  });
  const r = await V.buscar(g.pedir, API, WEB);
  assert.strictEqual(r.numero, '0.4.2');
  assert.deepStrictEqual(g.pedidas[1], [WEB, 'HEAD']);
});

test('con demasiadas peticiones (429), lo mismo', async () => {
  const g = github({ [API]: { estado: 429 }, [WEB]: { estado: 200, final: 'https://web/x/releases/tag/v1.0.0' } });
  assert.strictEqual((await V.buscar(g.pedir, API, WEB)).numero, '1.0.0');
});

test('con el cupo gastado y la página caída, dice que GitHub no deja mirar', async () => {
  const g = github({ [API]: { estado: 403 }, [WEB]: { estado: 429 } });
  assert.deepStrictEqual(plano(await V.buscar(g.pedir, API, WEB)), { motivo: 'GitHub no deja mirar ahora: prueba en un rato' });
});

test('sin conexión, dice que mire la conexión', async () => {
  const g = github({});
  assert.deepStrictEqual(plano(await V.buscar(g.pedir, API, WEB)), { motivo: 'No se pudo llegar a GitHub: mira la conexión' });
});

test('el número sale solo de la página de una versión', () => {
  assert.strictEqual(V.numeroDeEnlace('https://github.com/Mvrex/Reswitch/releases/tag/v0.4.1'), '0.4.1');
  assert.strictEqual(V.numeroDeEnlace('https://github.com/Mvrex/Reswitch/releases'), null);
  assert.strictEqual(V.numeroDeEnlace('https://github.com/Mvrex/Reswitch/releases/tag/otra'), null);
});

test('comparar versiones por número, no por texto', () => {
  assert.strictEqual(V.masNueva('0.10.0', '0.9.9'), true);
  assert.strictEqual(V.masNueva('v0.4.0', '0.4.0'), false);
  assert.strictEqual(V.masNueva('0.4.0', '0.4.1'), false);
});

// La ventana dice «Versión X lista» con la que la tarea de Windows ya bajó: la que espera al lado (pendiente.json) o,
// si la puso el actualizador viejo directamente en la carpeta, la del manifiesto de la carpeta.
test('la versión lista: la que espera o la de la carpeta, si es más nueva que la que se usa', () => {
  assert.strictEqual(V.versionLista('0.6.0', '0.5.0', '0.5.0'), '0.6.0');
  assert.strictEqual(V.versionLista('', '0.6.0', '0.5.0'), '0.6.0', 'puesta por el actualizador viejo');
  assert.strictEqual(V.versionLista('0.6.0', '0.7.0', '0.5.0'), '0.7.0', 'la más nueva');
  assert.strictEqual(V.versionLista('0.5.0', '0.5.0', '0.5.0'), null);
  assert.strictEqual(V.versionLista('', '', '0.5.0'), null);
});
