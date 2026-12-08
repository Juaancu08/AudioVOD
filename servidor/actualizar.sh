#!/usr/bin/env bash
# Pone al día el grabador de un servidor ya instalado, sin cortar un directo y con vuelta atrás.
#
#   sudo bash actualizar.sh                 pone el grabador de esta carpeta (se copia entera desde el repositorio)
#   sudo bash actualizar.sh --aunque-haya-directo   igual, aunque haya un directo: el grabador nuevo rellena el hueco
#                                           del reinicio con el VOD en curso (solo con el sí del usuario)
#   sudo bash actualizar.sh --volver        vuelve al grabador de antes de la última actualización (también admite
#                                           --aunque-haya-directo)
#   sudo bash actualizar.sh --caddy         solo vuelve a escribir y recargar Caddy (tras cambiar los dominios)
#   sudo bash actualizar.sh --dominio NOMBRE   añade un dominio al servidor (Caddy saca su certificado)
#   sudo bash actualizar.sh --quitar-dominio NOMBRE   lo quita
#   sudo bash actualizar.sh --cloudflare    pide el token y la zona de Cloudflare, los guarda (solo root) y añade el
#                                           dominio a Caddy
#   sudo bash actualizar.sh --streamlink    pone al día streamlink (lo lanza solo, cada semana, un temporizador)
#   sudo bash actualizar.sh --cuenta NÚMERO NOMBRE   admite una cuenta de Twitch (su número: lo dice
#                                           herramientas/probar_sesion_twitch.py) para entrar con su sesión
#   sudo bash actualizar.sh --quitar-cuenta NÚMERO   deja de admitirla (sus aparatos pierden el permiso)
#
# Con un directo grabándose se niega (sale con 2) y no toca nada, salvo con --aunque-haya-directo. Las grabaciones, la clave y config.json no se tocan.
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

  echo "==> Guardando el grabador de ahora para poder volver"
  rm -rf "$ANTERIOR"
  mkdir -p "$ANTERIOR"
  local f
  for f in "${ARCHIVOS[@]}"; do [[ -f "$APP/$f" ]] && cp -p "$APP/$f" "$ANTERIOR/$f"; done
  cp -p "$SYSTEMD/audio-vod.service" "$ANTERIOR/" 2>/dev/null || true

  echo "==> Poniendo el nuevo"
  negarse_si_hay_directo   # por si empezó uno mientras tanto
  copiar_grabador "$AQUI"
  if ! poner_servicios || ! arrancar_y_comprobar "$nueva"; then
    echo "==> Falla: vuelvo al de antes" >&2
    volver_sin_preguntar
    rm -rf "$ANTERIOR"   # lo guardado como «anterior» sería el nuevo roto: no se deja para un --volver
    exit 1
  fi
  echo "==> La puerta"
  arrancar_puerta || echo "    (la puerta no arranca: los aparatos que entran con Twitch no tendrán audio; el grabador sigue)" >&2
  echo "==> Caddy"
  poner_caddy || echo "    (Caddy sigue con lo que tenía)"
  echo "Listo: grabador $nueva. Para volver al de antes: sudo bash $APP/actualizar.sh --volver"
}

volver_sin_preguntar() {
  if [[ ! -f "$ANTERIOR/grabador.py" ]]; then
    echo "No hay un grabador anterior guardado en $ANTERIOR." >&2
    return 1
  fi
  local f
  # Lo de ahora pasa a ser «el anterior»: volver dos veces deja lo que había
  local cambio
  cambio="$(mktemp -d)"
  for f in "${ARCHIVOS[@]}"; do [[ -f "$APP/$f" ]] && cp -p "$APP/$f" "$cambio/$f"; done
  cp -p "$SYSTEMD/audio-vod.service" "$cambio/" 2>/dev/null || true
  for f in "${ARCHIVOS[@]}" audio-vod.service; do
    [[ -f "$ANTERIOR/$f" ]] || continue
    # install deja un archivo nuevo: no pisa este mismo script mientras se ejecuta
    if [[ "$f" == audio-vod.service ]]; then install -m 644 "$ANTERIOR/$f" "$SYSTEMD/$f"
    else install -m 644 "$ANTERIOR/$f" "$APP/$f"; fi
  done
  # Lo que el de antes no traía (formatos.py, cloudflare_dns.py…) se queda: no estorba y vale para volver otra vez
  rm -rf "$ANTERIOR"
  mv "$cambio" "$ANTERIOR"
  chmod 755 "$ANTERIOR"
  systemctl daemon-reload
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

# Todo dentro de { …; exit; }: bash lo lee entero antes de empezar, así que cambiar este archivo a mitad no le afecta
{
case "${1:-}" in
  "") actualizar ;;
  --volver) volver ;;
  --caddy) poner_caddy ;;
  --dominio) [[ -n "${2:-}" ]] || { echo "Falta el dominio" >&2; exit 1; }; anadir_dominio "$2"; poner_caddy ;;
  --quitar-dominio)
    [[ -n "${2:-}" ]] || { echo "Falta el dominio" >&2; exit 1; }
    dominios >/dev/null || true
    grep -vxF "$2" "$ETC/dominios" > "$ETC/dominios.nuevo" || true
    mv "$ETC/dominios.nuevo" "$ETC/dominios"
    poner_caddy ;;
  --cloudflare) cloudflare ;;
  --streamlink) streamlink_al_dia ;;
  --cuenta) poner_cuenta "${2:-}" "${3:-}"; echo "Cuenta ${3:-} admitida." ;;
  --quitar-cuenta) quitar_cuenta "${2:-}"; echo "Cuenta ${2:-} quitada." ;;
  *) sed -n '2,20p' "$0" | sed 's/^# \{0,1\}//'; exit 1 ;;
esac
exit
}
