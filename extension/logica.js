// La lógica de lo que Reswitch pinta en Twitch, sin tocar la página: la usan reproductor.js y listas.js y la prueban
// tools/pruebas/extension-logica.test.js.
var ReswitchLogica = (() => {
  'use strict';

  // Cruza los tramos que Twitch silenció ([inicio, duración] en segundos, como los da su muteInfo) con lo grabado
  // ([inicio, fin]): lo silenciado que la grabación cubre ([rec]) y lo que no ([sin]).
  function cruzar(silenciados, grabado) {
    const rec = [];
    const sin = [];
    for (const [ini, dur] of silenciados) {
      const fin = ini + dur;
      let cur = ini;
      for (const [g0, g1] of grabado) {
        const a = Math.max(cur, g0);
        const b = Math.min(fin, g1);
        if (b > a) {
          if (a > cur) sin.push([cur, a]);
          rec.push([a, b]);
          cur = b;
        }
      }
      if (cur < fin) sin.push([cur, fin]);
    }
    return { rec, sin };
  }

  function leyenda({ rec, sin }) {
    const n = rec.length;
    const min = Math.round(sin.reduce((s, [a, b]) => s + b - a, 0) / 60);
    return {
      recuperados: n ? n + (n === 1 ? ' tramo silenciado' : ' tramos silenciados') + ' por Twitch, con tu grabación' : null,
      sinRecuperar: sin.length
        ? Math.max(1, min) + (Math.max(1, min) === 1 ? ' minuto silenciado' : ' minutos silenciados') + ' que tu servidor no grabó'
        : null,
    };
  }

  // Lo que dice el panel del botón según el estado que publica content.js (su resumen) y los ajustes.
  function panel(e, cfg) {
    const r = (tono, titular, detalle, extra) =>
      Object.assign({ tono, titular, detalle: detalle || '', suena: false, propio: false, conTramos: false }, extra);
    if (!cfg.activo) return r('neutro', 'Suena el audio de Twitch', 'En todos los VOD, hasta que vuelvas a encender tu grabación aquí abajo.');
    if (!cfg.servidor || e.estado === 'sin_servidor') {
      return r('mal', 'Falta conectar el servidor', 'Ponlo en el icono de Reswitch de la barra de Chrome.');
    }
    switch (e.estado) {
      case 'buscando': return r('neutro', 'Buscando la grabación…');
      case 'sin_grabacion': return r('neutro', 'Sin grabación de este VOD', 'Tu servidor no grabó ese directo. Suena el audio de Twitch.');
      case 'sin_desfase':
        return r('neutro', 'Preparando la grabación…', 'Aún se está calculando su posición en el VOD. Se reintenta solo.');
      case 'error': return r('mal', 'No se puede usar el servidor', e.detalle);
      case 'lista': break;
      default: return r('neutro', 'Esta página no es un VOD', 'Abre un vídeo de twitch.tv/videos/….');
    }
    let p;
    if (e.modo === 'propio') {
      p = e.pausado
        ? r('bien', 'Tu grabación, en pausa', 'Sonará al seguir el vídeo.', { propio: true })
        : r('bien', 'Suena tu grabación', 'En lugar del audio de Twitch.', { propio: true, suena: true });
    } else if (e.faltaClic) {
      p = r('neutro', 'Falta un clic en la página',
        'Pulsa reproducir o haz clic en el vídeo. Chrome no deja sonar audio nuevo hasta que tocas la página.');
    } else if (e.reintentando) {
      p = r('mal', 'Reintentando la descarga…', 'No se pudo cargar este trozo' + (e.ultimoError ? ' (' + e.ultimoError + ')' : '') +
        '. Se reintenta solo; mientras tanto suena el de Twitch.');
    } else if (e.cubierto) {
      p = r('neutro', 'Cargando audio…', 'Mientras tanto suena el de Twitch.');
    } else {
      p = r('neutro', 'Tramo sin grabación', 'En este punto suena el audio de Twitch.');
    }
    p.conTramos = true;
    if (e.enDirecto) p.detalle += ' El directo se sigue grabando.';
    if (!e.exacta) p.detalle += ' Sincronía aproximada por ahora.';
    return p;
  }

  function idDeEnlace(href) {
    const m = String(href || '').match(/\/videos\/(\d+)/);
    return m ? m[1] : null;
  }

  return { cruzar, leyenda, panel, idDeEnlace };
})();
