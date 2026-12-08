# Origen de esta skill

Copia de la skill `m3-expressive-compose` del proyecto m3-expressive-skill de Sanikant
(github.com/sanikantv/m3-expressive-skill), carpeta `skills/m3-expressive-compose/`, fijada al commit
`816a53d2e4ee9e4b5d6d2b075e9fd1785277f982` (26-10-2026) y traída el 2026-12-08. Se publica con la
licencia MIT de ese proyecto (`LICENSE`); `NOTICE.md` es su aviso de terceros. Del resto de aquel
repositorio (vídeo, web, `verify/`, `scripts/`, plugin) no se ha copiado ni ejecutado nada.

Sustituye a la skill `m3-expressive` de ahmed3elshaer, escrita para la 1.4.0-alpha de 2025.

## Cambios sobre el original (2026-12-08)

- **Al día con material3 1.5.0 estable** (`SKILL.md`, `references/api-status.md`, `theme.md`,
  `motion.md`, `shapes.md`, `components.md`, `audit.md`): comprobado con las fuentes publicadas en
  Google Maven de la beta02 y de la 1.5.0 (mismas piezas en pruebas, mismos avisos de obsoleto, solo
  cambios internos), con las BOM 2026.09.00, 2026.11.01 y 2026.12.00 y con lo que pide cada una
  (compileSdk 37 o 37.1). Una sola lista de piezas en pruebas, en `api-status.md`. Los ejemplos de
  código no se han vuelto a compilar con la 1.5.0: dice «unchecked».
- **Apartados nuevos**, cada dato con su fuente oficial: `predictive-back.md`, `transitions.md`,
  `haptics.md`, `accessibility.md` (con el movimiento reducido), `states.md` y `tv.md`.

Lo propio de Reswitch va encima, en `docs/DISENO.md`.
