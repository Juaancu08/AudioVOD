// Buscar la última versión publicada, sin tocar Chrome: la usa popup.js y la prueba
// tools/pruebas/extension-version.test.js. Lo mismo que la app (Actualizador.buscar, en tv/).
var ReswitchVersion = (() => {
  'use strict';

  // Las versiones se publican en las «releases» del repositorio público.
  const REPOSITORIO = 'Mvrex/Reswitch';
  const API = 'https://api.github.com/repos/' + REPOSITORIO + '/releases/latest';
  const WEB = 'https://github.com/' + REPOSITORIO + '/releases/latest';

  const MOTIVO_CUPO = 'GitHub no deja mirar ahora: prueba en un rato';
  const MOTIVO_CONEXION = 'No se pudo llegar a GitHub: mira la conexión';

  // «1.10.2» > «1.9.9». Lo que no sea número cuenta como 0.
  function masNueva(a, b) {
    const x = String(a).replace(/^v/, '').split('.').map(n => parseInt(n, 10) || 0);
    const y = String(b).replace(/^v/, '').split('.').map(n => parseInt(n, 10) || 0);
    for (let i = 0; i < Math.max(x.length, y.length); i++) {
      if ((x[i] || 0) !== (y[i] || 0)) return (x[i] || 0) > (y[i] || 0);
    }
    return false;
  }

  // «…/releases/tag/v0.4.1» → «0.4.1»; cualquier otra dirección (sin versiones, la lista de releases), null.
  function numeroDeEnlace(enlace) {
    const m = /\/releases\/tag\/v(\d+(?:\.\d+)*)\/?$/.exec(String(enlace || ''));
    return m ? m[1] : null;
  }

  // Mira la última versión con `pedir` (fetch). Primero la consulta de GitHub; si falla (su cupo sin sesión, 60 por
  // hora, es de toda la conexión de casa y se gasta), la página `releases/latest`, que no tiene ese cupo y lleva a
  // `/releases/tag/vX.Y.Z` (fetch la sigue: su `url` final). Devuelve { numero, url } (numero null si no hay ninguna
  // publicada) o { motivo }.
  async function buscar(pedir, api = API, web = WEB) {
    let conRespuesta = false;
    try {
      const r = await pedir(api, { cache: 'no-store' });
      conRespuesta = true;
      if (r.ok) {
        const j = await r.json();
        const numero = String(j.tag_name || '').replace(/^v/, '') || null;
        return { numero, url: j.html_url || WEB };
      }
    } catch (e) { /* sin respuesta: se prueba la página */ }
    try {
      const r = await pedir(web, { method: 'HEAD', cache: 'no-store' });
      if (!r.ok) return { motivo: MOTIVO_CUPO };
      return { numero: numeroDeEnlace(r.url), url: r.url };
    } catch (e) {
      return { motivo: conRespuesta ? MOTIVO_CUPO : MOTIVO_CONEXION };
    }
  }

  // La versión que la tarea de Windows ya bajó, si es más nueva que la que se usa: la que espera al lado a que se
  // cierre Chrome (pendiente.json) o, si la puso el actualizador viejo directamente en la carpeta (antes de que la tarea
  // pasara a la copia fija), la del manifiesto de la carpeta. Esa segunda sobra cuando todos los PC tengan la copia fija.
  function versionLista(pendiente, enCarpeta, enUso) {
    const nuevas = [pendiente, enCarpeta].filter(v => v && masNueva(v, enUso));
    if (!nuevas.length) return null;
    return nuevas.reduce((a, b) => (masNueva(b, a) ? b : a));
  }

  return { REPOSITORIO, MOTIVO_CUPO, MOTIVO_CONEXION, masNueva, numeroDeEnlace, buscar, versionLista };
})();
