#!/usr/bin/env bash
# Instala el grabador en un servidor Ubuntu (22.04 o 24.04), por ejemplo una VM gratuita de Oracle.
#
#   sudo bash instalar.sh CANAL DOMINIO
#   sudo bash instalar.sh mistreamer mi-audio.duckdns.org
#
# Se puede volver a ejecutar sin miedo: conserva la clave, la configuración y las grabaciones.
set -euo pipefail

if [[ $EUID -ne 0 ]]; then echo "Ejecútalo con sudo." >&2; exit 1; fi
if [[ $# -lt 2 ]]; then echo "Uso: sudo bash instalar.sh CANAL DOMINIO" >&2; exit 1; fi

CANAL="$(echo "$1" | tr '[:upper:]' '[:lower:]')"
DOMINIO="$2"
AQUI="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
APP=/opt/audio-vod
ETC=/etc/audio-vod
DATOS=/var/lib/audio-vod/datos

echo "==> Instalando paquetes"
export DEBIAN_FRONTEND=noninteractive
apt-get update -qq
apt-get install -y -qq python3-venv caddy openssl >/dev/null

echo "==> Preparando carpetas y usuario"
id audio-vod &>/dev/null || useradd --system --home-dir "$APP" --shell /usr/sbin/nologin audio-vod
mkdir -p "$APP" "$ETC" "$DATOS"
chown -R audio-vod:audio-vod /var/lib/audio-vod
chmod 755 /var/lib/audio-vod "$DATOS"

echo "==> Instalando streamlink"
[[ -x "$APP/venv/bin/python" ]] || python3 -m venv "$APP/venv"
"$APP/venv/bin/pip" install --quiet --upgrade pip streamlink
install -m 644 "$AQUI/grabador.py" "$APP/grabador.py"

if [[ ! -f "$ETC/config.json" ]]; then
  cat > "$ETC/config.json" <<EOF
{
  "canales": ["$CANAL"],
  "carpeta": "$DATOS",
  "dias_retencion": 30,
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

[[ -f "$ETC/clave" ]] || { openssl rand -hex 16 > "$ETC/clave"; chmod 600 "$ETC/clave"; }
CLAVE="$(cat "$ETC/clave")"

echo "==> Configurando el servicio del grabador"
cat > /etc/systemd/system/audio-vod.service <<EOF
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

echo "==> Configurando el servidor web con HTTPS"
if [[ -f /etc/caddy/Caddyfile ]] && ! grep -q "audio-vod" /etc/caddy/Caddyfile; then
  cp /etc/caddy/Caddyfile "/etc/caddy/Caddyfile.anterior.$(date +%s)"
fi
cat > /etc/caddy/Caddyfile <<EOF
# audio-vod: sirve las grabaciones solo a quien conozca la clave
{
	# Sin HTTP/3: usa el puerto UDP 443, que los cortafuegos de la nube suelen tener cerrado.
	servers {
		protocols h1 h2
	}
}

$DOMINIO {
	handle_path /$CLAVE/* {
		root * $DATOS
		header Access-Control-Allow-Origin "*"
		header Cache-Control "no-cache"
		file_server
	}
	handle {
		respond 404
	}
}
EOF

echo "==> Abriendo los puertos 80 y 443 en el cortafuegos del servidor"
if command -v iptables >/dev/null; then
  for P in 80 443; do
    iptables -C INPUT -p tcp --dport "$P" -j ACCEPT 2>/dev/null || iptables -I INPUT 1 -p tcp --dport "$P" -j ACCEPT || true
  done
fi
if command -v netfilter-persistent >/dev/null; then netfilter-persistent save >/dev/null 2>&1 || true; fi
if command -v ufw >/dev/null && ufw status | grep -q "Status: active"; then ufw allow 80,443/tcp >/dev/null; fi

systemctl daemon-reload
systemctl enable --now audio-vod >/dev/null
systemctl restart audio-vod
systemctl enable caddy >/dev/null 2>&1 || true
systemctl restart caddy

cat <<EOF

Listo. El grabador ya vigila el canal "$CANAL".

  Dirección para la extensión:   https://$DOMINIO/$CLAVE

  Ver qué hace el grabador:      sudo journalctl -u audio-vod -f
  Cambiar canal u opciones:      sudo nano $ETC/config.json && sudo systemctl restart audio-vod

Si la dirección no carga: revisa que $DOMINIO apunte a la IP pública de este servidor y que
los puertos 80 y 443 estén abiertos también en el panel de tu proveedor (Oracle: reglas de entrada de la
subred; Google Cloud: casillas "Permitir tráfico HTTP/HTTPS" de la máquina).
EOF
