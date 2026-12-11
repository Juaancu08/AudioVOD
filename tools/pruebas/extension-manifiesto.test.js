// El manifiesto de la extensión: content.js usa ReswitchLogica (colocar los trozos) y ReswitchServidor, así que
// logica.js y servidor.js tienen que cargarse antes. Si el orden cambia, el audio deja de ir del todo.
'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

const m = JSON.parse(fs.readFileSync(path.join(__dirname, '..', '..', 'extension', 'manifest.json'), 'utf8'));

test('en Twitch, servidor.js y logica.js van antes de los que los usan', () => {
  const js = m.content_scripts[0].js;
  for (const usa of ['content.js', 'reproductor.js', 'listas.js']) {
    for (const antes of ['servidor.js', 'logica.js']) {
      assert.ok(js.indexOf(antes) >= 0 && js.indexOf(antes) < js.indexOf(usa), antes + ' antes de ' + usa + ': ' + js.join(', '));
    }
  }
});
