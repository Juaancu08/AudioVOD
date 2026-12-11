# Lo que comparten instalar.sh y actualizar.sh. Se carga con «source»; no se lanza solo.
#
# Las rutas se pueden cambiar desde fuera (las pruebas lo hacen); en el servidor valen las de siempre.

APP="${APP:-/opt/audio-vod}"
ETC="${ETC:-/etc/audio-vod}"
CADDYFILE="${CADDYFILE:-/etc/caddy/Caddyfile}"
SYSTEMD="${SYSTEMD:-/etc/systemd/system}"
# La carpeta de este archivo (la del repositorio al instalar o actualizar; $APP después): ahí está disco.py
COMUN="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
# Lo que se copia a $APP: el grabador y sus herramientas
ARCHIVOS=(grabador.py formatos.py disco.py cloudflare_dns.py puerta.py comun.sh actualizar.sh)
# Lo que guarda una actualización para poder volver, además del grabador: su sitio y su nombre en $ANTERIOR
ANTERIOR="$APP/anterior"
AJENOS=("$SYSTEMD/audio-vod.service:audio-vod.service" "$SYSTEMD/audio-vod-puerta.service:audio-vod-puerta.service"
        "$ETC/config.json:config.json" "$ETC/cuentas.json:cuentas.json" "$ETC/dominios:dominios" "$CADDYFILE:Caddyfile")
# La puerta (entrar con Twitch y el permiso de cada aparato) escucha solo aquí; Caddy le pasa lo de fuera
PUERTA="127.0.0.1:8090"
APARATOS="${APARATOS:-/var/lib/audio-vod/puerta/aparatos.json}"

# La carpeta de las grabaciones, la de config.json
datos() {
  if [[ -f "$ETC/config.json" ]]; then
    python3 -c 'import json, sys; print(json.load(open(sys.argv[1])).get("carpeta") or "/var/lib/audio-vod/datos")' \
      "$ETC/config.json"
  else
    echo /var/lib/audio-vod/datos
  fi
}

# ¿Hay un directo? Sí si indice.json tiene una grabación en directo o si estado.json (reciente: el grabador está en
# marcha) dice que un canal emite o graba. Si no se puede saber, también dice que sí: mejor no tocar nada.
hay_directo() {
  local carpeta
  carpeta="$(datos)" || return 0
  python3 - "$carpeta" <<'EOF'
import json, os, sys, time
carpeta = sys.argv[1]
try:
    indice = os.path.join(carpeta, "indice.json")
    if os.path.exists(indice):
        d = json.load(open(indice, encoding="utf-8"))
        if any(g.get("en_directo") for g in d.get("grabaciones", [])):
            sys.exit(0)
    estado = os.path.join(carpeta, "estado.json")
    if os.path.exists(estado):
        e = json.load(open(estado, encoding="utf-8"))
        if time.time() - e.get("latido", 0) < 120 and any(
                c.get("en_directo") or c.get("grabando") for c in e.get("canales", {}).values()):
            sys.exit(0)
except SystemExit:
    raise
except Exception as e:
    print("No se puede saber si hay un directo (%s)" % e, file=sys.stderr)
    sys.exit(0)
sys.exit(1)
EOF
}

# Con un directo se niega, salvo con AUNQUE_HAYA_DIRECTO=1 (actualizar.sh --aunque-haya-directo): el grabador nuevo
# rellena después el hueco del reinicio con el VOD en curso (S11)
negarse_si_hay_directo() {
  if hay_directo; then
    if [[ "${AUNQUE_HAYA_DIRECTO:-0}" == 1 ]]; then
      echo "    Hay un directo: sigo igualmente (el grabador rellenará el hueco del reinicio con el VOD)."
      return 0
    fi
    echo "Hay un directo grabándose: no se toca nada para no cortarlo. Vuelve a probar cuando acabe." >&2
    exit 2
  fi
}

