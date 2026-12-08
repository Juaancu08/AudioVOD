'use strict';

// La ventana de la barra de Chrome: solo para configurar. La primera vez da la bienvenida y lleva a poner el servidor;
// después enseña el servidor, las últimas grabaciones, el aviso de versión nueva y la ayuda. Lo de cada VOD (qué
// suena, el interruptor, el ajuste fino y los avisos) está en el botón de Reswitch del reproductor (reproductor.js).

const $ = id => document.getElementById(id);
let servidor = '';
let desde = 'vistaBienvenida';

function ver(vista) {
  for (const v of ['vistaBienvenida', 'vistaConectar', 'vistaNormal']) $(v).hidden = v !== vista;
}

function limpiar(base) {
  return (base || '').trim().replace(/\/+$/, '');
}

// ------------------------------------------------------------ servidor

function aviso(texto, mal) {
  $('prueba').textContent = texto || 'La que te dio el instalador. Se guarda solo en este Chrome.';
  $('prueba').className = 't2' + (mal ? ' mal' : '');
  $('servidor').classList.toggle('mal', !!mal);
}

function pintarServidor(base, lista, error) {
  let host = base;
  try { host = new URL(base).host; } catch (e) { /* se muestra tal cual */ }
  $('servidorHost').textContent = host;
  if (error) {
    $('servidorInfo').textContent = 'Sin conexión: ' + error;
    $('punto').style.background = 'var(--error)';
    return;
  }
  $('punto').style.background = '';
  const vivos = lista.filter(g => g.en_directo).map(g => g.canal);
  $('servidorInfo').textContent = 'Conectado · ' + lista.length + (lista.length === 1 ? ' grabación' : ' grabaciones') +
    (vivos.length ? ' · grabando ' + vivos.join(', ') : '');
}

