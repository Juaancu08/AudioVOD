// Lo que tiene lógica al hablar con el servidor, sin tocar Chrome: la usan fondo.js (la parte interna, que entra y pide
// las grabaciones), popup.js y content.js, y la prueba tools/pruebas/extension-entrar.test.js.
var ReswitchServidor = (() => {
  'use strict';

  // La dirección guardada, como origen (https://dominio[:puerto]): la clave vieja que llevaba detrás ya no se usa.
  function origen(direccion) {
    try {
      const u = new URL(String(direccion || '').trim());
      return /^https?:$/.test(u.protocol) && u.host ? u.origin : '';
    } catch (e) {
      return '';
    }
  }

  // La dirección que se usa: la que trae la extensión (`dentro`, direccion.js) salvo la puesta a mano en el modo
  // escondido de pruebas (`aMano`, chrome.storage.local `servidorAMano`). Solo el origen.
  function direccionEnUso(aMano, dentro) {
    return origen(aMano) || origen(dentro);
  }

  // Solo rutas de grabaciones (indice.json, estado.json, <canal>/<carpeta>/info.json y sus trozos): nada de subir de
  // carpeta, otra dirección ni parámetros.
  function rutaValida(ruta) {
    return typeof ruta === 'string' && /^[A-Za-z0-9_\-.]+(\/[A-Za-z0-9_\-.]+)*$/.test(ruta) &&
      !ruta.split('/').some(p => p === '.' || p === '..');
  }

  function aBase64(buffer) {
    const b = new Uint8Array(buffer);
    let s = '';
    for (let i = 0; i < b.length; i += 0x8000) s += String.fromCharCode.apply(null, b.subarray(i, i + 0x8000));
    return btoa(s);
  }

  function deBase64(texto) {
    const s = atob(texto);
    const b = new Uint8Array(s.length);
    for (let i = 0; i < s.length; i++) b[i] = s.charCodeAt(i);
    return b;
  }

  const SISTEMAS = { win: 'Windows', mac: 'Mac', linux: 'Linux', cros: 'ChromeOS', android: 'Android' };
  function nombreAparato(os) {
    return 'Chrome · ' + (SISTEMAS[os] || 'PC');
  }

  const grabaciones = n => n + (n === 1 ? ' grabación' : ' grabaciones');

  // Lo que dice la fila del servidor (`estado.json` y cuántas grabaciones hay), como en la propuesta de Design. Sin
  // estado.json (un grabador de antes), basta con que responda el índice.
  function estadoServidor(estado, n, ahora) {
    if (!estado) return { bien: true, titulo: 'Funcionando', detalle: grabaciones(n) };
    const quieto = ahora - (estado.latido || 0);
    if (quieto > 300) {
      return { bien: false, titulo: 'El grabador está parado', detalle: 'Desde hace ' + Math.round(quieto / 60) +
        ' minutos: no se graba nada nuevo. Lo grabado sigue sonando.' };
    }
    const vivos = Object.entries(estado.canales || {}).filter(([, c]) => c && c.grabando).map(([k]) => k);
    return {
      bien: true,
      titulo: 'Funcionando',
      detalle: (vivos.length ? 'Grabando ' + vivos.join(', ') + ' ahora' : 'Esperando a que empiece un directo') +
        ' · ' + grabaciones(n),
    };
  }

  // Lo que se cuenta de cada estado de la entrada (el de chrome.storage.local `acceso`), en la ventana y en el panel.
  function textoAcceso(acceso) {
    switch (acceso && acceso.estado) {
      case 'sin_acceso': return 'Esta cuenta de Twitch no tiene acceso a tu servidor';
      case 'sin_sesion': return 'No hay ninguna cuenta de Twitch abierta en este Chrome';
      case 'sin_servidor': return 'Esta copia de Reswitch no trae la dirección del servidor';
      case 'sin_permiso': return 'Falta dar permiso a Chrome para hablar con tu servidor: pulsa «Entrar con Twitch» en la ventana de Reswitch';
      case 'error': return (acceso.detalle || 'No se pudo entrar en el servidor');
      default: return '';
    }
  }

  return { origen, direccionEnUso, rutaValida, aBase64, deBase64, nombreAparato, estadoServidor, textoAcceso };
})();
