# Revisión del código

Lo que encuentra la revisión del código, de más grave a menos; cada hallazgo con su arreglo y, entre paréntesis, la
tarea de `docs/TAREAS.md` que lo recoge. Los números (R1, R2…) no cambian aunque se arreglen: un hallazgo arreglado se
queda con «*Hecho (fecha):*» y lo que se hizo.

**Todavía no se ha hecho una revisión entera** (Revisión, 1; espera a que el usuario diga si va antes que lo demás). Lo
de abajo es lo que ya se sabe al montar el método (2026-12-06), sin haber leído el código línea a línea.

## Qué se ha comprobado y qué no

- **Compila y pasa:** `tools/check.ps1` (repositorio sin datos privados, versión, sintaxis del grabador, de las
  herramientas y de la extensión, y la versión final de la app).
- **Leído por encima** (estructura y funciones): el grabador, la extensión y el código propio de la app.
- **No leído línea a línea:** nada. **Sin comprobar en marcha** hoy: nada.

## Lo que ya se sabe

**R1 · No hay ninguna prueba automática.** Ni en la app (Xtra no trae pruebas y las nuestras no existen), ni en el
grabador, ni en la extensión. La sincronía, que es el corazón del proyecto, solo se ha medido a mano en el emulador.
*Arreglo:* pruebas de la sincronía, del grabador, de comparar versiones y de la extensión, metidas en el check
(Pruebas, 1 a 4).

**R2 · Nada vigila que la dirección del servidor no se cuele en git.** El repositorio es público y el check solo mira
que `privado/` y `local.properties` no estén dentro.
*Arreglo:* que el check busque la dirección real, leída de `privado/PRIVADO.md`, en lo que va a git (Pruebas, 5).
*Hecho (2c-1):* el check busca el dominio de `privado/servidor.txt`, la IP y el dominio viejo de `privado/PRIVADO.md`.

**R3 · Archivos grandes.** `Pantallas.kt` (906 líneas), `grabador.py` (826), `PantallaReproductor.kt` (782) y
`content.js` (624). Cuesta leerlos enteros antes de tocarlos.
*Arreglo:* partirlos al tocarlos, con lo nuevo en archivos propios (Más adelante, 1).

**R4 · El `LEEME.md` explica un montaje que no se usa** (Oracle Cloud en vez de Google Cloud).
*Arreglo:* reescribirlo si hace falta (Documentación, 1).

## El servidor (análisis del 2026-12-08, objetivo «Servidor» 2)

Leído entero `servidor/grabador.py`, `instalar.sh` y `config.ejemplo.json`, y lo que usa el servidor en la app y la
extensión, sin tocar el servidor. Se comprobó, solo mirando, que el grabador del servidor es el del repositorio. Lo
difícil está bien (la sincronía por la marca de tiempo, no duplicar ni perder audio al reconectar, la escritura atómica,
los anuncios descartados, el freno por disco lleno, Caddy sin registro de accesos y sin listar carpetas, la clave de 128
bits). Lo que falta es avisar cuando algo va mal. Las mejoras, de más a menos útil; las elige el usuario:

- **S1 · Si streamlink falla, se pierde el directo entero sin dejar rastro** (`grabador.py:545-550`, `717-720`): no se
  anota el error y se reintenta en silencio; streamlink solo se actualiza al reinstalar. Arreglo: anotar el error,
  avisar si un canal lleva 2–3 min en directo sin grabarse y actualizar streamlink cada semana sin directo.
  *Hecho (2026-12-08, sin poner aún en el servidor):* el motivo de cada fallo queda en el registro y en `estado.json`,
  error a los 2,5 min en directo sin grabarse (y se reintenta cada 15 s), streamlink al día cada semana sin directo
  (`actualizar.sh --streamlink`, temporizador).
- **S2 · Sin el VOD, la grabación no la usa nadie** (`grabador.py:731`, `376-389`, `568-575`): se busca una sola vez al
  acabar y no al reiniciar. Arreglo: repasar cada 10–15 min las grabaciones de 48–72 h sin `vod_id` o sin ancla exacta.
  *Hecho (2026-12-08):* `Indice.por_repasar()` y `Vigilante.repasar()`, cada 12 min.
- **S3 · No hay un estado que la app y la extensión puedan leer**: solo `journalctl`. Arreglo: un `estado.json`
  (versión, canales, último audio, cortes, errores, GB libres, latido) y enseñarlo (lo que se ve, antes en Design).
  *Hecho el dato (2026-12-08):* `estado.json` cada 30 s. Enseñarlo va en la parte 2b, con Design.
