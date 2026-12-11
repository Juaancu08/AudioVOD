// La parte interna de la extensión (sin página). Entra en tu servidor con la sesión de Twitch de este Chrome (la cookie
// `auth-token` de twitch.tv), guarda el permiso que le da el servidor y es la única que habla con él: content.js,
// listas.js y la ventana le mandan la ruta y reciben los datos (sin la dirección, el permiso ni la sesión), y la página de
// Twitch no ve esas peticiones ni puede leer nada de esto (S9). El permiso va en chrome.storage.local, que también
// podrían leer los scripts de la extensión en Twitch (mundo aislado: la página no llega); no lo leen. También pinta el punto del icono mientras no se haya entrado.
//
// Guarda en chrome.storage.local: `acceso` ({estado, cuenta, detalle}, lo que enseñan la ventana y el panel; sin
// secretos) y `puertas` ({<origen>: {permiso, dado, id, huella, fallo, limite}}: lo de cada servidor, para esta parte; así
// probar otra dirección no pierde lo del servidor bueno). La dirección va dentro de la extensión (direccion.js);
// `servidorAMano` es la del modo escondido de pruebas, y `servidorPendiente`, la dirección para la que la ventana pide
// permiso a Chrome en ese modo (la ventana se puede cerrar al preguntar; al darlo, se sigue aquí). Estados de
// `acceso`: dentro, sin_servidor, sin_permiso (falta el permiso de Chrome para esa dirección), sin_sesion, sin_acceso
// y error.
//
// La versión nueva la pone en la carpeta, con Chrome cerrado, la tarea de Windows del instalador (actualizar.ps1), y
// Chrome la usa al abrirse. No se recarga sola: chrome.runtime.reload() deja bloqueada una extensión descomprimida (comprobado el
// 2026-12-08 en Chrome for Testing, también sin cambiar nada) y las pestañas de Twitch abiertas, a medias.
'use strict';
importScripts('servidor.js', 'direccion.js');

const S = ReswitchServidor;
const TWITCH = 'https://www.twitch.tv';
// Tras no poder entrar, los pedidos de las páginas no vuelven a intentarlo hasta pasado este rato: cada intento cuenta
// en el límite del servidor, que es por dirección IP (la de casa, para todos los aparatos). La ventana («Volver a
// probar») y un cambio de sesión en Twitch sí lo intentan enseguida, salvo tras un «demasiados intentos».
const ESPERA_TRAS_FALLO_MS = 10 * 60 * 1000;
const ESPERA_TRAS_TROZO_MS = 20000;   // una descarga que no responde se corta
const ESPERA_RESPUESTA_MS = 15000;    // lo mismo con entrar y con las listas
// Un 401 a un permiso dado hace menos de esto no se arregla entrando otra vez (el servidor rechaza todo): es un fallo,
// sin gastar el límite de entradas de la casa. La misma regla que la app (AccesoServidor.PERMISO_RECIENTE_MS).
const PERMISO_RECIENTE_MS = 60000;

let entrando = null;   // la entrada en marcha: los que la necesitan a la vez esperan la misma
let otraVez = false;   // la sesión cambió durante la entrada en marcha: se entra otra vez al acabar

const leer = claves => new Promise(r => chrome.storage.local.get(claves, r));
const guardar = d => new Promise(r => chrome.storage.local.set(d, r));
const plazo = ms => (AbortSignal.timeout ? AbortSignal.timeout(ms) : undefined);

async function cookie(nombre) {
  try {
    const c = await chrome.cookies.get({ url: TWITCH, name: nombre });
    return c && c.value ? c.value : '';
  } catch (e) {
    return '';
  }
}

// Huella de la sesión (para saber si cambió sin guardarla).
async function huella(texto) {
  const h = await crypto.subtle.digest('SHA-256', new TextEncoder().encode(texto));
  return Array.from(new Uint8Array(h), b => b.toString(16).padStart(2, '0')).join('');
}

async function conPermisoDeChrome(base) {
  if (!chrome.permissions || !chrome.permissions.contains) return true;
  try {
    return await chrome.permissions.contains({ origins: [base + '/*'] });
  } catch (e) {
    return false;
  }
}

// La dirección que se usa (como origen) y lo de la puerta de ese servidor.
async function estadoGuardado() {
  const { servidorAMano, puertas } = await leer({ servidorAMano: '', puertas: {} });
  const base = S.direccionEnUso(servidorAMano, RESWITCH_DIRECCION);
  return { base, puerta: (base && puertas[base]) || {} };
}

async function cambiarPuerta(base, cambios) {
  const { puertas } = await leer({ puertas: {} });
  const p = { ...(puertas[base] || {}), ...cambios };
  for (const k of Object.keys(p)) if (p[k] === undefined) delete p[k];
  await guardar({ puertas: { ...puertas, [base]: p } });
}

async function ponerAcceso(estado, cuenta, detalle) {
  const acceso = { estado, cuenta: cuenta || '', detalle: detalle || '' };
  await guardar({ acceso });
  return acceso;
}

