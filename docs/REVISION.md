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

**R3 · Archivos grandes.** `Pantallas.kt` (906 líneas), `grabador.py` (826), `PantallaReproductor.kt` (782) y
`content.js` (624). Cuesta leerlos enteros antes de tocarlos.
*Arreglo:* partirlos al tocarlos, con lo nuevo en archivos propios (Más adelante, 1).

**R4 · El `LEEME.md` explica un montaje que no se usa** (Oracle Cloud en vez de Google Cloud).
*Arreglo:* reescribirlo si hace falta (Documentación, 1).
