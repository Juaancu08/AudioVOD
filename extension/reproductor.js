// En la página de un VOD de Twitch: el botón de Reswitch en los controles del reproductor (junto al engranaje), su
// panel (qué suena, el interruptor, el ajuste fino y los avisos) y, en la barra del vídeo, los tramos que Twitch
// silenció: morado si tu grabación los recupera, rojo si no. El sonido lo lleva content.js; aquí solo se enseña y se
// cambian los ajustes (chrome.storage, que content.js escucha). Si Twitch cambia su página y no se encuentra dónde
// ponerse, no pasa nada: el audio sigue igual y queda el aviso sobre el vídeo.
(() => {
  'use strict';
  if (window.__reswitchReproductor) return;
  window.__reswitchReproductor = true;

  const L = ReswitchLogica;
  const ICONO = chrome.runtime.getURL('iconos/icono.svg');
  // El identificador de la web de Twitch: con él se pregunta, sin sesión, qué tramos silenció en un VOD.
  const CLIENTE_WEB = 'kimne78kx3ncx6brgo4mv6wki5h1ko';
  const silenciadosDe = new Map();   // vod -> [[inicio, duración]] (o una promesa mientras se piden)
  const fallosDe = new Map();        // vod -> hora del último fallo: no se vuelve a pedir hasta pasado un minuto

  let boton = null;
  let panel = null;
  let marcas = null;
  let firmaMarcas = '';

  const api = () => window.__reswitch;
  const cfg = () => (api() ? api().cfg() : {});

  async function pedirSilenciados(vod) {
    const r = await fetch('https://gql.twitch.tv/gql', {
      method: 'POST',
      headers: { 'Client-ID': CLIENTE_WEB, 'Content-Type': 'application/json' },
      body: JSON.stringify({
        query: 'query($id:ID!){video(id:$id){muteInfo{mutedSegmentConnection{nodes{duration offset}}}}}',
        variables: { id: vod },
      }),
    });
    const j = await r.json();
    const nodos = (((j.data || {}).video || {}).muteInfo || {}).mutedSegmentConnection;
    return ((nodos && nodos.nodes) || []).map(n => [n.offset, n.duration]);
  }

  function silenciados(vod) {
    const v = silenciadosDe.get(vod);
    if (Array.isArray(v)) return v;
    if (!v && Date.now() - (fallosDe.get(vod) || 0) > 60000) {
      silenciadosDe.set(vod, pedirSilenciados(vod)
        .then(l => silenciadosDe.set(vod, l))
        .catch(() => { silenciadosDe.delete(vod); fallosDe.set(vod, Date.now()); }));
    }
    return null;
  }

  // ------------------------------------------------------------ el botón

  function crearBoton() {
    const b = document.createElement('button');
    b.type = 'button';
    b.className = 'rsw-boton';
    b.setAttribute('aria-haspopup', 'dialog');
    b.setAttribute('aria-expanded', 'false');
    const img = document.createElement('img');
    img.src = ICONO;
    img.alt = '';
    b.append(img);
    b.addEventListener('click', ev => {
      ev.stopPropagation();
      if (panel) cerrarPanel(); else abrirPanel();
    });
    return b;
  }

  function ponerBoton() {
    const ajustes = document.querySelector('[data-a-target="player-settings-button"]');
    if (!ajustes) return false;
    // El engranaje va dentro de su propio envoltorio; el botón va antes de ese envoltorio.
    let hueco = ajustes;
    while (hueco.parentElement && !hueco.parentElement.matches('.player-controls__right-control-group, [class*="right-control-group"]')) {
      hueco = hueco.parentElement;
      if (hueco === document.body) return false;
    }
    if (!boton) boton = crearBoton();
    if (boton.parentElement !== hueco.parentElement || boton.nextSibling !== hueco) hueco.parentElement.insertBefore(boton, hueco);
    return true;
  }

  // ------------------------------------------------------------ el panel

  function interruptor(etiqueta, clave) {
    const b = document.createElement('button');
    b.type = 'button';
    b.className = 'rsw-interruptor';
    b.setAttribute('role', 'switch');
    b.setAttribute('aria-label', etiqueta);
    b.innerHTML = '<span class="rsw-sw"><span class="rsw-bola"><svg width="16" height="16" viewBox="0 0 24 24" ' +
      'fill="none" stroke="#D1B3FF" stroke-width="3" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">' +
      '<path d="M5 12l5 5 9-10"/></svg></span></span>';
    b.addEventListener('click', () => chrome.storage.local.set({ [clave]: !cfg()[clave] }));
    b.dataset.clave = clave;
    return b;
  }

  function fila(titulo, subtitulo, control) {
    const f = document.createElement('div');
    f.className = 'rsw-fila';
    const t = document.createElement('span');
    t.className = 'rsw-txt';
    const t1 = document.createElement('span');
    t1.className = 'rsw-t1';
    t1.textContent = titulo;
    const t2 = document.createElement('span');
    t2.className = 'rsw-t2';
    t2.textContent = subtitulo;
    t.append(t1, t2);
    f.append(t, control);
    return f;
  }

  function paso() {
    const p = document.createElement('div');
    p.className = 'rsw-paso';
    const cambiar = v => chrome.storage.local.set({ ajusteMs: Math.max(-2000, Math.min(2000, v)) });
    const boton = (clase, texto, etiqueta, fn) => {
      const b = document.createElement('button');
      b.type = 'button';
      b.className = clase;
      b.textContent = texto;
      if (etiqueta) b.setAttribute('aria-label', etiqueta);
      b.addEventListener('click', fn);
      return b;
    };
    p.append(
      boton('menos', '−', 'Retrasar el audio 10 milisegundos', () => cambiar((Number(cfg().ajusteMs) || 0) - 10)),
      boton('valor', '', null, () => cambiar(0)),
      boton('mas', '+', 'Adelantar el audio 10 milisegundos', () => cambiar((Number(cfg().ajusteMs) || 0) + 10)),
    );
    p.querySelector('.valor').title = 'Volver a 0';
    return p;
  }

  function abrirPanel() {
    const sitio = document.querySelector('[data-a-target="video-player"]') || (boton && boton.closest('.video-player'));
    if (!sitio) return;
    panel = document.createElement('div');
    panel.className = 'rsw-panel';
    panel.setAttribute('role', 'dialog');
    panel.setAttribute('aria-label', 'Reswitch');
    panel.addEventListener('click', ev => ev.stopPropagation());
    panel.innerHTML = '<div class="rsw-cab"><img alt=""><span>Reswitch</span></div>' +
      '<div class="rsw-estado" role="status"><div class="rsw-disco" aria-hidden="true"><b></b><b></b><b></b><b></b></div>' +
      '<div style="flex:1;min-width:0"><p class="rsw-titular"></p><p class="rsw-detalle"></p></div></div>' +
      '<div class="rsw-leyenda"></div><div class="rsw-grupo"></div>';
    panel.querySelector('.rsw-cab img').src = ICONO;
    panel.querySelector('.rsw-grupo').append(
      fila('Audio de tu grabación', 'En todos los VOD con grabación', interruptor('Audio de tu grabación', 'activo')),
      fila('Ajuste fino', 'Adelanta (+) o retrasa (−)', paso()),
      fila('Avisos sobre el vídeo', 'Al cambiar lo que suena', interruptor('Avisos sobre el vídeo', 'indicador')),
    );
    if (getComputedStyle(sitio).position === 'static') sitio.style.position = 'relative';
    sitio.append(panel);
    boton.setAttribute('aria-expanded', 'true');
    pintar();
  }

  function cerrarPanel() {
    if (panel) panel.remove();
    panel = null;
    if (boton) boton.setAttribute('aria-expanded', 'false');
  }

  document.addEventListener('click', () => { if (panel) cerrarPanel(); });
  document.addEventListener('keydown', ev => { if (ev.key === 'Escape' && panel) cerrarPanel(); });

  // ------------------------------------------------------------ las marcas de la barra

  function ponerMarcas(e, c) {
    const barra = document.querySelector('[data-a-target="player-seekbar"]');
    const total = e.duracion || 0;
    if (!barra || !(total > 0) || !c) {
      if (marcas) { marcas.remove(); marcas = null; firmaMarcas = ''; }
      return;
    }
    const firma = total + '|' + JSON.stringify(c);
    if (!marcas || !marcas.isConnected || marcas.parentElement !== barra) {
      if (marcas) marcas.remove();
      marcas = document.createElement('div');
      marcas.className = 'rsw-marcas';
      marcas.setAttribute('aria-hidden', 'true');
      if (getComputedStyle(barra).position === 'static') barra.style.position = 'relative';
      barra.append(marcas);
      firmaMarcas = '';
    }
    if (firma === firmaMarcas) return;
    firmaMarcas = firma;
    marcas.textContent = '';
    for (const [clase, tramos] of [['rec', c.rec], ['sin', c.sin]]) {
      for (const [a, b] of tramos) {
        const i = document.createElement('i');
        i.className = clase;
        i.style.left = (100 * a / total) + '%';
        i.style.width = Math.max(0.3, 100 * (b - a) / total) + '%';
        marcas.append(i);
      }
    }
  }

  // ------------------------------------------------------------ pintar

  function pintar() {
    const a = api();
    if (!a) return;
    const e = a.estado();
    const enVod = !!e.vodId;
    if (!enVod) {
      cerrarPanel();
      if (boton) boton.remove();
      if (marcas) { marcas.remove(); marcas = null; }
      return;
    }
    if (!ponerBoton()) return;
    const c = cfg();
    const p = L.panel(e, c);
    boton.classList.toggle('twitch', !p.propio);
    const etiqueta = 'Reswitch: ' + (p.propio ? 'suena tu grabación' : 'suena el audio de Twitch');
    boton.setAttribute('aria-label', etiqueta);
    boton.title = etiqueta;
    // Apagado o sin servidor, ni marcas ni leyenda: no hay grabación con la que cruzar.
    const lista = c.activo && e.estado !== 'sin_servidor' ? silenciados(e.vodId) : null;
    const cruce = lista ? L.cruzar(lista, e.tramos || []) : null;
    ponerMarcas(e, cruce);
    if (!panel) return;
    const disco = panel.querySelector('.rsw-disco');
    disco.className = 'rsw-disco ' + p.tono + (p.suena ? ' suena' : '');
    panel.querySelector('.rsw-titular').textContent = p.titular;
    const det = panel.querySelector('.rsw-detalle');
    det.textContent = p.detalle;
    det.hidden = !p.detalle;
    const ley = panel.querySelector('.rsw-leyenda');
    ley.textContent = '';
    if (p.conTramos && cruce) {
      const l = L.leyenda(cruce);
      for (const [color, texto] of [['#D1B3FF', l.recuperados], ['#FF8280', l.sinRecuperar]]) {
        if (!texto) continue;
        const s = document.createElement('span');
        const i = document.createElement('i');
        i.style.background = color;
        s.append(i, document.createTextNode(texto));
        ley.append(s);
      }
    }
    ley.hidden = !ley.childNodes.length;
    for (const b of panel.querySelectorAll('.rsw-interruptor')) b.setAttribute('aria-checked', String(!!c[b.dataset.clave]));
    const v = Number(c.ajusteMs) || 0;
    panel.querySelector('.rsw-paso .valor').textContent = (v > 0 ? '+' : '') + v + ' ms';
  }

  setInterval(pintar, 500);
})();