// Entra en el servidor con la sesión de Twitch de Chrome y devuelve el permiso ('' si no hay). `viejo`: el permiso que
// acaba de fallar; si otra entrada ya trajo uno nuevo, se usa ese. `forzar`: aunque haga poco que falló.
async function entrar(viejo, forzar) {
  const { base, puerta } = await estadoGuardado();
  if (viejo !== undefined && puerta.permiso && puerta.permiso !== viejo) return puerta.permiso;
  const ahora = Date.now();
  if (viejo !== undefined && puerta.permiso === viejo && ahora - (puerta.dado || 0) < PERMISO_RECIENTE_MS) {
    // Se vuelve a leer justo antes de escribir: si otra entrada ya dejó uno nuevo, se usa ese.
    const { puertas } = await leer({ puertas: {} });
    const p = puertas[base] || {};
    if (p.permiso && p.permiso !== viejo) return p.permiso;
    await cambiarPuerta(base, { permiso: undefined, dado: undefined, fallo: ahora });
    await ponerAcceso('error', '', 'El servidor no acepta el permiso de este Chrome');
    return '';
  }
  const frenado = puerta.limite && ahora - puerta.limite < ESPERA_TRAS_FALLO_MS;
  const reciente = puerta.fallo && ahora - puerta.fallo < ESPERA_TRAS_FALLO_MS;
  if (!entrando && (frenado || (!forzar && reciente))) return '';
  if (!entrando) {
    entrando = (async () => {
      do {
        otraVez = false;
        await hacerEntrada();
      } while (otraVez);
    })().finally(() => { entrando = null; });
  }
  await entrando;
  return (await estadoGuardado()).puerta.permiso || '';
}

async function hacerEntrada() {
  const { base, puerta } = await estadoGuardado();
  if (!base) return ponerAcceso('sin_servidor');
  if (!(await conPermisoDeChrome(base))) return ponerAcceso('sin_permiso');
  const sesion = await cookie('auth-token');
  const login = await cookie('login');
  if (!sesion) return ponerAcceso('sin_sesion');
  let so = '';
  try { so = (await chrome.runtime.getPlatformInfo()).os; } catch (e) { /* sin nombre del sistema */ }
  const aparato = { tipo: 'pc', nombre: S.nombreAparato(so) };
  if (puerta.id) aparato.id = puerta.id;
  const marca = await huella(sesion);
  // Un fallo pasajero (sin red, demasiados intentos, el servidor o Twitch caídos) no tira el permiso que hubiera: puede
  // seguir valiendo. Solo un «no» del servidor a esta sesión (401 o 403) lo olvida.
  const pasajero = async (detalle, limite) => {
    await cambiarPuerta(base, { fallo: Date.now(), limite: limite ? Date.now() : undefined });
    return puerta.permiso ? null : ponerAcceso('error', login, detalle);
  };
  let r;
  try {
    r = await fetch(base + '/entrar', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ twitch: sesion, aparato }),
      cache: 'no-store',
      credentials: 'omit',
      signal: plazo(ESPERA_RESPUESTA_MS),
    });
  } catch (e) {
    return pasajero(e && e.name === 'TimeoutError' ? 'El servidor no respondió' : 'No se pudo conectar con el servidor');
  }
  if (r.status === 200) {
    let d;
    try { d = await r.json(); } catch (e) { return pasajero('El servidor no respondió bien'); }
    await cambiarPuerta(base, { permiso: d.permiso, dado: Date.now(), id: d.id, huella: marca, fallo: undefined, limite: undefined });
    return ponerAcceso('dentro', d.cuenta || login);
  }
  if (r.status === 401 || r.status === 403) {
    await cambiarPuerta(base, { permiso: undefined, dado: undefined, huella: marca, fallo: Date.now() });
    return ponerAcceso(r.status === 403 ? 'sin_acceso' : 'sin_sesion', login);
  }
  if (r.status === 404) return pasajero('Tu servidor aún no deja entrar con Twitch');
  if (r.status === 429) return pasajero('Demasiados intentos: espera unos minutos', true);
  return pasajero('El servidor respondió ' + r.status);
}

