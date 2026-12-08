# Lo que comparten instalar.sh y actualizar.sh. Se carga con «source»; no se lanza solo.
#
# Las rutas se pueden cambiar desde fuera (las pruebas lo hacen); en el servidor valen las de siempre.

APP="${APP:-/opt/audio-vod}"
ETC="${ETC:-/etc/audio-vod}"
CADDYFILE="${CADDYFILE:-/etc/caddy/Caddyfile}"
SYSTEMD="${SYSTEMD:-/etc/systemd/system}"
# Lo que se copia a $APP: el grabador y sus herramientas
ARCHIVOS=(grabador.py formatos.py cloudflare_dns.py comun.sh actualizar.sh)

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

# El Caddyfile del grabador, a la salida estándar
caddyfile() {
  local lista clave carpeta
  lista="$(dominios | paste -sd, - | sed 's/,/, /g')"
  clave="$(cat "$ETC/clave")"
  carpeta="$(datos)"
  [[ -n "$lista" ]] || { echo "No hay ningún dominio en $ETC/dominios" >&2; return 1; }
  [[ -n "$clave" ]] || { echo "La clave de $ETC/clave está vacía" >&2; return 1; }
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
	# Las grabaciones, solo para quien conozca la clave
	handle_path /$clave/* {
		root * $carpeta
		header Access-Control-Allow-Origin "*"
		# Un trozo de audio no cambia nunca (su nombre es su marca de tiempo); las listas, sí
		@trozos path *.aac
		@listas not path *.aac
		header @trozos Cache-Control "public, max-age=31536000, immutable"
		header @listas Cache-Control "no-cache"
		file_server
	}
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
  # Si no sale entero (sin dominios, sin clave), no se pone nada: un Caddyfile vacío dejaría el audio sin servir
  if ! caddyfile > "$nuevo" || ! grep -qF "handle_path /$(cat "$ETC/clave")/" "$nuevo"; then
    echo "No se pudo escribir el Caddyfile; se deja el que había." >&2
    rm -f "$nuevo"
    return 1
  fi
  if [[ -f "$CADDYFILE" ]] && cmp -s "$nuevo" "$CADDYFILE"; then
    echo "    Caddy: sin cambios"
    rm -f "$nuevo"
    return 0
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

  systemctl daemon-reload
  systemctl enable audio-vod >/dev/null 2>&1 || true
  # Los temporizadores no son imprescindibles: si fallan se avisa, pero no se para a medias
  systemctl enable --now audio-vod-streamlink.timer audio-vod-dns.timer >/dev/null 2>&1 ||
    echo "    (no se pudieron poner los temporizadores; el grabador sigue igual)" >&2
}

# Copia el grabador de la carpeta $1 a $APP
copiar_grabador() {
  local f
  for f in "${ARCHIVOS[@]}"; do
    install -m 644 "$1/$f" "$APP/$f"   # install deja un archivo nuevo: no pisa un script que se esté ejecutando
  done
}

# Arranca (o reinicia) el grabador y comprueba que sigue en marcha y dice la versión esperada
arrancar_y_comprobar() {
  local version="$1" desde registro
  desde="$(date '+%Y-%m-%d %H:%M:%S')"
  systemctl restart audio-vod
  sleep 8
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