# Los dominios del servidor, uno por línea, en $ETC/dominios. La primera vez se sacan del Caddyfile, si es el nuestro
# (el que trae Caddy empieza por «:80», que no es un dominio).
dominios() {
  if [[ ! -s "$ETC/dominios" && -f "$CADDYFILE" ]] && grep -q "audio-vod" "$CADDYFILE"; then
    grep -E '^[^#{[:space:]][^{]*\{[[:space:]]*$' "$CADDYFILE" | sed -E 's/[[:space:]]*\{[[:space:]]*$//' |
      tr ',' '\n' | sed -E 's/^[[:space:]]+|[[:space:]]+$//g' | grep -v -E '^$|^:' > "$ETC/dominios" || true
  fi
  [[ -f "$ETC/dominios" ]] && grep -v -E '^[[:space:]]*(#|$)' "$ETC/dominios"
}

anadir_dominio() {
  dominios >/dev/null || true
  grep -qxF "$1" "$ETC/dominios" 2>/dev/null || echo "$1" >> "$ETC/dominios"
}

quitar_dominio() {
  dominios >/dev/null || true
  python3 - "$COMUN" "$ETC/dominios" "$1" <<'EOF'
import os, sys
sys.path.insert(0, sys.argv[1])
from disco import escribir_atomico
ruta, quitar = sys.argv[2:]
texto = open(ruta, encoding="utf-8").read() if os.path.exists(ruta) else ""
lineas = [l for l in texto.splitlines() if l.strip() != quitar]
escribir_atomico(ruta, ("\n".join(lineas) + "\n" if lineas else "").encode("utf-8"), modo=0o644)
EOF
}

