#!/usr/bin/env bash
# Pone al día el grabador de un servidor ya instalado, sin cortar un directo y con vuelta atrás.
#
#   sudo bash actualizar.sh                 pone el grabador de esta carpeta (se copia entera desde el repositorio),
#                                           con la puerta y Caddy, y comprueba que responden; si algo falla, vuelve
#                                           solo a lo de antes (grabador, config.json, dominios y Caddy)
#   sudo bash actualizar.sh --poner [--cuenta NÚMERO NOMBRE]… [--quitar-dominio NOMBRE]…   lo mismo, y en el mismo
#                                           paso (con la misma vuelta atrás) admite cuentas y quita dominios
#   sudo bash actualizar.sh --aunque-haya-directo   igual, aunque haya un directo: el grabador nuevo rellena el hueco
#                                           del reinicio con el VOD en curso (solo con el sí del usuario)
#   sudo bash actualizar.sh --volver        vuelve a lo de antes de la última actualización: grabador, config.json,
#                                           dominios y Caddy (también admite --aunque-haya-directo)
#   sudo bash actualizar.sh --comprobar     comprueba Caddy y la puerta, sin cambiar nada
#   sudo bash actualizar.sh --quitar-lo-viejo [DOMINIO]…   quita la dirección vieja con la clave y esos dominios
#                                           (DuckDNS), sin tocar el grabador; comprueba y, si falla, vuelve solo
#   sudo bash actualizar.sh --volver-lo-viejo   lo deja como antes de --quitar-lo-viejo
#   sudo bash actualizar.sh --caddy         solo vuelve a escribir y recargar Caddy (tras cambiar los dominios)
#   sudo bash actualizar.sh --dominio NOMBRE   añade un dominio al servidor (Caddy saca su certificado)
#   sudo bash actualizar.sh --quitar-dominio NOMBRE   lo quita
#   sudo bash actualizar.sh --cloudflare    pide el token y la zona de Cloudflare, los guarda (solo root) y añade el
#                                           dominio a Caddy
#   sudo bash actualizar.sh --red           que la red no se enfríe entre trozos (el audio carga antes tras un salto);
#                                           sin reiniciar nada, vale con directo. --quitar-red lo vuelve al valor normal de Linux
#   sudo bash actualizar.sh --streamlink    pone al día streamlink (lo lanza solo, cada semana, un temporizador)
#   sudo bash actualizar.sh --cuenta NÚMERO NOMBRE   admite una cuenta de Twitch (su número: lo dice
#                                           herramientas/probar_sesion_twitch.py) para entrar con su sesión
#   sudo bash actualizar.sh --quitar-cuenta NÚMERO   deja de admitirla (sus aparatos pierden el permiso)
#
# Con un directo grabándose se niega (sale con 2) y no toca nada, salvo con --aunque-haya-directo. Las grabaciones
# no se tocan; de config.json solo se quitan las opciones viejas y se ponen las nuevas (grabador.py --migrar-config).
set -euo pipefail

if [[ $EUID -ne 0 ]]; then echo "Ejecútalo con sudo." >&2; exit 1; fi
AQUI="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
# --aunque-haya-directo vale con cualquier orden (poner el nuevo o volver al de antes)
ARGS=()
for a in "$@"; do
  if [[ "$a" == --aunque-haya-directo ]]; then AUNQUE_HAYA_DIRECTO=1; else ARGS+=("$a"); fi
done
set -- ${ARGS[@]+"${ARGS[@]}"}
# shellcheck source=comun.sh
source "$AQUI/comun.sh"
ANTERIOR="$APP/anterior"
# Lo que guarda una actualización para poder volver, además del grabador: su sitio y su nombre en $ANTERIOR
AJENOS=("$SYSTEMD/audio-vod.service:audio-vod.service" "$SYSTEMD/audio-vod-puerta.service:audio-vod-puerta.service"
        "$ETC/config.json:config.json" "$ETC/cuentas.json:cuentas.json" "$ETC/dominios:dominios" "$CADDYFILE:Caddyfile")
# Uno a la vez: el temporizador de streamlink y uno lanzado a mano no se pisan
exec 9>/run/audio-vod-actualizar.lock
flock -n 9 || { echo "Ya hay otro actualizar.sh en marcha." >&2; exit 1; }