// Pide una ruta de las grabaciones (bajo /audio/) con el permiso; si ya no vale, entra otra vez (una sola) y repite.
// Si el permiso rechazado era de hace menos de un minuto, no entra: cuenta como fallo (entrar).
async function pedir(ruta, bytes) {
  if (!S.rutaValida(ruta)) return { ok: false, error: 'ruta no válida' };
  const { base, puerta } = await estadoGuardado();
  if (!base) return { ok: false, acceso: 'sin_servidor', error: S.textoAcceso({ estado: 'sin_servidor' }) };
  let permiso = puerta.permiso || await entrar();
  for (let intento = 0; permiso; intento++) {
    let r;
    try {
      r = await fetch(base + '/audio/' + ruta, {
        headers: { Authorization: 'Bearer ' + permiso },
        // Las listas cambian; los trozos no (el servidor los deja guardar un año): al saltar en el vídeo no se bajan otra vez.
        cache: ruta.endsWith('.json') ? 'no-store' : 'default',
        credentials: 'omit',
        signal: plazo(bytes ? ESPERA_TRAS_TROZO_MS : ESPERA_RESPUESTA_MS),
      });
    } catch (e) {
      return { ok: false, error: e && e.name === 'TimeoutError' ? 'la descarga no respondió' : 'sin conexión con el servidor' };
    }
    if (r.status === 401 && intento === 0) {
      permiso = await entrar(permiso);
      continue;
    }
    if (!r.ok) return { ok: false, error: 'el servidor respondió ' + r.status, codigo: r.status };
    try {
      return bytes ? { ok: true, b64: S.aBase64(await r.arrayBuffer()) } : { ok: true, json: await r.json() };
    } catch (e) {
      return { ok: false, error: 'la descarga se cortó' };
    }
  }
  const { acceso } = await leer({ acceso: null });
  return { ok: false, acceso: acceso && acceso.estado, error: S.textoAcceso(acceso) || 'no se pudo entrar en el servidor' };
}

// La ventana pidió permiso a Chrome para una dirección de pruebas: con él, se guarda y se entra (aunque la ventana se
// haya cerrado al preguntar). Sin dirección pendiente, entra en la que se use.
async function alDarPermiso() {
  const { servidorPendiente } = await leer({ servidorPendiente: '' });
  const base = S.origen(servidorPendiente);
  if (base && (await conPermisoDeChrome(base))) {
    await guardar({ servidorAMano: base });
    await new Promise(r => chrome.storage.local.remove('servidorPendiente', r));
  }
  const { base: actual } = await estadoGuardado();
  if (actual && (await conPermisoDeChrome(actual))) await entrar(undefined, true);
  return (await leer({ acceso: null })).acceso;
}

const desdeLaExtension = quien => String(quien.url || '').startsWith('chrome-extension://' + chrome.runtime.id + '/');

chrome.runtime.onMessage.addListener((msj, quien, responder) => {
  if (!msj || quien.id !== chrome.runtime.id) return false;
  if (msj.tipo === 'pedir') {
    pedir(msj.ruta, !!msj.bytes).then(responder, e => responder({ ok: false, error: String(e && e.message || e) }));
    return true;
  }
  // Solo una página de la propia extensión (la ventana), no una de Twitch, puede pedir que se vuelva a entrar.
  if (msj.tipo === 'entrar' && desdeLaExtension(quien)) {
    alDarPermiso().then(responder);
    return true;
  }
  return false;
});

// ------------------------------------------------------------ el punto del icono

async function pintarPunto() {
  const { acceso } = await leer({ acceso: null });
  const dentro = acceso && acceso.estado === 'dentro';
  chrome.action.setBadgeBackgroundColor({ color: '#A66BFF' });
  chrome.action.setBadgeText({ text: dentro ? '' : ' ' });
  chrome.action.setTitle({ title: dentro ? 'Reswitch' : 'Reswitch: ' + (S.textoAcceso(acceso) || 'falta entrar con Twitch') });
}

// Al instalarse o arrancar Chrome, si aún no se ha entrado, entra. La dirección que se guardaba hasta la 0.3.5 (con la
// clave detrás) ya no se usa: va dentro de la extensión.
async function alArrancar() {
  await new Promise(r => chrome.storage.local.remove('servidor', r));
  const { base, puerta } = await estadoGuardado();
  if (base && !puerta.permiso) await entrar(undefined, true);
  pintarPunto();
}

chrome.runtime.onInstalled.addListener(alArrancar);
chrome.runtime.onStartup.addListener(alArrancar);
chrome.storage.onChanged.addListener((cambios, zona) => { if (zona === 'local' && 'acceso' in cambios) pintarPunto(); });
if (chrome.permissions && chrome.permissions.onAdded) chrome.permissions.onAdded.addListener(() => { alDarPermiso(); });

// Al entrar en Twitch (o cambiar de cuenta) en este Chrome, se vuelve a entrar con esa sesión; si es la misma con la
// que ya se entró (Twitch reescribe la cookie para alargarla), no. Al cerrar la sesión se olvida el permiso, como en la
// app: Chrome avisa con `removed` también al reescribir la cookie (cause «overwrite»), así que eso no cuenta, ni si
// después sigue estando.
chrome.cookies.onChanged.addListener(({ removed, cause, cookie: c }) => {
  if (!c || c.name !== 'auth-token' || !/(^|\.)twitch\.tv$/.test(c.domain)) return;
  (async () => {
    const { base, puerta } = await estadoGuardado();
    if (!base) return;
    if (removed) {
      if (cause === 'overwrite' || await cookie('auth-token')) return;
      await cambiarPuerta(base, { permiso: undefined, dado: undefined, huella: undefined });
      await ponerAcceso('sin_sesion');
      return;
    }
    if (!c.value) return;
    if (puerta.huella === (await huella(c.value))) return;
    if (entrando) otraVez = true;
    entrar(undefined, true);
  })();
});
