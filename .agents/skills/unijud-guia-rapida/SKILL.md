---
name: unijud-guia-rapida
description: >
  Actualiza la guía rápida visual de levantamiento y el catálogo del observatorio
  cuando cambia el arranque. Usar al modificar scripts/start.ps1, scripts/bootstrap.ps1,
  scripts/totp-code.ps1, docker/scripts/start.ps1, docker/compose/compose.yaml,
  secretos sintéticos, cuentas de prueba, TOTP, puertos, README de arranque,
  docs/operations/GUIA-RAPIDA.md u observatory/data/guides.json, y al agregar
  una sección junto a Docker, front, back o tablas.
---

# unijud-guia-rapida

## Reglas compartidas

Lee AGENTS.md, SECURITY.md y docs/operations/GUIA-RAPIDA.md. Solo datos sintéticos. No copies claves, secretos TOTP ni contenido de `.poc/`. No declares un arranque verificado si no lo ejecutaste. No reescribas secciones que el cambio no toca.

## Qué mantener junto

| Pieza | Papel |
| --- | --- |
| `docs/operations/GUIA-RAPIDA.md` | Guía que lee una persona. Cada sección tiene tabla y diagrama. |
| `observatory/data/guides.json` | Los mismos pasos, para la vista Levantamiento. |
| `observatory/src/app.js` | Solo si cambia el contrato de campos. |
| `README-SKILLS.md` | Si se agrega o renombra esta skill. |

Las secciones vigentes son `DOCKER`, `FRONT`, `BACK` y `DATOS`, en ese orden. Una sección nueva va después, con `order` mayor, sin renumerar estas cuatro.

## Cuándo actuar

Actualiza la guía y el catálogo en el mismo cambio si se mueve alguno de estos contratos:

- comando, perfil, puerto, URL o contexto Docker del arranque
- orden de contenedores o nombre fijo (`unijud-oracle`, `unijud-audit-init`, `unijud-app`)
- versiones de Node, Temurin o Maven en `scripts/bootstrap.ps1`
- cuentas de prueba, archivos de secretos o el flujo TOTP
- el criterio de “listo” de un paso (salud, código impreso, causa de humo)

Si el cambio no altera esos contratos, no edites la guía.

## Procedimiento

1. Lee el script o documento que cambió y la sección afectada de `docs/operations/GUIA-RAPIDA.md`.
2. Ajusta esa sección: diagrama Mermaid, tabla de pasos y el texto de parada. Conserva el resto.
3. Refleja los mismos pasos en `observatory/data/guides.json`. Cada paso lleva `n` consecutivo, `title`, `action` y `done`. `command` es opcional. `before` lista condiciones previas, no pasos.
4. La entidad de sección lleva `id`, `order`, `title`, `summary`, `provenance` y `source`. `source` apunta a `docs/operations/GUIA-RAPIDA.md`. Procedencia `declarado`. No uses `VERIFICADO` en esta guía.
5. Cita la ruta `docs/operations/GUIA-RAPIDA.md` dentro de algún JSON de `observatory/data/` para que `update` no la marque como omitida.
6. Desde `observatory/`, ejecuta `node scripts/validate.mjs` y `node --test tests/rules.test.mjs`. No hace falta regenerar `dist/` para dar por cerrada la edición del catálogo; si lo regeneras, no afirmes que corriste la PoC.
7. Anota el ajuste en `docs/PROGRESS.md` con fecha UTC. Di qué contrato cambió y que el arranque no se reejecutó, si ese fue el caso.

## Sección nueva

Copia el bloque de `DOCKER`. Una secuencia única usa `steps` en la sección. Una vía con alternativas usa `tracks` con `id`, `title`, `when`, `before` y `steps`. La vista pinta ambos. Agrega el encabezado `##` en la guía, en el mismo orden que `order`.

## Campos que la vista pinta

`title`, `summary`, `tracks[].title`, `tracks[].when`, `tracks[].before`, `steps[].n`, `steps[].title`, `steps[].action`, `steps[].command`, `steps[].done`. Un campo nuevo no se ve hasta actualizar `levantamiento` en `observatory/src/app.js`.