version_de() { "$APP/venv/bin/python" "$1/grabador.py" --version 2>/dev/null || true; }

actualizar() {
  if [[ "$AQUI" == "$APP" ]]; then
    echo "Lánzalo desde la carpeta servidor/ copiada del repositorio, no desde $APP." >&2
    exit 1
  fi
  negarse_si_hay_directo
  echo "==> Comprobando el grabador nuevo"
  local nueva
  nueva="$(version_de "$AQUI")"
  if [[ -z "$nueva" ]]; then
    echo "El grabador nuevo no arranca (python grabador.py --version falla)." >&2
    exit 1
  fi
  if [[ -d "$AQUI/pruebas" ]]; then
    PYTHONDONTWRITEBYTECODE=1 "$APP/venv/bin/python" -m unittest discover -s "$AQUI/pruebas" -q ||
      { echo "Las pruebas del grabador fallan: no se pone." >&2; exit 1; }
  fi
  echo "    versión $nueva (la puesta: $(version_de "$APP" || true))"

  echo "==> Guardando lo de ahora para poder volver"
  rm -rf "$ANTERIOR"
  guardar_en "$ANTERIOR"

  echo "==> Poniendo el nuevo"
  negarse_si_hay_directo   # por si empezó uno mientras tanto
  copiar_grabador "$AQUI"
  local migrado
  migrado="$("$APP/venv/bin/python" "$APP/grabador.py" --migrar-config "$ETC/config.json")" || falla_y_vuelve
  echo "    config.json: $migrado"
  if ! poner_servicios || ! arrancar_y_comprobar "$nueva"; then
    falla_y_vuelve
  fi
  echo "==> La puerta"
  arrancar_puerta || falla_y_vuelve
  local c
  for c in ${CUENTAS[@]+"${CUENTAS[@]}"}; do
    poner_cuenta "${c%%:*}" "${c#*:}" || falla_y_vuelve
    echo "    cuenta ${c#*:} admitida"
  done
  for c in ${QUITAR_DOMINIOS[@]+"${QUITAR_DOMINIOS[@]}"}; do quitar_dominio "$c"; echo "    dominio $c quitado"; done
  echo "==> Caddy"
  poner_caddy || falla_y_vuelve
  echo "==> Comprobando que responde"
  comprobar_puesta || falla_y_vuelve
  echo "Listo: grabador $nueva. Para volver a lo de antes: sudo bash $APP/actualizar.sh --volver"
}

# Algo del paso ha fallado: todo vuelve a como estaba y no se deja nada para un --volver (sería lo nuevo roto)
falla_y_vuelve() {
  echo "==> Falla: vuelvo a lo de antes" >&2
  volver_sin_preguntar || echo "    (no se pudo volver del todo: revisa sudo journalctl -u audio-vod)" >&2
  rm -rf "$ANTERIOR"
  exit 1
}

# Guarda en la carpeta $1 el grabador y lo de AJENOS que exista
guardar_en() {
  local f a
  mkdir -p "$1"
  for f in "${ARCHIVOS[@]}"; do [[ -f "$APP/$f" ]] && cp -p "$APP/$f" "$1/$f"; done
  for a in "${AJENOS[@]}"; do [[ -f "${a%%:*}" ]] && cp -p "${a%%:*}" "$1/${a#*:}"; done
  return 0
}

quitar_dominio() {
  dominios >/dev/null || true
  grep -vxF "$1" "$ETC/dominios" > "$ETC/dominios.nuevo" || true
  mv "$ETC/dominios.nuevo" "$ETC/dominios"
}