function pintarGrabaciones(lista) {
  const ul = $('grabaciones');
  ul.textContent = '';
  $('bloqueGrabaciones').hidden = false;
  $('sinGrabaciones').hidden = lista.length > 0;
  for (const g of lista.slice(0, 6)) {
    const conVod = /^\d+$/.test(String(g.vod_id || ''));
    const boton = document.createElement('button');
    boton.type = 'button';
    boton.className = 'fila';
    boton.disabled = !conVod;
    const txt = document.createElement('span');
    txt.className = 'txt';
    const nombre = document.createElement('span');
    nombre.className = 't1';
    nombre.textContent = g.canal;
    const fecha = document.createElement('span');
    fecha.className = 't2';
    fecha.textContent = new Date(g.inicio * 1000).toLocaleString('es-ES',
      { weekday: 'short', day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit' }) + (conVod ? '' : ' · sin VOD aún');
    txt.append(nombre, fecha);
    boton.append(txt);
    if (g.en_directo) {
      const e = document.createElement('span');
      e.className = 'directo';
      e.textContent = 'En directo';
      boton.append(e);
    }
    if (conVod) {
      const abrir = document.createElement('span');
      abrir.className = 'abrir';
      abrir.textContent = 'Ver VOD ↗';
      boton.append(abrir);
      boton.addEventListener('click', () => chrome.tabs.create({ url: 'https://www.twitch.tv/videos/' + g.vod_id }));
    }
    const li = document.createElement('li');
    li.append(boton);
    ul.append(li);
  }
}

async function indice(base) {
  const r = await fetch(base + '/indice.json', { cache: 'no-store' });
  if (!r.ok) throw new Error('el servidor respondió ' + r.status);
  return (await r.json()).grabaciones || [];
}

// Al poner una dirección nueva, solo se guarda si responde.
async function conectar(ev) {
  ev.preventDefault();
  const base = limpiar($('servidor').value);
  if (!base) return aviso('Pega la dirección que te dio el instalador.', true);
  if (!/^https?:\/\//i.test(base)) return aviso('La dirección tiene que empezar por https://', true);
  aviso('Conectando…');
  $('conectar').disabled = true;
  try {
    const lista = await indice(base);
    servidor = base;
    await chrome.storage.local.set({ servidor: base });
    pintarServidor(base, lista);
    pintarGrabaciones(lista);
    ver('vistaNormal');
  } catch (e) {
    aviso('No se pudo conectar: ' + (e.message || e) + '. Revisa la dirección y que el servidor esté encendido.', true);
  } finally {
    $('conectar').disabled = false;
  }
}

async function refrescar() {
  pintarServidor(servidor, []);
  $('servidorInfo').textContent = 'Conectando…';
  try {
    const lista = await indice(servidor);
    pintarServidor(servidor, lista);
    pintarGrabaciones(lista);
  } catch (e) {
    pintarServidor(servidor, [], e.message || String(e));
  }
}

$('formulario').addEventListener('submit', conectar);
$('irConectar').addEventListener('click', () => { desde = 'vistaBienvenida'; abrirConectar(); });
$('cambiar').addEventListener('click', () => { desde = 'vistaNormal'; abrirConectar(); });
$('volver').addEventListener('click', () => ver(desde));
$('irBienvenida').addEventListener('click', () => ver('vistaBienvenida'));

function abrirConectar() {
  aviso('');
  $('servidor').value = servidor;
  ver('vistaConectar');
  $('servidor').focus();
  $('servidor').select();
}

// ------------------------------------------------------------ diagnóstico

$('version').textContent = 'v' + chrome.runtime.getManifest().version;
$('copiar').addEventListener('click', () => {
  chrome.tabs.query({ active: true, currentWindow: true }, async pestanas => {
    const p = pestanas && pestanas[0];
    const estado = await new Promise(res => {
      if (!p) return res(null);
      chrome.tabs.sendMessage(p.id, { tipo: 'estado' }, r => { void chrome.runtime.lastError; res(r || null); });
    });
    const datos = { version: chrome.runtime.getManifest().version, hora: new Date().toISOString(), estado };
    if (estado) datos.estado = { ...estado, tramos: (estado.tramos || []).length + ' tramos' };
    try {
      await navigator.clipboard.writeText(JSON.stringify(datos, null, 1));
      $('copiarTexto').textContent = 'Copiado';
    } catch (e) {
      $('copiarTexto').textContent = 'No se pudo copiar';
    }
    setTimeout(() => { $('copiarTexto').textContent = 'Copiar diagnóstico'; }, 2000);
  });
});

// ------------------------------------------------------------ versión nueva

// Las versiones se publican en las «releases» del repositorio público.
const REPOSITORIO = 'Mvrex/Reswitch';

function masNueva(a, b) {
  const x = a.replace(/^v/, '').split('.').map(n => parseInt(n, 10) || 0);
  const y = b.replace(/^v/, '').split('.').map(n => parseInt(n, 10) || 0);
  for (let i = 0; i < Math.max(x.length, y.length); i++) {
    if ((x[i] || 0) !== (y[i] || 0)) return (x[i] || 0) > (y[i] || 0);
  }
  return false;
}

async function buscarVersion() {
  try {
    // Ya descargada en la carpeta (por la tarea de Windows): Chrome la usa al reiniciarse.
    const enCarpeta = (await (await fetch(chrome.runtime.getURL('manifest.json'), { cache: 'no-store' })).json()).version;
    if (enCarpeta && masNueva(enCarpeta, chrome.runtime.getManifest().version)) {
      $('nuevaTitulo').textContent = 'Versión ' + enCarpeta + ' lista';
      $('nuevaTexto').textContent = 'Cierra Chrome del todo y vuelve a abrirlo para usarla.';
      $('nueva').removeAttribute('href');
      $('nueva').hidden = false;
      return;
    }
    // Se consulta como mucho una vez cada 6 horas; entre medias se usa lo último que se supo.
    const { ultimaVersion } = await chrome.storage.local.get('ultimaVersion');
    let info = ultimaVersion;
    if (!info || Date.now() - info.hora > 6 * 3600 * 1000) {
      const r = await fetch('https://api.github.com/repos/' + REPOSITORIO + '/releases/latest', { cache: 'no-store' });
      if (!r.ok) return;
      const j = await r.json();
      info = { numero: String(j.tag_name || '').replace(/^v/, ''), url: j.html_url, hora: Date.now() };
      chrome.storage.local.set({ ultimaVersion: info });
    }
    if (info.numero && masNueva(info.numero, chrome.runtime.getManifest().version)) {
      $('nuevaTitulo').textContent = 'Versión ' + info.numero + ' disponible';
      $('nueva').href = info.url;
      $('nueva').hidden = false;
    }
  } catch (e) { /* sin conexión: no se avisa */ }
}

// ------------------------------------------------------------ arranque

chrome.storage.local.get({ servidor: '' }, g => {
  servidor = g.servidor;
  if (servidor) {
    ver('vistaNormal');
    refrescar();
  } else {
    ver('vistaBienvenida');
  }
  buscarVersion();
});