# El Caddyfile del grabador, a la salida estándar
caddyfile() {
  local lista carpeta clave=""
  lista="$(dominios | paste -sd, - | sed 's/,/, /g')"
  carpeta="$(datos)"
  [[ -s "$ETC/clave" ]] && clave="$(tr -d '[:space:]' < "$ETC/clave")"
  [[ -n "$lista" ]] || { echo "No hay ningún dominio en $ETC/dominios" >&2; return 1; }
  cat <<EOF
# audio-vod: lo escriben instalar.sh y actualizar.sh a partir de $ETC/dominios. No se edita a mano.
{
	# Sin HTTP/3: usa el puerto UDP 443, que los cortafuegos de la nube suelen tener cerrado.
	servers {
		protocols h1 h2
	}
}

$lista {
	encode zstd gzip
	header {
		X-Content-Type-Options nosniff
		Referrer-Policy no-referrer
		Strict-Transport-Security "max-age=31536000"
		-Server
	}
	# Entrar con la sesión de Twitch y la lista de aparatos: la puerta (puerta.py)
	handle /entrar {
		reverse_proxy $PUERTA
	}
	handle /aparatos* {
		reverse_proxy $PUERTA
	}
	# Las grabaciones, para los aparatos con permiso: la puerta lo comprueba antes de servir cada archivo
	# (en «route», en este orden: las cabeceras de caché solo se ponen si la puerta ha dejado pasar)
	handle_path /audio/* {
		route {
			forward_auth $PUERTA {
				uri /permiso
			}
			root * $carpeta
			# Un trozo de audio no cambia nunca (su nombre es su marca de tiempo); las listas, sí
			@trozos path *.aac
			@listas not path *.aac
			header @trozos Cache-Control "private, max-age=31536000, immutable"
			header @listas Cache-Control "no-cache"
			file_server
		}
	}
EOF
  # La dirección vieja con la clave, para los aparatos de antes de entrar con Twitch: mientras exista $ETC/clave. Se
  # quita con «actualizar.sh --quitar-lo-viejo», al publicar la versión que trae la dirección dentro.
  if [[ -n "$clave" ]]; then
    cat <<EOF
	# Lo viejo: las grabaciones con la clave (se quita con actualizar.sh --quitar-lo-viejo)
	handle_path /$clave/* {
		root * $carpeta
		header Access-Control-Allow-Origin "*"
		@trozos path *.aac
		@listas not path *.aac
		header @trozos Cache-Control "public, max-age=31536000, immutable"
		header @listas Cache-Control "no-cache"
		file_server
	}
EOF
  fi
  cat <<EOF
	handle {
		respond 404
	}
}
EOF
}

# Pone el Caddyfile nuevo solo si cambia y Caddy lo da por bueno; si al recargar falla, vuelve al de antes.
poner_caddy() {
  local nuevo
  nuevo="$(mktemp)"
  # Si no sale entero (sin dominios), no se pone nada: un Caddyfile vacío dejaría el audio sin servir
  if ! caddyfile > "$nuevo" || ! grep -qF "handle_path /audio/" "$nuevo"; then
    echo "No se pudo escribir el Caddyfile; se deja el que había." >&2
    rm -f "$nuevo"
    return 1
  fi
  if [[ -f "$CADDYFILE" ]] && cmp -s "$nuevo" "$CADDYFILE"; then
    echo "    Caddy: sin cambios"
    rm -f "$nuevo"
    return 0
  fi
  if ! caddy_al_dia; then
    rm -f "$nuevo"
    return 1
  fi
  if ! caddy validate --adapter caddyfile --config "$nuevo" >/dev/null 2>&1; then
    echo "El Caddyfile nuevo no es válido; se deja el que había:" >&2
    caddy validate --adapter caddyfile --config "$nuevo" >&2 || true
    rm -f "$nuevo"
    return 1
  fi
  [[ -f "$CADDYFILE" ]] && cp "$CADDYFILE" "$CADDYFILE.anterior"
  install -m 644 "$nuevo" "$CADDYFILE"
  rm -f "$nuevo"
  systemctl enable caddy >/dev/null 2>&1 || true
  # Recargar no corta lo que se está sirviendo; si Caddy no estaba en marcha, se arranca
  if systemctl is-active --quiet caddy; then
    if ! systemctl reload caddy; then
      echo "Caddy no aceptó el Caddyfile nuevo: vuelvo al anterior." >&2
      install -m 644 "$CADDYFILE.anterior" "$CADDYFILE"
      systemctl reload caddy || true
      return 1
    fi
  else
    systemctl start caddy
  fi
  echo "    Caddy: recargado"
}

# La puerta necesita forward_auth, que llegó en Caddy 2.5
caddy_al_dia() {
  local v
  v="$(caddy version 2>/dev/null | head -1)"
  if python3 -c '
import re, sys
m = re.match(r"v?(\d+)\.(\d+)", sys.argv[1].strip())
sys.exit(0 if m and (int(m.group(1)), int(m.group(2))) >= (2, 5) else 1)' "$v"; then
    return 0
  fi
  echo "Caddy ${v:-(no se sabe qué versión)} es anterior a la 2.5 y no sabe preguntar a la puerta: se deja el Caddyfile que había." >&2
  return 1
}

# Revisa las cabeceras de una respuesta (las de `pedir_aqui`, por la entrada) y dice si es el código $1 y no se
# puede guardar en caché (nunca public, max-age ni immutable). Si no, dice por qué y sale con 1.
cabeceras_bien() {
  python3 -c '
import sys
lineas = [l.strip() for l in sys.stdin.read().replace("\r", "").split("\n") if l.strip()]
codigo = lineas[0].split()[1] if lineas and len(lineas[0].split()) > 1 else "?"
cache = ",".join(l.split(":", 1)[1].strip().lower() for l in lineas[1:] if l.lower().startswith("cache-control:"))
mal = []
if codigo != sys.argv[1]:
    mal.append("da %s y no %s" % (codigo, sys.argv[1]))
if any(p in cache for p in ("public", "max-age", "immutable")):
    mal.append("se podría guardar en caché (Cache-Control: %s)" % cache)
if mal:
    print("; ".join(mal))
    sys.exit(1)' "$1"
}

# Tras ponerlo: comprueba desde el propio servidor (sin salir a internet) que Caddy y la puerta responden como deben
comprobar_puesta() {
  local d r fallos=0
  d="$(dominios | head -1)"
  [[ -n "$d" ]] || { echo "    No hay dominios" >&2; return 1; }
  caddy_al_dia || fallos=1
  systemctl is-active --quiet audio-vod-puerta || { echo "    La puerta no está en marcha" >&2; fallos=1; }
  # El audio sin permiso: 401 y sin caché (si saliera guardable, un proxy podría dárselo a otro)
  if r="$(pedir_aqui "$d" /audio/indice.json | cabeceras_bien 401)"; then echo "    /audio/ sin permiso: 401, sin caché"
  else echo "    /audio/ sin permiso: $r" >&2; fallos=1; fi
  # La puerta, por Caddy: la lista de aparatos sin permiso también es 401
  if r="$(pedir_aqui "$d" /aparatos | cabeceras_bien 401)"; then echo "    /aparatos sin permiso: 401"
  else echo "    /aparatos sin permiso: $r" >&2; fallos=1; fi
  # La dirección vieja con la clave: sigue sirviendo mientras exista $ETC/clave; quitada (su clave, en $CLAVE_QUITADA),
  # da 404
  if [[ -s "$ETC/clave" ]]; then
    if r="$(pedir_aqui "$d" "/$(tr -d '[:space:]' < "$ETC/clave")/indice.json" | cabeceras_bien 200)"; then
      echo "    la dirección vieja con la clave: sigue sirviendo"
    else echo "    la dirección vieja con la clave: $r" >&2; fallos=1; fi
  elif [[ -n "${CLAVE_QUITADA:-}" ]]; then
    if r="$(pedir_aqui "$d" "/$CLAVE_QUITADA/indice.json" | cabeceras_bien 404)"; then
      echo "    la dirección vieja con la clave: 404"
    else echo "    la dirección vieja con la clave: $r" >&2; fallos=1; fi
  fi
  return "$fallos"
}

# La red, sin enfriarse entre trozos: Linux, tras unos segundos sin mandar nada por una conexión, la vuelve a empezar
# despacio, y cada trozo de audio tras un salto tardaba 0,52 s en vez de 0,12-0,2 s (medido el 2026-12-09 desde España).
# Es un ajuste del sistema: se pone y se quita al momento, sin reiniciar nada (vale con directo).
RED="${RED:-/etc/sysctl.d/90-audio-vod.conf}"
poner_red() {
  printf '%s\n' "# audio-vod: los trozos de audio salen deprisa también tras una pausa (al saltar en el vídeo)" \
    "net.ipv4.tcp_slow_start_after_idle = 0" > "$RED"
  sysctl -q -p "$RED"
}
quitar_red() {
  rm -f "$RED"
  sysctl -q -w net.ipv4.tcp_slow_start_after_idle=1
}

# Las cabeceras de https://$1$2, pidiéndolo a este mismo servidor. Con GET (la puerta no contesta a HEAD), sin el cuerpo.
pedir_aqui() { curl -sS -o /dev/null -D - --max-time 15 --resolve "$1:443:127.0.0.1" "https://$1$2" 2>&1; }

# El servicio del grabador y los temporizadores (streamlink al día y el registro de Cloudflare)
poner_servicios() {
  cat > "$SYSTEMD/audio-vod.service" <<EOF
[Unit]
Description=Grabador de audio de directos de Twitch
After=network-online.target
Wants=network-online.target

[Service]
User=audio-vod
ExecStart=$APP/venv/bin/python $APP/grabador.py --config $ETC/config.json
Restart=always
RestartSec=10
UMask=0022

[Install]
WantedBy=multi-user.target
EOF

  cat > "$SYSTEMD/audio-vod-streamlink.service" <<EOF
[Unit]
Description=Pone al día streamlink si no hay un directo grabándose

[Service]
Type=oneshot
ExecStart=/bin/bash $APP/actualizar.sh --streamlink
EOF
  cat > "$SYSTEMD/audio-vod-streamlink.timer" <<EOF
[Unit]
Description=Mira cada día si toca poner al día streamlink (una vez por semana)

[Timer]
OnCalendar=*-*-* 06:00
RandomizedDelaySec=1h
Persistent=true

[Install]
WantedBy=timers.target
EOF

  cat > "$SYSTEMD/audio-vod-dns.service" <<EOF
[Unit]
Description=Pone al día el registro del dominio propio en Cloudflare
After=network-online.target

[Service]
Type=oneshot
ExecStart=/usr/bin/python3 $APP/cloudflare_dns.py
EOF
  cat > "$SYSTEMD/audio-vod-dns.timer" <<EOF
[Unit]
Description=Mira cada 5 minutos si la IP del servidor ha cambiado

[Timer]
OnBootSec=1min
OnUnitActiveSec=5min

[Install]
WantedBy=timers.target
EOF

  cat > "$SYSTEMD/audio-vod-puerta.service" <<EOF
[Unit]
Description=La puerta del servidor: entrar con Twitch y el permiso de cada aparato
After=network.target

[Service]
User=audio-vod
ExecStart=/usr/bin/python3 $APP/puerta.py --cuentas $ETC/cuentas.json --aparatos $APARATOS --puerto ${PUERTA##*:}
Restart=always
RestartSec=5
NoNewPrivileges=true
ProtectSystem=strict
ReadWritePaths=$(dirname "$APARATOS")
ProtectHome=true
PrivateTmp=true

[Install]
WantedBy=multi-user.target
EOF

  systemctl daemon-reload
  systemctl enable audio-vod >/dev/null 2>&1 || true
  # Los temporizadores no son imprescindibles: si fallan se avisa, pero no se para a medias
  systemctl enable --now audio-vod-streamlink.timer audio-vod-dns.timer >/dev/null 2>&1 ||
    echo "    (no se pudieron poner los temporizadores; el grabador sigue igual)" >&2
}

# Las cuentas de Twitch admitidas, por su número (no por su nombre, que se puede cambiar), en $ETC/cuentas.json.
# La puerta lo relee sola al cambiar.
poner_cuenta() {
  [[ "${1:-}" =~ ^[0-9]+$ && -n "${2:-}" ]] || { echo "Uso: poner_cuenta NÚMERO NOMBRE" >&2; return 1; }
  cuentas_cambiar "$1" "$2"
}

quitar_cuenta() {
  [[ "${1:-}" =~ ^[0-9]+$ ]] || { echo "Uso: quitar_cuenta NÚMERO" >&2; return 1; }
  cuentas_cambiar "$1" ""
}

# Los permisos (640) y el grupo de la puerta van puestos antes de cambiar el archivo: la puerta nunca lo encuentra sin
# poder leerlo (se quedaría con la lista de antes). Sin el grupo (solo en las pruebas), se avisa: la puerta no podría
# leerlo y no admitiría a nadie.
cuentas_cambiar() {
  python3 - "$COMUN" "$ETC/cuentas.json" "$1" "$2" <<'EOF'
import json, os, sys
sys.path.insert(0, sys.argv[1])
from disco import escribir_atomico
ruta, numero, nombre = sys.argv[2:]
d = json.load(open(ruta, encoding="utf-8")) if os.path.exists(ruta) else {"cuentas": {}}
if nombre:
    d["cuentas"][numero] = nombre
else:
    d["cuentas"].pop(numero, None)
try:
    import grp
    dueno = (-1, grp.getgrnam("audio-vod").gr_gid)
except (ImportError, KeyError):
    dueno = None
    print("    (aviso: no se pudo dar %s al grupo audio-vod)" % ruta, file=sys.stderr)
escribir_atomico(ruta, json.dumps(d, ensure_ascii=False, indent=1).encode("utf-8"), modo=0o640, dueno=dueno)
EOF
}

# Copia el grabador de la carpeta $1 a $APP
copiar_grabador() {
  local f
  for f in "${ARCHIVOS[@]}"; do
    install -m 644 "$1/$f" "$APP/$f"   # install deja un archivo nuevo: no pisa un script que se esté ejecutando
  done
}

# (Re)arranca la puerta. Reiniciarla no corta nada: los aparatos ya conectados siguen con su permiso guardado.
arrancar_puerta() {
  install -d -o audio-vod -g audio-vod -m 700 "$(dirname "$APARATOS")"
  systemctl enable audio-vod-puerta >/dev/null 2>&1 || true
  systemctl restart audio-vod-puerta
  sleep 2
  if ! systemctl is-active --quiet audio-vod-puerta; then
    echo "La puerta no sigue en marcha tras arrancar:" >&2
    journalctl -u audio-vod-puerta -n 20 --no-pager >&2 || true
    return 1
  fi
}

# Arranca (o reinicia) el grabador y comprueba que sigue en marcha y dice la versión esperada
arrancar_y_comprobar() {
  local version="$1" desde registro
  desde="$(date '+%Y-%m-%d %H:%M:%S')"
  systemctl restart audio-vod
  sleep "${ESPERA_ARRANQUE:-8}"
  registro="$(journalctl -u audio-vod --since "$desde" --no-pager 2>&1 || true)"
  if ! systemctl is-active --quiet audio-vod; then
    echo "El grabador no sigue en marcha tras arrancar." >&2
    tail -20 <<< "$registro" >&2
    return 1
  fi
  # (el grabador de antes de la 2.0.0 no dice su versión: con versión vacía basta con que siga en marcha)
  if [[ -n "$version" && "$registro" != *"Grabador $version"* ]]; then
    echo "El grabador está en marcha pero no dice «Grabador $version»." >&2
    tail -20 <<< "$registro" >&2
    return 1
  fi
}

# ---------------------------------------------------------------- volver a lo de antes (actualizar.sh)

version_de() { "$APP/venv/bin/python" "$1/grabador.py" --version 2>/dev/null || true; }

# Guarda en la carpeta $1 el grabador y lo de AJENOS que exista; lo que no existe queda apuntado en $1/no-habia (volver
# quita de ahí solo el servicio de la puerta)
guardar_en() {
  local f a
  mkdir -p "$1"
  : > "$1/no-habia"
  for f in "${ARCHIVOS[@]}"; do [[ -f "$APP/$f" ]] && cp -p "$APP/$f" "$1/$f"; done
  for a in "${AJENOS[@]}"; do
    if [[ -f "${a%%:*}" ]]; then cp -p "${a%%:*}" "$1/${a#*:}"; else echo "${a#*:}" >> "$1/no-habia"; fi
  done
  return 0
}

# Vuelve a lo guardado en $ANTERIOR: el grabador y lo de AJENOS que había. Si antes no había puerta (la trajo la
# actualización), la para y quita su servicio; lo demás que no había se queda (las cuentas las pone el usuario después
# de actualizar: borrarlas las perdería). Lo de ahora pasa a ser «el anterior»: volver dos veces deja lo que había.
volver_sin_preguntar() {
  if [[ ! -f "$ANTERIOR/grabador.py" ]]; then
    echo "No hay un grabador anterior guardado en $ANTERIOR." >&2
    return 1
  fi
  local f a caddy_cambia=0
  local cambio
  cambio="$(mktemp -d)"
  guardar_en "$cambio"
  for f in "${ARCHIVOS[@]}"; do
    # install deja un archivo nuevo: no pisa este mismo script mientras se ejecuta
    [[ -f "$ANTERIOR/$f" ]] && install -m 644 "$ANTERIOR/$f" "$APP/$f"
  done
  for a in "${AJENOS[@]}"; do
    if [[ -f "$ANTERIOR/${a#*:}" ]]; then
      cmp -s "$ANTERIOR/${a#*:}" "${a%%:*}" && continue
      [[ "${a#*:}" == Caddyfile ]] && caddy_cambia=1
      cp -p "$ANTERIOR/${a#*:}" "${a%%:*}"   # cp -p: config.json conserva su dueño y permisos (lleva la sesión)
    elif [[ "${a#*:}" == audio-vod-puerta.service && -f "${a%%:*}" ]] &&
         grep -qxF "${a#*:}" "$ANTERIOR/no-habia" 2>/dev/null; then
      systemctl disable --now audio-vod-puerta >/dev/null 2>&1 || echo "    (no se pudo parar la puerta)" >&2
      rm -f "${a%%:*}"
      echo "    la puerta: quitada (antes no estaba)"
    fi
  done
  if [[ "$caddy_cambia" == 1 ]]; then
    systemctl reload caddy && echo "    Caddy: el de antes, recargado" || echo "    (Caddy no recargó el de antes)" >&2
  fi
  # Lo que el de antes no traía de ARCHIVOS (disco.py, cloudflare_dns.py…) se queda: no estorba y vale para volver
  # otra vez
  rm -rf "$ANTERIOR"
  mv "$cambio" "$ANTERIOR"
  chmod 755 "$ANTERIOR"
  systemctl daemon-reload
  # La puerta, con su código y sus cuentas de antes, y activada para que arranque sola tras un reinicio del servidor
  # (al volver dos veces, la repuesta venía de un «disable»); si antes no había puerta, se ha parado arriba
  if [[ -f "$SYSTEMD/audio-vod-puerta.service" ]]; then
    systemctl enable audio-vod-puerta >/dev/null 2>&1 || true
    systemctl restart audio-vod-puerta || echo "    (la puerta de antes no arranca)" >&2
  fi
  arrancar_y_comprobar "$(version_de "$APP")"
}