volver_sin_preguntar() {
  if [[ ! -f "$ANTERIOR/grabador.py" ]]; then
    echo "No hay un grabador anterior guardado en $ANTERIOR." >&2
    return 1
  fi
  local f a caddy_cambia=0
  # Lo de ahora pasa a ser «el anterior»: volver dos veces deja lo que había
  local cambio
  cambio="$(mktemp -d)"
  guardar_en "$cambio"
  for f in "${ARCHIVOS[@]}"; do
    # install deja un archivo nuevo: no pisa este mismo script mientras se ejecuta
    [[ -f "$ANTERIOR/$f" ]] && install -m 644 "$ANTERIOR/$f" "$APP/$f"
  done
  for a in "${AJENOS[@]}"; do
    [[ -f "$ANTERIOR/${a#*:}" ]] || continue
    cmp -s "$ANTERIOR/${a#*:}" "${a%%:*}" && continue
    [[ "${a#*:}" == Caddyfile ]] && caddy_cambia=1
    cp -p "$ANTERIOR/${a#*:}" "${a%%:*}"   # cp -p: config.json conserva su dueño y permisos (lleva la sesión)
  done
  if [[ "$caddy_cambia" == 1 ]]; then
    systemctl reload caddy && echo "    Caddy: el de antes, recargado" || echo "    (Caddy no recargó el de antes)" >&2
  fi
  # Lo que el de antes no traía (formatos.py, cloudflare_dns.py…) se queda: no estorba y vale para volver otra vez
  rm -rf "$ANTERIOR"
  mv "$cambio" "$ANTERIOR"
  chmod 755 "$ANTERIOR"
  systemctl daemon-reload
  # La puerta, con su código y sus cuentas de antes (si no había, se para)
  if [[ -f "$SYSTEMD/audio-vod-puerta.service" ]]; then
    systemctl restart audio-vod-puerta || echo "    (la puerta de antes no arranca)" >&2
  fi
  arrancar_y_comprobar "$(version_de "$APP")"
}

volver() {
  negarse_si_hay_directo
  echo "==> Volviendo al grabador anterior"
  volver_sin_preguntar
  local v
  v="$(version_de "$APP")"
  echo "Listo: grabador ${v:-de antes de la 2.0.0}."
}

streamlink_al_dia() {
  local marca="$APP/.streamlink-al-dia"
  # Una vez por semana, y nunca con un directo: se usa al empezar a grabar
  if [[ -f "$marca" ]] && [[ -z "$(find "$marca" -mtime +6)" ]]; then exit 0; fi
  if hay_directo; then echo "Hay un directo: streamlink se pondrá al día otro día."; exit 0; fi
  local antes
  antes="$("$APP/venv/bin/pip" show streamlink 2>/dev/null | awk '/^Version:/ {print $2}')"
  "$APP/venv/bin/pip" install --quiet --upgrade streamlink
  if ! "$APP/venv/bin/streamlink" --version >/dev/null 2>&1; then
    echo "streamlink nuevo no arranca: vuelvo a la $antes" >&2
    [[ -n "$antes" ]] && "$APP/venv/bin/pip" install --quiet "streamlink==$antes"
    exit 1
  fi
  touch "$marca"
  local ahora
  ahora="$("$APP/venv/bin/pip" show streamlink | awk '/^Version:/ {print $2}')"
  [[ "$ahora" == "$antes" ]] || echo "streamlink: $antes -> $ahora"
}

cloudflare() {
  # El token lo escribe el usuario en su ventana: no se enseña ni queda en el historial de la consola
  local token zona nombre
  read -r -p "Nombre del dominio (como en Cloudflare): " nombre
  read -r -p "Zone ID (en la página del dominio en Cloudflare, abajo a la derecha): " zona
  read -r -s -p "Token de la API (no se ve al escribir): " token
  echo
  [[ -n "$token" && -n "$zona" && -n "$nombre" ]] || { echo "Falta algún dato; no se guarda nada." >&2; exit 1; }
  umask 077
  TOKEN="$token" ZONA="$zona" NOMBRE="$nombre" python3 - "$ETC/cloudflare.json" <<'EOF'
import json, os, sys
json.dump({"token": os.environ["TOKEN"], "zona_id": os.environ["ZONA"], "nombre": os.environ["NOMBRE"]},
          open(sys.argv[1], "w"))
EOF
  chmod 600 "$ETC/cloudflare.json"
  chown root:root "$ETC/cloudflare.json"
  echo "Guardado en $ETC/cloudflare.json (solo root). Probando:"
  python3 "$APP/cloudflare_dns.py" && echo "    bien: el registro apunta a este servidor"
  echo "==> Añadiendo $nombre a Caddy"
  anadir_dominio "$nombre"
  poner_caddy
}

# Lo viejo (la dirección con la clave y DuckDNS), aparte del grabador: se quita al publicar la versión que trae la
# dirección dentro. Lo de antes queda en $VIEJO para --volver-lo-viejo. Recargar Caddy no corta nada: vale con directo.
VIEJO="$APP/lo-viejo"

