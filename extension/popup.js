'use strict';

// La ventana de la barra de Chrome: solo para configurar. La primera vez da la bienvenida y entra con Twitch; después
// enseña el servidor, la cuenta con la que se entró, las últimas grabaciones, el aviso de versión nueva y la ayuda. Si
// la cuenta de Twitch de este Chrome no tiene acceso, lo dice. Lo de cada VOD está en el botón de Reswitch del
// reproductor (reproductor.js). Todo lo del servidor lo pide la parte interna (fondo.js).
//
// La pantalla para escribir la dirección («Tu servidor» y el botón «Cambiar») está hasta la parte 2c, en que la
// dirección vendrá dentro de la extensión.

const S = ReswitchServidor;
const $ = id => document.getElementById(id);
let servidor = '';
let desde = 'vistaBienvenida';

function ver(vista) {
  for (const v of ['vistaBienvenida', 'vistaSinAcceso', 'vistaConectar', 'vistaNormal']) $(v).hidden = v !== vista;
}

const mandar = msj => new Promise(res => chrome.runtime.sendMessage(msj, r => { void chrome.runtime.lastError; res(r || null); }));
const pedir = ruta => mandar({ tipo: 'pedir', ruta });

// Chrome solo deja hablar con el servidor si se le da permiso para esa dirección, y solo al pulsar un botón: por eso
// se pide aquí, antes de nada más (hasta 2c, en que la dirección vendrá en el manifiesto). La dirección se apunta antes
// como pendiente: si la ventana se cierra al preguntar Chrome, fondo.js la guarda y entra al darse el permiso.
function pedirPermisoDeChrome(base) {
  chrome.storage.local.set({ servidorPendiente: base });
  return chrome.permissions.request({ origins: [base + '/*'] }).catch(() => false);
}

// ------------------------------------------------------------ entrar

// Enseña lo que toca según cómo fue la entrada (`acceso`, de fondo.js).
function pintarAcceso(acceso) {
  const estado = acceso && acceso.estado;
  bienvenidaAviso('');
  if (!servidor || estado === 'sin_servidor') return ver('vistaBienvenida');
  if (estado === 'sin_acceso' || estado === 'sin_sesion') {
    const sin = estado === 'sin_acceso';
    $('sinAccesoTitulo').textContent = sin ? 'Esta cuenta de Twitch no tiene acceso' : 'No hay ninguna cuenta de Twitch abierta';
    $('sinAccesoTexto').textContent = sin
      ? 'En este Chrome está abierta la cuenta ' + (acceso.cuenta || 'de otra persona') +
        ', y tu servidor solo deja entrar a las vuestras. Mientras, suena el audio de Twitch.'
      : 'Reswitch entra en tu servidor con la cuenta de Twitch de este Chrome. Mientras, suena el audio de Twitch.';
    $('sinAccesoPaso').textContent = 'Entra en twitch.tv con tu cuenta y vuelve a probar.';
    return ver('vistaSinAcceso');
  }
  if (estado === 'sin_permiso' || !estado) return ver('vistaBienvenida');
  ver('vistaNormal');
  $('cuenta').textContent = (acceso.cuenta ? acceso.cuenta + ' · ' : '') + 'los aparatos se quitan desde la app';
  refrescar(acceso);
}

// El aviso de «Entrar con Twitch» o «Volver a probar», en la vista que se esté viendo.
function bienvenidaAviso(texto, mal) {
  for (const id of ['bienvenidaAviso', 'sinAccesoAviso']) {
    $(id).textContent = texto;
    $(id).hidden = !texto;
    $(id).classList.toggle('mal', !!mal);
  }
}

// «Entrar con Twitch» y «Volver a probar»: sin dirección, primero se pone (hasta 2c).
function alEntrar() {
  const base = S.origen(servidor);
  if (!base) { desde = 'vistaBienvenida'; return abrirConectar(); }
  pedirPermisoDeChrome(base).then(async dado => {
    if (!dado) return bienvenidaAviso('Sin ese permiso, Chrome no deja a Reswitch hablar con tu servidor.', true);
    bienvenidaAviso('Entrando…');
    pintarAcceso(await mandar({ tipo: 'entrar' }));
  });
}

// ------------------------------------------------------------ servidor

function aviso(texto, mal) {
  $('prueba').textContent = texto || 'La que te dio el instalador. Se guarda solo en este Chrome.';
  $('prueba').className = 't2' + (mal ? ' mal' : '');
  $('servidor').classList.toggle('mal', !!mal);
}

function pintarServidor(estado) {
  $('servidorTitulo').textContent = estado.titulo;
  $('servidorInfo').textContent = estado.detalle;
  $('punto').style.background = estado.bien ? '' : 'var(--error)';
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

async function refrescar(acceso) {
  if (acceso && acceso.estado === 'error') {
    pintarServidor({ bien: false, titulo: 'Sin conexión con el servidor',
      detalle: (acceso.detalle || 'No responde') + '. Mientras, suena el audio de Twitch.' });
    return;
  }
  pintarServidor({ bien: true, titulo: 'Conectando…', detalle: '' });
  const [indice, estado] = await Promise.all([pedir('indice.json'), pedir('estado.json')]);
  if (!indice || !indice.ok) {
    pintarServidor({ bien: false, titulo: 'Sin conexión con el servidor',
      detalle: ((indice && indice.error) || 'no responde') + '. Mientras, suena el audio de Twitch.' });
    return;
  }
  const lista = indice.json.grabaciones || [];
  pintarServidor(S.estadoServidor(estado && estado.ok ? estado.json : null, lista.length, Date.now() / 1000));
  pintarGrabaciones(lista);
}

// Poner o cambiar la dirección (hasta 2c): se guarda al dar Chrome el permiso y se entra con Twitch. Si no responde, la
// fila del servidor lo dice y «Cambiar» sigue a mano; lo del servidor anterior (permiso y aparato) no se pierde.
function conectar(ev) {
  ev.preventDefault();
  const texto = $('servidor').value.trim();
  const base = S.origen(/^https?:\/\//i.test(texto) ? texto : 'https://' + texto);
  if (!texto || !base) return aviso('Pega la dirección que te dio el instalador.', true);
  pedirPermisoDeChrome(base).then(async dado => {
    if (!dado) return aviso('Sin ese permiso, Chrome no deja a Reswitch hablar con tu servidor.', true);
    aviso('Entrando…');
    $('conectar').disabled = true;
    const acceso = await mandar({ tipo: 'entrar' });
    $('conectar').disabled = false;
    servidor = base;
    pintarAcceso(acceso);
  });
}

$('formulario').addEventListener('submit', conectar);
$('entrarTwitch').addEventListener('click', alEntrar);
$('volverAProbar').addEventListener('click', alEntrar);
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

chrome.storage.local.get({ servidor: '', acceso: null }, g => {
  servidor = g.servidor;
  pintarAcceso(g.acceso);
  buscarVersion();
});
