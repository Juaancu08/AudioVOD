"""Un canal de Twitch: lo vigila, graba el audio de cada directo en su grabación (`grabaciones.py`), busca su VOD y
su ancla exacta, y rellena los huecos con el audio del VOD en curso (S11).
"""
import logging
import subprocess
import threading
import time
import urllib.error

from formatos import audio_de_trozo, desenrollar, info_init, iso_a_unix, parse_lista
from grabaciones import RELLENANDO, RELLENANDO_LOCK, RELLENO_SIN_EXITO, Grabacion, mismo_dt
from red import PARAR, conf_sesion, gql, http_get

SIN_ESPACIO = threading.Event()   # el disco está casi lleno: no se guarda audio hasta que haya sitio
SIN_GRABAR_AVISO = 150            # s en directo sin grabarse antes de dar el error
RELLENO_MAX = 1800                # s de audio que se rellenan con el VOD como mucho en cada intento
RELLENO_DESVIO = 5                # s de diferencia entre la marca de un trozo del VOD y donde debería ir: no se usa
LISTA_FALLOS = 3                  # fallos seguidos de la lista del directo antes de pedir otra dirección…
LISTA_SIN_RESPUESTA = 20          # …o s sin lista
log = logging.getLogger("grabador")


# ---------------------------------------------------------------- canal