quitar_lo_viejo() {
  [[ -s "$ETC/clave" || $# -gt 0 ]] || { echo "No queda nada viejo que quitar."; return 0; }
  echo "==> Guardando lo de ahora para poder volver"
  rm -rf "$VIEJO"
  mkdir -p "$VIEJO"
  chmod 700 "$VIEJO"
  local a
  for a in "$ETC/clave" "$ETC/dominios" "$CADDYFILE"; do [[ -f "$a" ]] && cp -p "$a" "$VIEJO/"; done
  echo "==> Quitando la dirección con la clave y los dominios viejos"
  CLAVE_QUITADA="$( [[ -s "$ETC/clave" ]] && tr -d '[:space:]' < "$ETC/clave" || true)"
  rm -f "$ETC/clave"
  for a in "$@"; do quitar_dominio "$a"; echo "    dominio $a quitado"; done
  if ! poner_caddy || ! comprobar_puesta; then
    echo "==> Falla: vuelvo a lo de antes" >&2
    volver_lo_viejo
    exit 1
  fi
  echo "Listo. Para volver a ponerlo: sudo bash $APP/actualizar.sh --volver-lo-viejo"
}

volver_lo_viejo() {
  [[ -d "$VIEJO" ]] || { echo "No hay nada guardado en $VIEJO." >&2; return 1; }
  [[ -f "$VIEJO/clave" ]] && cp -p "$VIEJO/clave" "$ETC/clave"
  [[ -f "$VIEJO/dominios" ]] && cp -p "$VIEJO/dominios" "$ETC/dominios"
  if [[ -f "$VIEJO/Caddyfile" ]] && ! cmp -s "$VIEJO/Caddyfile" "$CADDYFILE"; then
    cp -p "$VIEJO/Caddyfile" "$CADDYFILE"
    systemctl reload caddy && echo "    Caddy: el de antes, recargado" || echo "    (Caddy no recargó el de antes)" >&2
  fi
  echo "Vuelta a lo de antes de quitar lo viejo."
}

# Todo dentro de { …; exit; }: bash lo lee entero antes de empezar, así que cambiar este archivo a mitad no le afecta
{
case "${1:-}" in
  ""|--poner)
    # Lo que se hace en el mismo paso que poner el grabador nuevo (con su vuelta atrás)
    CUENTAS=(); QUITAR_DOMINIOS=()
    [[ $# -gt 0 ]] && shift
    while [[ $# -gt 0 ]]; do
      case "$1" in
        --cuenta)
          [[ "${2:-}" =~ ^[0-9]+$ && -n "${3:-}" ]] || { echo "Uso: --cuenta NÚMERO NOMBRE" >&2; exit 1; }
          CUENTAS+=("$2:$3"); shift 3 ;;
        --quitar-dominio)
          [[ -n "${2:-}" ]] || { echo "Falta el dominio" >&2; exit 1; }
          QUITAR_DOMINIOS+=("$2"); shift 2 ;;
        *) echo "No sé qué es $1" >&2; exit 1 ;;
      esac
    done
    actualizar ;;
  --volver) volver ;;
  --caddy) poner_caddy ;;
  --dominio) [[ -n "${2:-}" ]] || { echo "Falta el dominio" >&2; exit 1; }; anadir_dominio "$2"; poner_caddy ;;
  --comprobar) comprobar_puesta ;;
  --quitar-lo-viejo) shift; quitar_lo_viejo "$@" ;;
  --volver-lo-viejo) volver_lo_viejo ;;
  --cloudflare) cloudflare ;;
  --streamlink) streamlink_al_dia ;;
  --red) poner_red; echo "Red puesta: $(sysctl -n net.ipv4.tcp_slow_start_after_idle) (0 = sin enfriarse)." ;;
  --quitar-red) quitar_red; echo "Red con el valor normal de Linux." ;;
  --cuenta) poner_cuenta "${2:-}" "${3:-}"; echo "Cuenta ${3:-} admitida." ;;
  --quitar-dominio)
    [[ -n "${2:-}" ]] || { echo "Falta el dominio" >&2; exit 1; }
    quitar_dominio "$2"
    poner_caddy ;;
  --quitar-cuenta) quitar_cuenta "${2:-}"; echo "Cuenta ${2:-} quitada." ;;
  *) sed -n '2,28p' "$0" | sed 's/^# \{0,1\}//'; exit 1 ;;
esac
exit
}