- **S4 · Actualizar el grabador puede cortar un directo y no hay vuelta atrás** (`instalar.sh:111-112`, `79-99`, `34`):
  reinicia siempre, pisa el `Caddyfile` y no guarda el grabador anterior. Arreglo: `actualizar.sh` que se niega con un
  directo en marcha, comprueba la sintaxis, guarda el anterior y recarga Caddy; una `VERSION` en el grabador.
  *Hecho (2026-12-08):* `servidor/actualizar.sh` (y `--volver`), con lo común en `comun.sh`; `VERSION` 2.0.0.
- **S5 · Pruebas del grabador** (Pruebas, 2): `parse_lista`, las tramas TS y fMP4, `Grabacion.anadir`, `Indice.limpiar`.
  *Hecho (2026-12-08):* `servidor/pruebas`, en el check.
- **S6 · Huecos al reiniciar o reconectar**: al parar busca el VOD (hasta 90 s, `:731`, `:540`); al reconectar espera 8
  fallos (`:681-686`). Arreglo: no buscarlo al parar y pedir el enlace en el acto con un 403/404.
  *Hecho (2026-12-08):* con 403/404/410 pide otra dirección en el acto; el VOD se busca aparte y nunca al apagar.
- **S7 · Cambiar canales obliga a reiniciar** (`:796-799`). Arreglo: releer `config.json` sin tocar lo que graba.
  *Hecho (2026-12-08):* `Vigilante.poner()`, cada minuto.
- **S8 · `audiovod://servidor` cambia el servidor sin preguntar** (`GuardarServidorActivity.kt:24-29`, manifiesto
  `:75-91`): cualquier web o app puede hacerlo. Arreglo: preguntar y usar `cambiarServidor()`.
  *Hecho (2b-2b y 2c-1):* pregunta antes, y desde 2c-1 es solo el modo escondido de pruebas: sin BROWSABLE, una web ya
  no puede abrirlo (otra app instalada sí, y entonces pregunta).
- **S9 · La clave pasa por la página de Twitch** (`content.js`): se ve en las herramientas de Chrome. Arreglo: pedirlo
  desde la parte interna de la extensión y quitar el `*` de CORS.
  *En parte (2026-12-08):* la ruta nueva `/audio/` del servidor va sin CORS abierto y con el permiso de cada aparato
  (la puerta); la extensión lo pide todo desde `fondo.js` (2b-2a): la página no ve dirección, permiso ni peticiones.
  *Preparado (2c-1):* la ruta vieja con la clave convive mientras exista `/etc/audio-vod/clave`; la quita
  `actualizar.sh --quitar-lo-viejo` (con DuckDNS) al publicar la versión que trae la dirección dentro, y comprueba que
  da 404.
- **S10 · Detalles**: forzar a disco antes de renombrar (`:366-370`), no pisar un `info.json` roto (`:450-462`), caché
  larga de los `.aac`, compresión y cabeceras de seguridad en Caddy, la clave de Twitch fuera de la línea de órdenes.
  *Hecho (2026-12-08):* todo lo de la lista; la sesión de Twitch va en un archivo temporal de solo el grabador.

- **S11 · Un hueco de la grabación se pierde para siempre** (idea del usuario, 2026-12-08): un reinicio, una
  actualización, un corte o los anuncios dejan un hueco. Arreglo: rellenarlo con el audio del VOD en curso, que Twitch
  no silencia hasta que acaba el directo.
  *Hecho (2026-12-08):* `Canal.rellenar()` y `Grabacion.huecos()` / `rellenar()`, con su prueba; medido con un
  directo público (sin sesión, unos 11 s de retraso, nada silenciado, mismas marcas). Sin comprobar con un VOD solo
  para suscriptores: si el grabador no lo puede leer, el hueco se queda como estaba.

**Conectarse sin el enlace largo (recomendado):** un código corto de emparejar con QR, como twitch.tv/activate. El
aparato pide el nombre corto del servidor y enseña un código; se aprueba desde un móvil ya conectado; cada aparato
recibe un permiso propio que se puede quitar (Caddy lo comprueba con `forward_auth` contra un servicio pequeño aparte
del grabador, `servidor/api.py`, y sirve igual que hoy en `/d/<permiso>/…`, sin cambiar cómo leen la app y la
extensión). La dirección vieja sigue valiendo hasta que todos los aparatos se pasan solos. Descartadas: la clave de
cuatro palabras (una sola para todos y más débil), el QR con la dirección (la enseña y la tele no tiene cámara) y el
enlace `audiovod://` (no resuelve la tele).