class Canal:
    def __init__(self, nombre, cfg, raiz, indice):
        self.nombre = nombre.lower().strip()
        self.cfg = cfg
        self.raiz = raiz
        self.indice = indice
        self.grab = None
        self.inits = {}
        self.ultimo_aviso = 0.0
        self.retirado = threading.Event()   # quitado de la configuración: acaba lo que graba y para
        self.ultimo_streamlink = 0.0
        self.avisado_sin_grabar = False
        # Lo que enseña estado.json de este canal
        self.estado = {"en_directo": False, "grabando": False, "ultimo_audio": None, "cortes": 0,
                       "sin_grabar_desde": None, "ultimo_error": None}

    # --- avisos

    def aviso(self, texto, *args):
        """Aviso repetible: como mucho uno por minuto en el registro; el último queda en estado.json."""
        self._anotar(texto % args if args else texto)
        if time.time() - self.ultimo_aviso > 60:
            self.ultimo_aviso = time.time()
            log.warning("[%s] " + texto, self.nombre, *args)

    def _anotar(self, texto):
        self.estado["ultimo_error"] = {"t": int(time.time()), "texto": texto[:300]}

    # --- Twitch

    def streamlink(self, url, anotar=True):
        """Dirección del directo o del VOD, o None. Si falla, el motivo queda anotado en el estado del canal (salvo con
        anotar=False: lo del VOD, que no dice nada de si el directo se graba)."""
        avisar = self.aviso if anotar else (lambda texto, *a: log.debug("[%s] " + texto, self.nombre, *a))
        orden = [self.cfg["streamlink"], "--stream-url"]
        try:
            # La sesión de Twitch va en un archivo propio y no en la orden (conf_sesion)
            with conf_sesion(self.cfg.get("oauth_token")) as conf:
                if conf:
                    orden += ["--config", conf]
                r = subprocess.run(orden + [url, "audio_only"], capture_output=True, text=True, timeout=90)
        except FileNotFoundError:
            log.error("No encuentro el programa '%s'. Instálalo o pon su ruta en la configuración.",
                      self.cfg["streamlink"])
            self._anotar("No está streamlink")
            return None
        except subprocess.TimeoutExpired:
            avisar("streamlink no contestó en 90 s (%s).", url)
            return None
        except OSError as e:   # sin sitio para el archivo temporal, sin memoria para lanzarlo…
            avisar("No se pudo lanzar streamlink: %s", e)
            return None
        salida = r.stdout.strip().splitlines()
        if r.returncode != 0 or not salida or not salida[-1].startswith("http"):
            motivo = ((r.stderr or "") + "\n" + (r.stdout or "")).strip().splitlines()
            avisar("streamlink falló (%s): %s", url, motivo[-1] if motivo else "código %d" % r.returncode)
            return None
        return salida[-1]

    def emision(self):
        """Datos de la emisión en curso, None si no emite, o False si no se pudo preguntar."""
        try:
            u = gql("query($l:String!){user(login:$l){stream{id createdAt}}}", {"l": self.nombre})["user"]
            if u is None:
                log.error("[%s] Ese canal no existe en Twitch.", self.nombre)
                return None
            return u["stream"]
        except Exception as e:
            log.debug("[%s] No se pudo consultar el estado: %s", self.nombre, e)
            return False

    def viva(self, grab):
        """La grabación en la que hay que escribir: si el canal ha vuelto a abrir la misma carpeta (la misma emisión,
        tras un corte), la suya; si no, `grab`. Así dos objetos no se pisan info.json."""
        actual = self.grab
        return actual if actual is not None and actual is not grab and actual.carpeta == grab.carpeta else grab

    def resolver_vod(self, grab):
        """Busca el VOD de esta emisión y lee su primer trozo para fijar el desfase exacto."""
        grab = self.viva(grab)   # si el canal volvió a abrir la carpeta, se lee y se escribe en la suya
        try:
            if not grab.info.get("vod_id"):
                u = gql("query($l:String!){user(login:$l){videos(first:8,type:ARCHIVE)"
                        "{edges{node{id recordedAt createdAt}}}}}", {"l": self.nombre})["user"]
                mejor = None
                for e in u["videos"]["edges"]:
                    t = iso_a_unix(e["node"].get("recordedAt") or e["node"].get("createdAt") or "")
                    if t is not None and abs(t - grab.info["inicio"]) < 300:
                        if mejor is None or abs(t - grab.info["inicio"]) < mejor[0]:
                            mejor = (abs(t - grab.info["inicio"]), e["node"]["id"])
                if not mejor:
                    return
                grab = self.viva(grab)
                with grab.lock:
                    grab.info["vod_id"] = mejor[1]
                    grab.guardar()
                log.info("[%s] Esta emisión es el VOD %s", self.nombre, mejor[1])
            if not grab.info.get("ancla_exacta"):
                url = self.streamlink("https://www.twitch.tv/videos/%s" % grab.info["vod_id"], anotar=False)
                if not url:
                    return
                lista = parse_lista(http_get(url).decode("utf-8", "replace"), url)
                if not lista["segs"]:
                    return
                s0 = lista["segs"][0]
                marca, _, _, vuelta = audio_de_trozo(http_get(s0["uri"], timeout=60), self.inicio_de(s0, {}))
                if marca is None:
                    return
                g = self.viva(grab)
                with g.lock:
                    antes = g.info.get("ancla")
                    # Si lo grabado empezó pasada la vuelta de la marca (R9), el ancla estimada va en esa vuelta: la
                    # exacta se pone en la misma, para que «marca − ancla» siga siendo el segundo del VOD
                    marca = desenrollar(marca, antes, vuelta)
                    g.info["ancla"] = round(marca, 5)
                    g.info["ancla_exacta"] = True
                    g.guardar()
                log.info("[%s] Desfase exacto leído del VOD: %.4f s (estimado antes: %s)", self.nombre, marca,
                         "%.4f s" % antes if antes is not None else "ninguno")
        except Exception as e:
            log.debug("[%s] Aún no se pudo resolver el VOD: %s", self.nombre, e)

    def resolver_vod_aparte(self, grab):
        threading.Thread(target=self.resolver_vod, args=(grab,), daemon=True).start()

    def completar(self, grab):
        """El VOD y su ancla, y después los huecos rellenados con el VOD."""
        self.resolver_vod(grab)
        self.rellenar(grab)

    def completar_aparte(self, grab):
        threading.Thread(target=self.completar, args=(grab,), daemon=True).start()

    # --- relleno de huecos con el VOD en curso (S11)

    def rellenar(self, grab, limite=RELLENO_MAX):
        """Rellena los huecos de la grabación con el audio del VOD, que Twitch genera mientras dura el directo y no
        silencia hasta que lo procesa al acabar. Las marcas de tiempo del VOD son las mismas que las del directo (el
        audio va recodificado, pero trama a trama en el mismo sitio). Lo silenciado (-muted) no se usa nunca."""
        grab = self.viva(grab)
        clave = str(grab.carpeta)
        with RELLENANDO_LOCK:   # el candado es de la carpeta: el canal y el repaso pueden tener cada uno su objeto
            candado = RELLENANDO.setdefault(clave, threading.Lock())
        if SIN_ESPACIO.is_set() or not candado.acquire(blocking=False):
            return
        fallos, ultimo = RELLENO_SIN_EXITO.get(clave, (0, 0.0))
        if time.time() - ultimo < min(120 * 2 ** fallos, 6 * 3600):   # tras intentos sin nada, cada vez más espera
            candado.release()
            return
        puestas = 0
        try:
            with grab.lock:
                huecos = grab.huecos()
                vod, ancla, dt = grab.info.get("vod_id"), grab.info.get("ancla"), grab.info.get("dt")
            if not huecos or not vod or not grab.info.get("ancla_exacta") or dt is None:
                return
            url = self.streamlink("https://www.twitch.tv/videos/%s" % vod, anotar=False)
            if not url:
                return
            lista = parse_lista(http_get(url).decode("utf-8", "replace"), url)
            inits = {}
            bajado = 0.0
            # Lo más reciente primero: es lo que suele faltar tras un reinicio, y lo primero que Twitch silenciará
            for a, b in reversed(huecos):
                for s in reversed(lista["segs"]):
                    t0 = s["rel"] + ancla
                    margen = s["dur"] + 1
                    if t0 + s["dur"] <= a - margen or t0 >= b + margen or "muted" in s["uri"].rsplit("/", 1)[-1]:
                        continue
                    m0, dt_vod, tramas, vuelta = audio_de_trozo(http_get(s["uri"], timeout=60),
                                                                self.inicio_de(s, inits))
                    m0 = desenrollar(m0, t0, vuelta)   # el VOD de un maratón también da la vuelta (R9)
                    bajado += s["dur"]
                    if tramas and abs(m0 - t0) > RELLENO_DESVIO:
                        # Otra línea de tiempo (una reconexión, Twitch renumerando): mejor un hueco que audio fuera de
                        # su sitio
                        log.warning("[%s] El VOD no cuadra con la grabación en %.0f s (%.1f s de diferencia); ese "
                                    "trozo no se usa", self.nombre, t0 - ancla, m0 - t0)
                    elif tramas:
                        puestas += self.viva(grab).rellenar(a, b, m0, dt_vod, tramas)
                    # Tope de lo puesto y de lo bajado: si no cabe nada, no se baja el VOD entero cada vez
                    if puestas * dt >= limite or bajado >= 2 * limite or PARAR.is_set() or SIN_ESPACIO.is_set():
                        break
                if puestas * dt >= limite or bajado >= 2 * limite or PARAR.is_set() or SIN_ESPACIO.is_set():
                    break
            if puestas:
                log.info("[%s] Hueco rellenado con el VOD en curso: %.0f s de audio", self.nombre, puestas * dt)
        except Exception as e:   # no es un fallo de la grabación: no va al estado del canal
            log.warning("[%s] No se pudo rellenar un hueco con el VOD: %s", self.nombre, e)
        finally:
            RELLENO_SIN_EXITO[clave] = (0, 0.0) if puestas else (fallos + 1, time.time())
            candado.release()

    def rellenar_aparte(self, grab):
        threading.Thread(target=self.rellenar, args=(grab,), daemon=True).start()

    @staticmethod
    def inicio_de(s, inits):
        """Lo que dice el trozo de inicio fMP4 de un trozo (guardado en `inits`), o None si es MPEG-TS."""
        if not s["mapa"]:
            return None
        if s["mapa"] not in inits:
            if len(inits) > 8:
                inits.clear()
            inits[s["mapa"]] = info_init(http_get(s["mapa"]))
        return inits[s["mapa"]]

    # --- grabación

    def procesar(self, s, lista, pdt0, emision):
        if SIN_ESPACIO.is_set():
            self.aviso("Disco casi lleno: no se guarda audio hasta que haya espacio libre.")
            return
        m, dt, tramas, vuelta = audio_de_trozo(http_get(s["uri"]), self.inicio_de(s, self.inits))
        if not tramas:
            return

        t_lista = None
        if lista["elapsed"] is not None:
            t_lista = lista["elapsed"] + ((s["pdt"] - pdt0) if s["pdt"] is not None and pdt0 is not None else s["rel"])

        if self.grab is None:
            if t_lista is not None and s["pdt"] is not None:
                inicio = s["pdt"] - t_lista
            elif emision and iso_a_unix(emision.get("createdAt") or ""):
                inicio = iso_a_unix(emision["createdAt"])
            else:
                inicio = time.time()
            self.grab = Grabacion(self.raiz, self.nombre, inicio, self.cfg["segundos_por_trozo"], self.indice, dt)
            log.info("[%s] Grabando en %s", self.nombre, self.grab.carpeta)
        elif not mismo_dt(self.grab.info["dt"], dt):
            self.otra_parte(dt)
        g = self.grab
        with g.lock:
            if g.info["dt"] is None:
                g.info["dt"] = dt
            # La marca da la vuelta a las 25-26 h (R9): se pone en la vuelta de donde debería caer (por la lista; si
            # no, por la hora del trozo, que vale aunque haya habido un corte largo; si no, tras lo ya grabado)
            if g.info["ancla"] is not None and t_lista is not None:
                m = desenrollar(m, g.info["ancla"] + t_lista, vuelta)
            elif g.info["ancla"] is not None and s["pdt"] is not None:
                m = desenrollar(m, g.info["ancla"] + (s["pdt"] - g.info["inicio"]), vuelta)
            elif g.buf_n or g.info["trozos"]:
                m = desenrollar(m, g.fin(), vuelta)
            if g.info["ancla"] is None:
                if t_lista is not None:
                    g.info["ancla"] = round(m - t_lista, 5)
                elif s["pdt"] is not None:
                    g.info["ancla"] = round(m - (s["pdt"] - g.info["inicio"]), 5)
            ancla = g.info["ancla"]
        if ancla is not None and t_lista is not None:
            desv = (m - ancla) - t_lista
            if abs(desv) > 30:
                self.aviso("Trozo con una línea de tiempo distinta (%.0f s de diferencia); se descarta.", desv)
                return
            if abs(desv) > 1:
                self.aviso("Las marcas de tiempo se desvían %.2f s de lo esperado.", desv)
        g.anadir(m, tramas)
        self.estado["ultimo_audio"] = int(time.time())

        if time.time() - g.ultimo_intento_vod > 120:
            if not g.info.get("vod_id") or not g.info.get("ancla_exacta"):
                g.ultimo_intento_vod = time.time()
                self.resolver_vod_aparte(g)
            elif g.huecos():
                g.ultimo_intento_vod = time.time()
                self.rellenar_aparte(g)

    def otra_parte(self, dt):
        """El formato del audio cambió a mitad de emisión (R10): la grabación de antes se cierra y lo que llega sigue en
        otra de la misma emisión (o en la de ese formato, si ya la hubo), con el mismo VOD y la misma ancla."""
        antes = self.grab
        log.error("[%s] El formato del audio cambió a mitad de emisión (%.6f -> %.6f s por trama): sigo grabando en "
                  "una grabación aparte.", self.nombre, antes.info["dt"], dt)
        self._anotar("El formato del audio cambió a mitad de emisión: sigue en una grabación aparte")
        antes.terminar()   # guardada: la nueva parte lee de ella su VOD y su ancla
        self.grab = Grabacion(self.raiz, self.nombre, antes.info["inicio"], self.cfg["segundos_por_trozo"],
                              self.indice, dt)
        log.info("[%s] Grabando en %s", self.nombre, self.grab.carpeta)

    def sesion(self, url, emision):
        """Graba desde la lista del directo. Devuelve por qué acabó: fin, caducada, sin_respuesta o parada."""
        ultimo = -1
        fallos = 0
        ultima_lista = time.time()
        while not PARAR.is_set():
            try:
                txt = http_get(url, intentos=1).decode("utf-8", "replace")
                fallos = 0
                ultima_lista = time.time()
            except Exception as e:
                if isinstance(e, urllib.error.HTTPError) and e.code in (403, 404, 410):
                    # La dirección caducó: se pide otra en el acto en vez de esperar ocho fallos
                    log.info("[%s] La dirección del directo caducó (%d); pido otra.", self.nombre, e.code)
                    return "caducada"
                fallos += 1
                # Con fallos o sin respuesta, otra dirección pronto: cada segundo de espera es audio que no se graba
                if fallos >= LISTA_FALLOS or time.time() - ultima_lista > LISTA_SIN_RESPUESTA:
                    log.info("[%s] La lista dejó de responder (%s).", self.nombre, e)
                    return "sin_respuesta"
                PARAR.wait(2)
                continue
            lista = parse_lista(txt, url)
            pdt0 = lista["segs"][0]["pdt"] if lista["segs"] else None
            for s in lista["segs"]:
                if s["seq"] <= ultimo:
                    continue
                if ultimo >= 0 and s["seq"] > ultimo + 1:
                    self.estado["cortes"] += 1
                    self.aviso("Se perdieron %d trozos (red lenta o corte).", s["seq"] - ultimo - 1)
                ultimo = s["seq"]
                if s["anuncio"]:
                    continue
                try:
                    self.procesar(s, lista, pdt0, emision)
                except Exception as e:
                    self.aviso("No se pudo guardar un trozo: %s", e)
                if PARAR.is_set():
                    return "parada"
            if lista["fin"]:
                return "fin"
            PARAR.wait(2)
        return "parada"

    def bucle(self):
        self.ultimo_streamlink = 0.0
        while not PARAR.is_set() and not self.retirado.is_set():
            try:
                self.vuelta()
            except Exception:   # nada debe dejar el canal sin vigilar: se anota y se sigue
                log.exception("[%s] Error inesperado vigilando el canal", self.nombre)
                PARAR.wait(self.cfg["segundos_entre_comprobaciones"])

    def vuelta(self):
        """Una vuelta de vigilancia: si emite, graba hasta que acabe la sesión."""
        espera = self.cfg["segundos_entre_comprobaciones"]
        em = self.emision()
        if em is not False:
            self.estado["en_directo"] = bool(em)
        if em is None:   # seguro que no emite (un fallo al preguntar no cuenta)
            self.estado["sin_grabar_desde"] = None
        if em is None or (em is False and time.time() - self.ultimo_streamlink < 180):
            PARAR.wait(espera)
            return
        self.ultimo_streamlink = time.time()
        url = self.streamlink("https://www.twitch.tv/" + self.nombre)
        if not url:
            if em:  # en directo y sin grabarse: se reintenta pronto y, si sigue, es un error
                if self.estado["sin_grabar_desde"] is None:
                    self.estado["sin_grabar_desde"] = int(time.time())
                    self.avisado_sin_grabar = False
                desde = self.estado["sin_grabar_desde"]
                if time.time() - desde >= SIN_GRABAR_AVISO and not self.avisado_sin_grabar:
                    self.avisado_sin_grabar = True   # una vez por episodio, no cada 15 s
                    log.error("[%s] Lleva %d min en directo sin grabarse: %s", self.nombre,
                              (time.time() - desde) // 60, (self.estado["ultimo_error"] or {}).get("texto"))
                PARAR.wait(min(espera, 15))
            else:
                PARAR.wait(espera)
            return
        self.estado["sin_grabar_desde"] = None
        log.info("[%s] En directo. Empiezo a grabar el audio.", self.nombre)
        self.grab = None
        self.inits.clear()
        self.estado["grabando"] = True
        motivo = "error"
        try:
            motivo = self.sesion(url, em or None)
        except Exception:
            log.exception("[%s] Error inesperado grabando", self.nombre)
        self.estado["grabando"] = False
        if self.grab is not None:
            g = self.grab
            g.terminar()
            # Buscar el VOD lleva hasta un minuto: aparte, para no dejar un hueco si el directo sigue, y nunca
            # al apagar (lo hará el repaso al volver).
            if not PARAR.is_set():
                self.completar_aparte(g)
            with g.lock:
                dur = sum(n for _, _, n in g.info["trozos"]) * (g.info["dt"] or 0)
            log.info("[%s] Fin de la sesión (%s). Audio guardado: %.1f min.", self.nombre, motivo, dur / 60)
        PARAR.wait(1 if motivo == "caducada" else 5)
