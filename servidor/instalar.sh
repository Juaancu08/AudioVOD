#!/usr/bin/env bash
# Instala el grabador en un servidor Ubuntu (22.04 o 24.04), por ejemplo una máquina pequeña de Google Cloud.
#
#   sudo bash instalar.sh CANAL DOMINIO [OTRO_DOMINIO…]
#   sudo bash instalar.sh mistreamer midominio.org
#
# Se puede volver a ejecutar sin miedo: conserva la configuración, los dominios y las grabaciones, y se niega
# si hay un directo grabándose. Para poner al día un grabador ya instalado, mejor actualizar.sh (guarda el anterior).
set -euo pipefail

if [[ $EUID -ne 0 ]]; then echo "Ejecútalo con sudo." >&2; exit 1; fi
if [[ $# -lt 2 ]]; then echo "Uso: sudo bash instalar.sh CANAL DOMINIO [OTRO_DOMINIO…]" >&2; exit 1; fi

CANAL="$(echo "$1" | tr '[:upper:]' '[:lower:]')"
shift
AQUI="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
# shellcheck source=comun.sh
source "$AQUI/comun.sh"
DATOS=/var/lib/audio-vod/datos

negarse_si_hay_directo

echo "==> Instalando paquetes"
export DEBIAN_FRONTEND=noninteractive
apt-get update -qq
apt-get install -y -qq python3-venv caddy curl >/dev/null

echo "==> Preparando carpetas y usuario"
id audio-vod &>/dev/null || useradd --system --home-dir "$APP" --shell /usr/sbin/nologin audio-vod
mkdir -p "$APP" "$ETC" "$DATOS"
chown -R audio-vod:audio-vod /var/lib/audio-vod
chmod 755 /var/lib/audio-vod "$DATOS"

echo "==> Instalando streamlink y el grabador"
[[ -x "$APP/venv/bin/python" ]] || python3 -m venv "$APP/venv"
"$APP/venv/bin/pip" install --quiet --upgrade pip streamlink
touch "$APP/.streamlink-al-dia"
copiar_grabador "$AQUI"

if [[ ! -f "$ETC/config.json" ]]; then
  cat > "$ETC/config.json" <<EOF
{
  "canales": ["$CANAL"],
  "carpeta": "$DATOS",
  "grabaciones_maximas": 180,
  "disco_maximo_pct": 90,
  "segundos_por_trozo": 30,
  "segundos_entre_comprobaciones": 45,
  "streamlink": "$APP/venv/bin/streamlink",
  "oauth_token": ""
}
EOF
  chown root:audio-vod "$ETC/config.json"
  chmod 640 "$ETC/config.json"
else
  echo "    (ya había configuración en $ETC/config.json; no se toca)"
fi

for D in "$@"; do anadir_dominio "$D"; done

echo "==> Configurando el servicio del grabador y sus temporizadores"
poner_servicios

echo "==> La red, sin enfriarse entre trozos (al saltar en el vídeo)"
poner_red || echo "    (no se pudo: es solo una mejora, el resto sigue)" >&2

echo "==> Abriendo los puertos 80 y 443 en el cortafuegos del servidor"
if command -v iptables >/dev/null; then
  for P in 80 443; do
    iptables -C INPUT -p tcp --dport "$P" -j ACCEPT 2>/dev/null || iptables -I INPUT 1 -p tcp --dport "$P" -j ACCEPT || true
  done
fi
if command -v netfilter-persistent >/dev/null; then netfilter-persistent save >/dev/null 2>&1 || true; fi
if command -v ufw >/dev/null && ufw status | grep -q "Status: active"; then ufw allow 80,443/tcp >/dev/null; fi

echo "==> Arrancando el grabador"
arrancar_y_comprobar "$("$APP/venv/bin/python" "$APP/grabador.py" --version)"

echo "==> Arrancando la puerta (entrar con Twitch)"
arrancar_puerta || echo "    (la puerta no arranca: revisa sudo journalctl -u audio-vod-puerta)" >&2

echo "==> Configurando el servidor web con HTTPS"
if [[ -f "$CADDYFILE" ]] && ! grep -q "audio-vod" "$CADDYFILE"; then
  cp "$CADDYFILE" "$CADDYFILE.de-antes.$(date +%s)"
fi
poner_caddy
comprobar_puesta || echo "    (algo no responde como debe: revisa lo de arriba)" >&2

cat <<EOF

Listo. El grabador ya vigila el canal "$CANAL".

  Dirección del servidor:        https://$(dominios | head -1)  (la app y la extensión la llevan dentro al
                                 compilarse: secreto RESWITCH_SERVIDOR de GitHub; se entra con la cuenta de Twitch)

  Ver qué hace el grabador:      sudo journalctl -u audio-vod -f
  Admitir tu cuenta de Twitch:   sudo bash $APP/actualizar.sh --cuenta NÚMERO NOMBRE
  Cambiar canal u opciones:      sudo nano $ETC/config.json   (el grabador lo relee solo en un minuto)
  Poner al día el grabador:      copia servidor/ y lanza sudo bash actualizar.sh

Si la dirección no carga: revisa que el dominio apunte a la IP pública de este servidor y que los puertos 80 y 443
estén abiertos también en el panel de tu proveedor (Google Cloud: casillas "Permitir tráfico HTTP/HTTPS" de la
máquina). Con un dominio en Cloudflare, el servidor puede ponerlo al día solo: sudo bash $APP/actualizar.sh --cloudflare
EOF
