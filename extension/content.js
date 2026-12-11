// Audio recuperado para VODs de Twitch.
// En la página de un VOD, busca en tu servidor la grabación del directo y la
// reproduce encima del vídeo, colocando cada trozo en su segundo exacto.
(() => {
  'use strict';
  if (window.__audioVodCargado) return;
  window.__audioVodCargado = true;

  const PRE = '[Audio VOD]';
  const TIPO = 'audio/aac';
  const TROZOS_POR_DELANTE = 3;     // cuánto se precarga (cada trozo son unos 30 s)
  // Chrome guarda como mucho unos 7 minutos de este audio y, al pasarse, recorta por su cuenta.
  // Se mantiene bastante menos para que nunca llegue a recortar nada.
  const MAX_TROZOS_EN_MEMORIA = 8;
  const BYTES_EN_MEMORIA = 6 * 1024 * 1024;
  // La descarga la corta fondo.js (20 s, y 15 s por entrada; en el peor caso entra, baja, vuelve a entrar y baja: 70 s).
  // Este plazo, mayor que todo eso, es solo por si su respuesta no vuelve nunca.
  const ESPERA_DESCARGA_MS = 75000;

  let cfg = { activo: true, ajusteMs: 0, indicador: true };
  let sesion = null;
  const rutas = new WeakMap();      // vídeo -> { ctx, ganancia } para poder silenciarlo sin tocar su volumen

  // ------------------------------------------------------------ utilidades

  const idVod = () => (location.pathname.match(/^\/videos\/(\d+)/) || [])[1] || null;

  // Las grabaciones las pide la parte interna de la extensión (fondo.js), que entra en el servidor con Twitch: esta
  // página no ve ni la dirección ni el permiso, y Twitch no ve las peticiones (S9). Si no se puede entrar, el error lleva
  // `acceso` (sin_servidor, sin_sesion, sin_acceso…).
  function pedirAlServidor(ruta, bytes) {
    return new Promise((res, rej) => {
      chrome.runtime.sendMessage({ tipo: 'pedir', ruta, bytes }, r => {
        const fallo = chrome.runtime.lastError;
        if (fallo || !r) return rej(new Error(fallo ? fallo.message : 'la extensión no respondió'));
        if (!r.ok) return rej(Object.assign(new Error(r.error || 'no se pudo pedir al servidor'), { acceso: r.acceso }));
        res(bytes ? ReswitchServidor.deBase64(r.b64).buffer : r.json);
      });
    });
  }

  const pedirJSON = ruta => pedirAlServidor(ruta, false);

  function enBuffer(el, t) {
    const b = el.buffered;
    for (let i = 0; i < b.length; i++) {
      if (t >= b.start(i) - 0.01 && t < b.end(i) - 0.1) return true;
    }
    return false;
  }

  function hayAnuncio() {
    return !!document.querySelector('[data-a-target="video-ad-label"], [data-a-target="video-ad-countdown"]');
  }

  function buscarVideo() {
    return document.querySelector('[data-a-target="video-player"] video') || document.querySelector('video');
  }

  // El contexto de sonido por el que pasa el vídeo. Lleva siempre una señal constante mínima (una millonésima,
  // inaudible): si su salida quedara en silencio absoluto (el vídeo a volumen 0), Chrome la pasaría a un reloj de
  // ahorro que, con la ventana minimizada, va al 65 % y frena el vídeo; el audio propio se recolocaría cada 2 s.
  let ctx = null;
  function contexto() {
    if (!ctx) {
      ctx = new AudioContext();
      const senal = ctx.createConstantSource();
      senal.offset.value = 1e-6;
      senal.connect(ctx.destination);
      senal.start();
    }
    return ctx;
  }

  // Silencia (o no) el sonido propio del vídeo sin cambiar el volumen que ve Twitch.
  // Devuelve false mientras no sea posible (así nunca se deja el vídeo mudo por error).
  function silenciarVideo(video, silenciar) {
    let r = rutas.get(video);
    if (!r) {
      if (!silenciar) return false;
      try {
        const c = contexto();
        if (c.state !== 'running') {
          // El navegador aún no deja sonar audio nuevo (falta un clic en la página): no se toca el vídeo.
          c.resume().catch(() => {});
          return false;
        }
        const origen = c.createMediaElementSource(video);
        const ganancia = c.createGain();
        origen.connect(ganancia).connect(c.destination);
        r = { ctx: c, ganancia };
      } catch (e) {
        console.warn(PRE, 'No se pudo enrutar el sonido del vídeo:', e);
        r = { ctx: null, ganancia: null };
      }
      rutas.set(video, r);
    }
    if (!r.ganancia) return false;
    r.ganancia.gain.value = silenciar ? 0 : 1;
    if (r.ctx.state === 'suspended') r.ctx.resume().catch(() => {});
    return true;
  }

  // Si el navegador dejó el sonido en pausa a la espera de un gesto, lo reanuda al primer clic o tecla.
  for (const ev of ['pointerdown', 'keydown']) {
    window.addEventListener(ev, () => {
      if (ctx && ctx.state === 'suspended') ctx.resume().catch(() => {});
    }, { capture: true, passive: true });
  }

  // El aviso sobre el vídeo y lo demás que se pinta en Twitch llevan sus estilos en reswitch.css.
  const ICONO = chrome.runtime.getURL('iconos/icono.svg');

  // ------------------------------------------------------------ una sesión por VOD

  class Sesion {
    constructor(vodId) {
      this.vodId = vodId;
      this.viva = true;
      this.estado = 'buscando';     // buscando | sin_servidor | sin_grabacion | sin_desfase | lista | error
      this.detalle = '';
      this.modo = 'original';       // original | propio
      this.trozos = [];
      this.ancla = null;
      this.exacta = false;
      this.enDirecto = false;
      this.tramos = [];
      this.video = null;
      this.audio = null;
      this.sb = null;
      this.cola = Promise.resolve();
      this.corrigiendo = false;
      this.temporizadores = [];
      this.alTick = () => this.tick();
      this.iniciar();
    }

    cada(ms, fn) {
      this.temporizadores.push(setInterval(() => { if (this.viva) fn(); }, ms));
    }

    async iniciar() {
      await this.buscarGrabacion();
      if (this.estado === 'sin_servidor') return;
      this.cada(60000, () => { if (this.estado === 'sin_grabacion' || this.estado === 'error') this.buscarGrabacion(); });
      this.cada(30000, () => { if (this.base && (this.enDirecto || !this.exacta)) this.cargarInfo().catch(() => {}); });
      this.cada(200, this.alTick);
    }

    async buscarGrabacion() {
      try {
        const idx = await pedirJSON('indice.json');
        if (!this.viva) return;
        const g = (idx.grabaciones || []).find(x => String(x.vod_id) === this.vodId);
        if (!g) { this.estado = 'sin_grabacion'; return; }
        this.canal = g.canal;
        this.base = g.canal + '/' + g.carpeta + '/';
        await this.cargarInfo();
      } catch (e) {
        this.estado = e.acceso === 'sin_servidor' ? 'sin_servidor' : 'error';
        this.detalle = String(e.message || e);
        console.warn(PRE, 'No se pudo consultar el servidor:', this.detalle);
      }
    }

    async cargarInfo() {
      const info = await pedirJSON(this.base + 'info.json');
      if (!this.viva) return;
      this.enDirecto = !!info.en_directo;
      if (info.ancla == null || !info.dt) { this.estado = 'sin_desfase'; return; }
      const cambioAncla = this.ancla !== null && Math.abs(this.ancla - info.ancla) > 1e-6;
      this.ancla = info.ancla;
      this.exacta = !!info.ancla_exacta;
      const previos = new Map(this.trozos.map(t => [t.f, t]));
      this.trozos = ReswitchLogica.colocarTrozos(info.trozos, info.ancla, info.dt).map(({ f, ini, fin }) => {
        const t = previos.get(f) || { f, cargado: false, pidiendo: false, fallos: 0, noAntes: 0, cargadoEn: 0, bytes: 0 };
        t.ini = ini;
        t.fin = fin;
        return t;
      });
      this.tramos = [];             // tramos continuos con grabación, para dibujar la línea de tiempo
      for (const t of this.trozos) {
        const u = this.tramos[this.tramos.length - 1];
        if (u && t.ini - u[1] < 0.25) u[1] = t.fin;
        else this.tramos.push([t.ini, t.fin]);
      }
      if (cambioAncla) await this.vaciar();
      if (!this.audio) this.crearAudio();
      if (this.audio) this.estado = 'lista';   // sin él, se queda el error de crearAudio()
    }

    crearAudio() {
      if (!window.MediaSource || !MediaSource.isTypeSupported(TIPO)) {
        this.estado = 'error';
        this.detalle = 'Este navegador no puede reproducir el formato de la grabación.';
        return;
      }
      this.audio = new Audio();
      this.audio.preload = 'auto';
      // El tono, en sincronizar().
      this.audio.preservesPitch = false;
      this.ms = new MediaSource();
      this.url = URL.createObjectURL(this.ms);
      this.audio.src = this.url;
      this.ms.addEventListener('sourceopen', () => {
        if (this.sb || !this.viva) return;
        this.sb = this.ms.addSourceBuffer(TIPO);
      }, { once: true });
    }

    // --- buffer

    enCola(fn) {
      const p = this.cola.then(fn);
      this.cola = p.catch(() => {});
      return p;
    }

    libre() {
      const sb = this.sb;
      if (!sb) return Promise.reject(new Error('el reproductor de audio se está reiniciando'));
      return new Promise(res => {
        if (!sb.updating) res();
        else sb.addEventListener('updateend', () => res(), { once: true });
      });
    }

    async anexar(tr, datos) {
      if (!this.viva) return;
      if (!this.sb || this.ms.readyState !== 'open') throw new Error('el reproductor de audio no está disponible');
      const sb = this.sb;
      await this.libre();
      let rechazado = false;
      const alFallar = () => { rechazado = true; };
      sb.addEventListener('error', alFallar);
      try {
        sb.timestampOffset = tr.ini;
        sb.appendBuffer(datos);
        await this.libre();
      } finally {
        sb.removeEventListener('error', alFallar);
      }
      if (rechazado) throw new Error('el navegador rechazó el audio de este trozo');
      tr.cargado = true;
      tr.cargadoEn = Date.now();
      tr.bytes = datos.byteLength;
    }

    async quitar(tr) {
      tr.cargado = false;
      if (!this.sb || this.ms.readyState !== 'open') return;
      await this.libre();
      this.sb.remove(Math.max(0, tr.ini - 0.01), tr.fin + 0.01);
      await this.libre();
    }

    // ¿Sigue este trozo de verdad en la memoria del navegador?
    // Lo ya reproducido del trozo actual (antes de t) no cuenta: eso sí puede faltar sin problema.
    enMemoria(tr, t) {
      const desde = Math.max(tr.ini + 0.3, Math.min(t, tr.fin - 1));
      const b = this.audio.buffered;
      for (let i = 0; i < b.length; i++) {
        if (b.start(i) <= desde && b.end(i) >= tr.fin - 0.3) return true;
      }
      return false;
    }

    // Si el reproductor de audio se estropea, se monta uno nuevo y se vuelve a cargar lo necesario.
    reiniciarAudio() {
      if (Date.now() - (this.ultimoReinicio || 0) < 5000) return;
      this.ultimoReinicio = Date.now();
      const motivo = this.audio && this.audio.error ? this.audio.error.message || 'error ' + this.audio.error.code : 'se cerró';
      this.anotarError('se reinició el reproductor de audio (' + motivo + ')');
      console.warn(PRE, 'Se reinicia el reproductor de audio:', motivo);
      try {
        this.audio.pause();
        this.audio.removeAttribute('src');
        this.audio.load();
        URL.revokeObjectURL(this.url);
      } catch (e) { /* ya estaba roto */ }
      for (const tr of this.trozos) tr.cargado = false;
      this.audio = null;
      this.sb = null;
      this.cola = Promise.resolve();
      this.crearAudio();
    }

    anotarError(texto) {
      this.ultimoError = texto;
      this.ultimoErrorEn = Date.now();
    }

    vaciar() {
      return this.enCola(async () => {
        for (const tr of this.trozos) tr.cargado = false;
        if (!this.sb || this.ms.readyState !== 'open') return;
        await this.libre();
        this.sb.remove(0, Infinity);
        await this.libre();
      });
    }

    indiceDe(t) {
      let a = 0, b = this.trozos.length - 1;
      while (a <= b) {
        const c = (a + b) >> 1;
        const tr = this.trozos[c];
        if (t < tr.ini) b = c - 1;
        else if (t >= tr.fin) a = c + 1;
        else return c;
      }
      return -1;
    }

    async pedir(tr, tActual) {
      tr.pidiendo = true;
      // Una descarga que no responde se deja y se reintenta, en vez de esperar para siempre.
      let reloj = null;
      const plazo = new Promise((_, rej) => {
        reloj = setTimeout(() => rej(Object.assign(new Error('plazo'), { name: 'AbortError' })), ESPERA_DESCARGA_MS);
      });
      try {
        const datos = await Promise.race([pedirAlServidor(this.base + tr.f, true), plazo]);
        clearTimeout(reloj);
        if (!this.viva) return;
        await this.enCola(async () => {
          const ahora = this.video ? this.video.currentTime : tActual;
          const cargados = this.trozos.filter(x => x.cargado && x !== tr);
          cargados.sort((x, y) => Math.abs(y.ini - ahora) - Math.abs(x.ini - ahora));   // los más lejanos, primero
          let bytes = cargados.reduce((s, x) => s + (x.bytes || 0), 0);
          while (cargados.length && (cargados.length >= MAX_TROZOS_EN_MEMORIA || bytes + datos.byteLength > BYTES_EN_MEMORIA)) {
            const viejo = cargados.shift();
            bytes -= viejo.bytes || 0;
            await this.quitar(viejo);
          }
          // Si el navegador tiene que hacer sitio, conserva lo que rodea a la posición del reproductor de audio.
          // Mientras no suena puede haberse quedado en otro punto: se lleva al del vídeo antes de añadir nada.
          const a = this.audio;
          if (a && a.paused && Math.abs(a.currentTime - ahora) > 1) {
            try { a.currentTime = ahora; } catch (e) { /* aún sin datos: no importa */ }
          }
          try {
            await this.anexar(tr, datos);
          } catch (e) {
            if (!e || e.name !== 'QuotaExceededError') throw e;
            // La memoria de audio del navegador está llena: se suelta todo lo que no esté cerca y se reintenta.
            for (const x of this.trozos) {
              if (x.cargado && Math.abs(x.ini - ahora) > 40) await this.quitar(x);
            }
            await this.anexar(tr, datos);
          }
        });
      } catch (e) {
        tr.fallos = (tr.fallos || 0) + 1;
        tr.noAntes = Date.now() + Math.min(30000, 1000 * 2 ** (tr.fallos - 1));   // 1 s, 2 s, 4 s… hasta 30 s
        this.anotarError(e && e.name === 'AbortError' ? 'la parte interna de la extensión no respondió'
          : (e && e.message ? e.message : String(e)));
        console.warn(PRE, 'No se pudo cargar un trozo de audio (se reintenta):', e);
      } finally {
        clearTimeout(reloj);
        tr.pidiendo = false;
        tr.porSalto = false;
      }
      // Sin esperar al reloj: si era el trozo de lo que se está viendo, que suene ya; si no (tras varias pulsaciones),
      // que se pida el del sitio donde se paró.
      if (this.viva) this.tick();
    }

    // Pide lo que haga falta alrededor de t. Devuelve true si hay grabación para ese instante.
    // La primera vez que falta el trozo de t (tras un salto) se pide solo ese: los de después compartirían la conexión y
    // lo retrasarían (con el servidor lejos, es lo que más tarda). En cuanto llega, o si ya ha fallado alguna vez (que
    // un trozo roto no deje sin precargar los siguientes), se piden también los de después.
    // Con muchas pulsaciones seguidas (el vídeo aún buscando), si ya se está bajando un trozo pedido por un salto no se
    // pide otro: los de por medio se quedarían en cola delante del del final. Al acabar esa descarga, o al pararse el
    // vídeo, se mira otra vez dónde está. La precarga normal no frena nada.
    asegurar(t, buscando) {
      const i = this.indiceDe(t);
      if (i < 0) return false;
      if (buscando && this.trozos.some(x => x.pidiendo && x.porSalto)) return true;
      const actual = this.trozos[i];
      const todos = actual.cargado || actual.fallos > 0;
      const hasta = todos ? Math.min(i + TROZOS_POR_DELANTE, this.trozos.length) : i + 1;
      const ahora = Date.now();
      for (let k = i; k < hasta; k++) {
        const tr = this.trozos[k];
        if (tr.cargado && !tr.pidiendo && ahora - tr.cargadoEn > 2000) {
          if (this.enMemoria(tr, t)) {
            if (tr.fallos && ahora - tr.cargadoEn > 30000) tr.fallos = 0;
          } else {
            // El navegador puede soltar audio de su memoria por su cuenta: si un trozo ya no está, se vuelve a pedir.
            tr.cargado = false;
            tr.fallos = (tr.fallos || 0) + 1;
            tr.noAntes = tr.fallos > 1 ? ahora + Math.min(30000, 1000 * 2 ** (tr.fallos - 1)) : 0;
            this.anotarError('el navegador descartó audio que ya estaba cargado');
          }
        }
        if (!tr.cargado && !tr.pidiendo && ahora >= (tr.noAntes || 0)) {
          tr.porSalto = !!buscando;
          this.pedir(tr, t);
        }
      }
      return true;
    }

    // --- control

    engancharVideo() {
      const v = buscarVideo();
      if (v === this.video) return;
      this.soltarVideo();
      this.video = v;
      if (!v) return;
      for (const ev of ['play', 'pause', 'seeking', 'seeked', 'ratechange', 'waiting', 'playing', 'volumechange']) {
        v.addEventListener(ev, this.alTick);
      }
    }

    soltarVideo() {
      const v = this.video;
      if (!v) return;
      for (const ev of ['play', 'pause', 'seeking', 'seeked', 'ratechange', 'waiting', 'playing', 'volumechange']) {
        v.removeEventListener(ev, this.alTick);
      }
      if (rutas.has(v)) silenciarVideo(v, false);
      this.video = null;
    }

    tick() {
      if (!this.viva) return;
      // Twitch pasa a otro VOD sin recargar y con el mismo <video>: con el VOD nuevo ya en el vídeo, esta sesión no
      // toca nada (sonaría la grabación del anterior). Se cambia ya, sin esperar al reloj de revisar().
      if (idVod() !== this.vodId) { revisar(); return; }
      try {
        if (!this.video || !this.video.isConnected) this.engancharVideo();
        const v = this.video;
        if (this.audio && this.sb && (this.audio.error || this.ms.readyState !== 'open')) this.reiniciarAudio();
        const a = this.audio;
        let propio = false;
        let cubierto = false;
        let faltaClic = false;
        let reintentando = false;
        if (v && a && this.sb && this.estado === 'lista' && cfg.activo && !hayAnuncio()) {
          const t = v.currentTime + (Number(cfg.ajusteMs) || 0) / 1000;
          cubierto = this.asegurar(t, v.seeking);
          if (cubierto && enBuffer(a, t)) {
            propio = silenciarVideo(v, true);
            if (propio) this.sincronizar(v, a, t);
            // El audio está listo, pero el navegador aún no deja sonar nada: falta un clic en la página.
            else faltaClic = !!ctx && ctx.state !== 'running';
          } else if (cubierto) {
            const tr = this.trozos[this.indiceDe(t)];
            reintentando = !!(tr && !tr.cargado && tr.fallos > 0);
          }
        }
        if (!propio) {
          if (a && !a.paused) a.pause();
          if (v && rutas.has(v)) silenciarVideo(v, false);
        }
        this.modo = propio ? 'propio' : 'original';
        this.cubierto = cubierto;
        this.faltaClic = faltaClic;
        this.reintentando = reintentando;
        this.pintar();
      } catch (e) {
        console.warn(PRE, e);
      }
    }

    sincronizar(v, a, t) {
      a.volume = v.volume;
      a.muted = v.muted;
      // A 1× la corrección fina (±3 %) va sin estirado de tiempo: el estirado deja la voz con un eco metálico y, sin él,
      // el cambio de tono es inapreciable. A otra velocidad (1,5×, 2×) el tono se conserva, como el audio de Twitch.
      const conTono = Math.abs(v.playbackRate - 1) > 0.01;
      if (a.preservesPitch !== conTono) a.preservesPitch = conTono;
      const sonando = !v.paused && !v.seeking && !v.ended && v.readyState >= 3;
      if (!sonando) {
        if (!a.paused) a.pause();
        return;
      }
      const d = a.currentTime - t;      // positivo = el audio va adelantado
      this.derivaMs = Math.round(d * 1000);
      if (a.paused || Math.abs(d) > 0.3) {
        a.currentTime = t;
        this.corrigiendo = false;
        if (!a.paused) this.saltos = (this.saltos || 0) + 1;
        a.playbackRate = v.playbackRate;
        if (a.paused) a.play().catch(() => {});
        return;
      }
      // Corrección suave: pequeñas diferencias se absorben variando un pelín la velocidad.
      if (Math.abs(d) > 0.025) this.corrigiendo = true;
      else if (Math.abs(d) < 0.008) this.corrigiendo = false;
      const factor = this.corrigiendo ? 1 - Math.max(-0.03, Math.min(0.03, d * 0.5)) : 1;
      const vel = v.playbackRate * factor;
      if (Math.abs(a.playbackRate - vel) > 0.001) a.playbackRate = vel;
    }

    // --- aviso sobre el vídeo
    // Sale unos segundos cada vez que cambia lo que suena y se va: lo que suena lo dice siempre el botón de Reswitch
    // de los controles (reproductor.js). «Haz clic» y «Reintentando» se quedan hasta que se resuelven.

    pintar() {
      const mostrar = cfg.indicador && cfg.activo && this.estado === 'lista' && this.video && this.video.parentElement;
      if (!mostrar) {
        if (this.chapa) { this.chapa.remove(); this.chapa = null; }
        return;
      }
      const propio = this.modo === 'propio';
      const texto = propio ? 'Audio recuperado'
        : this.faltaClic ? 'Haz clic para activar el audio'
        : this.reintentando ? 'Reintentando la descarga…'
        : this.cubierto ? 'Cargando audio…' : 'Tramo sin grabación';
      if (!this.chapa || !this.chapa.isConnected) {
        this.chapa = document.createElement('div');
        this.chapa.setAttribute('role', 'status');
        this.video.parentElement.appendChild(this.chapa);
        this.chapaTexto = null;
      }
      if (this.chapaTexto !== texto) {
        this.chapaTexto = texto;
        this.chapaCambio = Date.now();
        this.chapa.textContent = '';
        let marca;
        if (propio) {
          marca = document.createElement('img');
          marca.src = ICONO;
          marca.alt = '';
        } else {
          marca = document.createElement('span');
          marca.className = 'rsw-ondas';
          marca.append(document.createElement('b'), document.createElement('b'), document.createElement('b'));
        }
        const t = document.createElement('span');
        t.textContent = texto;
        this.chapa.append(marca, t);
      }
      const fijo = this.faltaClic || this.reintentando;
      const clase = 'rsw-aviso' + (fijo || Date.now() - this.chapaCambio < 4000 ? '' : ' oculto');
      if (this.chapa.className !== clase) this.chapa.className = clase;
    }

    // Datos internos para averiguar por qué no suena el audio en un punto concreto.
    diagnostico() {
      const a = this.audio;
      if (!a) return 'sin audio';
      const b = a.buffered;
      const rangos = [];
      for (let i = 0; i < b.length && i < 8; i++) rangos.push(b.start(i).toFixed(2) + '-' + b.end(i).toFixed(2));
      const t = this.video ? this.video.currentTime : -1;
      const i = this.indiceDe(t);
      const tr = i >= 0 ? this.trozos[i] : null;
      return 'memoria=[' + rangos.join(' ') + ']' + (b.length > 8 ? '+' + (b.length - 8) : '') +
        ' cargados=' + this.trozos.filter(x => x.cargado).length +
        ' pidiendo=' + this.trozos.filter(x => x.pidiendo).length +
        (tr ? ' trozoActual=' + tr.ini.toFixed(2) + '-' + tr.fin.toFixed(2) + (tr.cargado ? ' cargado' : ' NO cargado') +
          (tr.pidiendo ? ' pidiendo' : '') + (tr.fallos ? ' fallos=' + tr.fallos : '') : ' sinTrozo') +
        ' audio.t=' + a.currentTime.toFixed(2) + ' listo=' + a.readyState +
        (a.error ? ' ERROR_AUDIO=' + a.error.code + ':' + a.error.message : '') +
        (this.ms ? ' ms=' + this.ms.readyState : '') +
        ' oculto=' + document.hidden + ' resincronizaciones=' + (this.saltos || 0) +
        ' velocidad=' + a.playbackRate.toFixed(3) +
        (this.ultimoError ? ' ultimoError="' + this.ultimoError + '" hace ' +
          Math.round((Date.now() - this.ultimoErrorEn) / 1000) + ' s' : '');
    }

    resumen() {
      const total = this.trozos.reduce((s, t) => s + (t.fin - t.ini), 0);
      const v = this.video;
      return {
        vodId: this.vodId, estado: this.estado, detalle: this.detalle, modo: this.modo,
        canal: this.canal || null, cubierto: !!this.cubierto,
        faltaClic: !!this.faltaClic, reintentando: !!this.reintentando,
        ultimoError: this.ultimoError && Date.now() - this.ultimoErrorEn < 120000 ? this.ultimoError : null,
        t: v ? v.currentTime : null,
        duracion: v && isFinite(v.duration) ? v.duration : null,
        pausado: v ? v.paused : true,
        tramos: this.tramos.slice(0, 300),
        minutos: Math.round(total / 60), exacta: this.exacta, enDirecto: this.enDirecto,
        derivaMs: this.modo === 'propio' ? this.derivaMs : null,
        sonido: ctx ? ctx.state : null,
        diag: this.diagnostico(),
        silenciado: !!(this.video && rutas.get(this.video) && rutas.get(this.video).ganancia &&
                       rutas.get(this.video).ganancia.gain.value === 0),
        desde: this.trozos.length ? this.trozos[0].ini : null,
        hasta: this.trozos.length ? this.trozos[this.trozos.length - 1].fin : null,
      };
    }

    cerrar() {
      this.viva = false;
      this.temporizadores.forEach(clearInterval);
      this.soltarVideo();
      if (this.chapa) this.chapa.remove();
      if (this.audio) {
        this.audio.pause();
        this.audio.removeAttribute('src');
        this.audio.load();
        URL.revokeObjectURL(this.url);
      }
    }
  }

  // ------------------------------------------------------------ arranque

  function revisar() {
    const id = cfg.activo ? idVod() : null;
    if (sesion && sesion.vodId === id) return;
    if (sesion) { sesion.cerrar(); sesion = null; }
    if (id) sesion = new Sesion(id);
  }

  function reiniciar() {
    if (sesion) { sesion.cerrar(); sesion = null; }
    revisar();
  }

  chrome.storage.local.get(cfg, guardado => {
    cfg = guardado;
    revisar();
    setInterval(revisar, 1000);   // Twitch cambia de página sin recargar
  });

  chrome.storage.onChanged.addListener((cambios, zona) => {
    if (zona !== 'local') return;
    let rehacer = false;
    for (const k of Object.keys(cambios)) {
      if (!(k in cfg)) continue;
      cfg[k] = cambios[k].newValue;
      if (k === 'activo') rehacer = true;
    }
    // Al entrar en el servidor (o cambiarlo, o quedarse sin acceso) se vuelve a buscar la grabación.
    if (cambios.acceso && (cambios.acceso.newValue || {}).estado !== (cambios.acceso.oldValue || {}).estado) rehacer = true;
    if (rehacer) reiniciar();
  });

  function estado() {
    return sesion ? sesion.resumen() : { vodId: idVod(), estado: !cfg.activo ? 'apagado' : idVod() ? 'buscando' : 'no_vod' };
  }

  chrome.runtime.onMessage.addListener((msj, _quien, responder) => {
    if (msj && msj.tipo === 'estado') responder(estado());
  });

  // Para el botón y el panel del reproductor (reproductor.js) y las marcas de las listas (listas.js), que van en
  // este mismo mundo aislado de la extensión, no en el de la página de Twitch.
  window.__reswitch = { estado, cfg: () => cfg };
})();
