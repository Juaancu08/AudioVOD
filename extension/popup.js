'use strict';

const $ = id => document.getElementById(id);
const PREDETERMINADO = { servidor: '', activo: true, ajusteMs: 0, indicador: true };
let cfg = { ...PREDETERMINADO };
let ultimoEstado = null;
let firmaLinea = '';

// ------------------------------------------------------------ utilidades

function hms(s) {
  s = Math.max(0, Math.floor(s));
  const h = Math.floor(s / 3600), m = Math.floor(s / 60) % 60, x = s % 60;
  return h + ':' + String(m).padStart(2, '0') + ':' + String(x).padStart(2, '0');
}

function limpiar(base) {
  return (base || '').trim().replace(/\/+$/, '');
}

// ------------------------------------------------------------ servidor

function mostrarFormulario(si, conCancelar) {
  $('formulario').hidden = !si;
  $('servidorOk').hidden = si;
  $('cancelar').hidden = !conCancelar;
  if (si) $('servidor').value = cfg.servidor;
}

function aviso(texto, clase) {
  $('prueba').textContent = texto;
  $('prueba').className = clase || '';
}

function pintarServidor(base, lista) {
  let host = base;
  try { host = new URL(base).host; } catch (e) { /* se muestra tal cual */ }
  const vivos = lista.filter(g => g.en_directo).map(g => g.canal);
  $('servidorHost').textContent = host;
  $('servidorInfo').textContent = 'Conectado · ' + lista.length + (lista.length === 1 ? ' grabación' : ' grabaciones') +
    (vivos.length ? ' · grabando ' + vivos.join(', ') : '');
  aviso('');
  mostrarFormulario(false);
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
    boton.disabled = !conVod;
    const quien = document.createElement('span');
    quien.className = 'quien';
    const nombre = document.createElement('strong');
    nombre.textContent = g.canal;
    const fecha = document.createElement('small');
    fecha.textContent = new Date(g.inicio * 1000).toLocaleString('es-ES',
      { weekday: 'short', day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit' });
    quien.append(nombre, fecha);
    boton.append(quien);
    if (g.en_directo) {
      const e = document.createElement('span');
      e.className = 'etiqueta';
      e.textContent = 'EN DIRECTO';
      boton.append(e);
    }
    const abrir = document.createElement('span');
    abrir.className = 'abrir';
    abrir.textContent = conVod ? 'Ver VOD ↗' : 'Sin VOD aún';
    boton.append(abrir);
    if (conVod) boton.addEventListener('click', () => chrome.tabs.create({ url: 'https://www.twitch.tv/videos/' + g.vod_id }));
    const li = document.createElement('li');
    li.append(boton);
    ul.append(li);
  }
}

async function conectar(base, guardar) {
  base = limpiar(base);
  if (!base) return aviso('Pega la dirección que te mostró el instalador.', 'mal');
  if (!/^https?:\/\//i.test(base)) return aviso('La dirección tiene que empezar por https://', 'mal');
  if (guardar) aviso('Conectando…');
  try {
    const r = await fetch(base + '/indice.json', { cache: 'no-store' });
    if (!r.ok) throw new Error('el servidor respondió ' + r.status);
    const lista = (await r.json()).grabaciones || [];
    if (guardar) {
      cfg.servidor = base;
      chrome.storage.local.set({ servidor: base });
    }
    pintarServidor(base, lista);
    pintarGrabaciones(lista);
  } catch (e) {
    mostrarFormulario(true, false);
    $('servidor').value = base;
    aviso('No se pudo conectar: ' + (e.message || e) + '. Revisa la dirección y que el servidor esté encendido.', 'mal');
  }
}

$('formulario').addEventListener('submit', ev => {
  ev.preventDefault();
  conectar($('servidor').value, true);
});
$('cambiar').addEventListener('click', () => {
  aviso('');
  mostrarFormulario(true, true);
  $('servidor').focus();
  $('servidor').select();
});
$('cancelar').addEventListener('click', () => mostrarFormulario(false));

// ------------------------------------------------------------ ajustes

function pintarAjuste() {
  const v = Number(cfg.ajusteMs) || 0;
  $('ajusteValor').textContent = (v > 0 ? '+' : '') + v + ' ms';
}

function cambiarAjuste(v) {
  cfg.ajusteMs = Math.max(-2000, Math.min(2000, v));
  chrome.storage.local.set({ ajusteMs: cfg.ajusteMs });
  pintarAjuste();
}

$('menos').addEventListener('click', () => cambiarAjuste((Number(cfg.ajusteMs) || 0) - 10));
$('mas').addEventListener('click', () => cambiarAjuste((Number(cfg.ajusteMs) || 0) + 10));
$('ajusteValor').addEventListener('click', () => cambiarAjuste(0));
$('indicador').addEventListener('change', () => chrome.storage.local.set({ indicador: $('indicador').checked }));
$('activo').addEventListener('change', () => {
  cfg.activo = $('activo').checked;
  chrome.storage.local.set({ activo: cfg.activo });
  pintarEstado(ultimoEstado);
});

// ------------------------------------------------------------ estado del VOD de la pestaña

function pintarLinea(e) {
  const total = Math.max(e.duracion || 0, e.hasta || 0);
  const tramos = e.tramos || [];
  $('tiempo').hidden = !(total > 0);
  if (!(total > 0)) return;
  const firma = total.toFixed(0) + '|' + tramos.map(t => t[0].toFixed(0) + '-' + t[1].toFixed(0)).join(',');
  if (firma !== firmaLinea) {
    firmaLinea = firma;
    const pista = $('pista');
    pista.textContent = '';
    for (const [ini, fin] of tramos) {
      const i = document.createElement('i');
      i.style.left = (100 * ini / total) + '%';
      i.style.width = (100 * (fin - ini) / total) + '%';
      pista.append(i);
    }
  }
  const t = Math.min(total, Math.max(0, e.t || 0));
  $('cursor').style.left = (100 * t / total) + '%';
  $('reloj').textContent = hms(t) + ' / ' + hms(total);
  const grabado = tramos.reduce((s, x) => s + (x[1] - x[0]), 0);
  const pct = Math.min(100, Math.round(100 * grabado / total));
  $('cobertura').textContent = (e.canal ? e.canal + ' · ' : '') + pct + ' % grabado';
}

function pintarEstado(e) {
  ultimoEstado = e;
  let tono = 'neutro', titular, detalle = '', sonando = false, conLinea = false;
  if (!cfg.activo) {
    titular = 'Desactivada';
    detalle = 'Los VODs suenan con el audio de Twitch. Actívala con el interruptor de arriba.';
  } else if (!e) {
    titular = 'Abre un VOD de Twitch';
    detalle = 'Aquí verás si hay audio grabado para ese vídeo. Si ya estás en uno, recarga la página.';
  } else {
    switch (e.estado) {
      case 'buscando':
        tono = 'espera'; titular = 'Buscando la grabación…'; break;
      case 'sin_servidor':
        tono = 'mal'; titular = 'Falta conectar el servidor'; detalle = 'Pega su dirección aquí abajo.'; break;
      case 'sin_grabacion':
        titular = 'Sin grabación de este VOD';
        detalle = 'Tu servidor no grabó ese directo. Suena el audio de Twitch.'; break;
      case 'sin_desfase':
        tono = 'espera'; titular = 'Preparando la grabación…';
        detalle = 'Aún se está calculando su posición en el VOD. Se reintenta solo.'; break;
      case 'error':
        tono = 'mal'; titular = 'No se puede usar el servidor'; detalle = e.detalle || ''; break;
      case 'lista':
        conLinea = true;
        if (e.modo === 'propio') {
          tono = 'bien'; titular = 'Audio recuperado'; sonando = !e.pausado;
          detalle = e.pausado ? 'En pausa.' : 'Sonando en lugar del audio de Twitch.';
        } else if (e.faltaClic) {
          tono = 'espera'; titular = 'Falta un clic en la página';
          detalle = 'Pulsa reproducir o haz clic en el vídeo. Chrome no deja sonar audio nuevo hasta que tocas la página.';
        } else if (e.reintentando) {
          tono = 'mal'; titular = 'Reintentando la descarga…';
          detalle = 'No se pudo cargar este trozo' + (e.ultimoError ? ' (' + e.ultimoError + ')' : '') +
            '. Se reintenta solo; mientras tanto suena el de Twitch.';
        } else if (e.cubierto) {
          tono = 'espera'; titular = 'Cargando audio…'; detalle = 'Mientras tanto suena el de Twitch.';
        } else {
          titular = 'Tramo sin grabación'; detalle = 'En este punto suena el audio de Twitch.';
        }
        if (e.enDirecto) detalle += ' El directo se sigue grabando.';
        if (!e.exacta) detalle += ' Sincronía aproximada por ahora.';
        break;
      default:
        titular = 'Esta página no es un VOD';
        detalle = 'Abre un vídeo de twitch.tv/videos/… o elige una grabación de la lista.';
    }
  }
  const caja = $('estado');
  caja.dataset.tono = tono;
  caja.dataset.sonando = sonando ? '1' : '0';
  $('titular').textContent = titular;
  $('detalle').textContent = detalle;
  if (conLinea) pintarLinea(e);
  else $('tiempo').hidden = true;
}

function consultar() {
  chrome.tabs.query({ active: true, currentWindow: true }, pestanas => {
    const p = pestanas && pestanas[0];
    if (!p) return pintarEstado(null);
    chrome.tabs.sendMessage(p.id, { tipo: 'estado' }, respuesta => {
      void chrome.runtime.lastError;
      pintarEstado(respuesta || null);
    });
  });
}

// ------------------------------------------------------------ diagnóstico

$('version').textContent = 'v' + chrome.runtime.getManifest().version;
$('copiar').addEventListener('click', async () => {
  const datos = { version: chrome.runtime.getManifest().version, hora: new Date().toISOString(), estado: ultimoEstado };
  if (datos.estado) datos.estado = { ...datos.estado, tramos: (datos.estado.tramos || []).length + ' tramos' };
  try {
    await navigator.clipboard.writeText(JSON.stringify(datos, null, 1));
    $('copiar').textContent = 'Copiado';
  } catch (e) {
    $('copiar').textContent = 'No se pudo copiar';
  }
  setTimeout(() => { $('copiar').textContent = 'Copiar diagnóstico'; }, 2000);
});

// ------------------------------------------------------------ versión nueva

// Las versiones se publican en las «releases» del repositorio público de AudioVOD.
const REPOSITORIO = 'Juaancu08/AudioVOD';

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

chrome.storage.local.get(PREDETERMINADO, guardado => {
  cfg = guardado;
  $('activo').checked = cfg.activo;
  $('indicador').checked = cfg.indicador;
  pintarAjuste();
  if (cfg.servidor) {
    pintarServidor(cfg.servidor, []);
    $('servidorInfo').textContent = 'Conectando…';
    conectar(cfg.servidor, false);
  } else {
    mostrarFormulario(true, false);
  }
  consultar();
  setInterval(consultar, 1000);
  buscarVersion();
});
