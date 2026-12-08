// En las listas de vídeos de Twitch (un canal, Siguiendo, la página de vídeos…): el icono redondo de Reswitch sobre la
// miniatura de cada VOD que tiene grabación en tu servidor, la misma marca de «Audio completo» que en la tele y el
// móvil. Las grabaciones se leen del índice del servidor (indice.json), como mucho cada 5 minutos.
(() => {
  'use strict';
  if (window.__reswitchListas) return;
  window.__reswitchListas = true;

  const L = ReswitchLogica;
  const ICONO = chrome.runtime.getURL('iconos/icono.svg');
  let conGrabacion = new Set();
  let servidorLeido = '';
  let leidoEn = 0;

  async function leerIndice(servidor) {
    try {
      const r = await fetch(servidor.replace(/\/+$/, '') + '/indice.json', { cache: 'no-store' });
      if (!r.ok) return;
      const g = (await r.json()).grabaciones || [];
      conGrabacion = new Set(g.map(x => String(x.vod_id || '')).filter(x => /^\d+$/.test(x)));
    } catch (e) { /* sin conexión: se quedan las marcas que había */ }
  }

  function marcar() {
    const a = window.__reswitch;
    const cfg = a ? a.cfg() : {};
    const servidor = cfg.activo ? cfg.servidor || '' : '';
    if (servidor !== servidorLeido || (servidor && Date.now() - leidoEn > 5 * 60 * 1000)) {
      servidorLeido = servidor;
      leidoEn = Date.now();
      if (servidor) leerIndice(servidor); else conGrabacion = new Set();
    }
    for (const enlace of document.querySelectorAll('a[data-a-target="preview-card-image-link"]')) {
      const id = L.idDeEnlace(enlace.getAttribute('href'));
      const hay = !!id && conGrabacion.has(id);
      const marca = enlace.querySelector(':scope .rsw-marca');
      if (hay && !marca) {
        const img = document.createElement('img');
        img.className = 'rsw-marca';
        img.src = ICONO;
        img.alt = 'Audio completo';
        if (getComputedStyle(enlace).position === 'static') enlace.style.position = 'relative';
        enlace.append(img);
      } else if (!hay && marca) {
        marca.remove();
      }
    }
  }

  setInterval(marcar, 1500);
})();
