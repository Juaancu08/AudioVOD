# Reswitch: audio recuperado para VODs de Twitch

> **Aviso:** el montaje del servidor que explica este LEEME (Oracle Cloud) no es el que se usa; el
> servidor real está en Google Cloud y está pendiente actualizarlo. Lo de instalar la app y la
> extensión sí está al día. Quien trabaje en el proyecto: [`CLAUDE.md`](CLAUDE.md) y la carpeta `docs/`.

Twitch silencia en los VODs los tramos con música con derechos. Reswitch guarda el audio del
directo en tu propio servidor y lo vuelve a poner en el VOD cuando lo ves. (La extensión en cada
versión y la carpeta donde se instala se siguen llamando AudioVOD, el nombre de antes.)

Tiene tres partes:

| Carpeta | Qué es |
|---|---|
| `servidor/` | El grabador. Vigila el canal y guarda solo el audio del directo (70–100 MB por hora). |
| `extension/` | La extensión de Chrome. En la página de un VOD pone tu audio grabado en lugar del de Twitch. |
| `tv/` | La app de Android TV y móvil, hecha sobre [Xtra](https://github.com/crackededed/Xtra). En la tele tiene su propia interfaz para el mando. |

La sincronía es exacta y automática: el audio del directo y el del VOD son los mismos datos con
la misma marca de tiempo interna, así que cada trozo se coloca en su segundo sin ajustar nada.

**Importante:** solo se puede recuperar lo que se grabó. El grabador tiene que estar encendido
*antes* de que empiece el directo (o al menos mientras dura). No sirve para VODs antiguos.

---

## Instalar la versión publicada

Todo está en la [última versión](https://github.com/Mvrex/Reswitch/releases/latest). Hace falta
tener ya un servidor grabando (más abajo), con tu cuenta de Twitch admitida en él.

**Tele, Chromecast o móvil Android:** descarga `Reswitch.apk` e instálalo y entra con tu cuenta de
Twitch: la dirección del servidor ya va dentro (se mete al publicar, desde el secreto `RESWITCH_SERVIDOR` del
repositorio; ver `docs/HERRAMIENTAS.md`) y solo entran las cuentas admitidas en el servidor. Después la app avisa de las versiones nuevas y se actualiza sola,
sin perder nada. Si tienes la app de antes, AudioVOD (hasta la 0.2.3), es otra app: desinstálala y
pon el servidor en Reswitch ([`docs/MUDANZA.md`](docs/MUDANZA.md)).

**Chrome en Windows:** descarga `instalar-extension.cmd` y ábrelo. La primera vez en cada equipo:

1. En la página `chrome://extensions` que se abre, activa «Modo de desarrollador».
2. Pulsa «Cargar descomprimida» y pega la ruta, que ya está copiada.
3. Pulsa el icono de Reswitch en la barra de Chrome: te da la bienvenida y entras con tu cuenta de Twitch.

Después se pone al día sola: el instalador deja una tarea de Windows que cada hora mira si hay versión
nueva y la pone en la misma carpeta con Chrome cerrado (al encender el PC, o si Chrome lleva unos 10 minutos
cerrado); la extensión la usa al abrir Chrome. Si alguna vez no llega, cierra Chrome y vuelve a abrir
`instalar-extension.cmd`.


## 1. Probarlo primero en tu PC (opcional, 5 minutos)

Sirve para ver que funciona antes de montar el servidor. Necesitas Python.

```powershell
pip install streamlink
```

```powershell
python servidor\grabador.py --canal NOMBRE_DEL_CANAL --carpeta datos
```

Déjalo abierto mientras el canal está en directo. Para oírlo, sirve esa carpeta con la puerta de
pruebas, que hace en el PC lo mismo que el servidor:

```powershell
python tools\puerta_local.py --carpeta datos --puerto 8787
```

Luego instala la extensión (paso 3) y, con su modo escondido (Alt+S en su ventana), pon como dirección
`http://127.0.0.1:8787` (los detalles, en `docs/HERRAMIENTAS.md`, «Probar la extensión»). Abre el VOD de ese directo (Twitch lo publica mientras aún se
emite) y ve a un momento posterior a cuando arrancaste el grabador. Chrome puede pedirte permiso
para que twitch.tv acceda a tu red local: acéptalo.

## 2. Montar el servidor gratis en Oracle

1. **Crea la máquina.** En Oracle Cloud, crea una instancia *Always Free* con imagen **Ubuntu 22.04
   o 24.04**. Sirve cualquiera de las formas gratuitas. Guarda la clave SSH y apunta la IP pública.
2. **Abre los puertos en Oracle.** En la red de la instancia (subred → lista de seguridad), añade
   dos reglas de entrada para origen `0.0.0.0/0`, protocolo TCP, puertos de destino **80** y **443**.
3. **Consigue un nombre gratis.** Chrome exige HTTPS, y para eso hace falta un nombre. En
   [duckdns.org](https://www.duckdns.org) crea un subdominio (por ejemplo `mi-audio`) y pon en él
   la IP pública de la instancia.
4. **Copia la carpeta `servidor/` a la máquina e instala:**

   ```powershell
   scp -r servidor ubuntu@IP_PUBLICA:~
   ```

   ```powershell
   ssh ubuntu@IP_PUBLICA "sudo bash ~/servidor/instalar.sh NOMBRE_DEL_CANAL mi-audio.duckdns.org"
   ```

   Al terminar te muestra la **dirección del servidor** (`https://mi-audio.duckdns.org`). La app y la
   extensión la llevan dentro al publicarse (el secreto `RESWITCH_SERVIDOR`, en `docs/HERRAMIENTAS.md`).
5. **Admite tu cuenta de Twitch:** `sudo bash /opt/audio-vod/actualizar.sh --cuenta NÚMERO NOMBRE` (el número
   lo dice `herramientas/probar_sesion_twitch.py`). Solo las cuentas admitidas pueden oír las grabaciones.

El grabador arranca solo con la máquina y se reinicia si falla. Para ver qué hace:
`sudo journalctl -u audio-vod -f`.

## 3. Instalar la extensión

En Windows, con `instalar-extension.cmd` (arriba). A mano, en cualquier sistema:

1. Abre `chrome://extensions` y activa **Modo de desarrollador** (arriba a la derecha).
2. Pulsa **Cargar descomprimida** y elige la carpeta `extension`.
3. Abre twitch.tv con tu cuenta, pulsa el icono de Reswitch y **Entrar con Twitch**. La dirección del servidor
   ya va dentro de la extensión publicada.

A partir de ahí no hay que hacer nada. Los VOD con grabación llevan el icono de Reswitch en su
miniatura, y al abrir uno suena tu grabación. El botón de Reswitch del reproductor, junto al
engranaje, dice qué suena y deja apagarla o ajustarla; en la barra del vídeo, en morado lo que
Twitch silenció y tu grabación recupera, y en rojo lo que no. El volumen y el silencio se siguen
controlando con los botones de Twitch. Donde no haya grabación suena el audio normal de Twitch.

---

## Opciones del grabador (`/etc/audio-vod/config.json`)

| Opción | Para qué |
|---|---|
| `canales` | Lista de canales a vigilar. Puedes poner varios. |
| `grabaciones_maximas` | Cuántas grabaciones se guardan, entre todos los canales (180): al llegar una más, se borra la más antigua. 0 = no borrar nunca. |
| `disco_maximo_pct` | Si el disco llega a este porcentaje (90) antes, se borran también las más antiguas hasta bajar de ahí. |
| `oauth_token` | Opcional. Tu sesión de Twitch, para grabar sin cortes por anuncios si estás suscrito al canal o tienes Turbo. |

Tras cambiar algo: `sudo systemctl restart audio-vod`.

**Espacio:** un directo de 8 horas ocupa unos 600–800 MB. El disco gratuito de Oracle (unos 47 GB)
da para aproximadamente 60 directos de ese tamaño; ajusta `grabaciones_maximas` a tu disco.

## Límites que conviene conocer

- **Anuncios.** Sin suscripción, Twitch sustituye el directo por anuncios durante las pausas
  publicitarias, y esos segundos no se pueden grabar. En esos huecos sonará el audio de Twitch
  (o silencio si está silenciado). Con `oauth_token` de una cuenta suscrita o con Turbo no ocurre.
- **Reinicios.** Si el servidor se reinicia a mitad de directo se pierden como mucho unos 30 segundos.
- **Máquinas inactivas en Oracle.** Oracle puede recuperar instancias gratuitas que apenas usan CPU
  durante días. Si te ocurre, pasar la cuenta a *Pay As You Go* (sigue siendo gratis dentro de los
  límites) lo evita.
- **Uso personal.** Las grabaciones contienen música con derechos: guárdalas para ti y no admitas
  más cuentas que la tuya.

## Si algo no va

| Síntoma | Qué mirar |
|---|---|
| «Entrar con Twitch» no entra | Que tu cuenta esté admitida (`actualizar.sh --cuenta`), que el dominio apunte a la IP y que los puertos 80/443 estén abiertos en el panel del proveedor. |
| El popup dice que no hay grabación de ese VOD | El grabador no estaba encendido durante ese directo, o el canal no guarda VODs. Mira `journalctl -u audio-vod`. |
| No suena nada al abrir el VOD | Haz un clic en la página: Chrome no deja sonar audio nuevo hasta que interactúas con ella. |
| El audio va ligeramente adelantado o retrasado | Usa «Ajuste fino» en el panel del botón de Reswitch del reproductor. No debería hacer falta. |
